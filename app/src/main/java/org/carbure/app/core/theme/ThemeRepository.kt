package org.carbure.app.core.theme

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.carbure.app.core.data.AppPreferences
import org.carbure.app.core.network.CarbureApi
import org.carbure.app.core.network.SessionManager
import retrofit2.HttpException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Display theme of the app: the system appearance by default, or the theme of the user
 * profile (`GET user/me`) when the user has chosen one, in the app or in the portal.
 *
 * The last theme is kept on the device, so the app starts with it before the profile loads.
 */
@Singleton
class ThemeRepository @Inject constructor(
    private val api: CarbureApi,
    private val session: SessionManager,
    private val preferences: AppPreferences,
) {
    val theme: StateFlow<AppTheme> = preferences.theme

    /** Why the last choice could not be saved on the server; it still applies on this device. */
    private val _saveError = MutableStateFlow<SaveError?>(null)
    val saveError: StateFlow<SaveError?> = _saveError.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private var userId: Int? = null

    /** Why a theme was not saved: the server database is not migrated yet, or the request failed. */
    enum class SaveError { MigrationPending, Failed }

    /**
     * Reads the theme of the user profile; a profile without theme keeps the current one.
     *
     * @return the profile read, null when it could not be loaded
     */
    suspend fun refresh(): UserProfile? {
        if (!session.isAuthenticated) return null
        return try {
            val profile = api.profile()
            userId = profile.id
            AppTheme.fromApi(profile.theme)?.let(preferences::setTheme)
            profile
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.e(TAG, "Theme of the profile not loaded", failure)
            null
        }
    }

    /** Uses [theme] now, and saves it in the profile so the portal and the other devices follow. */
    suspend fun select(theme: AppTheme) {
        if (theme == this.theme.value) return
        preferences.setTheme(theme)
        _saveError.value = null
        if (!session.isAuthenticated) return

        _isSaving.value = true
        try {
            val id = userId ?: api.profile().id.also { userId = it }
            api.updateTheme(id, theme.apiValue)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (failure: Exception) {
            Log.e(TAG, "Theme not saved", failure)
            val pending = (failure as? HttpException)?.code() == HTTP_CONFLICT
            _saveError.value = if (pending) SaveError.MigrationPending else SaveError.Failed
        } finally {
            _isSaving.value = false
        }
    }

    /** Forgets the user of the ended session; the theme stays until the next profile. */
    fun sessionEnded() {
        userId = null
        _saveError.value = null
    }

    private companion object {
        const val TAG = "ThemeRepository"

        /** The server knows the theme but its database migration is not applied yet. */
        const val HTTP_CONFLICT = 409
    }
}
