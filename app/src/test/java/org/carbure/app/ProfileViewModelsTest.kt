package org.carbure.app

import kotlinx.coroutines.test.runTest
import org.carbure.app.core.network.NetworkModule
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.profile.AccountViewModel
import org.carbure.app.features.profile.DevicesViewModel
import org.carbure.app.features.profile.MfaAction
import org.carbure.app.features.profile.MfaViewModel
import org.carbure.app.features.profile.NotificationsViewModel
import org.carbure.app.features.profile.ProfileRepository
import org.carbure.app.features.profile.ProfileSection
import org.carbure.app.features.profile.ProfileViewModel
import org.carbure.app.features.profile.ThresholdEdit
import org.carbure.app.features.profile.alertThresholdOf
import org.carbure.app.features.profile.budgetThresholdOf
import org.carbure.app.features.profile.model.CategoryThreshold
import org.carbure.app.features.profile.model.Channels
import org.carbure.app.features.profile.model.MfaStatus
import org.carbure.app.features.profile.model.MobileDevice
import org.carbure.app.features.profile.model.NotificationSettings
import org.carbure.app.features.profile.model.NotificationsUpdate
import org.carbure.app.features.profile.model.ProfileUpdate
import org.carbure.app.features.profile.model.WatchableBudget
import org.carbure.app.features.profile.model.WebBrowser
import org.carbure.app.shared.UiText
import org.carbure.app.shared.apiErrorMessage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

/** The profile, its repository and the sections of My profile. */
class ProfileViewModelsTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeCarbureApi()
    private val profileApi = FakeProfileApi()
    private val session = SessionManager().apply { start("jwt") }
    private val credentials = FakeCredentialStore()
    private val profiles = ProfileRepository(api, profileApi, session, credentials, NetworkModule.provideJson())

    init {
        api.profile = profileApi.profile
    }

    @Test
    fun `the name of the user is their first and last names, or their username`() {
        assertEquals(
            "Marie Curie",
            UserProfile(1, username = "marie", firstname = "Marie", lastname = "Curie").displayName,
        )
        assertEquals("Marie", UserProfile(1, username = "marie", firstname = "Marie", lastname = " ").displayName)
        assertEquals("marie", UserProfile(1, username = "marie").displayName)
    }

    @Test
    fun `a new password keeps the session and the biometric login`() = runTest {
        credentials.saveCredentials("marie", "old password", "https://carbure.example/api/")
        profiles.loaded(api.profile)

        profiles.save(ProfileUpdate(password = "new password", currentPassword = "old password"))

        assertEquals("renewed", session.token)
        assertEquals("new password", credentials.stored?.password)
        assertEquals(listOf("updateProfile 7"), profileApi.calls)
    }

    @Test
    fun `the biometric login of another user is left alone`() = runTest {
        credentials.saveCredentials("pierre", "his password", "https://carbure.example/api/")
        profileApi.newToken = null

        profiles.save(ProfileUpdate(password = "new password", currentPassword = "old password"))

        assertEquals("the profile is read first", listOf("profile"), api.calls)
        assertEquals("jwt", session.token)
        assertEquals("his password", credentials.stored?.password)
        profiles.sessionEnded()
        assertNull(profiles.profile.value)
    }

    @Test
    fun `my profile hides the sections an older server does not have`() = runTest {
        val viewModel = ProfileViewModel(profiles, profileApi)
        viewModel.load()
        assertEquals(ProfileSection.entries, ProfileSection.visible(viewModel.state.value))
        assertEquals("Marie", viewModel.state.value.profile?.displayName)

        profileApi.failures["mfa"] = httpError(404)
        profileApi.failures["notifications"] = httpError(404)
        viewModel.load()
        assertEquals(
            listOf(ProfileSection.Account, ProfileSection.Devices),
            ProfileSection.visible(viewModel.state.value),
        )

        profileApi.failures["mfa"] = IOException()
        profileApi.failures["notifications"] = IOException()
        viewModel.load()
        assertEquals(
            "a failure of another kind keeps them",
            ProfileSection.entries,
            ProfileSection.visible(viewModel.state.value),
        )

        profileApi.failures.clear()
        profileApi.mfa = MfaStatus(available = false)
        viewModel.load()
        assertFalse("not migrated yet", viewModel.state.value.hasMfa)
    }

    @Test
    fun `only the changed fields are saved, the password with the current one`() = runTest {
        val viewModel = AccountViewModel(profiles)
        assertFalse(viewModel.state.value.canSave)

        viewModel.edit { it.copy(lastname = "Curie", language = "en") }
        assertTrue(viewModel.state.value.canSave)
        assertFalse(viewModel.state.value.needsCurrentPassword)

        viewModel.edit { it.copy(password = "short") }
        assertTrue(viewModel.state.value.isPasswordTooShort)
        assertFalse(viewModel.state.value.canSave)
        viewModel.edit { it.copy(password = "long enough") }
        assertTrue(viewModel.state.value.needsCurrentPassword)
        assertFalse("the current password is missing", viewModel.state.value.canSave)
        viewModel.edit { it.copy(currentPassword = "current") }

        viewModel.save()

        assertEquals(
            ProfileUpdate(lastname = "Curie", language = "en", password = "long enough", currentPassword = "current"),
            profileApi.profileUpdates.single(),
        )
        val state = viewModel.state.value
        assertTrue(state.saved)
        assertEquals(UiText.Resource(R.string.profile_saved), state.message)
        assertEquals("", state.draft.password)
        assertEquals("Curie", state.profile?.lastname)
    }

    @Test
    fun `a new email asks the current password, and a refusal is told in the language of the app`() = runTest {
        val viewModel = AccountViewModel(profiles)
        viewModel.edit { it.copy(email = "marie@curie.org") }
        assertTrue(viewModel.state.value.needsCurrentPassword)
        viewModel.edit { it.copy(currentPassword = "wrong") }
        profileApi.failures["updateProfile"] = httpError(
            403,
            """{"error":"wrong","error_code":"current_password_invalid"}""",
        )

        viewModel.save()

        assertFalse(viewModel.state.value.saved)
        assertEquals(UiText.Resource(R.string.error_current_password_invalid), viewModel.state.value.message)
        assertEquals("what was typed stays", "marie@curie.org", viewModel.state.value.draft.email)
    }

    @Test
    fun `the profile that cannot be read can be read again`() = runTest {
        api.failures["profile"] = IOException()
        val viewModel = AccountViewModel(profiles)
        assertEquals(UiText.Resource(R.string.error_unable_to_connect), viewModel.state.value.loadError)

        api.failures.clear()
        viewModel.load()
        assertNull(viewModel.state.value.loadError)
        assertEquals("marie@example.org", viewModel.state.value.draft.email)
    }

    @Test
    fun `the errors of the server are told with their values, or by their status`() {
        val tooShort = httpError(400, """{"error":"short","error_code":"password_too_short","params":{"min":8}}""")
        assertEquals(UiText.Resource(R.string.profile_password_too_short, listOf(8)), apiErrorMessage(tooShort))
        val unknown = httpError(400, """{"error":"new","error_code":"something_new"}""")
        assertEquals(UiText.Resource(R.string.error_server_code, listOf(400)), apiErrorMessage(unknown))
        assertEquals(
            UiText.Resource(R.string.error_server_code, listOf(500)),
            apiErrorMessage(httpError(500, "not json")),
        )
    }

    @Test
    fun `an authenticator app is set up with its first code, then gives the recovery codes`() = runTest {
        val viewModel = MfaViewModel(profileApi)
        assertFalse(viewModel.state.value.status!!.enabled)

        viewModel.startSetup()
        assertEquals("SECRET", viewModel.state.value.setup?.secret)
        viewModel.submit()
        assertEquals("no code, nothing sent", listOf("mfa", "setupMfa"), profileApi.calls)

        viewModel.onCodeChange("123 456")
        viewModel.submit()

        val state = viewModel.state.value
        assertTrue(profileApi.calls.contains("enableMfa 123456"))
        assertTrue(state.status!!.enabled)
        assertNull(state.setup)
        assertEquals(listOf("code-1", "code-2"), state.recoveryCodes)
        assertEquals(UiText.Resource(R.string.mfa_enabled), state.message)
        viewModel.codesKept()
        assertTrue(viewModel.state.value.recoveryCodes.isEmpty())
    }

    @Test
    fun `new recovery codes and the disabling ask a code, a wrong one is told`() = runTest {
        profileApi.mfa = MfaStatus(available = true, enabled = true, recoveryCodesLeft = 3)
        val viewModel = MfaViewModel(profileApi)

        viewModel.ask(MfaAction.RenewCodes)
        viewModel.onCodeChange("111111")
        viewModel.submit()
        assertEquals(listOf("code-1", "code-2"), viewModel.state.value.recoveryCodes)
        assertNull(viewModel.state.value.action)

        viewModel.ask(MfaAction.Disable)
        viewModel.onCodeChange("000000")
        profileApi.failures["disableMfa"] = httpError(
            400,
            """{"error":"Invalid code","error_code":"mfa_code_invalid"}""",
        )
        viewModel.submit()
        assertEquals(UiText.Resource(R.string.error_mfa_invalid_code), viewModel.state.value.error)
        assertEquals("the dialog stays", MfaAction.Disable, viewModel.state.value.action)

        profileApi.failures.clear()
        viewModel.submit()
        assertFalse(viewModel.state.value.status!!.enabled)
        assertEquals(UiText.Resource(R.string.mfa_disabled), viewModel.state.value.message)

        viewModel.ask(MfaAction.Disable)
        viewModel.cancel()
        assertNull(viewModel.state.value.action)
    }

    @Test
    fun `the status of two-factor authentication that cannot be read can be read again`() = runTest {
        profileApi.failures["mfa"] = IOException()
        val viewModel = MfaViewModel(profileApi)
        assertNull(viewModel.state.value.status)
        assertEquals(UiText.Resource(R.string.error_unable_to_connect), viewModel.state.value.loadError)
        profileApi.failures.clear()
        viewModel.load()
        assertFalse(viewModel.state.value.isLoading)
        assertTrue(viewModel.state.value.status!!.available)
    }

    @Test
    fun `a channel is saved alone, and comes back when refused`() = runTest {
        val viewModel = NotificationsViewModel(profileApi)

        viewModel.setChannel("expense", NotificationSettings.EMAIL, true)
        assertEquals(
            NotificationsUpdate(preferences = mapOf("expense" to mapOf("email" to true))),
            profileApi.notificationUpdates.last(),
        )
        assertEquals(Channels(push = true, email = true), viewModel.state.value.settings!!.preferences["expense"])

        profileApi.failures["updateNotifications"] = IOException()
        viewModel.setChannel("sync", NotificationSettings.PUSH, false)
        assertEquals(Channels(), viewModel.state.value.settings!!.preferences["sync"])
        assertEquals(UiText.Resource(R.string.error_unable_to_connect), viewModel.state.value.error)
    }

    @Test
    fun `the thresholds typed are checked, then saved`() = runTest {
        profileApi.notifications = profileApi.notifications.copy(
            budgets = listOf(WatchableBudget(2, "Food"), WatchableBudget(5, "Leisure")),
            budgetThresholds = listOf(CategoryThreshold(2, 80)),
        )
        val viewModel = NotificationsViewModel(profileApi)

        viewModel.saveThreshold(ThresholdEdit.Expense, "150,5")
        assertEquals("150.5", profileApi.notificationUpdates.last().alertThreshold)
        viewModel.saveThreshold(ThresholdEdit.Expense, "")
        assertEquals("an empty amount disables the alert", "", profileApi.notificationUpdates.last().alertThreshold)
        viewModel.saveThreshold(ThresholdEdit.Budget, "90")
        assertEquals(90, viewModel.state.value.settings!!.budgetThreshold)
        viewModel.setBudgetAll(false)
        assertEquals(false, profileApi.notificationUpdates.last().budgetAll)

        viewModel.saveThreshold(ThresholdEdit.Category(5), "120")
        assertEquals(
            listOf(CategoryThreshold(2, 80), CategoryThreshold(5, 120)),
            profileApi.notificationUpdates.last().budgetThresholds,
        )
        viewModel.saveThreshold(ThresholdEdit.Category(2), null)
        assertEquals(listOf(CategoryThreshold(5, 120)), viewModel.state.value.settings!!.budgetThresholds)

        val sent = profileApi.notificationUpdates.size
        viewModel.saveThreshold(ThresholdEdit.Budget, "300")
        viewModel.saveThreshold(ThresholdEdit.Category(null), "100")
        viewModel.saveThreshold(ThresholdEdit.Expense, "-3")
        assertEquals("nothing invalid is sent", sent, profileApi.notificationUpdates.size)
    }

    @Test
    fun `the settings of the notifications name the kinds and the budgets the app knows`() = runTest {
        val settings = NotificationSettings(
            preferences = mapOf("balance" to Channels(), "sync" to Channels(), "newer" to Channels()),
            budgets = listOf(WatchableBudget(2, "Food"), WatchableBudget(5, "Leisure")),
            budgetThresholds = listOf(CategoryThreshold(2, 80)),
        )
        assertEquals(listOf("sync", "balance"), settings.kinds)
        assertFalse("an older server", settings.hasCategoryThresholds)
        assertEquals("Food", settings.budgetName(2))
        assertEquals("#9", settings.budgetName(9))
        assertEquals(listOf(WatchableBudget(5, "Leisure")), settings.budgetsWithoutThreshold)
        assertEquals("150", alertThresholdOf(" 150 "))
        assertNull(alertThresholdOf("abc"))
        assertNull(alertThresholdOf("0"))
        assertEquals(50, budgetThresholdOf("50"))
        assertNull(budgetThresholdOf("49"))

        profileApi.failures["notifications"] = IOException()
        val viewModel = NotificationsViewModel(profileApi)
        assertEquals(UiText.Resource(R.string.error_unable_to_connect), viewModel.state.value.loadError)
        viewModel.setBudgetAll(true)
        assertTrue("nothing to change before the settings are read", profileApi.notificationUpdates.isEmpty())
    }

    @Test
    fun `this device is recognized, the others and the browsers removed`() = runTest {
        val tokens = FakePushTokens("my-token")
        profileApi.devices = listOf(
            MobileDevice(1, "Pixel 8", token = "my-token", platform = "android"),
            MobileDevice(2, "iPhone", token = "other", platform = "ios"),
        )
        profileApi.browsers = listOf(WebBrowser(3, "Firefox"))
        val viewModel = DevicesViewModel(profileApi, tokens)
        val state = viewModel.state.value
        assertTrue(state.isCurrent(profileApi.devices[0]))
        assertFalse(state.isCurrent(profileApi.devices[1]))

        viewModel.deleteDevice(profileApi.devices[1])
        viewModel.deleteBrowser(WebBrowser(3, "Firefox"))
        assertEquals(listOf(1), viewModel.state.value.devices.map { it.id })
        assertEquals(emptyList<WebBrowser>(), viewModel.state.value.browsers)
        assertEquals(UiText.Resource(R.string.browser_deleted), viewModel.state.value.message)

        profileApi.failures["deleteDevice"] = httpError(
            404,
            """{"error":"Device not found","error_code":"device_not_found"}""",
        )
        viewModel.deleteDevice(profileApi.devices[0])
        assertTrue(viewModel.state.value.failed)
        assertEquals(UiText.Resource(R.string.error_device_not_found), viewModel.state.value.message)
    }

    @Test
    fun `without a push token this device is the one of its name, and the browsers of an older server are hidden`() =
        runTest {
            profileApi.devices = listOf(
                MobileDevice(1, "Pixel 8", platform = "android"),
                MobileDevice(2, "Pixel 8", platform = "ios"),
            )
            profileApi.failures["browsers"] = httpError(404)
            val viewModel = DevicesViewModel(profileApi, FakePushTokens())
            val state = viewModel.state.value
            assertTrue(state.isCurrent(profileApi.devices[0]))
            assertFalse(state.isCurrent(profileApi.devices[1]))
            assertNull(state.browsers)

            profileApi.failures["browsers"] = IOException()
            viewModel.load()
            assertEquals("another failure shows none", emptyList<WebBrowser>(), viewModel.state.value.browsers)

            profileApi.failures["devices"] = IOException()
            viewModel.load()
            assertEquals(UiText.Resource(R.string.error_unable_to_connect), viewModel.state.value.loadError)
        }
}
