package com.example.finance.presentation.home

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.R
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.data.local.entity.WalletType
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.isDebtReimbursement
import com.example.finance.domain.repository.CategoryRepository
import com.example.finance.domain.repository.TransactionRepository
import com.example.finance.domain.repository.WalletRepository
import com.example.finance.util.currentMonth
import com.example.finance.util.currentYear
import com.example.finance.util.monthEndMillis
import com.example.finance.util.monthStartMillis
import com.example.finance.util.formatMoney
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val wallets: List<Wallet> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val totalBalance: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val recentTransactions: List<Transaction> = emptyList(),
    val spentByCategory: Map<Long, Double> = emptyMap(),
    val receivedByCategory: Map<Long, Double> = emptyMap(),
    val isLoading: Boolean = true
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val walletRepo: WalletRepository,
    private val categoryRepo: CategoryRepository,
    private val transactionRepo: TransactionRepository,
    bankCapture: com.example.finance.data.repository.BankCaptureRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val startOfMonth = monthStartMillis(currentMonth(), currentYear())
    private val endOfMonth = monthEndMillis(currentMonth(), currentYear())

    private val _uiEvent = Channel<String>(Channel.BUFFERED)
    val uiEvent = _uiEvent.receiveAsFlow()

    /** Movimientos de los bancos que esperan confirmación. */
    val pendingBankMovements: StateFlow<Int> = bankCapture.observePendingCount()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

    private val financialsFlow = combine(
        walletRepo.getTotalBalance(),
        transactionRepo.getSumByTypeAndDateRange(TransactionType.EXPENSE, startOfMonth, endOfMonth)
    ) { total, expense -> total to expense }

    private val categoriesFlow = combine(
        categoryRepo.getCategoriesByType(CategoryType.INCOME),
        categoryRepo.getCategoriesByType(CategoryType.EXPENSE)
    ) { incomeCats, expenseCats -> Pair(incomeCats, expenseCats) }

    private val monthlyTransactionsFlow = transactionRepo.getTransactionsByDateRange(startOfMonth, endOfMonth)

    val uiState: StateFlow<HomeUiState> = combine(
        walletRepo.getAllWallets(),
        transactionRepo.getRecentTransactions(10),
        financialsFlow,
        categoriesFlow,
        monthlyTransactionsFlow
    ) { wallets, recent, financials, categories, monthlyTransactions ->
        val (total, expense) = financials
        // Lo que te devuelven de un gasto compartido no es ingreso: se excluye del mes.
        val income = monthlyTransactions
            .filter { it.type == TransactionType.INCOME && !it.isDebtReimbursement }
            .sumOf { it.amount }
        val (incomeCats, expenseCats) = categories
        val spent = monthlyTransactions
            .filter { it.type == TransactionType.EXPENSE && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, txns) -> txns.sumOf { it.amount } }
        val received = monthlyTransactions
            .filter { it.type == TransactionType.INCOME && !it.isDebtReimbursement && it.categoryId != null }
            .groupBy { it.categoryId!! }
            .mapValues { (_, txns) -> txns.sumOf { it.amount } }
        HomeUiState(
            wallets = wallets,
            incomeCategories = incomeCats,
            expenseCategories = expenseCats,
            totalBalance = total,
            monthlyIncome = income,
            monthlyExpense = expense,
            recentTransactions = recent,
            spentByCategory = spent,
            receivedByCategory = received,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState()
    )

    fun addIncomeTransaction(
        walletId: Long,
        categoryId: Long,
        amount: Double,
        note: String,
        date: Long = System.currentTimeMillis()
    ) = viewModelScope.launch {
        if (amount <= 0) {
            _uiEvent.send(context.getString(R.string.err_amount_positive))
            return@launch
        }
        if (walletId == 0L || categoryId == 0L) {
            _uiEvent.send(context.getString(R.string.err_select_wallet))
            return@launch
        }

        transactionRepo.addTransaction(
            Transaction(
                walletId = walletId,
                categoryId = categoryId,
                amount = amount,
                type = TransactionType.INCOME,
                note = note,
                date = date
            )
        )
        _uiEvent.send(context.getString(R.string.msg_income_registered))
    }

    fun addExpenseTransaction(
        walletId: Long,
        categoryId: Long,
        amount: Double,
        note: String,
        expenseMode: ExpenseMode = ExpenseMode.PERSONAL,
        date: Long = System.currentTimeMillis()
    ) = viewModelScope.launch {
        if (amount <= 0) {
            _uiEvent.send(context.getString(R.string.err_amount_positive))
            return@launch
        }
        if (walletId == 0L || categoryId == 0L) {
            _uiEvent.send(context.getString(R.string.err_select_wallet))
            return@launch
        }

        val wallet = walletRepo.getWalletById(walletId)
        if (wallet == null) {
            _uiEvent.send(context.getString(R.string.err_wallet_not_found))
            return@launch
        }

        if (!wallet.canCover(amount)) {
            _uiEvent.send(context.getString(R.string.err_insufficient_balance, formatMoney(wallet.balance)))
            return@launch
        }

        transactionRepo.addTransaction(
            Transaction(
                walletId = walletId,
                categoryId = categoryId,
                amount = amount,
                type = TransactionType.EXPENSE,
                note = expenseMode.applyTo(note),
                date = date
            )
        )
        _uiEvent.send(context.getString(R.string.msg_expense_registered))
    }

    fun addTransfer(
        fromWalletId: Long,
        toWalletId: Long,
        amount: Double,
        note: String,
        date: Long = System.currentTimeMillis()
    ) = viewModelScope.launch {
        if (amount <= 0) {
            _uiEvent.send(context.getString(R.string.err_amount_positive))
            return@launch
        }
        val source = walletRepo.getWalletById(fromWalletId)
        if (source == null || walletRepo.getWalletById(toWalletId) == null) {
            _uiEvent.send(context.getString(R.string.err_wallet_not_found))
            return@launch
        }
        if (fromWalletId == toWalletId) {
            _uiEvent.send(context.getString(R.string.transactions_select_destination))
            return@launch
        }
        if (!source.canCover(amount)) {
            _uiEvent.send(context.getString(R.string.err_insufficient_balance, formatMoney(source.balance)))
            return@launch
        }

        transactionRepo.addTransaction(
            Transaction(
                walletId = fromWalletId,
                toWalletId = toWalletId,
                amount = amount,
                type = TransactionType.TRANSFER,
                note = note,
                date = date
            )
        )
        _uiEvent.send(context.getString(R.string.msg_transfer_registered))
    }

    fun createIncomeSource(name: String, colorHex: String, iconName: String, budgetLimit: Double) = viewModelScope.launch {
        if (name.isBlank()) {
            _uiEvent.send(context.getString(R.string.err_category_name_empty))
            return@launch
        }
        categoryRepo.upsertCategory(
            Category(
                name = name.trim(),
                type = CategoryType.INCOME,
                colorHex = colorHex,
                iconName = iconName,
                budgetLimit = budgetLimit
            )
        )
        _uiEvent.send(context.getString(R.string.msg_income_source_created))
    }

    fun createOutcome(name: String, colorHex: String, iconName: String, budgetLimit: Double) = viewModelScope.launch {
        if (name.isBlank()) {
            _uiEvent.send(context.getString(R.string.err_category_name_empty))
            return@launch
        }
        categoryRepo.upsertCategory(
            Category(
                name = name.trim(),
                type = CategoryType.EXPENSE,
                colorHex = colorHex,
                iconName = iconName,
                budgetLimit = budgetLimit
            )
        )
        _uiEvent.send(context.getString(R.string.msg_outcome_created))
    }

    fun createWallet(
        name: String,
        type: WalletType,
        balance: Double,
        currency: String,
        colorHex: String,
        iconName: String
    ) = viewModelScope.launch {
        if (name.isBlank()) {
            _uiEvent.send(context.getString(R.string.err_wallet_name_empty))
            return@launch
        }
        walletRepo.upsertWallet(
            Wallet(
                name = name.trim(),
                type = type,
                balance = balance,
                currency = currency,
                colorHex = colorHex,
                iconName = iconName
            )
        )
        _uiEvent.send(context.getString(R.string.msg_wallet_created))
    }

    fun updateCategory(id: Long, name: String, type: CategoryType, colorHex: String, iconName: String, budgetLimit: Double) =
        viewModelScope.launch {
            if (name.isBlank()) {
                _uiEvent.send(context.getString(R.string.err_category_name_empty))
                return@launch
            }
            categoryRepo.upsertCategory(
                Category(id = id, name = name.trim(), type = type, colorHex = colorHex, iconName = iconName, budgetLimit = budgetLimit)
            )
            _uiEvent.send(context.getString(R.string.msg_category_updated))
        }

    /** Recibe la billetera completa para conservar su id remoto. */
    fun updateWallet(wallet: Wallet) =
        viewModelScope.launch {
            if (wallet.name.isBlank()) {
                _uiEvent.send(context.getString(R.string.err_wallet_name_empty))
                return@launch
            }
            walletRepo.upsertWallet(wallet.copy(name = wallet.name.trim()))
            _uiEvent.send(context.getString(R.string.msg_wallet_updated))
        }

    fun deleteWallet(wallet: Wallet) = viewModelScope.launch {
        walletRepo.deleteWallet(wallet)
        _uiEvent.send(context.getString(R.string.msg_wallet_deleted))
    }

    fun deleteCategory(category: Category) = viewModelScope.launch {
        categoryRepo.deleteCategory(category)
        _uiEvent.send(context.getString(R.string.msg_category_deleted))
    }
}
