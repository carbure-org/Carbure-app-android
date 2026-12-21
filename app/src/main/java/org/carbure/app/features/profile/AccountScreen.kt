package org.carbure.app.features.profile

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.features.settings.AppearanceSection
import org.carbure.app.shared.components.FailureState
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.components.LoadingState
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.theme.CarbureColors

/** The profile section of My profile: names, email, language, theme and password. */
@Composable
fun AccountScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: AccountViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    ScreenScaffold(title = stringResource(R.string.profile_section), onBack = onBack, modifier = modifier) { padding ->
        when {
            state.profile == null && state.loadError != null -> Box(Modifier.padding(padding)) {
                FailureState(
                    Icons.Filled.Person,
                    stringResource(R.string.profile_unavailable),
                    stringResource(R.string.retry),
                    viewModel::load,
                )
            }

            state.profile == null -> Box(Modifier.padding(padding)) {
                LoadingState(
                    stringResource(R.string.loading_data),
                )
            }

            else -> ProfileColumn(padding) {
                IdentitySection(state, viewModel::edit)
                LanguageSection(state.draft.language) { language -> viewModel.edit { it.copy(language = language) } }
                PasswordSection(state, viewModel::edit)
                ResultText(state.message, failed = !state.saved)
                Button(
                    onClick = viewModel::save,
                    enabled = state.canSave,
                    colors = ButtonDefaults.buttonColors(containerColor = CarbureColors.Pink),
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(stringResource(R.string.profile_save)) }
                AppearanceSection()
            }
        }
    }
}

@Composable
private fun IdentitySection(state: AccountUiState, onEdit: ((AccountDraft) -> AccountDraft) -> Unit) {
    GroupedSection(header = stringResource(R.string.profile_section)) {
        state.profile?.username?.let { username ->
            ValueRow(stringResource(R.string.profile_username), username, enabled = false) {}
            GroupedDivider()
        }
        ProfileField(
            stringResource(R.string.profile_firstname),
            state.draft.firstname,
            { value -> onEdit { it.copy(firstname = value) } },
        )
        ProfileField(
            stringResource(R.string.profile_lastname),
            state.draft.lastname,
            { value -> onEdit { it.copy(lastname = value) } },
        )
        ProfileField(
            stringResource(R.string.profile_email),
            state.draft.email,
            { value -> onEdit { it.copy(email = value) } },
            keyboardType = KeyboardType.Email,
        )
    }
}

@Composable
private fun LanguageSection(language: String, onSelect: (String) -> Unit) {
    GroupedSection(
        header = stringResource(R.string.profile_language),
        footer = stringResource(R.string.profile_language_help),
    ) {
        AccountUiState.LANGUAGES.forEachIndexed { index, option ->
            if (index > 0) GroupedDivider()
            val selected = option == language
            GroupedRow(
                onClick = { onSelect(option) },
                modifier = Modifier.semantics {
                    role = Role.RadioButton
                    this.selected = selected
                },
            ) {
                Text(stringResource(languageName(option)), modifier = Modifier.weight(1f))
                if (selected) Icon(Icons.Filled.Check, contentDescription = null, tint = CarbureColors.Pink)
            }
        }
    }
}

@Composable
private fun PasswordSection(state: AccountUiState, onEdit: ((AccountDraft) -> AccountDraft) -> Unit) {
    val tooShort = stringResource(R.string.profile_password_too_short, AccountUiState.MIN_PASSWORD)
    val footer = stringResource(R.string.profile_current_password_help).takeIf { state.needsCurrentPassword }
    GroupedSection(header = stringResource(R.string.profile_password), footer = footer) {
        ProfileField(
            stringResource(R.string.profile_password),
            state.draft.password,
            { value -> onEdit { it.copy(password = value) } },
            keyboardType = KeyboardType.Password,
            supportingText = if (state.isPasswordTooShort) tooShort else stringResource(R.string.profile_password_keep),
        )
        if (state.needsCurrentPassword) {
            ProfileField(
                stringResource(R.string.profile_current_password),
                state.draft.currentPassword,
                { value -> onEdit { it.copy(currentPassword = value) } },
                keyboardType = KeyboardType.Password,
            )
        }
        Box(Modifier.padding(bottom = 6.dp))
    }
}

private fun languageName(code: String): Int = when (code) {
    "fr" -> R.string.language_fr
    "de" -> R.string.language_de
    "es" -> R.string.language_es
    "it" -> R.string.language_it
    "pt" -> R.string.language_pt
    else -> R.string.language_en
}
