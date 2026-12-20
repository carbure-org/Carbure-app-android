package org.carbure.app.shared.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.carbure.app.R
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** Centered icon and message shown when a list has nothing to display. */
@Composable
fun EmptyState(
    icon: ImageVector,
    message: String,
    modifier: Modifier = Modifier,
    iconSize: Dp = 50.dp,
    topPadding: Dp = 40.dp,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(top = topPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = secondaryText, modifier = Modifier.size(iconSize))
        Text(message, style = CarbureText.headline, color = secondaryText, textAlign = TextAlign.Center)
    }
}

/** Progress indicator with [message] while a screen loads. */
@Composable
fun LoadingState(message: String, modifier: Modifier = Modifier, topPadding: Dp = 100.dp) {
    Column(
        modifier = modifier.fillMaxWidth().padding(top = topPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        CircularProgressIndicator()
        Text(message, style = CarbureText.label, color = secondaryText)
    }
}

/** Message of a failed load, with a button to try again. */
@Composable
fun FailureState(
    icon: ImageVector,
    message: String,
    retryLabel: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(top = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Icon(icon, contentDescription = null, tint = secondaryText, modifier = Modifier.size(50.dp))
        Text(message, style = CarbureText.headline, color = secondaryText, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text(retryLabel) }
    }
}

/**
 * Shown in place of the write actions to a read-only member (role viewer), who can read
 * the household data but not change it.
 */
@Composable
fun ReadOnlyNotice(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(vertical = 12.dp).semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Lock, contentDescription = null, tint = secondaryText, modifier = Modifier.size(16.dp))
        Text(
            stringResource(R.string.read_only_notice),
            style = CarbureText.label,
            color = secondaryText,
            textAlign = TextAlign.Center,
        )
    }
}
