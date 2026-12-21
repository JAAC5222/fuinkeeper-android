package com.example.finance.presentation.transactions

import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.R
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.model.Wallet
import com.example.finance.domain.model.ExpenseMode
import com.example.finance.domain.model.SettlementTag
import com.example.finance.domain.repository.CategoryRepository
import com.example.finance.domain.repository.TransactionRepository
import com.example.finance.domain.repository.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.util.Calendar
import javax.inject.Inject

sealed class TransactionFilter {
    object All : TransactionFilter()
    object Income : TransactionFilter()
    object Expense : TransactionFilter()
    object Transfer : TransactionFilter()
}

/** Rangos de fechas predefinidos para el filtro de periodo. */
enum class TransactionPeriod(@StringRes val label: Int) {
    ALL(R.string.transactions_filter_all),
    THIS_MONTH(R.string.transactions_period_this_month),
    LAST_MONTH(R.string.transactions_period_last_month),
    LAST_30_DAYS(R.string.transactions_period_last_30_days),
    THIS_YEAR(R.string.transactions_period_this_year);

    /** Rango [inicio, fin) en milisegundos, o null si no limita. */
    fun range(now: Long = System.currentTimeMillis()): LongRange? {
        fun startOfMonth(offset: Int) = Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.MONTH, offset)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        return when (this) {
            ALL -> null
            THIS_MONTH -> startOfMonth(0)..Long.MAX_VALUE
            LAST_MONTH -> startOfMonth(-1) until startOfMonth(0)
            LAST_30_DAYS -> (now - 30L * 24 * 60 * 60 * 1000)..Long.MAX_VALUE
            THIS_YEAR -> Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            }.timeInMillis..Long.MAX_VALUE
        }
    }
}

/** Criterios para filtrar el historial; todos se combinan con "y". */
data class TransactionCriteria(
    val type: TransactionFilter = TransactionFilter.All,
    val query: String = "",
    val walletId: Long? = null,
    val categoryId: Long? = null,
    val incomeSourceId: Long? = null,
    val period: TransactionPeriod = TransactionPeriod.ALL
) {
    /** Hay algo más que la búsqueda de texto aplicado. */
    val hasFilters: Boolean
        get() = walletId != null || categoryId != null || incomeSourceId != null || period != TransactionPeriod.ALL
    val isActive: Boolean get() = hasFilters || query.isNotBlank() || type != TransactionFilter.All

    fun matches(tx: Transaction, now: Long = System.currentTimeMillis()): Boolean {
        val typeOk = when (type) {
            TransactionFilter.All -> true
            TransactionFilter.Income -> tx.type == TransactionType.INCOME
            TransactionFilter.Expense -> tx.type == TransactionType.EXPENSE
            TransactionFilter.Transfer -> tx.type == TransactionType.TRANSFER
        }
        val text = query.trim()
        return typeOk &&
            (text.isEmpty() ||
                tx.note.contains(text, ignoreCase = true) ||
                tx.categoryName.contains(text, ignoreCase = true) ||
                tx.walletName.contains(text, ignoreCase = true) ||
                tx.toWalletName.contains(text, ignoreCase = true)) &&
            (walletId == null || tx.walletId == walletId || tx.toWalletId == walletId) &&
            (categoryId == null || tx.categoryId == categoryId) &&
            (incomeSourceId == null || tx.categoryId == incomeSourceId) &&
            (period.range(now)?.contains(tx.date) ?: true)
    }
}

data class TransactionsUiState(
    val transactions: List<Transaction> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val criteria: TransactionCriteria = TransactionCriteria(),
    val showAddSheet: Boolean = false,
    val editingTransaction: Transaction? = null,
    val isLoading: Boolean = true
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val transactionRepo: TransactionRepository,
    private val walletRepo: WalletRepository,
    private val categoryRepo: CategoryRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val _criteria = MutableStateFlow(TransactionCriteria())
    private val _showAddSheet = MutableStateFlow(false)
    private val _editingTransaction = MutableStateFlow<Transaction?>(null)
    private val _uiEvent = Channel<String>(Channel.BUFFERED)

    val uiEvent = _uiEvent.receiveAsFlow()

    val uiState: StateFlow<TransactionsUiState> = combine(
        transactionRepo.getAllTransactions(),
        walletRepo.getAllWallets(),
        categoryRepo.getCategoriesByType(CategoryType.EXPENSE),
        categoryRepo.getCategoriesByType(CategoryType.INCOME),
        combine(_criteria, _showAddSheet, _editingTransaction) { criteria, showSheet, editingTx ->
            Triple(criteria, showSheet, editingTx)
        }
    ) { transactions, wallets, expCats, incCats, (criteria, showSheet, editingTx) ->
        val now = System.currentTimeMillis()
        val filtered = transactions.filter { criteria.matches(it, now) }

        TransactionsUiState(
            transactions = filtered,
            wallets = wallets,
            expenseCategories = expCats,
            incomeCategories = incCats,
            criteria = criteria,
            showAddSheet = showSheet,
            editingTransaction = editingTx,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionsUiState()
    )

    fun setFilter(filter: TransactionFilter) = _criteria.update { it.copy(type = filter) }

    fun setSearch(query: String) = _criteria.update { it.copy(query = query) }

    fun setWallet(id: Long?) = _criteria.update { it.copy(walletId = id) }

    fun setCategory(id: Long?) = _criteria.update { it.copy(categoryId = id) }

    fun setIncomeSource(id: Long?) = _criteria.update { it.copy(incomeSourceId = id) }

    fun setPeriod(period: TransactionPeriod) = _criteria.update { it.copy(period = period) }

    /** Quita los filtros desplegables y la búsqueda. */
    fun clearFilters() = _criteria.update { TransactionCriteria(type = it.type) }

    fun showAddSheet() {
        _showAddSheet.value = true
    }

    fun hideAddSheet() {
        _showAddSheet.value = false
    }

    fun startEditTransaction(transaction: Transaction) {
        _editingTransaction.value = transaction
    }

    fun stopEditTransaction() {
        _editingTransaction.value = null
    }

    fun addTransaction(
        walletId: Long,
        categoryId: Long?,
        amount: Double,
        type: TransactionType,
        note: String,
        date: Long,
        toWalletId: Long?,
        expenseMode: ExpenseMode = ExpenseMode.PERSONAL
    ) = viewModelScope.launch {
        if (amount <= 0) {
            _uiEvent.send(context.getString(R.string.err_amount_positive))
            return@launch
        }

        if (walletId == 0L) {
            _uiEvent.send(context.getString(R.string.transactions_select_wallet))
            return@launch
        }

        if (type == TransactionType.TRANSFER && (toWalletId == null || toWalletId == 0L || toWalletId == walletId)) {
            _uiEvent.send(context.getString(R.string.transactions_select_destination))
            return@launch
        }

        transactionRepo.addTransaction(
            Transaction(
                walletId = walletId,
                categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                amount = amount,
                type = type,
                note = if (type == TransactionType.EXPENSE) expenseMode.applyTo(note) else note,
                date = date,
                toWalletId = if (type == TransactionType.TRANSFER) toWalletId else null
            )
        )

        _showAddSheet.value = false
        _uiEvent.send(context.getString(R.string.msg_transaction_added))
    }

    fun deleteTransactions(transactions: List<Transaction>, revertBalance: Boolean) = viewModelScope.launch {
        if (transactions.isEmpty()) return@launch
        transactions.forEach { transactionRepo.deleteTransaction(it, revertBalance) }
        _editingTransaction.value = null
        val message = if (transactions.size == 1) {
            context.getString(R.string.msg_transaction_deleted)
        } else {
            context.getString(R.string.msg_transactions_deleted, transactions.size)
        }
        _uiEvent.send(message)
    }

    fun updateTransaction(
        original: Transaction,
        walletId: Long,
        categoryId: Long?,
        amount: Double,
        type: TransactionType,
        note: String,
        expenseMode: ExpenseMode = ExpenseMode.PERSONAL,
        toWalletId: Long? = null,
        date: Long = original.date
    ) = viewModelScope.launch {
        if (amount <= 0) {
            _uiEvent.send(context.getString(R.string.err_amount_positive))
            return@launch
        }
        if (type == TransactionType.TRANSFER && (toWalletId == null || toWalletId == walletId)) {
            _uiEvent.send(context.getString(R.string.transactions_select_destination))
            return@launch
        }
        if (walletId == 0L) {
            _uiEvent.send(context.getString(R.string.transactions_select_wallet))
            return@launch
        }

        val editedNote = if (type == TransactionType.EXPENSE) expenseMode.applyTo(note) else note
        val settlementId = SettlementTag.idOf(original.note)

        transactionRepo.updateTransaction(
            original.copy(
                walletId = walletId,
                toWalletId = if (type == TransactionType.TRANSFER) toWalletId else null,
                categoryId = if (type == TransactionType.TRANSFER) null else categoryId,
                amount = amount,
                type = type,
                date = date,
                // La marca del pago de deuda se conserva para no volver a pedir su billetera.
                note = settlementId?.let { SettlementTag.apply(it, editedNote) } ?: editedNote
            )
        )
        _editingTransaction.value = null
        _uiEvent.send(context.getString(R.string.msg_transaction_updated))
    }
}
