package com.example.finance.presentation.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.data.local.entity.TransactionType
import com.example.finance.domain.model.Transaction
import com.example.finance.domain.repository.*
import com.example.finance.util.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class CategorySpend(val name: String, val amount: Double, val color: String)

data class StatisticsUiState(
    val totalIncome: Double = 0.0, val totalExpense: Double = 0.0,
    val categoryBreakdown: List<CategorySpend> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val month: Int = currentMonth(), val year: Int = currentYear(),
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val transactionRepo: TransactionRepository,
    private val categoryRepo: CategoryRepository
) : ViewModel() {
    private val _month = MutableStateFlow(currentMonth())
    private val _year = MutableStateFlow(currentYear())

    val uiState: StateFlow<StatisticsUiState> = combine(_month, _year) { m, y -> Pair(m, y) }
        .flatMapLatest { (month, year) ->
            val start = monthStartMillis(month, year)
            val end = monthEndMillis(month, year)
            combine(
                transactionRepo.getTransactionsByDateRange(start, end),
                transactionRepo.getSumByTypeAndDateRange(TransactionType.INCOME, start, end),
                transactionRepo.getSumByTypeAndDateRange(TransactionType.EXPENSE, start, end),
                categoryRepo.getCategoriesByType(CategoryType.EXPENSE)
            ) { transactions, income, expense, cats ->
                val breakdown = cats.mapNotNull { cat ->
                    val spent = transactions.filter { it.categoryId == cat.id && it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                    if (spent > 0) CategorySpend(cat.name, spent, cat.colorHex) else null
                }.sortedByDescending { it.amount }
                StatisticsUiState(income, expense, breakdown, transactions, month, year, false)
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StatisticsUiState())

    fun previousMonth() {
        val m = _month.value; val y = _year.value
        if (m == 1) { _month.value = 12; _year.value = y - 1 } else _month.value = m - 1
    }
    fun nextMonth() {
        val m = _month.value; val y = _year.value
        if (m == 12) { _month.value = 1; _year.value = y + 1 } else _month.value = m + 1
    }
}
