package org.carbure.app.features.profile

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import org.carbure.app.R
import org.carbure.app.shared.theme.CarbureColors

/** The sections of My profile, as the tabs of the portal. */
enum class ProfileSection(@StringRes val title: Int, val icon: ImageVector, val color: Color) {
    Account(R.string.profile_section, Icons.Filled.Person, CarbureColors.Blue),
    Mfa(R.string.profile_mfa, Icons.Filled.Lock, CarbureColors.Green),
    Notifications(R.string.profile_notifications, Icons.Filled.Notifications, CarbureColors.Red),
    Devices(R.string.profile_devices, Icons.Filled.Devices, CarbureColors.Orange),
    ;

    companion object {
        /** The sections the server has: two-factor authentication and the notifications came later. */
        fun visible(state: ProfileUiState): List<ProfileSection> = entries.filter {
            when (it) {
                Mfa -> state.hasMfa
                Notifications -> state.hasNotifications
                else -> true
            }
        }
    }
}
