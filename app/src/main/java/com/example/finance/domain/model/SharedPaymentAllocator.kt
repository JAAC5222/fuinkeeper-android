package com.example.finance.domain.model

/** Un pago (liquidación) entre dos personas del grupo. */
data class PaymentRecord(val fromUserId: String, val toUserId: String, val amount: Double)

/**
 * Reparte lo que una persona ya abonó entre sus gastos compartidos, del más viejo al más nuevo.
 *
 * Para cada par (X debe a Y) el saldo neto es lo que X debe menos lo que Y debe a X, descontando los
 * pagos de ambos. Lo que X ya cubrió de ese neto (sus pagos y los gastos que X pagó y Y le debe) se
 * aplica a sus partes pendientes empezando por el gasto más viejo que no esté pagado del todo, después
 * de respetar los pagos hechos expresamente a un gasto.
 */
object SharedPaymentAllocator {

    /** [items] va del más nuevo al más viejo; `ExpenseShare.paid` trae solo los pagos expresos. */
    fun allocate(items: List<SharedExpenseItem>, payments: List<PaymentRecord>): List<SharedExpenseItem> {
        // Posición de cada parte: (índice del gasto, índice de la parte).
        data class Ref(val item: Int, val share: Int)

        val debtors = items.flatMapIndexed { i, item ->
            item.shares.mapIndexedNotNull { s, share ->
                if (share.isSettled) null else Triple(share.userId, item.payerId, Ref(i, s))
            }
        }
        val result = items.map { it.shares.toMutableList() }

        fun owed(from: String, to: String) = debtors
            .filter { it.first == from && it.second == to }
            .sumOf { cents(items[it.third.item].shares[it.third.share].amount) }

        fun paid(from: String, to: String) = payments
            .filter { it.fromUserId == from && it.toUserId == to }
            .sumOf { cents(it.amount) }

        debtors.groupBy { it.first to it.second }.forEach { (pair, parts) ->
            val (debtor, payee) = pair
            val total = owed(debtor, payee)
            val net = (total - paid(debtor, payee)) - (owed(payee, debtor) - paid(payee, debtor))
            val remaining = net.coerceAtLeast(0L)

            val explicit = parts.sumOf { part ->
                val share = items[part.third.item].shares[part.third.share]
                minOf(cents(share.paid), cents(share.amount))
            }
            var pool = (total - remaining - explicit).coerceAtLeast(0L)

            // Del más viejo (final de la lista) al más nuevo.
            parts.sortedByDescending { it.third.item }.forEach { part ->
                val share = items[part.third.item].shares[part.third.share]
                val already = minOf(cents(share.paid), cents(share.amount))
                val fill = minOf(cents(share.amount) - already, pool)
                pool -= fill
                result[part.third.item][part.third.share] = share.copy(paid = (already + fill) / 100.0)
            }
        }

        return items.mapIndexed { i, item -> item.copy(shares = result[i]) }
    }

    private fun cents(value: Double): Long = Math.round(value * 100)
}
