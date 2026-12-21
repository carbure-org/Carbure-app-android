package org.carbure.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.core.theme.UserProfile
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.components.IconTile
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** My profile: the user, then the sections of the account the server has. */
@Composable
fun ProfileScreen(
    onBack: () -> Unit,
    onOpen: (ProfileSection) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // Again when back from a section: two-factor authentication may have changed
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.load() }

    ScreenScaffold(title = stringResource(R.string.profile), onBack = onBack, modifier = modifier) { padding ->
        ProfileColumn(padding) {
            state.profile?.let { ProfileHeader(it) }
            GroupedSection {
                ProfileSection.visible(state).forEachIndexed { index, section ->
                    if (index > 0) GroupedDivider()
                    GroupedRow(onClick = { onOpen(section) }) {
                        IconTile(section.icon, section.color, size = 36.dp)
                        Text(stringResource(section.title), modifier = Modifier.weight(1f))
                        if (section == ProfileSection.Mfa) {
                            state.mfa?.let {
                                Text(
                                    stringResource(if (it.enabled) R.string.mfa_on else R.string.mfa_off),
                                    color = secondaryText,
                                )
                            }
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = secondaryText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileHeader(profile: UserProfile) {
    GroupedSection {
        GroupedRow(Modifier.padding(vertical = 8.dp)) {
            IconTile(Icons.Filled.AccountCircle, CarbureColors.Purple, size = 60.dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(profile.displayName, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                profile.username?.takeIf { it != profile.displayName }?.let {
                    Text(
                        it,
                        style = CarbureText.label,
                        color = secondaryText,
                    )
                }
                profile.email?.takeIf { it.isNotBlank() }?.let {
                    Text(
                        it,
                        style = CarbureText.caption2,
                        color = secondaryText,
                    )
                }
            }
        }
    }
}
