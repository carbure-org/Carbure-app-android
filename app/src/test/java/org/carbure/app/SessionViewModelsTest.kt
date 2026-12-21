package org.carbure.app

import kotlinx.coroutines.test.runTest
import org.carbure.app.core.data.ServerLinks
import org.carbure.app.core.data.ServerSwitcher
import org.carbure.app.core.data.UserAccess
import org.carbure.app.core.network.NetworkModule
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.theme.AppTheme
import org.carbure.app.core.theme.ThemeRepository
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.features.login.ServerLinkViewModel
import org.carbure.app.features.profile.ProfileRepository
import org.carbure.app.features.settings.AppearanceViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class ThemeRepositoryTest {

    private val api = FakeCarbureApi()
    private val session = SessionManager()
    private val preferences = testPreferences()
    private val themes = ThemeRepository(api, session, preferences)

    @Test
    fun `the theme of the profile applies once signed in, a profile without theme keeps the current one`() = runTest {
        api.profile = UserProfile(id = 7, theme = "dark")
        assertNull("signed out: nothing to read", themes.refresh())
        assertTrue(api.calls.isEmpty())

        session.start("jwt")
        assertEquals(api.profile, themes.refresh())
        assertEquals(AppTheme.Dark, themes.theme.value)

        api.profile = UserProfile(id = 7)
        themes.refresh()
        assertEquals(AppTheme.Dark, themes.theme.value)

        api.failures["profile"] = IOException()
        assertNull(themes.refresh())
    }

    @Test
    fun `a chosen theme applies at once, and is saved in the profile once signed in`() = runTest {
        themes.select(AppTheme.Light)
        assertEquals(AppTheme.Light, preferences.theme.value)
        assertTrue("signed out: kept on the device only", api.calls.isEmpty())

        session.start("jwt")
        themes.select(AppTheme.Dark)
        themes.select(AppTheme.Dark)
        themes.select(AppTheme.System)

        assertEquals(listOf("profile", "updateTheme 7 dark", "updateTheme 7 system"), api.calls)
        assertEquals(AppTheme.System, themes.theme.value)
        assertNull(themes.saveError.value)
        assertFalse(themes.isSaving.value)
    }

    @Test
    fun `a theme the server cannot save yet is told apart from a failure`() = runTest {
        session.start("jwt")
        themes.refresh()

        api.failures["updateTheme"] = httpError(409)
        themes.select(AppTheme.Dark)
        assertEquals(ThemeRepository.SaveError.MigrationPending, themes.saveError.value)
        assertEquals("the theme still applies on the device", AppTheme.Dark, themes.theme.value)

        api.failures["updateTheme"] = IOException()
        themes.select(AppTheme.Light)
        assertEquals(ThemeRepository.SaveError.Failed, themes.saveError.value)
        assertFalse(themes.isSaving.value)

        themes.sessionEnded()
        assertNull(themes.saveError.value)
        api.failures.clear()
        api.calls.clear()
        themes.select(AppTheme.Dark)
        assertEquals("the user of the next session is read again", listOf("profile", "updateTheme 7 dark"), api.calls)
    }
}

class RootViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    private val api = FakeCarbureApi()
    private val session = SessionManager()
    private val auth = FakeAuthService()
    private val access = UserAccess()
    private val preferences = testPreferences()
    private val themes = ThemeRepository(api, session, preferences)
    private val repository = testRepository(api)
    private val profiles = ProfileRepository(
        api,
        FakeProfileApi(),
        session,
        FakeCredentialStore(),
        NetworkModule.provideJson(),
    )

    @Test
    fun `only a return from the background checks what changed on the server`() = runTest {
        val viewModel = RootViewModel(session, auth, themes, access, repository, preferences, profiles)
        repository.loadCategories()
        api.calls.clear()

        viewModel.onForeground()
        assertTrue("the start of the app", api.calls.isEmpty())

        viewModel.onBackground()
        viewModel.onForeground()
        assertEquals(listOf("changes"), api.calls)
    }

    @Test
    fun `the profile gives the theme and the role once signed in, forgotten when signed out`() {
        api.profile = UserProfile(id = 7, theme = "dark", role = UserAccess.ROLE_VIEWER, username = "marie")
        val viewModel = RootViewModel(session, auth, themes, access, repository, preferences, profiles)
        assertFalse(viewModel.isAuthenticated.value)

        session.start("jwt")

        assertTrue(viewModel.isAuthenticated.value)
        assertTrue(viewModel.readOnly.value)
        assertEquals(AppTheme.Dark, themes.theme.value)
        assertEquals("the menu shows who is signed in", "marie", viewModel.profileName.value)

        session.clear()

        assertFalse(viewModel.isAuthenticated.value)
        assertFalse(viewModel.readOnly.value)
        assertNull(viewModel.profileName.value)
    }

    @Test
    fun `the first launch lasts until a server is saved`() {
        val viewModel = RootViewModel(session, auth, themes, access, repository, preferences, profiles)
        assertFalse(viewModel.serverConfigured.value)

        preferences.setServerUrl("https://carbure.example/api/")

        assertTrue(viewModel.serverConfigured.value)
    }

    @Test
    fun `logging out goes through the auth service`() {
        RootViewModel(session, auth, themes, access, repository, preferences, profiles).logout()
        assertEquals(1, auth.logouts)
    }
}

class AppearanceViewModelTest {

    @get:Rule val mainDispatcher = MainDispatcherRule()

    @Test
    fun `the chosen theme is applied through the theme repository`() {
        val themes = ThemeRepository(FakeCarbureApi(), SessionManager(), testPreferences())
        val viewModel = AppearanceViewModel(themes)

        viewModel.select(AppTheme.Light)

        assertEquals(AppTheme.Light, viewModel.theme.value)
        assertNull(viewModel.saveError.value)
        assertFalse(viewModel.isSaving.value)
    }
}

class ServerLinkViewModelTest {

    private val preferences = testPreferences()
    private val session = SessionManager()
    private val credentials = FakeCredentialStore()
    private val serverLinks = ServerLinks(
        preferences,
        session,
        ServerSwitcher(preferences, session, FakeAuthService(), credentials),
    )
    private val viewModel = ServerLinkViewModel(serverLinks, session)
    private val link = "https://carbure.org/app/?server=https%3A%2F%2Fother.example%2Fapi&user=bob"

    @Test
    fun `a link to another server waits for the user, who can use it`() {
        session.start("jwt")
        serverLinks.receive(link)

        assertEquals("https://other.example/api/", viewModel.pending.value?.serverUrl)
        assertTrue(viewModel.isAuthenticated)

        viewModel.apply()

        assertNull(viewModel.pending.value)
        assertEquals("https://other.example/api/", preferences.serverUrl.value)
        assertEquals("bob", preferences.savedUsername)
    }

    @Test
    fun `a dismissed link changes nothing`() {
        val server = preferences.serverUrl.value
        serverLinks.receive(link)

        viewModel.dismiss()

        assertNull(viewModel.pending.value)
        assertEquals(server, preferences.serverUrl.value)
        assertFalse(viewModel.isAuthenticated)
    }
}
