package org.carbure.app.features.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.core.theme.AppTheme
import org.carbure.app.core.theme.ThemeRepository
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.theme.CarbureColors
import javax.inject.Inject

/** Display theme chosen in the settings, applied and saved by [ThemeRepository]. */
@HiltViewModel
class AppearanceViewModel @Inject constructor(private val themeRepository: ThemeRepository) : ViewModel() {
    val theme = themeRepository.theme
    val saveError = themeRepository.saveError
    val isSaving = themeRepository.isSaving

    /** Applies [theme] now and saves it in the profile of the user. */
    fun select(theme: AppTheme) {
        viewModelScope.launch { themeRepository.select(theme) }
    }
}
