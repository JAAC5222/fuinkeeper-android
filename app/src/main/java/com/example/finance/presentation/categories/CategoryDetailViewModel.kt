package com.example.finance.presentation.categories

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.R
import com.example.finance.domain.model.Category
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.repository.CategoryRepository
import com.example.finance.domain.repository.TransactionRepository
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

data class CategoryDetailUiState(
    val category: Category? = null,
    val movements: List<Transaction> = emptyList(),
    val isLoading: Boolean = true
)

@HiltViewModel
class CategoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    @ApplicationContext private val context: Context
) : ViewModel() {

    private val categoryId: Long =
        savedStateHandle.get<Long>("categoryId")
            ?: savedStateHandle.get<String>("categoryId")?.toLongOrNull()
            ?: 0L
    private val _uiEvent = Channel<String>(Channel.BUFFERED)
    val uiEvent = _uiEvent.receiveAsFlow()

    val uiState: StateFlow<CategoryDetailUiState> = combine(
        categoryRepository.getAllCategories(),
        transactionRepository.getAllTransactions()
    ) { categories, transactions ->
        val category = categories.find { it.id == categoryId }
        val movements = transactions
            .filter { it.categoryId == categoryId }
            .sortedByDescending { it.date }

        CategoryDetailUiState(
            category = category,
            movements = movements,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CategoryDetailUiState()
    )

    fun updateCategory(name: String, colorHex: String, iconName: String, budgetLimit: Double) = viewModelScope.launch {
        val current = uiState.value.category
        if (current == null) {
            _uiEvent.send(context.getString(R.string.err_category_not_found))
            return@launch
        }

        if (name.isBlank()) {
            _uiEvent.send(context.getString(R.string.err_category_name_empty))
            return@launch
        }

        categoryRepository.upsertCategory(
            current.copy(
                name = name.trim(),
                colorHex = colorHex,
                iconName = iconName,
                budgetLimit = budgetLimit
            )
        )

        _uiEvent.send(context.getString(R.string.msg_category_updated))
    }

    fun deleteCategory() = viewModelScope.launch {
        uiState.value.category?.let { categoryRepository.deleteCategory(it) }
    }

    fun updateMovement(transaction: Transaction, amount: Double, note: String) = viewModelScope.launch {
        if (amount <= 0) {
            _uiEvent.send(context.getString(R.string.err_amount_positive))
            return@launch
        }

        transactionRepository.updateTransaction(
            transaction.copy(
                amount = amount,
                note = note
            )
        )
        _uiEvent.send(context.getString(R.string.msg_transaction_updated))
    }

    fun deleteMovement(transaction: Transaction) = viewModelScope.launch {
        transactionRepository.deleteTransaction(transaction)
        _uiEvent.send(context.getString(R.string.msg_transaction_deleted))
    }
}




