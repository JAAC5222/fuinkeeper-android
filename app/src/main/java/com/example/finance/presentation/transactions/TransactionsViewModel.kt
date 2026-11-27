package com.example.finance.presentation.transactions

import android.content.Context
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
import javax.inject.Inject

sealed class TransactionFilter {
    object All : TransactionFilter()
    object Income : TransactionFilter()
    object Expense : TransactionFilter()
    object Transfer : TransactionFilter()
}

data class TransactionsUiState(
    val transactions: List<Transaction> = emptyList(),
    val wallets: List<Wallet> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val incomeCategories: List<Category> = emptyList(),
    val filter: TransactionFilter = TransactionFilter.All,
    val searchQuery: String = "",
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

    private val _filter = MutableStateFlow<TransactionFilter>(TransactionFilter.All)
    private val _searchQuery = MutableStateFlow("")
    private val _showAddSheet = MutableStateFlow(false)
    private val _editingTransaction = MutableStateFlow<Transaction?>(null)
    private val _uiEvent = Channel<String>(Channel.BUFFERED)

    val uiEvent = _uiEvent.receiveAsFlow()

    val uiState: StateFlow<TransactionsUiState> = combine(
        transactionRepo.getAllTransactions(),
        walletRepo.getAllWallets(),
        categoryRepo.getCategoriesByType(CategoryType.EXPENSE),
        categoryRepo.getCategoriesByType(CategoryType.INCOME),
        combine(_filter, _searchQuery, _showAddSheet, _editingTransaction) { filter, query, showSheet, editingTx ->
            Quadruple(filter, query, showSheet, editingTx)
        }
    ) { transactions, wallets, expCats, incCats, (filter, query, showSheet, editingTx) ->
        val filtered = transactions
            .filter { tx ->
                when (filter) {
                    TransactionFilter.All -> true
                    TransactionFilter.Income -> tx.type == TransactionType.INCOME
                    TransactionFilter.Expense -> tx.type == TransactionType.EXPENSE
                    TransactionFilter.Transfer -> tx.type == TransactionType.TRANSFER
                }
            }
            .filter { tx ->
                query.isBlank() ||
                    tx.note.contains(query, ignoreCase = true) ||
                    tx.categoryName.contains(query, ignoreCase = true) ||
                    tx.walletName.contains(query, ignoreCase = true)
            }

        TransactionsUiState(
            transactions = filtered,
            wallets = wallets,
            expenseCategories = expCats,
            incomeCategories = incCats,
            filter = filter,
            searchQuery = query,
            showAddSheet = showSheet,
            editingTransaction = editingTx,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = TransactionsUiState()
    )

    fun setFilter(filter: TransactionFilter) {
        _filter.value = filter
    }

    fun setSearch(query: String) {
        _searchQuery.value = query
    }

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
        toWalletId: Long? = null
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
                // La marca del pago de deuda se conserva para no volver a pedir su billetera.
                note = settlementId?.let { SettlementTag.apply(it, editedNote) } ?: editedNote
            )
        )
        _editingTransaction.value = null
        _uiEvent.send(context.getString(R.string.msg_transaction_updated))
    }
}

private data class Quadruple<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
