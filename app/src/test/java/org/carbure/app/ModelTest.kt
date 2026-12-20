package org.carbure.app

import androidx.compose.ui.graphics.Color
import kotlinx.serialization.json.Json
import kotlinx.serialization.serializer
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.data.ServerLink
import org.carbure.app.core.network.LoginResponse
import org.carbure.app.core.network.MfaChallenge
import org.carbure.app.core.network.PushDeviceResult
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.core.network.compareVersions
import org.carbure.app.core.network.requiresUpdate
import org.carbure.app.core.theme.AppTheme
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.budget.model.BudgetStatus
import org.carbure.app.features.budget.parseBudgetAmount
import org.carbure.app.features.insight.CreditChart
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.features.trend.model.TrendRow
import org.carbure.app.shared.theme.lightenedForDarkMode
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
        assertEquals(-20.0, budget.remaining, 0.0)
    }

    @Test
    fun `not exceeded without a budget (carbure-org Carbure 612)`() {
        val budget = Budget(id = 1, budget = 0.0, consummed = 45.0, progress = 0.0)
        assertFalse(budget.isExceeded)
        assertNull("nothing to judge", budget.status)
    }

    @Test
    fun `an overrun is small up to 5 percent of the budget`() {
        fun status(consumed: Double) = Budget(id = 1, budget = 100.0, consummed = consumed).status

        assertEquals("no warning near the limit", BudgetStatus.WITHIN, status(95.0))
        assertEquals(BudgetStatus.WITHIN, status(100.0))
        assertEquals(BudgetStatus.SLIGHTLY_OVER, status(100.01))
        assertEquals(BudgetStatus.SLIGHTLY_OVER, status(105.0))
        assertEquals(BudgetStatus.OVER, status(105.01))
    }

    @Test
    fun `the amount spent carries the sign of the money`() {
        assertEquals(-350.0, Budget(id = 1, consummed = 350.0, net = -350.0).signedConsumed, 0.0)
        assertEquals("net refund", 20.0, Budget(id = 1, consummed = 0.0, net = 20.0).signedConsumed, 0.0)
        assertEquals(0.0, Budget(id = 1, net = 0.0).signedConsumed, 0.0)
    }

    @Test
    fun `an older server sends no net, the sign follows the type of the category`() {
        assertEquals(-350.0, Budget(id = 1, consummed = 350.0).signedConsumed, 0.0)
        assertEquals(2_000.0, Budget(id = 1, consummed = 2_000.0, type = "CREDIT").signedConsumed, 0.0)
        assertEquals(0.0, Budget(id = 1).signedConsumed, 0.0)
    }

    @Test
    fun `display order puts budgeted lines first, largest first`() {
        val sorted = Budget.sortForDisplay(
            listOf(
                Budget(1, budget = 0.0),
                Budget(2, budget = 50.0),
                Budget(3, budget = 200.0),
                Budget(4, budget = 0.0),
            ),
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

    @Test
    fun `insight amounts are read as absolute values`() {
        val insight = Insight(1, "Dépenses", -2_000.0, "red", "trending_down")
        assertEquals(2_000.0, insight.absoluteAmount, 0.0)
        assertTrue(insight.isNegative)
    }

    @Test
    fun `one square is 100 euros for ordinary incomes`() {
        val chart = CreditChart.build(credit = 5_000.0, planned = 3_000.0, debit = 2_050.0)
        assertEquals(100.0, chart.amountPerSquare, 0.0)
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
        assertEquals(1_000.0, chart.amountPerSquare, 0.0)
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
    fun `built from a trend row`() {
        val trend = MonthlyTrend.fromRow(TrendRow("2026-03", debit = 6.0, credit = 10.0, planned = 8.0))
        assertEquals(MonthlyTrend(month, 10.0, 8.0, 6.0), trend)
        assertNull(MonthlyTrend.fromRow(TrendRow("March")))
    }

    @Test
    fun `months before now are negative in the future`() {
        val now = YearMonth.of(2026, 1)
        assertEquals(2, CarbureRepository.monthsBeforeNow(YearMonth.of(2025, 11), now))
        assertEquals(0, CarbureRepository.monthsBeforeNow(now, now))
        assertEquals(-1, CarbureRepository.monthsBeforeNow(YearMonth.of(2026, 2), now))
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
        assertFalse(ServerConfiguration.isValidUrl("https://carbure.org@evil.example.com/api/"))
        assertFalse(ServerConfiguration.isValidUrl("http://user:secret@192.168.2.2/api/"))
    }

    @Test
    fun `normalize adds the trailing slash once`() {
        assertEquals("http://a/api/", ServerConfiguration.normalize("http://a/api"))
        assertEquals("http://a/api/", ServerConfiguration.normalize("http://a/api/"))
    }
}

class ApiResponseTest {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        explicitNulls =
            false
    }

    @Test
    fun `a login answers with the session`() {
        val response = json.decodeFromString<LoginResponse>("""{"exp":1,"sub":"bob","iat":0,"token":"abc"}""")
        assertEquals("abc", response.token)
        assertNull(MfaChallenge.from(response))
    }

    @Test
    fun `a login answers with a two-factor registration`() {
        val response = json.decodeFromString<LoginResponse>(
            """{"mfa":"enroll","mfa_token":"t","exp":300,"secret":"JBSW","otpauth":"otpauth://totp/x"}""",
        )
        assertNull(response.token)
        assertEquals(
            MfaChallenge(MfaChallenge.Kind.Enroll, "t", "JBSW", "otpauth://totp/x"),
            MfaChallenge.from(response),
        )
    }

    @Test
    fun `a registration link that does not open an authenticator is ignored`() {
        val response = json.decodeFromString<LoginResponse>(
            """{"mfa":"enroll","mfa_token":"t","exp":300,"secret":"JBSW","otpauth":"https://evil.example.com/"}""",
        )
        assertEquals(MfaChallenge(MfaChallenge.Kind.Enroll, "t", "JBSW", null), MfaChallenge.from(response))
    }

    @Test
    fun `the second factor gives the recovery codes`() {
        val response = json.decodeFromString<LoginResponse>("""{"token":"abc","recovery_codes":["a-b","c-d"]}""")
        assertEquals(listOf("a-b", "c-d"), response.recoveryCodes)
    }

    @Test
    fun `the health of the server is decoded as the app does, by reflection`() {
        val json = Json { ignoreUnknownKeys = true }
        val body = """{"status": "ok", "version": "1.13.0", "min_mobile_version": "1.0", "currency": "CHF"}"""

        // Looked up from the type, as Retrofit's converter does: it fails on a private companion object
        val health = json.decodeFromString(json.serializersModule.serializer(ServerHealth::class.java), body)

        assertEquals(ServerHealth("1.13.0", "1.0", "CHF"), health)
    }

    @Test
    fun `the note of the budgets needs a server 1_13, or a development one`() {
        fun hasNotes(version: String?) = ServerHealth(version).hasBudgetNotes

        listOf("1.13.0", "v1.14.2", "1.13.0-81-gb5e2f22", "dev").forEach { assertTrue(it, hasNotes(it)) }
        listOf("1.12.3", "v1.5.0", "", null).forEach { assertFalse(it.orEmpty(), hasNotes(it)) }
    }

    @Test
    fun `versions are compared numerically`() {
        assertTrue(compareVersions("1.10", "1.9") > 0)
        assertEquals(0, compareVersions("1.0", "1"))
        assertTrue(ServerHealth(minMobileVersion = "2.0").requiresUpdate("1.1"))
        assertFalse(ServerHealth(minMobileVersion = "1.0").requiresUpdate("1.1"))
        assertFalse(ServerHealth().requiresUpdate("1.1"))
    }

    @Test
    fun `trend rows decode numbers`() {
        val rows = json.decodeFromString<List<TrendRow>>(
            """[{"month":"2026-09","debit":1200.5,"credit":3150,"offBudget":0,"planned":2530,"savings":0}]""",
        )
        assertEquals(TrendRow("2026-09", 1200.5, 3150.0, 0.0, 2530.0, 0.0), rows.single())
    }

    @Test
    fun `transactions accept a null card and extra fields`() {
        val transaction = json.decodeFromString<Transaction>(
            """{"id":1,"date":"2026-09-01","rdate":"2026-09-01","label":"X","amount":-3,"card":null,"uuid":"u","imported":"2026-09-02"}""",
        )
        assertEquals("", transaction.card)
        assertEquals(-3.0, transaction.amount, 0.0)
    }

    @Test
    fun `push results are read by device, and an empty list means no device`() {
        val results = PushDeviceResult.parse(
            json.parseToJsonElement(
                """{"tok":{"success":false,"http_code":404,"status":"UNREGISTERED","response":null,"error":null}}""",
            ),
        )
        assertEquals(listOf(PushDeviceResult(success = false, status = "UNREGISTERED")), results)
        assertTrue(PushDeviceResult.parse(json.parseToJsonElement("[]")).isEmpty())
    }
}

class ServerLinkTest {

    @Test
    fun `a link gives the server and the user`() {
        assertEquals(
            ServerLink("https://carbure.example.com/api/", "bob"),
            ServerLink.parse("https://carbure.org/app/?server=https%3A%2F%2Fcarbure.example.com%2Fapi&user=bob"),
        )
        assertEquals(
            ServerLink("http://192.168.1.10:3002/api/"),
            ServerLink.parse("https://www.carbure.org/app?server=http://192.168.1.10:3002/api/"),
        )
    }

    @Test
    fun `other sites, paths and servers are refused`() {
        assertNull(ServerLink.parse("https://evil.org/app/?server=https://a.example.com/"))
        assertNull(ServerLink.parse("http://carbure.org/app/?server=https://a.example.com/"))
        assertNull(ServerLink.parse("https://carbure.org/docs/?server=https://a.example.com/"))
        assertNull(ServerLink.parse("https://carbure.org/app/"))
        assertNull(ServerLink.parse("https://carbure.org/app/?server=javascript:alert(1)"))
        assertNull(ServerLink.parse(null))
    }
}

class AppThemeTest {

    @Test
    fun `the system theme follows the device, the others force it`() {
        assertTrue(AppTheme.System.isDark(systemDark = true))
        assertFalse(AppTheme.System.isDark(systemDark = false))
        assertTrue(AppTheme.Dark.isDark(systemDark = false))
        assertFalse(AppTheme.Light.isDark(systemDark = true))
    }

    @Test
    fun `themes are read from the profile, unknown ones ignored`() {
        val json = Json {
            ignoreUnknownKeys = true
            coerceInputValues = true
            isLenient = true
        }
        val profile = json.decodeFromString<UserProfile>("""{"id":3,"username":"bob","theme":"dark","language":"fr"}""")
        assertEquals(AppTheme.Dark, AppTheme.fromApi(profile.theme))
        assertNull(AppTheme.fromApi("sepia"))
        assertNull(AppTheme.fromApi(json.decodeFromString<UserProfile>("""{"id":3}""").theme))
    }

    @Test
    fun `dark colours are lightened, light ones kept`() {
        val blue = Color(0xFF0000FF).lightenedForDarkMode()
        assertTrue(blue.red > 0.3f && blue.blue == 1f)
        assertEquals(Color(0xFFFFFF00), Color(0xFFFFFF00).lightenedForDarkMode())
    }
}
