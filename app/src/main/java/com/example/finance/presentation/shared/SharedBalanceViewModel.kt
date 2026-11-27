package com.example.finance.presentation.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.domain.model.MemberIncomeShare
import com.example.finance.domain.model.SharedDebt
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.domain.model.SharedSplitMode
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.model.SettlementTag
import com.example.finance.domain.repository.AuthRepository
import com.example.finance.domain.repository.SharedExpenseRepository
import com.example.finance.domain.repository.TransactionRepository
import com.example.finance.domain.repository.WalletRepository
import com.example.finance.domain.usecase.BuildIncomeSuggestionUseCase
import com.example.finance.domain.usecase.ComputeMemberIncomeSharesUseCase
import com.example.finance.domain.usecase.ResolveMonthlyIncomePeriodsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale
import javax.inject.Inject

data class SharedBalanceUiState(
    val isLoading: Boolean = false,
    val selectedGroupId: String? = null,
    val currentUserId: String? = null,
    val sharedExpenses: List<SharedExpenseItem> = emptyList(),
    val signedNetBalance: Double = 0.0,
    val debtsToPay: List<SharedDebt> = emptyList(),
    val debtBeingPaid: SharedDebt? = null,
    val isPaying: Boolean = false,
    val wallets: List<Wallet> = emptyList(),
    val paymentFailed: Boolean = false,
    val paymentRegistered: Boolean = false,
    val memberShares: List<MemberIncomeShare> = emptyList(),
    val monthlyIncomePeriod: String? = null,
    val monthlyIncomeSuggestion: Double = 0.0,
    val monthlyIncomeInput: String = "",
    val showMonthlyIncomePrompt: Boolean = false,
    val ownMonthlyIncome: Double? = null,
    val isEditingMonthlyIncome: Boolean = false,
    val isSavingMonthlyIncome: Boolean = false,
    val monthlyIncomeError: String? = null,
    val incomeReadyAnnouncementPeriod: String? = null,
    val incomeReadyAnnouncementSignature: String? = null,
    val error: String? = null
)

@HiltViewModel
class SharedBalanceViewModel @Inject constructor(
    private val appPreferences: AppPreferences,
    private val authRepository: AuthRepository,
    private val sharedExpenseRepository: SharedExpenseRepository,
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository
) : ViewModel() {

    private val resolveMonthlyIncomePeriods = ResolveMonthlyIncomePeriodsUseCase()
    private val buildIncomeSuggestion = BuildIncomeSuggestionUseCase()
    private val computeMemberIncomeShares = ComputeMemberIncomeSharesUseCase()

    private val _uiState = MutableStateFlow(SharedBalanceUiState())
    val uiState: StateFlow<SharedBalanceUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            walletRepository.getAllWallets().collect { wallets ->
                _uiState.update { it.copy(wallets = wallets) }
            }
        }
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                resolveGroupId() ?: error("No group available")
            }.onSuccess { selectedGroup ->
                _uiState.update { it.copy(selectedGroupId = selectedGroup) }
                loadDebts()
            }.onFailure {
                _uiState.update { it.copy(isLoading = false, error = "LOAD_DEBTS") }
            }
        }
    }

    private suspend fun resolveGroupId(): String? {
        val persisted = appPreferences.selectedGroupId.first()
            ?.takeIf { it.isNotBlank() && it != "personal" }
        val groups = runCatching { authRepository.listGroups() }.getOrDefault(emptyList())
        if (groups.isEmpty()) return persisted

        val resolved = groups.firstOrNull { it.id == persisted }?.id ?: groups.first().id
        if (resolved != persisted) {
            appPreferences.setSelectedGroupId(resolved)
        }
        return resolved
    }

    fun onMonthlyIncomeInputChanged(value: String) {
        _uiState.update { it.copy(monthlyIncomeInput = value, monthlyIncomeError = null) }
    }

    fun startEditingMonthlyIncome() {
        _uiState.update {
            val current = it.ownMonthlyIncome ?: return@update it
            it.copy(
                isEditingMonthlyIncome = true,
                monthlyIncomeInput = current.toInputAmount(),
                monthlyIncomeError = null
            )
        }
    }

    fun cancelEditingMonthlyIncome() {
        if (_uiState.value.isSavingMonthlyIncome) return
        _uiState.update { it.copy(isEditingMonthlyIncome = false, monthlyIncomeError = null) }
    }

    fun submitMonthlyIncome() {
        viewModelScope.launch {
            val state = _uiState.value
            val groupId = state.selectedGroupId
            val userId = state.currentUserId ?: authRepository.resolveCurrentUserId()
            val period = state.monthlyIncomePeriod

            if (groupId.isNullOrBlank() || userId.isNullOrBlank() || period.isNullOrBlank()) {
                _uiState.update { it.copy(monthlyIncomeError = "MONTHLY_INCOME_CONTEXT") }
                return@launch
            }

            val amount = state.monthlyIncomeInput.toDoubleOrNull()
            if (amount == null || amount <= 0.0) {
                _uiState.update { it.copy(monthlyIncomeError = "MONTHLY_INCOME_INVALID") }
                return@launch
            }

            _uiState.update { it.copy(isSavingMonthlyIncome = true, monthlyIncomeError = null) }
            runCatching {
                sharedExpenseRepository.upsertMonthlyIncome(
                    groupId = groupId,
                    userId = userId,
                    period = period,
                    amount = amount
                )
                _uiState.update { it.copy(isEditingMonthlyIncome = false) }
                loadMonthlyIncomeState(groupId = groupId)
            }.onFailure {
                _uiState.update { it.copy(monthlyIncomeError = "MONTHLY_INCOME_SAVE") }
            }
            _uiState.update { it.copy(isSavingMonthlyIncome = false) }
        }
    }

    private fun loadDebts() {
        viewModelScope.launch {
            val groupId = _uiState.value.selectedGroupId
            if (groupId.isNullOrBlank()) {
                _uiState.update { it.copy(isLoading = false, sharedExpenses = emptyList(), error = "NO_GROUP") }
                return@launch
            }

            _uiState.update { it.copy(isLoading = true, error = null) }
            runCatching {
                val currentUserId = authRepository.resolveCurrentUserId()
                val summary = sharedExpenseRepository.getSummary(groupId, SharedSplitMode.ALL)
                val expenses = sharedExpenseRepository.getSharedExpenses(groupId)
                Triple(summary, expenses, currentUserId)
            }.onSuccess { (summary, expenses, currentUserId) ->
                val signedNet = summary.debts.fold(0.0) { acc, debt ->
                    acc + when (currentUserId) {
                        debt.toUserId -> debt.amount
                        debt.fromUserId -> -debt.amount
                        else -> 0.0
                    }
                }

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        currentUserId = currentUserId,
                        sharedExpenses = expenses,
                        signedNetBalance = signedNet,
                        debtsToPay = summary.debts.filter { debt ->
                            debt.fromUserId == currentUserId && debt.amount >= 0.005
                        },
                        error = null
                    )
                }
                _uiState.update { current ->
                    val open = current.debtBeingPaid ?: return@update current
                    current.copy(debtBeingPaid = current.debtsToPay.firstOrNull { it.toUserId == open.toUserId })
                }
                loadMonthlyIncomeState(groupId)
            }.onFailure {
                _uiState.update { it.copy(isLoading = false, sharedExpenses = emptyList(), debtsToPay = emptyList(), error = "LOAD_DEBTS") }
            }
        }
    }

    fun startPayment(debt: SharedDebt) {
        _uiState.update { it.copy(debtBeingPaid = debt, paymentFailed = false) }
    }

    fun cancelPayment() {
        if (_uiState.value.isPaying) return
        _uiState.update { it.copy(debtBeingPaid = null, paymentFailed = false) }
    }

    /** Registra la liquidación y descuenta el importe de la billetera elegida. */
    fun payDebt(amount: Double, walletId: Long, note: String) {
        val state = _uiState.value
        val groupId = state.selectedGroupId ?: return
        val debt = state.debtBeingPaid ?: return
        if (state.isPaying || amount <= 0.0) return
        val wallet = state.wallets.firstOrNull { it.id == walletId } ?: return
        if (amount > wallet.balance + 0.005) return

        _uiState.update { it.copy(isPaying = true, paymentFailed = false) }
        viewModelScope.launch {
            runCatching {
                val settlementId =
                    sharedExpenseRepository.createSettlement(groupId, debt.fromUserId, debt.toUserId, amount)
                transactionRepository.addTransaction(
                    Transaction(
                        walletId = walletId,
                        amount = amount,
                        type = TransactionType.EXPENSE,
                        note = SettlementTag.apply(settlementId, note)
                    )
                )
                appPreferences.addHandledSettlement(settlementId)
            }.onSuccess {
                _uiState.update { it.copy(isPaying = false, debtBeingPaid = null, paymentRegistered = true) }
            }.onFailure {
                _uiState.update { it.copy(isPaying = false, paymentFailed = true) }
            }
            // También tras un fallo: el pago pudo registrarse aunque se perdiera la respuesta.
            loadDebts()
        }
    }

    fun onPaymentMessageShown() {
        _uiState.update { it.copy(paymentRegistered = false) }
    }

    fun onIncomeReadyAnnouncementDismissed() {
        viewModelScope.launch {
            val signature = _uiState.value.incomeReadyAnnouncementSignature
            if (!signature.isNullOrBlank()) {
                appPreferences.setLastIncomeReadyAnnouncement(signature)
            }
            _uiState.update {
                it.copy(
                    incomeReadyAnnouncementPeriod = null,
                    incomeReadyAnnouncementSignature = null
                )
            }
        }
    }

    private suspend fun loadMonthlyIncomeState(groupId: String) {
        val periods = resolveMonthlyIncomePeriods()
        val userId = _uiState.value.currentUserId ?: authRepository.resolveCurrentUserId()
        if (userId.isNullOrBlank()) {
            _uiState.update { it.copy(monthlyIncomeError = "MONTHLY_INCOME_CONTEXT") }
            return
        }

        runCatching {
            val targetPeriodIncomes = sharedExpenseRepository.getMonthlyIncomes(
                groupId = groupId,
                period = periods.targetPeriod
            )
            val suggestionPeriodIncomes = sharedExpenseRepository.getMonthlyIncomes(
                groupId = groupId,
                period = periods.suggestionSourcePeriod
            )

            val ownIncome = targetPeriodIncomes.firstOrNull { it.userId == userId }
            // Sugerencia = ingresos registrados en la app durante el mes a reportar;
            // si no hay ninguno, cae al ingreso reportado al backend el mes previo.
            val localSuggestion = runCatching {
                sumLocalIncomeForPeriod(periods.targetPeriod)
            }.getOrDefault(0.0)
            val suggestion = if (localSuggestion > 0.0) {
                localSuggestion
            } else {
                buildIncomeSuggestion(suggestionPeriodIncomes, userId)
            }

            var sharesFromApi = true
            val shares = runCatching {
                sharedExpenseRepository.getMonthlyIncomeShares(
                    groupId = groupId,
                    period = periods.targetPeriod
                )
            }.getOrElse {
                sharesFromApi = false
                // Fallback local por si el endpoint remoto no responde.
                computeMemberIncomeShares(targetPeriodIncomes)
            }

            val readySignature = "$groupId|${periods.targetPeriod}"
            val lastAnnouncement = appPreferences.lastIncomeReadyAnnouncement.first()
            val shouldAnnounce = sharesFromApi &&
                shares.size == 2 &&
                shares.all { it.income > 0.0 } &&
                lastAnnouncement != readySignature

            _uiState.update {
                it.copy(
                    monthlyIncomePeriod = periods.targetPeriod,
                    monthlyIncomeSuggestion = suggestion,
                    // Al recargar no se pisa lo que se está escribiendo.
                    monthlyIncomeInput = if (it.isEditingMonthlyIncome) {
                        it.monthlyIncomeInput
                    } else {
                        ownIncome?.amount?.toInputAmount() ?: suggestion.toInputAmount()
                    },
                    ownMonthlyIncome = ownIncome?.amount?.takeIf { amount -> amount > 0.0 },
                    showMonthlyIncomePrompt = ownIncome == null || ownIncome.amount <= 0.0,
                    memberShares = shares,
                    monthlyIncomeError = null,
                    incomeReadyAnnouncementPeriod = if (shouldAnnounce) periods.targetPeriod else null,
                    incomeReadyAnnouncementSignature = if (shouldAnnounce) readySignature else null
                )
            }
        }.onFailure {
            _uiState.update { it.copy(monthlyIncomeError = "MONTHLY_INCOME_LOAD") }
        }
    }

    private suspend fun sumLocalIncomeForPeriod(period: String): Double {
        val month = YearMonth.parse(period)
        val zone = ZoneId.systemDefault()
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        // Los cobros de deudas no son ingresos: no deben alterar el reparto.
        return transactionRepository
            .getTransactionsByDateRange(start, end)
            .first()
            .filter { it.type == TransactionType.INCOME && SettlementTag.idOf(it.note) == null }
            .sumOf { it.amount }
    }
}

private fun Double.toInputAmount(): String {
    val rounded = if (this % 1.0 == 0.0) String.format(Locale.US, "%.0f", this) else String.format(Locale.US, "%.2f", this)
    return rounded
}
