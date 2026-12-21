package com.example.finance.data.repository

import com.example.finance.data.local.dao.CategoryDao
import com.example.finance.data.local.dao.TransactionDao
import com.example.finance.data.remote.FuinKeeperApi
import com.example.finance.data.remote.SettlementPublicDto
import com.example.finance.data.sync.SyncManager
import com.example.finance.data.remote.IncomeCreateDto
import com.example.finance.data.remote.ExpensePublicDto
import com.example.finance.data.remote.SettlementCreateDto
import com.example.finance.domain.model.ExpensePayment
import com.example.finance.domain.model.ExpensePaymentTag
import com.example.finance.domain.model.ExpenseShare
import com.example.finance.domain.model.GroupMonthlyIncome
import com.example.finance.domain.model.SharedDescription
import com.example.finance.domain.model.SharedExpenses
import com.example.finance.domain.model.MemberIncomeShare
import com.example.finance.domain.model.PaymentRecord
import com.example.finance.domain.model.ReceivedPayment
import com.example.finance.domain.model.SharedPaymentAllocator
import com.example.finance.domain.model.SharedDebt
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.domain.model.SharedExpenseSummary
import com.example.finance.domain.model.SharedSplitMode
import com.example.finance.domain.repository.SharedExpenseRepository
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import retrofit2.HttpException

@Singleton
class SharedExpenseRepositoryImpl @Inject constructor(
    private val api: FuinKeeperApi,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val syncManager: SyncManager
) : SharedExpenseRepository {

    private val rowDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

    override suspend fun createSettlement(groupId: String, fromUserId: String, toUserId: String, amount: Double): String =
        api.createSettlement(
            groupId,
            SettlementCreateDto(from_user_id = fromUserId, to_user_id = toUserId, amount = amount)
        ).id

    override suspend fun getSettlementsReceivedBy(groupId: String, userId: String): List<ReceivedPayment> =
        api.listSettlements(groupId)
            .filter { it.to_user.id == userId && it.from_user.id != userId && it.amount > 0.0 }
            .sortedBy { it.created_at }
            .map { ReceivedPayment(it.id, it.from_user.name, it.amount, it.created_at.toDisplayDate()) }

    override suspend fun getSummary(groupId: String, mode: SharedSplitMode): SharedExpenseSummary {
        return when (mode) {
            SharedSplitMode.ALL -> {
                val balance = api.getBalance(groupId)
                SharedExpenseSummary(
                    groupId = groupId,
                    debts = balance.balances.map { entry ->
                        SharedDebt(
                            fromUserId = entry.from_user.id,
                            fromUserName = entry.from_user.name,
                            toUserId = entry.to_user.id,
                            toUserName = entry.to_user.name,
                            amount = entry.amount
                        )
                    }
                )
            }

            SharedSplitMode.TAG_50_50,
            SharedSplitMode.TAG_PERCENTAGES,
            SharedSplitMode.TAG_0_PERCENT -> {
                val expenses = api.listExpenses(groupId)
                val expectedTag = when (mode) {
                    SharedSplitMode.TAG_50_50 -> "50/50"
                    SharedSplitMode.TAG_PERCENTAGES -> "porcentajes"
                    SharedSplitMode.TAG_0_PERCENT -> "0%"
                    else -> ""
                }

                val debts = expenses
                    .filter { it.is_shared }
                    .filter { it.matchesMode(mode, expectedTag) }
                    .flatMap { expense ->
                        if (mode == SharedSplitMode.TAG_0_PERCENT) {
                            val nonPayerSplits = expense.splits
                                .filter { split -> !split.is_settled }
                                .filter { split -> split.user.id != expense.paid_by_user.id }

                            if (nonPayerSplits.isEmpty()) {
                                emptyList()
                            } else {
                                nonPayerSplits.map { split ->
                                    val amountPerCounterparty = if (split.amount_owed > 0.0) {
                                        split.amount_owed
                                    } else {
                                        expense.total_amount / nonPayerSplits.size
                                    }
                                    SharedDebt(
                                        fromUserId = split.user.id,
                                        fromUserName = split.user.name,
                                        toUserId = expense.paid_by_user.id,
                                        toUserName = expense.paid_by_user.name,
                                        amount = amountPerCounterparty
                                    )
                                }
                            }
                        } else {
                            expense.splits
                                .filter { split -> !split.is_settled }
                                .filter { split -> split.user.id != expense.paid_by_user.id }
                                .filter { split -> split.amount_owed > 0.0 }
                                .map { split ->
                                    SharedDebt(
                                        fromUserId = split.user.id,
                                        fromUserName = split.user.name,
                                        toUserId = expense.paid_by_user.id,
                                        toUserName = expense.paid_by_user.name,
                                        amount = split.amount_owed
                                    )
                                }
                        }
                    }

                SharedExpenseSummary(groupId = groupId, debts = mergeDebts(debts))
            }
        }
    }

    private fun mergeDebts(debts: List<SharedDebt>): List<SharedDebt> {
        return debts
            .groupBy { "${it.fromUserId}:${it.toUserId}" }
            .values
            .map { grouped ->
                val first = grouped.first()
                first.copy(amount = grouped.sumOf { it.amount })
            }
            .sortedByDescending { it.amount }
    }

    private fun ExpensePublicDto.matchesMode(mode: SharedSplitMode, expectedTag: String): Boolean {
        val categoryMatch = category.toCanonicalModeTag() == expectedTag.toCanonicalModeTag()
        if (categoryMatch) return true

        val descriptionTag = description.extractModeTagFromDescription()
        if (!descriptionTag.isNullOrBlank()) {
            return descriptionTag.toCanonicalModeTag() == expectedTag.toCanonicalModeTag()
        }

        return when (mode) {
            SharedSplitMode.TAG_50_50 -> {
                val raw = category.orEmpty().trim().lowercase()
                raw == "50/50" || raw == "5050" || raw == "50_50"
            }
            SharedSplitMode.TAG_PERCENTAGES -> {
                val raw = category.orEmpty().trim().lowercase()
                raw == "porcentajes" || raw == "percentages"
            }
            SharedSplitMode.TAG_0_PERCENT -> {
                val raw = category.orEmpty().trim().lowercase()
                raw == "0%" || raw == "0_percent" || raw == "0percent"
            }
            else -> false
        }
    }

    private fun String?.toCanonicalModeTag(): String {
        val normalized = this
            .orEmpty()
            .trim()
            .lowercase()
            .replace(" ", "")
            .replace("-", "_")

        return when (normalized) {
            "50/50", "50_50", "5050" -> "50_50"
            "porcentajes", "percentages", "percentageshare", "percentage" -> "percentages"
            "0%", "0_percent", "0percent" -> "0_percent"
            else -> normalized
        }
    }

    private fun String.extractModeTagFromDescription(): String? {
        val match = Regex("^\\[MODE:([A-Z0-9_]+)]").find(trim()) ?: return null
        return match.groupValues.getOrNull(1)
    }

    override suspend fun getMonthlyIncomes(groupId: String, period: String): List<GroupMonthlyIncome> {
        return api.listIncomes(groupId, period = period)
            .map {
                GroupMonthlyIncome(
                    incomeId = it.id,
                    userId = it.user.id,
                    userName = it.user.name,
                    amount = it.amount,
                    period = it.period
                )
            }
    }

    override suspend fun upsertMonthlyIncome(groupId: String, userId: String, period: String, amount: Double) {
        val existing = api.listIncomes(groupId, period = period)
            .firstOrNull { it.user.id == userId }

        val payload = IncomeCreateDto(amount = amount, period = period)
        if (existing == null) {
            api.registerIncome(groupId, body = payload)
        } else {
            api.updateIncome(groupId, incomeId = existing.id, body = payload)
        }
    }

    override suspend fun getMonthlyIncomeShares(groupId: String, period: String): List<MemberIncomeShare> {
        return api.getIncomePercentages(groupId, period = period)
            .breakdown
            .map {
                MemberIncomeShare(
                    userId = it.user.id,
                    userName = it.user.name,
                    income = it.income,
                    percentage = it.percentage
                )
            }
            .sortedByDescending { it.percentage }
    }

    override suspend fun getSharedExpenses(groupId: String): SharedExpenses {
        val expenses = api.listExpenses(groupId)
            .filter { it.is_shared }
            .filter { expense -> expense.resolveModeTag() != "personal" }
            .sortedByDescending { it.created_at ?: it.period }
        // Sin pagos la lista se muestra igual.
        val settlements = try {
            api.listSettlements(groupId)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
        val items = expenses.map { it.toItem(settlements.orEmpty()) }
        return SharedExpenses(
            // Los pagos sin gasto asignado y los gastos que compensan la deuda cubren primero lo más viejo.
            items = if (settlements == null) {
                items
            } else {
                SharedPaymentAllocator.allocate(
                    items,
                    settlements.map { PaymentRecord(it.from_user.id, it.to_user.id, it.amount) }
                )
            },
            paymentsAvailable = settlements != null
        )
    }

    override suspend fun findOriginalTransaction(groupId: String, expenseId: String): Long? =
        syncManager.linkTransaction(groupId, expenseId)

    override suspend fun syncChanges(): Boolean = !syncManager.sync().hasErrors

    override suspend fun deleteExpense(groupId: String, expenseId: String) {
        try {
            api.deleteExpense(groupId, expenseId)
        } catch (e: HttpException) {
            if (e.code() != 404) throw e // 404: ya no existe en el backend.
        }
    }

    private suspend fun ExpensePublicDto.toItem(settlements: List<SettlementPublicDto>): SharedExpenseItem {
        val details = SharedDescription.parse(description)
        val paymentRef = details.ref ?: id
        val payments = settlements.filter {
            it.to_user.id == paid_by_user.id && ExpensePaymentTag.refOf(it.note) == paymentRef
        }
        return SharedExpenseItem(
            id = id,
            paymentRef = paymentRef,
            payerId = paid_by_user.id,
            payerName = paid_by_user.name,
            amount = total_amount,
            createdAt = created_at?.toDisplayDate() ?: period,
            tag = resolveModeTagDisplay(),
            comment = details.comment,
            categoryName = details.categoryName ?: localCategoryName(id),
            shares = splits
                .filter { it.user.id != paid_by_user.id && it.amount_owed > 0.0 }
                .map { split ->
                    ExpenseShare(
                        userId = split.user.id,
                        amount = split.amount_owed,
                        paid = payments.filter { it.from_user.id == split.user.id }.sumOf { it.amount },
                        isSettled = split.is_settled
                    )
                }
        )
    }

    /** Para gastos propios subidos sin categoría en la descripción. */
    private suspend fun localCategoryName(expenseId: String): String? =
        transactionDao.getBySharedRemoteId(expenseId)?.categoryId
            ?.let { categoryDao.getCategoryById(it)?.name }

    override suspend fun payExpenseShare(
        groupId: String,
        expense: SharedExpenseItem,
        userId: String
    ): ExpensePayment? {
        if (expense.shares.none { it.userId == userId }) return null

        suspend fun payments() = api.listSettlements(groupId).filter {
            it.from_user.id == userId && it.to_user.id == expense.payerId &&
                ExpensePaymentTag.refOf(it.note) == expense.paymentRef
        }

        // Se consulta de nuevo para no pagar dos veces; lo ya cubierto por abonos generales también cuenta.
        val before = payments()
        val due = getSharedExpenses(groupId).items
            .firstOrNull { it.id == expense.id }?.pendingFor(userId) ?: 0.0
        if (due == 0.0) return null

        return try {
            val created = api.createSettlement(
                groupId,
                SettlementCreateDto(
                    from_user_id = userId,
                    to_user_id = expense.payerId,
                    amount = due,
                    note = ExpensePaymentTag.of(expense.paymentRef)
                )
            )
            ExpensePayment(created.id, due)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // El backend pudo guardar el pago aunque la respuesta fallara.
            val knownIds = before.map { it.id }.toSet()
            val saved = runCatching { payments() }.getOrNull()?.firstOrNull { it.id !in knownIds }
                ?: throw e
            ExpensePayment(saved.id, saved.amount)
        }
    }

    private fun ExpensePublicDto.resolveModeTag(): String {
        val categoryTag = category.toCanonicalModeTag()
        if (categoryTag.isNotBlank()) return categoryTag

        val fromDescription = description.extractModeTagFromDescription()?.toCanonicalModeTag()
        return fromDescription.orEmpty()
    }

    private fun ExpensePublicDto.resolveModeTagDisplay(): String {
        return when (resolveModeTag()) {
            "50_50" -> "50/50"
            "percentages" -> "Porcentajes"
            "0_percent" -> "0%"
            else -> category?.takeIf { it.isNotBlank() } ?: "Sin tag"
        }
    }

    private fun String.toDisplayDate(): String {
        return runCatching {
            Instant.parse(this)
                .atZone(ZoneId.systemDefault())
                .toLocalDate()
                .format(rowDateFormatter)
        }.recoverCatching {
            OffsetDateTime.parse(this)
                .toLocalDate()
                .format(rowDateFormatter)
        }.getOrElse { this.take(10) }
    }
}
