package com.example.finance.domain.usecase

import com.example.finance.domain.model.GroupMonthlyIncome
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlin.math.abs

class MonthlyIncomeUseCasesTest {

    @Test
    fun `resolve periods uses previous month and suggestion source month`() {
        val fixedClock = Clock.fixed(Instant.parse("2026-04-03T12:00:00Z"), ZoneOffset.UTC)
        val useCase = ResolveMonthlyIncomePeriodsUseCase(fixedClock)

        val result = useCase()

        assertEquals("2026-03", result.targetPeriod)
        assertEquals("2026-02", result.suggestionSourcePeriod)
    }

    @Test
    fun `suggestion returns last known amount for current user`() {
        val useCase = BuildIncomeSuggestionUseCase()
        val incomes = listOf(
            GroupMonthlyIncome("1", "u1", "Alice", 1200.0, "2026-02"),
            GroupMonthlyIncome("2", "u2", "Bob", 800.0, "2026-02")
        )

        val result = useCase(incomes, "u2")

        assertEquals(800.0, result, 0.0)
    }

    @Test
    fun `compute shares returns percentages based on total`() {
        val useCase = ComputeMemberIncomeSharesUseCase()
        val incomes = listOf(
            GroupMonthlyIncome("1", "u1", "Alice", 3000.0, "2026-03"),
            GroupMonthlyIncome("2", "u2", "Bob", 1000.0, "2026-03")
        )

        val result = useCase(incomes)

        assertEquals(2, result.size)
        assertEquals("u1", result[0].userId)
        assertEquals(75.0, result[0].percentage, 0.0001)
        assertEquals("u2", result[1].userId)
        assertEquals(25.0, result[1].percentage, 0.0001)

        val sum = result.sumOf { it.percentage }
        assertEquals(true, abs(sum - 100.0) < 0.0001)
    }
}

