package org.carbure.app

import kotlinx.serialization.SerializationException
import okhttp3.ResponseBody.Companion.toResponseBody
import org.carbure.app.core.network.InvalidServerUrlException
import org.carbure.app.features.banksync.BankSyncLogParser
import org.carbure.app.features.banksync.LogLine
import org.carbure.app.features.category.CategoryTree
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.login.loginErrorMessage
import org.carbure.app.features.transaction.TransactionUiState
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.features.trend.BalancePoint
import org.carbure.app.features.trend.TrendSeries
import org.carbure.app.features.trend.TrendStats
import org.carbure.app.features.trend.axisPosition
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.features.trend.niceTicks
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.UiText
import org.carbure.app.shared.errorMessage
import org.carbure.app.shared.theme.namedColor
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.YearMonth
import java.util.Locale

class CategoryTreeTest {

    private val tree = CategoryTree(
        listOf(
            Category(1, "Food", parentCategory = 0, color = "green"),
            Category(2, "restaurant", parentCategory = 1, color = "red"),
            Category(3, "Groceries", parentCategory = 1, color = "blue"),
            Category(4, "Transport", parentCategory = 0, color = "blue"),
        ),
    )

    @Test
    fun `sub-categories take their parent colour`() {
        assertEquals(namedColor("green"), tree.color(2))
        assertEquals(namedColor("blue"), tree.color(4))
    }

    @Test
    fun `children are sorted case-insensitively`() {
        assertEquals(listOf("Groceries", "restaurant"), tree.children(1).map { it.name })
        assertEquals(listOf("Food", "Transport"), tree.children(0).map { it.name })
    }

    @Test
    fun `membership covers the category and its children`() {
        assertTrue(tree.belongsTo(2, 1))
        assertTrue(tree.belongsTo(1, 1))
        assertFalse(tree.belongsTo(4, 1))
        assertTrue(tree.hasChildren(1))
        assertFalse(tree.hasChildren(4))
    }

    @Test
    fun `unknown ids resolve to the fallback category`() {
        assertEquals(Category.Unknown, tree.category(99))
    }

    @Test
    fun `transactions filter by category tree and pointed state`() {
        val state = TransactionUiState(
            transactions = listOf(
                Transaction(10, category = 2, pointed = 0),
                Transaction(11, category = 3, pointed = 1),
                Transaction(12, category = 4, pointed = 0),
                Transaction(13, category = 1, pointed = 1),
            ),
            categories = tree,
        )
        assertEquals(listOf(10, 11, 13), state.filtered(1).map { it.id })
        assertEquals("not those of the sub-categories", listOf(13), state.filtered(1, ownOnly = true).map { it.id })
        assertEquals(listOf(10, 11, 12, 13), state.filtered(TransactionUiState.ALL_CATEGORIES).map { it.id })
        assertEquals(
            listOf(10, 12),
            state.copy(hidePointed = true).filtered(TransactionUiState.ALL_CATEGORIES).map { it.id },
        )
    }
}

class TrendStatsTest {

    private fun trend(month: Int, credit: Double, debit: Double, planned: Double = 0.0) =
        MonthlyTrend(YearMonth.of(2026, month), credit, planned, debit)

    @Test
    fun `empty months are left out of every figure`() {
        val stats = TrendStats(
            listOf(trend(1, 0.0, 0.0), trend(2, 1_000.0, 800.0), trend(3, 1_000.0, 1_200.0, planned = 900.0)),
        )
        assertEquals(2, stats.populated.size)
        assertEquals(1_000.0, stats.averageSpending, 0.0)
        assertEquals(1_000.0, stats.averageIncome, 0.0)
        assertEquals(0.0, stats.totalBalance, 0.0)
        assertEquals(1, stats.overBudgetCount)
        assertEquals(3, stats.highestSpendingMonth!!.month.monthValue)
        assertEquals(2, stats.lowestSpendingMonth!!.month.monthValue)
        assertEquals(3, stats.latest!!.month.monthValue)
    }

    @Test
    fun `drift compares the recent half with the older half`() {
        val stats = TrendStats(
            listOf(trend(1, 1.0, 100.0), trend(2, 1.0, 200.0), trend(3, 1.0, 300.0), trend(4, 1.0, 400.0)),
        )
        assertEquals(200.0, stats.spendingDrift!!, 0.0)
        assertNull(TrendStats(stats.trends.take(3)).spendingDrift)
    }

    @Test
    fun `a zero sample is inserted where the balance changes sign`() {
        val points = TrendStats.balancePoints(listOf(trend(1, 300.0, 200.0), trend(2, 100.0, 400.0)))
        val start = YearMonth.of(2026, 1).axisPosition()
        assertEquals(3, points.size)
        assertEquals(BalancePoint(start, 100.0), points[0])
        assertEquals(start + 0.25, points[1].x, 1e-9)
        assertEquals(0.0, points[1].value, 0.0)
        assertEquals(-300.0, points[2].value, 0.0)
    }

    @Test
    fun `no crossing sample when a month sits on zero`() {
        val points = TrendStats.balancePoints(listOf(trend(1, 100.0, 100.0), trend(2, 100.0, 300.0)))
        assertEquals(2, points.size)
    }

    @Test
    fun `value range is padded and always includes zero`() {
        val stats = TrendStats(listOf(trend(1, 1_000.0, 500.0)))
        val range = stats.valueRange(setOf(TrendSeries.Credit))
        assertEquals(-100.0, range.start, 1e-9)
        assertEquals(1_100.0, range.endInclusive, 1e-9)
        val mirrored = stats.valueRange(setOf(TrendSeries.Debit))
        assertEquals(-550.0, mirrored.start, 1e-9)
        assertEquals(50.0, mirrored.endInclusive, 1e-9)
    }

    @Test
    fun `axis ticks are round and include zero`() {
        val ticks = niceTicks(-550.0, 1_100.0, 4)
        assertTrue(0.0 in ticks)
        assertEquals(listOf(-500.0, 0.0, 500.0, 1_000.0), ticks)
    }
}

class AmountFormatterTest {

    @Before
    fun pinLocale() {
        AmountFormatter.localeOverride = Locale.US
    }

    @After
    fun resetLocale() {
        AmountFormatter.localeOverride = null
        AmountFormatter.setCurrency(null)
    }

    @Test
    fun `currency formats`() {
        assertEquals("€1,234.50", AmountFormatter.currency(1_234.5))
        assertEquals("€1,235", AmountFormatter.wholeCurrency(1_234.6))
        assertEquals("+€12.30", AmountFormatter.signedCurrency(12.3))
        assertEquals("-€12.30", AmountFormatter.signedCurrency(-12.3))
        assertEquals("€0.00", AmountFormatter.signedCurrency(0.0))
    }

    @Test
    fun `whole amounts carry their sign unless rounded to zero`() {
        assertEquals("-€350", AmountFormatter.signedWholeCurrency(-350.4))
        assertEquals("+€20", AmountFormatter.signedWholeCurrency(20.0))
        assertEquals("€0", AmountFormatter.signedWholeCurrency(0.0))
        assertEquals("€0", AmountFormatter.signedWholeCurrency(-0.3))
    }

    @Test
    fun `amounts carry the currency of the server, with its decimals`() {
        AmountFormatter.setCurrency("USD")
        assertEquals("$12.30", AmountFormatter.currency(12.3))
        assertEquals("-$350", AmountFormatter.signedWholeCurrency(-350.0))
        assertEquals("2 k$", AmountFormatter.compactCurrency(2_000.0))

        AmountFormatter.setCurrency("JPY")
        assertEquals("+¥1,200", AmountFormatter.signedCurrency(1_200.0))
    }

    @Test
    fun `compact amounts`() {
        assertEquals("2 k€", AmountFormatter.compactCurrency(2_000.0))
        assertEquals("-3 M€", AmountFormatter.compactCurrency(-3_000_000.0))
        assertEquals("€500", AmountFormatter.compactCurrency(500.0))
    }

    @Test
    fun `percent is read on a 0 to 100 scale`() {
        assertEquals("86%", AmountFormatter.percent(86.0))
    }
}

class LoginErrorsTest {

    private fun http(code: Int) = HttpException(Response.error<Unit>(code, "".toResponseBody()))

    @Test
    fun `http statuses map to dedicated messages`() {
        assertEquals(UiText.Resource(R.string.error_invalid_credentials), loginErrorMessage(http(401)))
        assertEquals(UiText.Resource(R.string.error_server_not_found), loginErrorMessage(http(404)))
        assertEquals(UiText.Resource(R.string.error_server), loginErrorMessage(http(500)))
        assertEquals(UiText.Resource(R.string.error_account_locked), loginErrorMessage(http(423)))
    }

    @Test
    fun `a refused login shows the message of the server`() {
        val error = HttpException(Response.error<Unit>(403, """{"error":"MFA required","code":403}""".toResponseBody()))
        assertEquals(UiText.Raw("MFA required"), loginErrorMessage(error))
    }

    @Test
    fun `network failures map to connection messages`() {
        assertEquals(UiText.Resource(R.string.error_invalid_server_url), loginErrorMessage(InvalidServerUrlException()))
        assertEquals(UiText.Resource(R.string.error_unable_to_connect), loginErrorMessage(IOException("down")))
    }

    @Test
    fun `an unexpected failure never shows its English message`() {
        assertEquals(
            UiText.Resource(R.string.error_connection),
            loginErrorMessage(IllegalStateException("Unexpected login response")),
        )
    }

    @Test
    fun `a failed request is explained in the language of the app`() {
        assertEquals(UiText.Resource(R.string.error_unable_to_connect), errorMessage(IOException("down")))
        assertEquals(UiText.Resource(R.string.error_server_code, listOf(500)), errorMessage(http(500)))
        assertEquals(UiText.Resource(R.string.error_server_code, listOf(403)), errorMessage(http(403)))
        val readOnly = HttpException(Response.error<Unit>(403, """{"error_code":"read_only"}""".toResponseBody()))
        assertEquals(UiText.Resource(R.string.error_read_only), errorMessage(readOnly))
        assertEquals(UiText.Resource(R.string.error_invalid_response), errorMessage(SerializationException("bad")))
        assertEquals(UiText.Resource(R.string.error_server), errorMessage(IllegalStateException("bug")))
    }
}

class BankSyncLogParserTest {

    @Test
    fun `json lines use message and level`() {
        assertEquals(
            "Fetched 12" to LogLine.Type.Success,
            BankSyncLogParser.parse("""{"message":"Fetched 12","level":"ok"}"""),
        )
        assertEquals("Oops" to LogLine.Type.Error, BankSyncLogParser.parse("""{"log":"Oops","type":"ERR"}"""))
        assertEquals("Hi" to LogLine.Type.Info, BankSyncLogParser.parse("""{"message":"Hi"}"""))
    }

    @Test
    fun `plain lines are typed by keywords`() {
        assertEquals(LogLine.Type.Error, BankSyncLogParser.parse("Erreur de connexion")!!.second)
        assertEquals(LogLine.Type.Warning, BankSyncLogParser.parse("Attention: slow")!!.second)
        assertEquals(LogLine.Type.Success, BankSyncLogParser.parse("Import completed")!!.second)
        assertEquals(LogLine.Type.Info, BankSyncLogParser.parse("Reading accounts")!!.second)
    }

    @Test
    fun `blank lines are skipped`() {
        assertNull(BankSyncLogParser.parse("   "))
    }

    @Test
    fun `server-sent events are read and heartbeats ignored`() {
        assertNull(BankSyncLogParser.parse(": heartbeat"))
        assertEquals(
            "Done 12 transactions" to LogLine.Type.Success,
            BankSyncLogParser.parse("data: Done 12 transactions"),
        )
        assertEquals(LogLine.Type.Warning, BankSyncLogParser.parse("data: Coming failed for account 3")!!.second)
        assertEquals(LogLine.Type.Warning, BankSyncLogParser.parse("data: Waiting for a validation")!!.second)
        assertEquals(LogLine.Type.Success, BankSyncLogParser.parse("data: Synchronization complete")!!.second)
    }
}
