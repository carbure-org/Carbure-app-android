package org.carbure.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.data.CarbureRepository
import org.carbure.app.core.data.UserAccess
import org.carbure.app.core.network.AuthService
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.theme.ThemeRepository
import org.carbure.app.features.banksync.BankSyncScreen
import org.carbure.app.features.login.FirstLaunchScreen
import org.carbure.app.features.login.LoginScreen
import org.carbure.app.features.login.ServerLinkDialog
import org.carbure.app.features.main.MainScreen
import org.carbure.app.features.menu.AboutScreen
import org.carbure.app.features.menu.LogoutScreen
import org.carbure.app.features.menu.MenuDestination
import org.carbure.app.features.menu.MenuScreen
import org.carbure.app.features.profile.AccountScreen
import org.carbure.app.features.profile.DevicesScreen
import org.carbure.app.features.profile.MfaScreen
import org.carbure.app.features.profile.NotificationsScreen
import org.carbure.app.features.profile.ProfileRepository
import org.carbure.app.features.profile.ProfileScreen
import org.carbure.app.features.profile.ProfileSection
import org.carbure.app.features.settings.SettingsScreen
import org.carbure.app.features.splash.SplashScreen
import org.carbure.app.features.trend.TrendScreen
import javax.inject.Inject

@Serializable private data object SplashRoute

@Serializable private data object MainRoute

@Serializable private data object MenuRoute

@Serializable private data object ProfileRoute

@Serializable private data object AccountRoute

@Serializable private data object MfaRoute

@Serializable private data object NotificationsRoute

@Serializable private data object DevicesRoute

@Serializable private data object TrendRoute

@Serializable private data object BankSyncRoute

@Serializable private data object SettingsRoute

@Serializable private data object AboutRoute

@Serializable private data object LogoutRoute

/** Session state of the whole app: signed in or not, and what the signed-in user may change. */
@HiltViewModel
class RootViewModel @Inject constructor(
    session: SessionManager,
    private val authService: AuthService,
    themeRepository: ThemeRepository,
    userAccess: UserAccess,
    private val repository: CarbureRepository,
    preferences: AppPreferences,
    private val profiles: ProfileRepository,
) : ViewModel() {

    /** Whether a server was saved; the first launch asks for it until then. */
    val serverConfigured: StateFlow<Boolean> = preferences.serverConfigured

    /** Set when the app goes to the background: the start of the app checks nothing. */
    private var wasInBackground = false

    /** A read-only member (role viewer) does not see the actions that write. */
    val readOnly: StateFlow<Boolean> = userAccess.readOnly

    /** Name of the signed-in user, shown in the menu; null until the profile is read. */
    val profileName: StateFlow<String?> = profiles.profile
        .map { it?.displayName }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val isAuthenticated: StateFlow<Boolean> = session.tokenFlow
        .map { !it.isNullOrEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, session.isAuthenticated)

    init {
        // The theme and the role of the profile apply once signed in
        viewModelScope.launch {
            isAuthenticated.collect { signedIn ->
                if (signedIn) {
                    themeRepository.refresh()?.let {
                        userAccess.update(it.role)
                        profiles.loaded(it)
                    }
                } else {
                    themeRepository.sessionEnded()
                    profiles.sessionEnded()
                    userAccess.sessionEnded()
                }
            }
        }
        viewModelScope.launch { repository.followChanges() }
    }

    /** The app is no longer visible. */
    fun onBackground() {
        wasInBackground = true
    }

    /** Back from the background, reloads the data changed meanwhile on the server. */
    fun onForeground() {
        if (!wasInBackground) return
        wasInBackground = false
        viewModelScope.launch { repository.checkChanges() }
    }

    /** Ends the session: the login screen replaces the app. */
    fun logout() = authService.logout()
}

/** What the app shows: the first launch until a server is saved, the login until a session exists, then the app itself. */
private enum class RootScreen { FirstLaunch, Login, App }

/** The first launch or the login until a session exists, then the splash loader and the app itself. */
@Composable
fun CarbureApp(viewModel: RootViewModel = hiltViewModel()) {
    val isAuthenticated by viewModel.isAuthenticated.collectAsStateWithLifecycle()
    val serverConfigured by viewModel.serverConfigured.collectAsStateWithLifecycle()
    val readOnly by viewModel.readOnly.collectAsStateWithLifecycle()
    val profileName by viewModel.profileName.collectAsStateWithLifecycle()
    val rootScreen = when {
        // Also the demo, without any server saved
        isAuthenticated -> RootScreen.App

        serverConfigured -> RootScreen.Login

        else -> RootScreen.FirstLaunch
    }

    // The lifecycle of the activity: the one of a screen also stops when another covers it
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onBackground() }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onForeground() }

    AnimatedContent(
        targetState = rootScreen,
        transitionSpec = {
            (fadeIn() + slideInVertically { it / 8 }) togetherWith (fadeOut() + slideOutVertically { -it / 8 })
        },
        label = "session",
    ) { screen ->
        when (screen) {
            RootScreen.FirstLaunch -> FirstLaunchScreen()

            RootScreen.Login -> LoginScreen()

            RootScreen.App -> AuthenticatedNavHost(
                readOnly = readOnly,
                profileName = profileName,
                onLogout = viewModel::logout,
            )
        }
    }
    ServerLinkDialog()
}

@Composable
private fun AuthenticatedNavHost(readOnly: Boolean, profileName: String?, onLogout: () -> Unit) {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = SplashRoute) {
        composable<SplashRoute> {
            SplashScreen(onReady = {
                navController.navigate(MainRoute) { popUpTo<SplashRoute> { inclusive = true } }
            })
        }
        composable<MainRoute> {
            MainScreen(onOpenMenu = { navController.navigate(MenuRoute) })
        }
        composable<MenuRoute> {
            MenuScreen(
                onClose = { navController.popBackStack() },
                onNavigate = { navController.navigate(it.route()) },
                readOnly = readOnly,
                profileName = profileName,
            )
        }
        composable<ProfileRoute> {
            ProfileScreen(onBack = navController::navigateUpSafely, onOpen = { navController.navigate(it.route()) })
        }
        composable<AccountRoute> { AccountScreen(onBack = navController::navigateUpSafely) }
        composable<MfaRoute> { MfaScreen(onBack = navController::navigateUpSafely) }
        composable<NotificationsRoute> { NotificationsScreen(onBack = navController::navigateUpSafely) }
        composable<DevicesRoute> { DevicesScreen(onBack = navController::navigateUpSafely) }
        composable<TrendRoute> { TrendScreen(onBack = navController::navigateUpSafely) }
        composable<BankSyncRoute> { BankSyncScreen(onBack = navController::navigateUpSafely) }
        composable<SettingsRoute> { SettingsScreen(onBack = navController::navigateUpSafely) }
        composable<AboutRoute> { AboutScreen(onBack = navController::navigateUpSafely) }
        composable<LogoutRoute> {
            LogoutScreen(onLogout = onLogout, onCancel = navController::navigateUpSafely)
        }
    }
}

private fun MenuDestination.route(): Any = when (this) {
    MenuDestination.Profile -> ProfileRoute
    MenuDestination.Trend -> TrendRoute
    MenuDestination.BankSync -> BankSyncRoute
    MenuDestination.Settings -> SettingsRoute
    MenuDestination.About -> AboutRoute
    MenuDestination.Logout -> LogoutRoute
}

private fun ProfileSection.route(): Any = when (this) {
    ProfileSection.Account -> AccountRoute
    ProfileSection.Mfa -> MfaRoute
    ProfileSection.Notifications -> NotificationsRoute
    ProfileSection.Devices -> DevicesRoute
}

/** Ignores repeated taps that would otherwise pop past the current screen. */
private fun NavHostController.navigateUpSafely() {
    if (currentBackStackEntry?.lifecycle?.currentState == Lifecycle.State.RESUMED) {
        popBackStack()
    }
}
