package com.example.finance.domain.usecase

import com.example.finance.domain.model.GroupMonthlyIncome
import com.example.finance.domain.model.MemberIncomeShare
import java.time.Clock
import java.time.YearMonth
import javax.inject.Inject

class ResolveMonthlyIncomePeriodsUseCase @Inject constructor(
    private val clock: Clock = Clock.systemDefaultZone()
) {
    operator fun invoke(now: YearMonth = YearMonth.now(clock)): MonthlyIncomePeriods {
        val targetPeriod = now.minusMonths(1)
        val suggestionSourcePeriod = targetPeriod.minusMonths(1)
        return MonthlyIncomePeriods(
            targetPeriod = targetPeriod.toString(),
            suggestionSourcePeriod = suggestionSourcePeriod.toString()
        )
    }
}

data class MonthlyIncomePeriods(
    val targetPeriod: String,
    val suggestionSourcePeriod: String
)

class BuildIncomeSuggestionUseCase @Inject constructor() {
    operator fun invoke(
        suggestionSourceIncomes: List<GroupMonthlyIncome>,
        userId: String
    ): Double {
        return suggestionSourceIncomes.firstOrNull { it.userId == userId }?.amount ?: 0.0
    }
}

class ComputeMemberIncomeSharesUseCase @Inject constructor() {
    operator fun invoke(incomes: List<GroupMonthlyIncome>): List<MemberIncomeShare> {
        if (incomes.isEmpty()) return emptyList()
        val total = incomes.sumOf { it.amount }
        if (total <= 0.0) {
            return incomes.map {
                MemberIncomeShare(
                    userId = it.userId,
                    userName = it.userName,
                    income = it.amount,
                    percentage = 0.0
                )
            }
        }

        return incomes.map {
            MemberIncomeShare(
                userId = it.userId,
                userName = it.userName,
                income = it.amount,
                percentage = (it.amount / total) * 100.0
            )
        }.sortedByDescending { it.percentage }
    }
}

