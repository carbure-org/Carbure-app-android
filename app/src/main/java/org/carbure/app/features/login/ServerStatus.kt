package org.carbure.app.features.login

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.core.data.ServerConfiguration
import org.carbure.app.core.network.MINIMUM_SERVER_VERSION
import org.carbure.app.shared.CarbureWebsite
import org.carbure.app.shared.theme.CarbureColors

/** Says whether the tested server can be used, or precisely why not; nothing before the end of a test. */
@Composable
internal fun ServerCheckStatus(check: ServerCheck, modifier: Modifier = Modifier) {
    val (icon, tint) = when (check) {
        ServerCheck.Idle, ServerCheck.Checking -> return
        is ServerCheck.Reachable -> Icons.Filled.CheckCircle to CarbureColors.Green
        ServerCheck.UpdateRequired, ServerCheck.ServerTooOld -> Icons.Filled.Warning to CarbureColors.Orange
        else -> Icons.Filled.Error to CarbureColors.Red
    }
    StatusLine(check.message(), icon, tint, modifier)
}

@Composable
private fun ServerCheck.message(): String = when (this) {
    ServerCheck.Idle, ServerCheck.Checking -> ""
    is ServerCheck.Reachable -> stringResource(R.string.server_reachable_version, version)
    ServerCheck.UpdateRequired -> stringResource(R.string.error_update_required)
    ServerCheck.ServerTooOld -> stringResource(R.string.server_too_old, MINIMUM_SERVER_VERSION)
    ServerCheck.NotCarbure -> stringResource(R.string.server_not_carbure)
    ServerCheck.InvalidCertificate -> stringResource(R.string.server_certificate_invalid)
    ServerCheck.ServerError -> stringResource(R.string.error_server)
    ServerCheck.Unreachable -> stringResource(R.string.server_unreachable)
}

/** Warns that the connection to [url] is in clear text, when it is. */
@Composable
internal fun InsecureServerWarning(url: String, modifier: Modifier = Modifier) {
    if (ServerConfiguration.isInsecure(url)) {
        StatusLine(stringResource(R.string.server_insecure), Icons.Filled.Warning, CarbureColors.Orange, modifier)
    }
}

/** A line read by TalkBack as soon as it shows. */
@Composable
private fun StatusLine(text: String, icon: ImageVector, tint: Color, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
        Text(text, style = MaterialTheme.typography.labelMedium)
    }
}

/** Tells those without a server that the app needs one, and how to install it, as on iOS. */
@Composable
internal fun InstallationHelp(modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val language = LocalConfiguration.current.locales[0].language
    val description = stringResource(R.string.server_install_description)
    val open = { uriHandler.openUri(CarbureWebsite.url(CarbureWebsite.Page.Installation, language)) }
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            stringResource(R.string.server_required),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
        )
        TextButton(
            onClick = open,
            modifier = Modifier.semantics {
                onClick(label = description) {
                    open()
                    true
                }
            },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    Icons.Outlined.OpenInNew,
                    contentDescription = null,
                    tint = CarbureColors.Pink,
                    modifier = Modifier.size(16.dp),
                )
                // Small pink text lacks contrast: only the icon is pink
                Text(
                    stringResource(R.string.server_install),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = TextDecoration.Underline,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
