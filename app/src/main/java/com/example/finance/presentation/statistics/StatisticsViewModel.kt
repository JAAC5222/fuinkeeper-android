package com.example.finance.presentation.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.local.entity.CategoryType
import com.example.finance.domain.repository.*
import com.example.finance.util.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import javax.inject.Inject

data class CategorySpend(val name: String, val amount: Double, val color: String)

data class StatisticsUiState(
    val data: StatisticsData = StatisticsData(),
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
            // Se piden los últimos meses completos para la gráfica de barras.
            val start = rangeStartMillis(month, year, MONTHS_SHOWN - 1)
            val end = monthEndMillis(month, year)
            combine(
                transactionRepo.getTransactionsByDateRange(start, end),
                categoryRepo.getCategoriesByType(CategoryType.EXPENSE)
            ) { transactions, cats ->
                StatisticsUiState(buildStatistics(transactions, cats, month, year, MONTHS_SHOWN), month, year, false)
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

    private companion object {
        const val MONTHS_SHOWN = 6
    }
}
