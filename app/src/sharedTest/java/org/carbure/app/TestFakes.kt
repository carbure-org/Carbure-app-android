package org.carbure.app

import android.content.ContextWrapper
import android.content.SharedPreferences
import androidx.fragment.app.FragmentActivity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody.Companion.toResponseBody
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.ChangeTracker
import org.carbure.app.core.data.ServerCurrency
import org.carbure.app.core.network.AuthService
import org.carbure.app.core.network.BudgetCopyStatus
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.ChangeMarker
import org.carbure.app.core.network.DeviceInfo
import org.carbure.app.core.network.LoginRequest
import org.carbure.app.core.network.LoginResponse
import org.carbure.app.core.network.LoginResult
import org.carbure.app.core.network.MfaChallenge
import org.carbure.app.core.network.MfaLoginRequest
import org.carbure.app.core.network.ServerHealth
import org.carbure.app.core.network.VerifiedLogin
import org.carbure.app.core.services.BiometricAuthService
import org.carbure.app.core.services.CredentialStore
import org.carbure.app.core.services.PushTokenSource
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.budget.model.Budget
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.insight.model.Insight
import org.carbure.app.features.transaction.model.RecurringSeries
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.features.trend.model.TrendRow
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import retrofit2.HttpException
import retrofit2.Response
import javax.crypto.Cipher

/** Runs `viewModelScope` on a test dispatcher, eager by default, during each test. */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(val dispatcher: TestDispatcher = UnconfinedTestDispatcher()) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

/** An HTTP error as Retrofit throws it. */
fun httpError(code: Int, body: String = ""): HttpException =
    HttpException(Response.error<Unit>(code, body.toResponseBody()))

/** Real [AppPreferences] saved in memory. */
fun testPreferences(sharedPreferences: SharedPreferences = FakeSharedPreferences()) =
    AppPreferences(object : ContextWrapper(null) {
        override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = sharedPreferences
    })

/** The repository of the app on [api], with its own preferences and change tracker unless given. */
fun testRepository(
    api: CarbureApi,
    preferences: AppPreferences = testPreferences(),
    changes: ChangeTracker = ChangeTracker(),
) = CarbureRepository(api, ServerCurrency(preferences), changes)

/**
 * The Carbure API answering from memory. Each call is recorded in [calls], and fails with
 * the exception of [failures] under its name when there is one.
 */
class FakeCarbureApi : CarbureApi {
    val calls = mutableListOf<String>()
    val failures = mutableMapOf<String, Exception>()

    var loginResponse = LoginResponse(token = "session")
    var mfaResponse = LoginResponse(token = "mfa-session", recoveryCodes = listOf("code-1"))
    var health = ServerHealth(version = "1.14.0", minMobileVersion = "1.0")
    var changes = mapOf<String, ChangeMarker>()
    var categories = listOf<Category>()
    var budgets = listOf<Budget>()
    var subBudgets = listOf<Budget>()
    var canCopyBudgets = false

    /** Sub-budgets of one parent category, instead of [subBudgets]. */
    var subBudgetsOf = mapOf<Int, List<Budget>>()
    var transactions = listOf<Transaction>()
    var recurring = listOf<RecurringSeries>()
    var insights = listOf<Insight>()
    var trends = listOf<TrendRow>()
    var profile = UserProfile(id = 7)
    var testPush: JsonElement = JsonArray(emptyList())

    val logins = mutableListOf<LoginRequest>()
    val mfaLogins = mutableListOf<MfaLoginRequest>()
    val registeredDevices = mutableListOf<DeviceInfo>()

    /** When set, every call is recorded, then waits for it to complete before answering. */
    var answer: CompletableDeferred<Unit>? = null

    private suspend fun call(name: String, vararg args: Any?) {
        calls += listOf(name, *args).joinToString(" ")
        answer?.await()
        failures[name]?.let { throw it }
    }

    override suspend fun login(request: LoginRequest): LoginResponse {
        call("login", request.username)
        logins += request
        return loginResponse
    }

    override suspend fun registerDevice(device: DeviceInfo): JsonElement {
        call("registerDevice", device.token)
        registeredDevices += device
        return JsonObject(emptyMap())
    }

    override suspend fun loginMfa(request: MfaLoginRequest): LoginResponse {
        call("loginMfa", request.code)
        mfaLogins += request
        return mfaResponse
    }

    override suspend fun health(): ServerHealth {
        call("health")
        return health
    }

    override suspend fun healthAt(url: String): ServerHealth {
        call("healthAt", url)
        return health
    }

    override suspend fun changes(): Map<String, ChangeMarker> {
        call("changes")
        return changes
    }

    override suspend fun trends(months: Int, offset: Int): List<TrendRow> {
        call("trends", months, offset)
        return trends
    }

    override suspend fun transactions(month: Int, year: Int): List<Transaction> {
        call("transactions", month, year)
        return transactions
    }

    /** Asked with every load of the transactions: not recorded in [calls]. */
    override suspend fun recurringTransactions(month: Int, year: Int): List<RecurringSeries> {
        failures["recurringTransactions"]?.let { throw it }
        return recurring
    }

    override suspend fun categories(): List<Category> {
        call("categories")
        return categories
    }

    override suspend fun budgets(month: Int, year: Int, category: Int?, own: Boolean?): List<Budget> {
        call("budgets", month, year, category, *listOfNotNull("own".takeIf { own == true }).toTypedArray())
        return if (category == null) budgets else subBudgetsOf[category] ?: subBudgets
    }

    override suspend fun insights(month: Int, year: Int): List<Insight> {
        call("insights", month, year)
        return insights
    }

    override suspend fun pointTransaction(id: Int) = call("pointTransaction", id)

    override suspend fun updateTransactionCategory(id: Int, category: Int) = call(
        "updateTransactionCategory",
        id,
        category,
    )

    override suspend fun budgetCopyStatus(month: Int, year: Int): BudgetCopyStatus {
        call("budgetCopyStatus", month, year)
        return BudgetCopyStatus(copyable = canCopyBudgets)
    }

    override suspend fun copyBudgets(month: Int, year: Int, overwrite: Boolean): JsonElement {
        call("copyBudgets", month, year, overwrite)
        return JsonObject(emptyMap())
    }

    override suspend fun createBudget(month: Int, year: Int, amount: Double, category: Int, note: String?) =
        call("createBudget", month, year, amount, category, *listOfNotNull(note).toTypedArray())

    override suspend fun profile(): UserProfile {
        call("profile")
        return profile
    }

    override suspend fun updateTheme(id: Int, theme: String): JsonElement {
        call("updateTheme", id, theme)
        return JsonObject(emptyMap())
    }

    override suspend fun sendTestPush(): JsonElement {
        call("sendTestPush")
        return testPush
    }
}

/** The device and its push token, without Firebase. */
class FakePushTokens(token: String? = null, override val isPushConfigured: Boolean = true) : PushTokenSource {
    override val deviceToken = MutableStateFlow(token)

    /** The token Firebase gives at the next refresh. */
    var token: String?
        get() = deviceToken.value
        set(value) {
            deviceToken.value = value
        }

    override fun updateDeviceToken(token: String) {
        deviceToken.value = token
    }

    override suspend fun refreshDeviceToken(): String? = deviceToken.value

    override fun deviceInfo(token: String) =
        DeviceInfo("Pixel 8", token, DeviceInfo.PLATFORM, "Google Pixel 8", "Android 15", "1.2")
}

/** Login answered from memory, recording what the view models ask. */
class FakeAuthService : AuthService {
    val logins = mutableListOf<Pair<String, String>>()
    val mfaCodes = mutableListOf<String>()
    val opened = mutableListOf<VerifiedLogin>()
    val healthChecks = mutableListOf<String>()
    var demos = 0
    var logouts = 0

    var onLogin: suspend (String, String) -> LoginResult = { _, _ -> LoginResult.Session }
    var onVerifyMfa: suspend (String) -> VerifiedLogin = { VerifiedLogin("session", emptyList()) }
    var onHealth: suspend () -> ServerHealth = { ServerHealth() }
    var onStartDemo: suspend () -> Unit = {}

    override suspend fun login(username: String, password: String): LoginResult {
        logins += username to password
        return onLogin(username, password)
    }

    override suspend fun verifyMfa(challenge: MfaChallenge, code: String): VerifiedLogin {
        mfaCodes += code
        return onVerifyMfa(code)
    }

    override fun open(login: VerifiedLogin) {
        opened += login
    }

    override suspend fun health(serverUrl: String): ServerHealth {
        healthChecks += serverUrl
        return onHealth()
    }

    override suspend fun startDemo() {
        demos++
        onStartDemo()
    }

    override fun logout() {
        logouts++
    }
}

/** Credentials kept in memory; [unlockable] false simulates a key invalidated by the system. */
class FakeCredentialStore : CredentialStore {
    var stored: CredentialStore.Credentials? = null
    var saves = 0
    var unlockable = true
    private val cipher: Cipher = Cipher.getInstance("AES/ECB/PKCS5Padding")

    override val hasStoredCredentials: Boolean get() = stored != null

    override fun saveCredentials(username: String, password: String, server: String): Boolean {
        saves++
        stored = CredentialStore.Credentials(username, password, server)
        return true
    }

    override fun lockedCredentials() = stored?.let { CredentialStore.LockedCredentials(it.username, it.server, cipher) }

    override fun unlock(locked: CredentialStore.LockedCredentials, cipher: Cipher) = stored?.takeIf { unlockable }

    override fun deleteCredentials() {
        stored = null
    }
}

/** Biometric hardware whose availability the test sets; the prompt is given to the view model. */
class FakeBiometricAuthService : BiometricAuthService {
    override var isBiometricAvailable = true

    override suspend fun authenticate(
        activity: FragmentActivity,
        title: String,
        negativeButton: String,
        cipher: Cipher,
    ) = throw UnsupportedOperationException("The tests give the prompt to the view model")
}

/** In-memory [SharedPreferences]: the edits apply at once. */
class FakeSharedPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any?>()

    override fun getAll(): Map<String, *> = values
    override fun getString(key: String, defValue: String?) = values[key] as String? ?: defValue
    override fun getStringSet(key: String, defValues: Set<String>?) =
        @Suppress("UNCHECKED_CAST")
        (values[key] as Set<String>? ?: defValues)
    override fun getInt(key: String, defValue: Int) = values[key] as Int? ?: defValue
    override fun getLong(key: String, defValue: Long) = values[key] as Long? ?: defValue
    override fun getFloat(key: String, defValue: Float) = values[key] as Float? ?: defValue
    override fun getBoolean(key: String, defValue: Boolean) = values[key] as Boolean? ?: defValue
    override fun contains(key: String) = key in values
    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = Unit
    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener,
    ) = Unit

    override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
        override fun putString(key: String, value: String?) = apply { values[key] = value }
        override fun putStringSet(key: String, values: Set<String>?) = apply {
            this@FakeSharedPreferences.values[key] =
                values
        }
        override fun putInt(key: String, value: Int) = apply { values[key] = value }
        override fun putLong(key: String, value: Long) = apply { values[key] = value }
        override fun putFloat(key: String, value: Float) = apply { values[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { values[key] = value }
        override fun remove(key: String) = apply { values.remove(key) }
        override fun clear() = apply { values.clear() }
        override fun commit() = true
        override fun apply() = Unit
    }
}
