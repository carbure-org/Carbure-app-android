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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dagger.hilt.android.lifecycle.HiltViewModel
import org.carbure.app.core.network.AuthService
import org.carbure.app.core.network.SessionManager
import org.carbure.app.core.theme.ThemeRepository
import org.carbure.app.features.banksync.BankSyncScreen
import org.carbure.app.features.login.LoginScreen
import org.carbure.app.features.login.ServerLinkDialog
import org.carbure.app.features.main.MainScreen
import org.carbure.app.features.menu.AboutScreen
import org.carbure.app.features.menu.LogoutScreen
import org.carbure.app.features.menu.MenuDestination
import org.carbure.app.features.menu.MenuScreen
import org.carbure.app.features.settings.SettingsScreen
import org.carbure.app.features.splash.SplashScreen
import org.carbure.app.features.trend.TrendScreen
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.Serializable
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@Serializable private data object SplashRoute
@Serializable private data object MainRoute
@Serializable private data object MenuRoute
@Serializable private data object TrendRoute
@Serializable private data object BankSyncRoute
@Serializable private data object SettingsRoute
@Serializable private data object AboutRoute
@Serializable private data object LogoutRoute

@HiltViewModel
class RootViewModel @Inject constructor(
    session: SessionManager,
    private val authService: AuthService,
    themeRepository: ThemeRepository,
) : ViewModel() {

    val isAuthenticated: StateFlow<Boolean> = session.tokenFlow
        .map { !it.isNullOrEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, session.isAuthenticated)

    init {
        // The theme of the profile applies once signed in
        viewModelScope.launch {
            isAuthenticated.collect { signedIn ->
                if (signedIn) themeRepository.refresh() else themeRepository.sessionEnded()
            }
        }
    }

    fun logout() = authService.logout()
}

/** Login until a session exists, then the splash loader and the app itself. */
@Composable
fun CarbureApp(viewModel: RootViewModel = hiltViewModel()) {
    val isAuthenticated by viewModel.isAuthenticated.collectAsStateWithLifecycle()

    AnimatedContent(
        targetState = isAuthenticated,
        transitionSpec = {
            (fadeIn() + slideInVertically { it / 8 }) togetherWith (fadeOut() + slideOutVertically { -it / 8 })
        },
        label = "session",
    ) { authenticated ->
        if (authenticated) AuthenticatedNavHost(onLogout = viewModel::logout) else LoginScreen()
    }
    ServerLinkDialog()
}

@Composable
private fun AuthenticatedNavHost(onLogout: () -> Unit) {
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
            )
        }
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
    MenuDestination.Trend -> TrendRoute
    MenuDestination.BankSync -> BankSyncRoute
    MenuDestination.Settings -> SettingsRoute
    MenuDestination.About -> AboutRoute
    MenuDestination.Logout -> LogoutRoute
}

/** Ignores repeated taps that would otherwise pop past the current screen. */
private fun NavHostController.navigateUpSafely() {
    if (currentBackStackEntry?.lifecycle?.currentState == androidx.lifecycle.Lifecycle.State.RESUMED) {
        popBackStack()
    }
}
