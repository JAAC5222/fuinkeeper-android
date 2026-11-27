package com.example.finance.presentation.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.data.sync.SyncManager
import com.example.finance.domain.model.ReceivedPayment
import com.example.finance.domain.model.SettlementTag
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.repository.AuthRepository
import com.example.finance.domain.repository.SharedExpenseRepository
import com.example.finance.domain.repository.TransactionRepository
import com.example.finance.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ReceivedPaymentUiState(
    val payment: ReceivedPayment? = null,
    val wallets: List<Wallet> = emptyList(),
    val isSaving: Boolean = false,
    val failed: Boolean = false
)

/** Detecta pagos de deudas recibidos que aún no se han asignado a una billetera. */
@HiltViewModel
class ReceivedPaymentViewModel @Inject constructor(
    private val appPreferences: AppPreferences,
    private val authRepository: AuthRepository,
    private val sharedExpenseRepository: SharedExpenseRepository,
    private val transactionRepository: TransactionRepository,
    walletRepository: WalletRepository,
    private val syncManager: SyncManager
) : ViewModel() {

    private val state = MutableStateFlow(ReceivedPaymentUiState())

    /** "Después": no se vuelven a mostrar hasta que se reinicie la app. */
    private val postponed = mutableSetOf<String>()

    val uiState = combine(state, walletRepository.getAllWallets()) { current, wallets ->
        current.copy(wallets = wallets)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ReceivedPaymentUiState())

    suspend fun check() {
        if (state.value.payment != null) return
        try {
            val groupId = appPreferences.selectedGroupId.first()
                ?.takeIf { it.isNotBlank() && it != "personal" }
                ?: authRepository.listGroups().firstOrNull()?.id
                ?: return
            val userId = authRepository.resolveCurrentUserId() ?: return
            val received = sharedExpenseRepository.getSettlementsReceivedBy(groupId, userId)
            if (unassigned(received).isEmpty()) return

            // Antes de preguntar, descarga lo ya registrado desde otro dispositivo.
            val sync = syncManager.sync()
            if (sync.errors.any { it.startsWith("Pull transactions") }) return

            val next = unassigned(received).firstOrNull()
            state.update { it.copy(payment = next, failed = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Sin conexión: se reintenta en la siguiente revisión.
        }
    }

    private suspend fun unassigned(received: List<ReceivedPayment>): List<ReceivedPayment> {
        val handled = appPreferences.handledSettlements.first()
        val recorded = transactionRepository.getAllTransactions().first()
            .mapNotNull { SettlementTag.idOf(it.note) }
            .toSet()
        return received.filter {
            it.settlementId !in handled && it.settlementId !in recorded && it.settlementId !in postponed
        }
    }

    fun assignToWallet(walletId: Long, note: String) {
        val payment = state.value.payment ?: return
        if (state.value.isSaving) return
        state.update { it.copy(isSaving = true, failed = false) }

        viewModelScope.launch {
            val saved = runCatching {
                if (unassigned(listOf(payment)).isNotEmpty()) {
                    transactionRepository.addTransaction(
                        Transaction(
                            walletId = walletId,
                            amount = payment.amount,
                            type = TransactionType.INCOME,
                            note = SettlementTag.apply(payment.settlementId, note)
                        )
                    )
                }
                appPreferences.addHandledSettlement(payment.settlementId)
            }.isSuccess

            if (!saved) {
                state.update { it.copy(isSaving = false, failed = true) }
                return@launch
            }
            state.update { ReceivedPaymentUiState() }
            check() // Puede haber más pagos pendientes.
        }
    }

    fun postpone() {
        val payment = state.value.payment ?: return
        if (state.value.isSaving) return
        postponed.add(payment.settlementId)
        state.update { ReceivedPaymentUiState() }
        viewModelScope.launch { check() }
    }

    fun skip() {
        val payment = state.value.payment ?: return
        if (state.value.isSaving) return
        viewModelScope.launch {
            appPreferences.addHandledSettlement(payment.settlementId)
            state.update { ReceivedPaymentUiState() }
            check()
        }
    }
}
