package com.example.finance.presentation.shared

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.example.finance.R
import com.example.finance.util.formatMoney
import kotlinx.coroutines.delay

private const val CHECK_INTERVAL_MILLIS = 60_000L

/** Mientras la app está visible, pregunta a qué billetera entró cada pago recibido. */
@Composable
fun ReceivedPaymentHost(viewModel: ReceivedPaymentViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current

    LaunchedEffect(lifecycleOwner) {
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.check()
                delay(CHECK_INTERVAL_MILLIS)
            }
        }
    }

    val payment = state.payment ?: return
    var walletId by remember(payment.settlementId) { mutableStateOf<Long?>(null) }
    val note = stringResource(R.string.received_payment_note, payment.fromUserName)

    AlertDialog(
        onDismissRequest = viewModel::postpone,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text(stringResource(R.string.received_payment_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(
                        R.string.received_payment_message,
                        payment.fromUserName,
                        formatMoney(payment.amount),
                        payment.createdAt
                    )
                )
                Text(stringResource(R.string.received_payment_question), style = MaterialTheme.typography.labelLarge)
                if (state.wallets.isEmpty()) {
                    Text(stringResource(R.string.shared_no_wallets), style = MaterialTheme.typography.bodySmall)
                }
                WalletOptions(state.wallets, walletId, enabled = !state.isSaving) { walletId = it }
                if (state.failed) {
                    Text(
                        stringResource(R.string.received_payment_error),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                TextButton(onClick = viewModel::skip, enabled = !state.isSaving) {
                    Text(stringResource(R.string.received_payment_skip))
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { walletId?.let { viewModel.assignToWallet(it, note) } },
                enabled = !state.isSaving && state.wallets.any { it.id == walletId }
            ) { Text(stringResource(R.string.received_payment_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = viewModel::postpone, enabled = !state.isSaving) {
                Text(stringResource(R.string.received_payment_later))
            }
        }
    )
}
