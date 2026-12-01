package com.example.finance.presentation.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.finance.R
import com.example.finance.domain.model.SharedDebt
import com.example.finance.domain.model.Wallet
import com.example.finance.presentation.components.walletBalanceText
import com.example.finance.util.formatMoney
import kotlin.math.abs

/** Los importes se muestran con 2 decimales: menos de medio centavo se considera igual. */
private const val CENT_TOLERANCE = 0.005

@Composable
fun PayDebtDialog(
    debt: SharedDebt,
    wallets: List<Wallet>,
    isPaying: Boolean,
    failed: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, walletId: Long, note: String) -> Unit,
    title: String = stringResource(R.string.shared_pay_title),
    summary: String = stringResource(R.string.shared_pay_summary, debt.toUserName, formatMoney(debt.amount)),
    note: String = stringResource(R.string.shared_pay_note, debt.toUserName),
    /** En false solo se puede pagar el importe completo. */
    allowPartial: Boolean = true,
    warning: String? = null
) {
    var payFull by rememberSaveable(debt.toUserId) { mutableStateOf(true) }
    var input by rememberSaveable(debt.toUserId) { mutableStateOf("") }

    var walletId by rememberSaveable(debt.toUserId) { mutableStateOf<Long?>(null) }
    val wallet = wallets.firstOrNull { it.id == walletId }

    val typed = input.toDoubleOrNull()
    val amount = when {
        payFull -> debt.amount
        typed == null || typed < CENT_TOLERANCE || typed > debt.amount + CENT_TOLERANCE -> null
        // Si equivale a la deuda, se envía exacta para no dejar residuos.
        abs(typed - debt.amount) < CENT_TOLERANCE -> debt.amount
        else -> typed
    }

    val insufficient = wallet != null && amount != null && !wallet.canCover(amount)

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(summary)
                warning?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                if (allowPartial) {
                    PaymentOption(R.string.shared_pay_full, selected = payFull, enabled = !isPaying) { payFull = true }
                    PaymentOption(R.string.shared_pay_other, selected = !payFull, enabled = !isPaying) { payFull = false }
                }
                if (!payFull) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { value ->
                            // Hasta 2 decimales; la coma se acepta como separador decimal.
                            val normalized = value.replace(',', '.')
                            if (normalized.matches(Regex("\\d*(\\.\\d{0,2})?"))) input = normalized
                        },
                        label = { Text(stringResource(R.string.label_amount)) },
                        prefix = { Text("$") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        isError = input.isNotEmpty() && amount == null,
                        enabled = !isPaying,
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (input.isNotEmpty() && amount == null) {
                        Text(
                            stringResource(R.string.shared_pay_invalid),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Text(stringResource(R.string.shared_pay_from), style = MaterialTheme.typography.labelLarge)
                if (wallets.isEmpty()) {
                    Text(stringResource(R.string.shared_no_wallets), style = MaterialTheme.typography.bodySmall)
                }
                WalletOptions(wallets, walletId, enabled = !isPaying) { walletId = it }
                if (insufficient && wallet != null) {
                    Text(
                        stringResource(R.string.err_insufficient_balance, formatMoney(wallet.balance)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (failed) {
                    Text(
                        stringResource(R.string.shared_pay_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (amount != null && wallet != null) onConfirm(amount, wallet.id, note) },
                enabled = amount != null && wallet != null && !insufficient && !isPaying
            ) {
                if (isPaying) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(stringResource(R.string.shared_pay_confirm))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isPaying) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Composable
internal fun WalletOptions(wallets: List<Wallet>, selectedId: Long?, enabled: Boolean, onSelected: (Long) -> Unit) {
    Column {
        wallets.forEach { wallet ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = wallet.id == selectedId, enabled = enabled) { onSelected(wallet.id) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = wallet.id == selectedId, onClick = { onSelected(wallet.id) }, enabled = enabled)
                Text(wallet.name, modifier = Modifier.weight(1f))
                Text(walletBalanceText(wallet), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun PaymentOption(label: Int, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, enabled = enabled, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick, enabled = enabled)
        Text(stringResource(label))
    }
}
