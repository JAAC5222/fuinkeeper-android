package com.example.finance.presentation.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.finance.data.local.entity.BudgetEntity
import com.example.finance.domain.model.BudgetSummary
import com.example.finance.domain.model.Category
import com.example.finance.domain.repository.*
import com.example.finance.util.*
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BudgetUiState(
    val budgetSummaries: List<BudgetSummary> = emptyList(),
    val expenseCategories: List<Category> = emptyList(),
    val month: Int = currentMonth(), val year: Int = currentYear(),
    val totalBudget: Double = 0.0, val totalSpent: Double = 0.0,
    val isLoading: Boolean = true
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class BudgetViewModel @Inject constructor(
    private val budgetRepo: BudgetRepository,
    private val categoryRepo: CategoryRepository,
    private val transactionRepo: TransactionRepository
) : ViewModel() {
    private val _month = MutableStateFlow(currentMonth())
    private val _year = MutableStateFlow(currentYear())
    private val _uiEvent = Channel<String>()
    val uiEvent = _uiEvent.receiveAsFlow()

    val uiState: StateFlow<BudgetUiState> = combine(_month, _year) { m, y -> Pair(m, y) }
        .flatMapLatest { (month, year) ->
            val start = monthStartMillis(month, year)
            val end = monthEndMillis(month, year)
            combine(budgetRepo.getBudgetsByMonth(month, year), categoryRepo.getAllCategories()) { budgets, cats ->
                Pair(budgets, cats)
            }.map { (budgets, cats) ->
                val summaries = budgets.mapNotNull { budget ->
                    val cat = cats.find { it.id == budget.categoryId } ?: return@mapNotNull null
                    val spent = transactionRepo.getSpentByCategoryAndMonth(budget.categoryId, start, end)
                    BudgetSummary(cat.id, cat.name, cat.colorHex, cat.iconName, budget.limitAmount, spent)
                }
                BudgetUiState(
                    summaries, cats.filter { it.type.name == "EXPENSE" },
                    month, year, summaries.sumOf { it.limitAmount }, summaries.sumOf { it.spentAmount }, false
                )
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), BudgetUiState())

    fun previousMonth() {
        val m = _month.value; val y = _year.value
        if (m == 1) { _month.value = 12; _year.value = y - 1 } else _month.value = m - 1
    }
    fun nextMonth() {
        val m = _month.value; val y = _year.value
        if (m == 12) { _month.value = 1; _year.value = y + 1 } else _month.value = m + 1
    }
    fun setBudget(categoryId: Long, limit: Double) = viewModelScope.launch {
        if (limit < 0) { _uiEvent.send("Budget limit must be positive"); return@launch }
        val existing = budgetRepo.getBudgetForCategory(categoryId, _month.value, _year.value)
        budgetRepo.upsertBudget(BudgetEntity(id = existing?.id ?: 0, categoryId = categoryId, month = _month.value, year = _year.value, limitAmount = limit))
        _uiEvent.send("Budget saved!")
    }
}
