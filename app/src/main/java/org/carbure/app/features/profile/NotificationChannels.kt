package org.carbure.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.features.profile.model.NotificationSettings
import org.carbure.app.features.profile.model.NotificationSettings.Companion.EMAIL
import org.carbure.app.features.profile.model.NotificationSettings.Companion.INSIGHT
import org.carbure.app.features.profile.model.NotificationSettings.Companion.PUSH
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** The channels the server can send on: an unavailable one is said once in the notice, not on every kind. */
private fun availableChannels(settings: NotificationSettings): List<String> =
    listOfNotNull(PUSH.takeIf { settings.pushAvailable }, EMAIL.takeIf { settings.emailAvailable })

private fun channelName(channel: String): Int =
    if (channel == EMAIL) R.string.notifications_email else R.string.notifications_push

private fun channelIcon(channel: String): ImageVector =
    if (channel == EMAIL) Icons.Filled.Email else Icons.Filled.PhoneAndroid

/** Every kind on one line, with a button for each channel the server can send on. */
@Composable
internal fun KindsSection(settings: NotificationSettings, onChannelChange: (String, String, Boolean) -> Unit) {
    val channels = availableChannels(settings)
    // No legend: the icons and their descriptions name the channels, the unavailable ones are said below
    val notes = listOfNotNull(
        stringResource(R.string.notifications_push_unavailable).takeUnless { settings.pushAvailable },
        emailUnavailable(settings),
        stringResource(R.string.notifications_insight_help).takeIf {
            INSIGHT in settings.kinds && channels.isNotEmpty()
        },
    )
    if (channels.isEmpty()) {
        notes.forEach { note ->
            Text(note, Modifier.padding(horizontal = 16.dp), style = CarbureText.detail, color = secondaryText)
        }
        return
    }
    GroupedSection(footer = notes.joinToString("\n").ifEmpty { null }) {
        settings.kinds.forEachIndexed { index, kind ->
            if (index > 0) GroupedDivider()
            KindRow(settings, kind, channels, onChannelChange)
        }
    }
}

@Composable
private fun KindRow(
    settings: NotificationSettings,
    kind: String,
    channels: List<String>,
    onChannelChange: (String, String, Boolean) -> Unit,
) {
    val name = stringResource(kindName(kind))
    val chosen = settings.preferences[kind] ?: return
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(name, modifier = Modifier.weight(1f))
        channels.forEach { channel ->
            val checked = if (channel == EMAIL) chosen.email else chosen.push
            val description = stringResource(R.string.notifications_toggle, stringResource(channelName(channel)), name)
            val state = stringResource(if (checked) R.string.on else R.string.off)
            FilledIconToggleButton(
                checked = checked,
                onCheckedChange = { onChannelChange(kind, channel, it) },
                colors = IconButtonDefaults.filledIconToggleButtonColors(
                    contentColor = secondaryText,
                    checkedContainerColor = CarbureColors.Pink,
                ),
                modifier = Modifier.semantics {
                    contentDescription = description
                    stateDescription = state
                },
            ) {
                Icon(channelIcon(channel), contentDescription = null)
            }
        }
    }
}

@Composable
private fun emailUnavailable(settings: NotificationSettings): String? = when {
    settings.emailAvailable -> null
    !settings.smtp -> stringResource(R.string.notifications_email_no_smtp)
    else -> stringResource(R.string.notifications_email_no_address)
}
