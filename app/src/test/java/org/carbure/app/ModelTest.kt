package io.carbure.app

import io.carbure.app.core.data.CarbureRepository
import io.carbure.app.core.data.ServerConfiguration
import io.carbure.app.features.budget.model.Budget
import io.carbure.app.features.budget.parseBudgetAmount
import io.carbure.app.features.insight.CreditChart
import io.carbure.app.features.insight.model.Insight
import io.carbure.app.features.insight.model.amountOfAggregate
import io.carbure.app.features.trend.model.MonthlyTrend
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.YearMonth

class BudgetTest {

    @Test
    fun `exceeded when consumption passes the budget`() {
        val budget = Budget(id = 1, budget = 100.0, consummed = 120.0, progress = 120.0)
        assertTrue(budget.isExceeded)
        assertFalse(budget.isWarning)
        assertEquals(-20.0, budget.remaining, 0.0)
    }

    @Test
    fun `warning above 80 percent while not exceeded`() {
        assertTrue(Budget(id = 1, budget = 100.0, consummed = 85.0, progress = 85.0).isWarning)
        assertFalse(Budget(id = 1, budget = 100.0, consummed = 80.0, progress = 80.0).isWarning)
    }

    @Test
    fun `display order puts budgeted lines first, largest first`() {
        val sorted = Budget.sortForDisplay(
            listOf(Budget(1, budget = 0.0), Budget(2, budget = 50.0), Budget(3, budget = 200.0), Budget(4, budget = 0.0)),
        )
        assertEquals(listOf(3, 2, 1, 4), sorted.map { it.id })
    }

    @Test
    fun `budget amount accepts only positive whole numbers`() {
        assertEquals(250, parseBudgetAmount(" 250 "))
        assertNull(parseBudgetAmount("0"))
        assertNull(parseBudgetAmount("-5"))
        assertNull(parseBudgetAmount("12.5"))
        assertNull(parseBudgetAmount("abc"))
    }
}

class InsightTest {

    private val insights = listOf(
        Insight(1, Insight.AggregateName.CREDIT, 5_000.0),
        Insight(2, Insight.AggregateName.PLANNED_BUDGET, -3_000.0),
        Insight(3, Insight.AggregateName.DEBIT, -2_000.0),
    )

    @Test
    fun `aggregates are read as absolute amounts`() {
        assertEquals(5_000.0, insights.amountOfAggregate(Insight.AggregateName.CREDIT), 0.0)
        assertEquals(3_000.0, insights.amountOfAggregate(Insight.AggregateName.PLANNED_BUDGET), 0.0)
        assertEquals(0.0, insights.amountOfAggregate("MISSING"), 0.0)
    }

    @Test
    fun `one square is 100 euros for ordinary incomes`() {
        val chart = CreditChart.build(credit = 5_000.0, planned = 3_000.0, debit = 2_050.0)
        assertEquals(100.0, chart.euroPerSquare, 0.0)
        assertEquals(50, chart.creditSquares)
        assertEquals(30, chart.plannedSquares)
        assertEquals(21, chart.debitSquares)
        assertEquals(CreditChart.Kind.Debit, chart.kindAt(20))
        assertEquals(CreditChart.Kind.Planned, chart.kindAt(21))
        assertEquals(CreditChart.Kind.Credit, chart.kindAt(30))
    }

    @Test
    fun `scale grows tenfold for large incomes and spending is capped at income`() {
        val chart = CreditChart.build(credit = 45_000.0, planned = 0.0, debit = 90_000.0)
        assertEquals(1_000.0, chart.euroPerSquare, 0.0)
        assertEquals(45, chart.creditSquares)
        assertEquals(45, chart.debitSquares)
    }

    @Test
    fun `at least one square is drawn`() {
        assertEquals(1, CreditChart.build(0.0, 0.0, 0.0).creditSquares)
    }
}

class MonthlyTrendTest {

    private val month = YearMonth.of(2026, 3)

    @Test
    fun `balance and budget usage`() {
        val trend = MonthlyTrend(month, credit = 3_000.0, plannedBudget = 2_000.0, debit = 2_500.0)
        assertEquals(500.0, trend.balance, 0.0)
        assertEquals(1.25, trend.budgetUsage!!, 1e-9)
        assertTrue(trend.isOverBudget)
        assertFalse(trend.isEmpty)
    }

    @Test
    fun `no usage without a planned budget`() {
        val trend = MonthlyTrend(month, credit = 0.0, plannedBudget = 0.0, debit = 0.0)
        assertNull(trend.budgetUsage)
        assertFalse(trend.isOverBudget)
        assertTrue(trend.isEmpty)
    }

    @Test
    fun `built from the insight aggregates`() {
        val trend = MonthlyTrend.fromInsights(
            month,
            listOf(Insight(1, "CREDIT", 10.0), Insight(2, "BUDGET-PLANIFIE", -8.0), Insight(3, "DEBIT", -6.0)),
        )
        assertEquals(MonthlyTrend(month, 10.0, 8.0, 6.0), trend)
    }

    @Test
    fun `month starts end at the given month, oldest first`() {
        val months = CarbureRepository.monthStarts(3, YearMonth.of(2026, 1))
        assertEquals(listOf(YearMonth.of(2025, 11), YearMonth.of(2025, 12), YearMonth.of(2026, 1)), months)
    }
}

class ServerConfigurationTest {

    @Test
    fun `accepts http and https urls with a host`() {
        assertTrue(ServerConfiguration.isValidUrl("http://192.168.2.2:3002/api/"))
        assertTrue(ServerConfiguration.isValidUrl("https://carbure.example.com"))
    }

    @Test
    fun `rejects other schemes and malformed input`() {
        assertFalse(ServerConfiguration.isValidUrl(""))
        assertFalse(ServerConfiguration.isValidUrl("ftp://example.com"))
        assertFalse(ServerConfiguration.isValidUrl("example.com"))
        assertFalse(ServerConfiguration.isValidUrl("http://"))
    }

    @Test
    fun `normalize adds the trailing slash once`() {
        assertEquals("http://a/api/", ServerConfiguration.normalize("http://a/api"))
        assertEquals("http://a/api/", ServerConfiguration.normalize("http://a/api/"))
    }
}
