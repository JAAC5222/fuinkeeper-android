package com.example.finance.presentation.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.data.preferences.AppPreferences
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.MemberIncomeShare
import com.example.finance.domain.model.SharedDebt
import com.example.finance.domain.model.SharedExpenseItem
import com.example.finance.domain.model.SharedSplitMode
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.model.SettlementTag
import com.example.finance.domain.repository.AuthRepository
import com.example.finance.domain.repository.CategoryRepository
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
    val paymentsAvailable: Boolean = true,
    val expenseBeingPaid: SharedExpenseItem? = null,
    /** Transacciones pagadas a las que se les quitó el filtro. */
    val revealedExpenseIds: Set<String> = emptySet(),
    val expenseNotice: ExpenseNotice? = null,
    /** Gasto sin transacción original que se va a eliminar. */
    val expenseBeingDeleted: SharedExpenseItem? = null,
    val editingTransaction: Transaction? = null,
    val deletingTransaction: Transaction? = null,
    val deletingHasPayments: Boolean = false,
    val isApplyingChange: Boolean = false,
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val isDeleting: Boolean = false,
    val deleteFailed: Boolean = false,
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

enum class ExpenseNotice {
    AWAITING_PAYMENT, NOTHING_DUE, PAYMENTS_UNAVAILABLE, DELETED,
    UPDATED, SYNC_PENDING, NOT_PAYER, NO_ORIGINAL, CHANGE_FAILED, INVALID_AMOUNT
}

@HiltViewModel
class SharedBalanceViewModel @Inject constructor(
    private val appPreferences: AppPreferences,
    private val authRepository: AuthRepository,
    private val sharedExpenseRepository: SharedExpenseRepository,
    private val transactionRepository: TransactionRepository,
    private val walletRepository: WalletRepository,
    private val categoryRepository: CategoryRepository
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
        viewModelScope.launch {
            categoryRepository.getCategoriesByType(CategoryType.EXPENSE).collect { categories ->
                _uiState.update { it.copy(expenseCategories = categories) }
            }
        }
        viewModelScope.launch {
            categoryRepository.getCategoriesByType(CategoryType.INCOME).collect { categories ->
                _uiState.update { it.copy(incomeCategories = categories) }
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
                        sharedExpenses = expenses.items,
                        paymentsAvailable = expenses.paymentsAvailable,
                        expenseBeingPaid = it.expenseBeingPaid?.let { open ->
                            expenses.items.firstOrNull { item ->
                                item.id == open.id && expenses.paymentsAvailable && item.pendingFor(currentUserId) > 0.0
                            }
                        },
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

    fun onExpenseTapped(expense: SharedExpenseItem) {
        _uiState.update {
            val userId = it.currentUserId
            when {
                !it.paymentsAvailable -> it.copy(expenseNotice = ExpenseNotice.PAYMENTS_UNAVAILABLE)
                expense.isPaidFor(userId) -> it.copy(
                    revealedExpenseIds = if (expense.id in it.revealedExpenseIds) {
                        it.revealedExpenseIds - expense.id
                    } else {
                        it.revealedExpenseIds + expense.id
                    }
                )
                expense.pendingFor(userId) > 0.0 -> it.copy(expenseBeingPaid = expense, paymentFailed = false)
                expense.payerId == userId && expense.shares.isNotEmpty() ->
                    it.copy(expenseNotice = ExpenseNotice.AWAITING_PAYMENT)
                else -> it.copy(expenseNotice = ExpenseNotice.NOTHING_DUE)
            }
        }
    }

    fun onExpenseNoticeShown() {
        _uiState.update { it.copy(expenseNotice = null) }
    }

    fun cancelExpensePayment() {
        if (_uiState.value.isPaying) return
        _uiState.update { it.copy(expenseBeingPaid = null, paymentFailed = false) }
    }

    fun editExpense(expense: SharedExpenseItem) = withOriginal(expense) { original ->
        _uiState.update {
            if (original == null) {
                it.copy(expenseNotice = ExpenseNotice.NO_ORIGINAL)
            } else {
                it.copy(
                    editingTransaction = original,
                    deletingHasPayments = expense.shares.any { s -> s.paid > 0.0 }
                )
            }
        }
    }

    /** Desde la pantalla de edición: pasa a confirmar la eliminación de la misma transacción. */
    fun startDeletingEdited() {
        _uiState.update { state ->
            state.editingTransaction?.let { state.copy(editingTransaction = null, deletingTransaction = it) } ?: state
        }
    }

    fun startDeletingExpense(expense: SharedExpenseItem) = withOriginal(expense) { original ->
        _uiState.update {
            if (original == null) {
                it.copy(expenseBeingDeleted = expense, deleteFailed = false)
            } else {
                it.copy(deletingTransaction = original, deletingHasPayments = expense.shares.any { s -> s.paid > 0.0 })
            }
        }
    }

    /** Busca la transacción original de un gasto propio antes de actuar sobre él. */
    private fun withOriginal(expense: SharedExpenseItem, action: (Transaction?) -> Unit) {
        val state = _uiState.value
        val groupId = state.selectedGroupId ?: return
        if (expense.payerId != state.currentUserId) {
            _uiState.update { it.copy(expenseNotice = ExpenseNotice.NOT_PAYER) }
            return
        }
        if (state.isApplyingChange) return

        _uiState.update { it.copy(isApplyingChange = true) }
        viewModelScope.launch {
            runCatching {
                sharedExpenseRepository.findOriginalTransaction(groupId, expense.id)
                    ?.let { transactionRepository.getTransactionById(it) }
            }.onSuccess(action).onFailure {
                _uiState.update { it.copy(expenseNotice = ExpenseNotice.CHANGE_FAILED) }
            }
            _uiState.update { it.copy(isApplyingChange = false) }
        }
    }

    fun cancelTransactionChange() {
        _uiState.update { it.copy(editingTransaction = null, deletingTransaction = null) }
    }

    fun saveTransaction(
        walletId: Long,
        categoryId: Long?,
        amount: Double,
        type: TransactionType,
        note: String,
        expenseMode: ExpenseMode,
        date: Long? = null
    ) {
        val original = _uiState.value.editingTransaction ?: return
        if (amount <= 0.0 || walletId == 0L) {
            _uiState.update { it.copy(expenseNotice = ExpenseNotice.INVALID_AMOUNT) }
            return
        }
        val updated = original.copy(
            walletId = walletId,
            categoryId = categoryId,
            amount = amount,
            type = type,
            date = date ?: original.date,
            note = if (type == TransactionType.EXPENSE) expenseMode.applyTo(note) else note
        )
        applyChange(ExpenseNotice.UPDATED) { transactionRepository.updateTransaction(updated) }
    }

    fun deleteOriginalTransaction(revertBalance: Boolean) {
        val original = _uiState.value.deletingTransaction ?: return
        applyChange(ExpenseNotice.DELETED) { transactionRepository.deleteTransaction(original, revertBalance) }
    }

    /** Cambia la transacción original y espera a que se refleje en el balance compartido. */
    private fun applyChange(done: ExpenseNotice, change: suspend () -> Unit) {
        if (_uiState.value.isApplyingChange) return
        _uiState.update { it.copy(isApplyingChange = true, editingTransaction = null, deletingTransaction = null) }
        viewModelScope.launch {
            val notice = runCatching {
                change()
                if (runCatching { sharedExpenseRepository.syncChanges() }.getOrDefault(false)) {
                    done
                } else {
                    ExpenseNotice.SYNC_PENDING
                }
            }.getOrDefault(ExpenseNotice.CHANGE_FAILED)
            _uiState.update { it.copy(isApplyingChange = false, expenseNotice = notice) }
            loadDebts()
        }
    }

    fun cancelDeletingExpense() {
        if (_uiState.value.isDeleting) return
        _uiState.update { it.copy(expenseBeingDeleted = null, deleteFailed = false) }
    }

    fun deleteExpense() {
        val state = _uiState.value
        val groupId = state.selectedGroupId ?: return
        val expense = state.expenseBeingDeleted ?: return
        if (state.isDeleting) return

        _uiState.update { it.copy(isDeleting = true, deleteFailed = false) }
        viewModelScope.launch {
            runCatching {
                sharedExpenseRepository.deleteExpense(groupId, expense.id)
            }.onSuccess {
                _uiState.update {
                    it.copy(isDeleting = false, expenseBeingDeleted = null, expenseNotice = ExpenseNotice.DELETED)
                }
            }.onFailure {
                _uiState.update { it.copy(isDeleting = false, deleteFailed = true) }
            }
            loadDebts()
        }
    }

    /** Paga una sola transacción y descuenta el importe de la billetera elegida. */
    fun payExpense(walletId: Long, note: String) {
        val state = _uiState.value
        val groupId = state.selectedGroupId ?: return
        val userId = state.currentUserId ?: return
        val expense = state.expenseBeingPaid ?: return
        if (state.isPaying) return
        val wallet = state.wallets.firstOrNull { it.id == walletId } ?: return
        if (!wallet.canCover(expense.pendingFor(userId))) return

        _uiState.update { it.copy(isPaying = true, paymentFailed = false) }
        viewModelScope.launch {
            runCatching {
                val payment = sharedExpenseRepository.payExpenseShare(groupId, expense, userId)
                if (payment != null) recordPayment(payment.settlementId, payment.amount, walletId, note)
                payment != null
            }.onSuccess { paid ->
                _uiState.update { it.copy(isPaying = false, expenseBeingPaid = null, paymentRegistered = paid) }
            }.onFailure {
                _uiState.update { it.copy(isPaying = false, paymentFailed = true) }
            }
            loadDebts()
        }
    }

    private suspend fun recordPayment(settlementId: String, amount: Double, walletId: Long, note: String) {
        transactionRepository.addTransaction(
            Transaction(
                walletId = walletId,
                amount = amount,
                type = TransactionType.EXPENSE,
                note = SettlementTag.apply(settlementId, note)
            )
        )
        appPreferences.addHandledSettlement(settlementId)
    }

    /** Registra la liquidación y descuenta el importe de la billetera elegida. */
    fun payDebt(amount: Double, walletId: Long, note: String) {
        val state = _uiState.value
        val groupId = state.selectedGroupId ?: return
        val debt = state.debtBeingPaid ?: return
        if (state.isPaying || amount <= 0.0) return
        val wallet = state.wallets.firstOrNull { it.id == walletId } ?: return
        if (!wallet.canCover(amount)) return

        _uiState.update { it.copy(isPaying = true, paymentFailed = false) }
        viewModelScope.launch {
            runCatching {
                val settlementId =
                    sharedExpenseRepository.createSettlement(groupId, debt.fromUserId, debt.toUserId, amount)
                recordPayment(settlementId, amount, walletId, note)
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
