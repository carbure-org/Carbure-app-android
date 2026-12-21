package org.carbure.app.e2e

import kotlinx.coroutines.runBlocking
import org.carbure.app.BuildConfig
import org.carbure.app.FakeCredentialStore
import org.carbure.app.FakePushTokens
import org.carbure.app.R
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.ChangeTracker
import org.carbure.app.core.data.DataKind
import org.carbure.app.core.data.UserAccess
import org.carbure.app.core.network.ApiAuthService
import org.carbure.app.core.network.AuthInterceptor
import org.carbure.app.core.network.BaseUrlInterceptor
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.ChangeInterceptor
import org.carbure.app.core.network.HttpsUpgradeInterceptor
import org.carbure.app.core.network.LoginResult
import org.carbure.app.core.network.MfaChallenge
import org.carbure.app.core.network.NetworkModule
import org.carbure.app.core.network.ProfileApi
import org.carbure.app.core.network.ReadOnlyInterceptor
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.network.compareVersions
import org.carbure.app.core.network.requiresUpdate
import org.carbure.app.core.services.PushRegistrar
import org.carbure.app.core.theme.AppTheme
import org.carbure.app.core.theme.ThemeRepository
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.login.loginErrorMessage
import org.carbure.app.features.profile.ProfileRepository
import org.carbure.app.features.profile.model.MfaCode
import org.carbure.app.features.profile.model.NotificationsUpdate
import org.carbure.app.features.profile.model.ProfileUpdate
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.shared.UiText
import org.carbure.app.shared.apiErrorMessage
import org.carbure.app.testPreferences
import org.carbure.app.testRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import retrofit2.HttpException
import java.time.YearMonth

/**
 * The app against a real Carbure server: every request the app sends is accepted, and every
 * answer is read as the screens need it. Run before a release with `e2e/run.sh`, against the
 * server version to support (see `e2e/README.md`); skipped otherwise.
 *
 * The tests go through the app's own network stack, wired as in the app by Hilt
 * ([NetworkModule] and its interceptors, [ApiAuthService], [CarbureRepository],
 * [ThemeRepository]), on the server's data set, recreated before each test (one database:
 * the tests run one after the other, as Gradle runs them).
 */
class ServerCompatibilityTest {

    /** The server's data set (`tests/e2e/server/seed.php` of the server repository). */
    private object DataSet {
        const val CATEGORY_COUNT = 8
        const val TRANSACTIONS_THIS_MONTH = 6
        const val FOOD = 1
        const val SUPERMARKET = 2
        const val RESTAURANT = 3
        const val HOUSING = 4
        const val SUPERMARKET_BUDGET = 300.0
        const val RESTAURANT_BUDGET = 100.0
        const val HOUSING_BUDGET = 1000.0
        val RECURRING_LABELS = setOf("PRLV LOYER AGENCE", "VIR SALAIRE ACME")
        const val UNPOINTED_LABEL = "CB SUPERMARCHE CASINO"
        const val UNCATEGORIZED_LABEL = "CB BOULANGERIE PAUL"
        const val UNCATEGORIZED = 0
    }

    private object Values {
        const val NEW_BUDGET = 150.0
        const val NOTE = "cantine + été"

        /** First server with the note of the budgets and the transactions of a parent itself. */
        const val BUDGET_NOTE_VERSION = "1.13.0"
        const val TREND_MONTHS = 3
        const val MEMBER_ROLE = "member"
        const val DEVICE_TOKEN = "e2e-android-device"
        const val RENEWED_TOKEN = "e2e-android-renewed"
        const val NEW_PASSWORD = "marie-new-password"

        /** First server with `POST device`, to give a push token once signed in. */
        const val DEVICE_REGISTRATION_VERSION = "1.11.0"

        /** First server with the change markers and `GET changes`. */
        const val CHANGES_VERSION = "1.11.0"
    }

    private val session = SessionManager()
    private val access = UserAccess()
    private val preferences = testPreferences()
    private val changes = ChangeTracker()
    private val pushTokens = FakePushTokens(Values.DEVICE_TOKEN)
    private lateinit var api: CarbureApi
    private lateinit var profileApi: ProfileApi
    private lateinit var repository: CarbureRepository
    private lateinit var auth: ApiAuthService
    private val month = YearMonth.now()

    @Before
    fun setUp() {
        assumeTrue("Set the test server with e2e/run.sh, see e2e/README.md", TestServer.isConfigured)
        TestServer.reset()
        preferences.setServerUrl(checkNotNull(TestServer.baseUrl))
        val client = NetworkModule.provideOkHttpClient(
            ChangeInterceptor(changes),
            BaseUrlInterceptor(preferences, session),
            HttpsUpgradeInterceptor(preferences, session),
            AuthInterceptor(session),
            ReadOnlyInterceptor(access),
        )
        val retrofit = NetworkModule.provideRetrofit(client, NetworkModule.provideJson())
        api = NetworkModule.provideCarbureApi(retrofit)
        profileApi = NetworkModule.provideProfileApi(retrofit)
        repository = testRepository(api, changes = changes)
        auth = ApiAuthService(api, session, pushTokens, repository, PushRegistrar(api, session, pushTokens))
    }

    // Helpers

    private suspend fun signIn(user: TestServer.User = TestServer.User.Marie) {
        assertEquals(LoginResult.Session, auth.login(user.username, user.password))
        assertTrue(session.isAuthenticated)
    }

    private fun transaction(label: String): Transaction =
        repository.transactions.value.firstOrNull { it.label == label } ?: error("No transaction $label")

    /** Whether the server is [version] or later; a development build (`dev`, no number) is the latest. */
    private suspend fun serverIsAtLeast(version: String): Boolean {
        val server = api.health().version?.takeIf { it.firstOrNull()?.isDigit() == true } ?: return true
        return compareVersions(server, version) >= 0
    }

    // Server

    @Test
    fun `the server accepts this version of the app`() = runBlocking<Unit> {
        val health = auth.health(checkNotNull(TestServer.baseUrl))

        assertFalse(
            "The server needs the app ${health.minMobileVersion}, this is ${BuildConfig.VERSION_NAME}",
            health.requiresUpdate(BuildConfig.VERSION_NAME),
        )
    }

    /** The currency is sent since server 1.14.0; the app shows euros without it. */
    @Test
    fun `the server gives the currency of its amounts`() = runBlocking<Unit> {
        val currency = auth.health(checkNotNull(TestServer.baseUrl)).currency ?: return@runBlocking

        assertEquals("EUR", currency)
    }

    // Login

    @Test
    fun `a member signs in, and reads their profile`() = runBlocking<Unit> {
        signIn()

        val profile = api.profile()
        // No role before server 1.14.0: the app then gives full access
        assertTrue(profile.role == null || profile.role == Values.MEMBER_ROLE)
        assertFalse(UserAccess.isReadOnly(profile.role))
        assertNotNull(AppTheme.fromApi(profile.theme))
    }

    @Test
    fun `a wrong password is refused with the message of wrong credentials`() = runBlocking<Unit> {
        val error = runCatching { auth.login(TestServer.User.Marie.username, "wrong") }.exceptionOrNull()

        assertEquals(401, (error as? HttpException)?.code())
        assertEquals(UiText.Resource(R.string.error_invalid_credentials), loginErrorMessage(error!!))
        assertFalse(session.isAuthenticated)
    }

    @Test
    fun `when the server requires it, a member registers an authenticator, then signs in with a code`() =
        runBlocking<Unit> {
            TestServer.requireMfa()
            val user = TestServer.User.Marie

            val enrollment = auth.login(user.username, user.password)
            val challenge = (enrollment as? LoginResult.Challenge)?.challenge
                ?: return@runBlocking fail("Expected a two-factor enrollment, got $enrollment")
            assertEquals(MfaChallenge.Kind.Enroll, challenge.kind)
            val secret = checkNotNull(challenge.secret) { "No secret to register" }
            val verified = auth.verifyMfa(challenge, TestServer.totp(secret))
            assertTrue("No recovery codes", verified.recoveryCodes.isNotEmpty())
            auth.open(verified)
            assertTrue(session.isAuthenticated)

            auth.logout()
            when (val nextLogin = auth.login(user.username, user.password)) {
                // The server skips the code for a device it knows: the push token sent at login
                LoginResult.Session -> assertEquals(Values.DEVICE_TOKEN, verified.deviceToken)

                is LoginResult.Challenge -> {
                    assertEquals(MfaChallenge.Kind.Verify, nextLogin.challenge.kind)
                    // A recovery code: the authenticator code of this 30 s window was just used
                    auth.open(auth.verifyMfa(nextLogin.challenge, verified.recoveryCodes.first()))
                    assertTrue(session.isAuthenticated)
                }
            }
        }

    // Reading

    @Test
    fun `every screen's data of the month is read`() = runBlocking<Unit> {
        signIn()

        assertTrue(repository.loadCategories())
        assertTrue(repository.loadMonth(month))

        assertNull(repository.error.value)
        assertEquals(DataSet.CATEGORY_COUNT, repository.categories.value.size)
        assertEquals(DataSet.TRANSACTIONS_THIS_MONTH, repository.transactions.value.size)
        assertEquals(DataSet.HOUSING_BUDGET, repository.budgets.value.first { it.id == DataSet.HOUSING }.budget, 0.0)
        assertTrue(repository.insights.value.isNotEmpty())
        assertNotNull("No totals of the month", repository.monthSummary.value)
    }

    @Test
    fun `the budgets of a category's sub-categories are read`() = runBlocking<Unit> {
        signIn()

        assertTrue(repository.loadSubBudgets(month, DataSet.FOOD))

        val amounts = repository.subBudgets.value.associate { it.id to it.budget }
        assertEquals(DataSet.SUPERMARKET_BUDGET, amounts[DataSet.SUPERMARKET])
        assertEquals(DataSet.RESTAURANT_BUDGET, amounts[DataSet.RESTAURANT])
    }

    @Test
    fun `the trends of the last months are read`() = runBlocking<Unit> {
        signIn()

        assertTrue(repository.loadMonthlyTrends(Values.TREND_MONTHS, month))

        assertEquals(Values.TREND_MONTHS, repository.monthlyTrends.value.size)
    }

    // Writing

    @Test
    fun `the rent and the salary are the recurring transactions of the month`() = runBlocking<Unit> {
        signIn()
        repository.loadTransactions(month)

        val series = repository.recurring.value
        assertEquals(DataSet.RECURRING_LABELS, series.map { it.label }.toSet())
        val ids = repository.transactions.value.map { it.id }
        assertTrue(series.all { it.day in 1..31 && ids.containsAll(it.ids) })
    }

    @Test
    fun `a pointed transaction stays pointed on the server`() = runBlocking<Unit> {
        signIn()
        repository.loadTransactions(month)
        val unpointed = transaction(DataSet.UNPOINTED_LABEL)
        assertFalse(unpointed.isPointed)

        assertTrue(repository.pointTransaction(unpointed))

        repository.loadTransactions(month)
        assertTrue(transaction(DataSet.UNPOINTED_LABEL).isPointed)
    }

    @Test
    fun `a recategorized transaction keeps its new category on the server, and is pointed`() = runBlocking<Unit> {
        signIn()
        repository.loadTransactions(month)
        val uncategorized = transaction(DataSet.UNCATEGORIZED_LABEL)
        assertEquals(DataSet.UNCATEGORIZED, uncategorized.category)

        assertTrue(repository.updateTransactionCategory(uncategorized, DataSet.SUPERMARKET))

        repository.loadTransactions(month)
        val updated = transaction(DataSet.UNCATEGORIZED_LABEL)
        assertEquals(DataSet.SUPERMARKET, updated.category)
        assertTrue(updated.isPointed)
    }

    /** A write of the app bumps the budgets by one, which reloads nothing. */
    @Test
    fun `the server tells what changed, and what a write changed`() = runBlocking<Unit> {
        if (!serverIsAtLeast(Values.CHANGES_VERSION)) return@runBlocking
        signIn()
        val before = api.changes()
        assertTrue(before.keys.containsAll(listOf("transactions", "budgets", "categories", "insights")))
        assertTrue(repository.loadBudgets(month))

        assertTrue(repository.createBudget(DataSet.RESTAURANT, Values.NEW_BUDGET, month))

        assertEquals(before.getValue("budgets").version + 1, api.changes().getValue("budgets").version)
        assertEquals("an own write is no change of someone else", emptySet<DataKind>(), changes.moved.value)
    }

    @Test
    fun `a budget set in the app is the budget of the month`() = runBlocking<Unit> {
        signIn()

        assertTrue(repository.createBudget(DataSet.RESTAURANT, Values.NEW_BUDGET, month))

        repository.loadSubBudgets(month, DataSet.FOOD)
        assertEquals(Values.NEW_BUDGET, repository.subBudgets.value.first { it.id == DataSet.RESTAURANT }.budget, 0.0)
    }

    @Test
    fun `a parent category has its own budget, or the sum of those of its sub-categories`() = runBlocking<Unit> {
        signIn()
        suspend fun food(): Budget {
            assertTrue(repository.loadBudgets(month))
            return repository.budgets.value.first { it.id == DataSet.FOOD }
        }

        assertTrue(repository.createBudget(DataSet.FOOD, 0.0, month))
        val sum = food()
        assertTrue(sum.isSumOfChildren)
        assertTrue(sum.children > 0)
        assertEquals(sum.childrenBudget, sum.budget, 0.0)

        assertTrue(repository.createBudget(DataSet.FOOD, Values.NEW_BUDGET, month))
        assertFalse(food().isSumOfChildren)
        assertEquals(Values.NEW_BUDGET, food().budget, 0.0)
    }

    @Test
    fun `the budgets of a month are copied to the next one`() = runBlocking<Unit> {
        signIn()
        val next = month.plusMonths(1)
        assertTrue(repository.createBudget(DataSet.RESTAURANT, Values.NEW_BUDGET, month))
        assertTrue(repository.loadBudgets(next))
        assertTrue("the next month has no budget yet", repository.canCopyBudgets.value)

        assertTrue(repository.copyBudgets(next, overwrite = false))

        assertFalse(repository.canCopyBudgets.value)
        repository.loadSubBudgets(next, DataSet.FOOD)
        assertEquals(Values.NEW_BUDGET, repository.subBudgets.value.first { it.id == DataSet.RESTAURANT }.budget, 0.0)
    }

    @Test
    fun `the transactions put on a parent category itself are listed with its sub-budgets`() = runBlocking<Unit> {
        if (!serverIsAtLeast(Values.BUDGET_NOTE_VERSION)) return@runBlocking
        signIn()
        repository.loadCategories()
        repository.loadTransactions(month)
        assertTrue(repository.updateTransactionCategory(transaction(DataSet.UNCATEGORIZED_LABEL), DataSet.FOOD))

        repository.loadSubBudgets(month, DataSet.FOOD)

        val own = repository.subBudgets.value.single { it.own }
        assertEquals(DataSet.FOOD, own.id)
        assertTrue(own.consummed > 0)
    }

    @Test
    fun `the note of a budget is saved, kept, then removed`() = runBlocking<Unit> {
        if (!serverIsAtLeast(Values.BUDGET_NOTE_VERSION)) return@runBlocking
        signIn()
        suspend fun note(): String? {
            assertTrue(repository.loadSubBudgets(month, DataSet.FOOD))
            return repository.subBudgets.value.first { it.id == DataSet.RESTAURANT }.note
        }

        assertTrue(repository.createBudget(DataSet.RESTAURANT, Values.NEW_BUDGET, month, Values.NOTE))
        assertEquals(Values.NOTE, note())
        assertTrue(repository.createBudget(DataSet.RESTAURANT, Values.NEW_BUDGET, month))
        assertEquals(Values.NOTE, note())
        assertTrue(repository.createBudget(DataSet.RESTAURANT, Values.NEW_BUDGET, month, note = ""))
        assertNull(note())
    }

    @Test
    fun `the theme chosen in the app is saved in the profile`() = runBlocking<Unit> {
        signIn()
        val themes = ThemeRepository(api, session, preferences)
        themes.refresh()

        themes.select(if (themes.theme.value == AppTheme.Dark) AppTheme.Light else AppTheme.Dark)

        assertNull(themes.saveError.value)
        assertEquals(themes.theme.value.apiValue, api.profile().theme)
    }

    // My profile

    @Test
    fun `a member changes their profile, then their password without losing the session`() = runBlocking<Unit> {
        signIn()
        val credentials = FakeCredentialStore().apply { saveCredentials("marie", "marie-password", "server") }
        val profiles = ProfileRepository(api, profileApi, session, credentials, NetworkModule.provideJson())
        val before = profiles.refresh()

        val saved = profiles.save(ProfileUpdate(firstname = "Maria", language = "en"))
        assertEquals("Maria", saved.firstname)
        assertEquals("en", api.profile().language)
        assertEquals(before.email, saved.email)

        val refused = runCatching { profiles.save(ProfileUpdate(password = Values.NEW_PASSWORD)) }.exceptionOrNull()
        assertEquals(UiText.Resource(R.string.error_current_password_required), apiErrorMessage(refused!!))

        profiles.save(ProfileUpdate(password = Values.NEW_PASSWORD, currentPassword = TestServer.User.Marie.password))
        assertEquals("the session goes on with its new token", "marie", api.profile().username)
        assertEquals(Values.NEW_PASSWORD, credentials.stored?.password)
        auth.logout()
        assertEquals(LoginResult.Session, auth.login("marie", Values.NEW_PASSWORD))
    }

    @Test
    fun `the notifications of a member are read, and saved setting by setting`() = runBlocking<Unit> {
        signIn()
        val settings = runCatching { profileApi.notifications() }
            .getOrElse { error -> return@runBlocking assumeTrue("No notification settings: $error", false) }
        assertTrue(settings.kinds.containsAll(listOf("sync", "expense", "budget")))

        val saved = profileApi.updateNotifications(
            NotificationsUpdate(
                preferences = mapOf("sync" to mapOf("push" to false)),
                budgetThreshold = 90,
                alertThreshold = "150.5",
            ),
        )
        assertFalse(saved.preferences.getValue("sync").push)
        assertEquals(90, saved.budgetThreshold)
        assertEquals(150.5, saved.alertThreshold!!, 0.0)
        assertNull(profileApi.updateNotifications(NotificationsUpdate(alertThreshold = "")).alertThreshold)

        val refused =
            runCatching { profileApi.updateNotifications(NotificationsUpdate(budgetThreshold = 300)) }.exceptionOrNull()
        assertEquals(400, (refused as? HttpException)?.code())
        assertEquals(90, profileApi.notifications().budgetThreshold)
    }

    @Test
    fun `a member sets up two-factor authentication from their profile, then disables it`() = runBlocking<Unit> {
        signIn()
        val status = runCatching { profileApi.mfa() }.getOrNull()
        assumeTrue("No two-factor authentication on this server", status?.available == true)
        assertFalse(status!!.enabled)

        val setup = profileApi.setupMfa()
        val codes = profileApi.enableMfa(MfaCode(TestServer.totp(setup.secret))).codes
        assertTrue("No recovery codes", codes.isNotEmpty())
        assertTrue(profileApi.mfa().enabled)

        val wrong = runCatching { profileApi.disableMfa(MfaCode("000000")) }.exceptionOrNull()
        assertEquals(UiText.Resource(R.string.error_mfa_invalid_code), apiErrorMessage(wrong!!))
        profileApi.disableMfa(MfaCode(codes.first()))
        assertFalse(profileApi.mfa().enabled)
    }

    @Test
    fun `the devices of a member are listed, and removed`() = runBlocking<Unit> {
        signIn()
        val device = profileApi.devices().firstOrNull { it.token == Values.DEVICE_TOKEN }
        assertNotNull("the device of the login is listed", device)
        // Before their migration, the browsers answer 404 or an empty list
        runCatching { profileApi.browsers() }.onSuccess { assertTrue(it.isEmpty()) }

        profileApi.deleteDevice(device!!.id)
        assertTrue(profileApi.devices().none { it.id == device.id })
        val missing = runCatching { profileApi.deleteDevice(device.id) }.exceptionOrNull()
        assertEquals(404, (missing as? HttpException)?.code())
    }

    @Test
    fun `a push token renewed once signed in is registered`() = runBlocking<Unit> {
        assumeTrue(
            "POST device came with server ${Values.DEVICE_REGISTRATION_VERSION}",
            serverIsAtLeast(Values.DEVICE_REGISTRATION_VERSION),
        )
        signIn()
        val registrar = PushRegistrar(api, session, pushTokens)

        assertTrue(registrar.register(Values.RENEWED_TOKEN))

        assertEquals(Values.RENEWED_TOKEN, registrar.registeredToken)
    }

    // Read-only member

    @Test
    fun `a read-only member reads the month, and their writes are refused as read-only`() = runBlocking<Unit> {
        signIn()
        // Roles came with server 1.14.0: before, every member can write (see the profile test).
        // Reported as skipped, not as passed, on an older server
        assumeTrue("The server has no roles (before 1.14.0)", api.profile().role != null)
        TestServer.setRole(UserAccess.ROLE_VIEWER, TestServer.User.Marie)

        assertTrue(UserAccess.isReadOnly(api.profile().role))
        assertTrue(repository.loadMonth(month))
        assertEquals(DataSet.TRANSACTIONS_THIS_MONTH, repository.transactions.value.size)

        val unpointed = transaction(DataSet.UNPOINTED_LABEL)
        val error = runCatching { api.pointTransaction(unpointed.id) }.exceptionOrNull() as? HttpException
        assertEquals(403, error?.code())
        assertTrue(UserAccess.isReadOnlyError(error?.response()?.errorBody()?.string()))
        // The interceptor turns the app read-only, as after a role change during a session
        assertTrue(access.readOnly.value)
    }
}
