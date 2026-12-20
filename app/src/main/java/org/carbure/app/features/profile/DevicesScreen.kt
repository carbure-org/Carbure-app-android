package org.carbure.app.features.profile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhoneIphone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.features.profile.model.MobileDevice
import org.carbure.app.features.profile.model.WebBrowser
import org.carbure.app.shared.components.FailureState
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.components.LoadingState
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.formatApiDate
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** What is about to be removed, once confirmed. */
private sealed interface Removal {
    data class Device(val device: MobileDevice, val name: String) : Removal
    data class Browser(val browser: WebBrowser) : Removal
}

/** My devices: the mobile apps and the web browsers of the account, which can be removed. */
@Composable
fun DevicesScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: DevicesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var removal by remember { mutableStateOf<Removal?>(null) }
    ScreenScaffold(title = stringResource(R.string.profile_devices), onBack = onBack, modifier = modifier) { padding ->
        when {
            state.isLoading -> Box(Modifier.padding(padding)) { LoadingState(stringResource(R.string.loading_data)) }

            state.loadError != null -> Box(Modifier.padding(padding)) {
                FailureState(
                    Icons.Filled.Devices,
                    state.loadError?.asString().orEmpty(),
                    stringResource(R.string.retry),
                    viewModel::load,
                )
            }

            else -> ProfileColumn(padding) {
                ResultText(state.message, failed = state.failed)
                MobileDevices(state) { removal = it }
                state.browsers?.let { browsers -> Browsers(browsers) { removal = Removal.Browser(it) } }
            }
        }
    }
    removal?.let { item ->
        val (title, message) = when (item) {
            is Removal.Device -> R.string.device_delete to stringResource(R.string.device_delete_confirm, item.name)

            is Removal.Browser -> R.string.browser_delete to stringResource(
                R.string.browser_delete_confirm,
                item.browser.label.orEmpty(),
            )
        }
        ConfirmDialog(
            title = stringResource(title),
            message = message,
            confirm = stringResource(R.string.delete),
            onConfirm = {
                when (item) {
                    is Removal.Device -> viewModel.deleteDevice(item.device)
                    is Removal.Browser -> viewModel.deleteBrowser(item.browser)
                }
            },
            onDismiss = { removal = null },
        )
    }
}

@Composable
private fun MobileDevices(state: DevicesUiState, onRemove: (Removal) -> Unit) {
    GroupedSection(header = stringResource(R.string.devices_mobile)) {
        if (state.devices.isEmpty()) {
            GroupedRow { Text(stringResource(R.string.devices_none), color = secondaryText) }
        }
        state.devices.forEachIndexed { index, device ->
            if (index > 0) GroupedDivider()
            val name = device.name?.takeIf { it.isNotBlank() } ?: stringResource(R.string.device_unnamed)
            val details = listOfNotNull(
                device.osVersion,
                device.appVersion?.let { stringResource(R.string.device_app_version, it) },
                device.lastLogin?.let { stringResource(R.string.device_last_used, apiDate(it)) },
                stringResource(R.string.device_no_push).takeIf { device.token == null },
            )
            val current = state.isCurrent(device)
            ListedRow(device.icon(), name, details, current, stringResource(R.string.device_delete)) {
                onRemove(
                    Removal.Device(device, name),
                )
            }
        }
    }
}

@Composable
private fun Browsers(browsers: List<WebBrowser>, onRemove: (WebBrowser) -> Unit) {
    GroupedSection(header = stringResource(R.string.browsers_title), footer = stringResource(R.string.browsers_help)) {
        if (browsers.isEmpty()) {
            GroupedRow { Text(stringResource(R.string.browsers_none), color = secondaryText) }
        }
        browsers.forEachIndexed { index, browser ->
            if (index > 0) GroupedDivider()
            val details = listOfNotNull(
                browser.lastLogin?.let {
                    stringResource(R.string.device_last_used, apiDate(it))
                },
                browser.createdAt?.let {
                    stringResource(
                        R.string.browser_first_login,
                        apiDate(it),
                    )
                },
            )
            ListedRow(
                Icons.Filled.Language,
                browser.label.orEmpty(),
                details,
                current = false,
                stringResource(R.string.browser_delete),
            ) {
                onRemove(browser)
            }
        }
    }
}

/** A device or a browser, with its removal unless it is this device. */
@Composable
private fun ListedRow(
    icon: ImageVector,
    name: String,
    details: List<String>,
    current: Boolean,
    removeLabel: String,
    onRemove: () -> Unit,
) {
    GroupedRow {
        Icon(icon, contentDescription = null, tint = CarbureColors.Orange)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(name)
            if (current) {
                Text(
                    stringResource(R.string.device_current),
                    style = CarbureText.detail,
                    color = CarbureColors.Pink,
                )
            }
            details.forEach { Text(it, style = CarbureText.detail, color = secondaryText) }
        }
        if (!current) {
            IconButton(onClick = onRemove) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "$removeLabel $name",
                    tint = CarbureColors.Red,
                )
            }
        }
    }
}

private fun MobileDevice.icon(): ImageVector = if (platform ==
    "ios"
) {
    Icons.Filled.PhoneIphone
} else {
    Icons.Filled.PhoneAndroid
}

/** `YYYY-MM-DD` of a date and time of the API. */
private const val DATE_LENGTH = 10

/** The day of a date and time of the API, in the language of the device. */
private fun apiDate(value: String): String = formatApiDate(value.take(DATE_LENGTH))
