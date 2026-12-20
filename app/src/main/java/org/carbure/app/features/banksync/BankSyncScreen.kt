package org.carbure.app.features.banksync

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.carbure.app.R
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

private object SyncLayout {
    val logPadding = 12.dp
    val logRadius = 12.dp
    val buttonHeight = 50.dp
    val buttonRadius = 14.dp
    val buttonIconSize = 18.dp
    val lineIconSize = 14.dp
}

/** Bank synchronisation: starts it and shows its logs as the server streams them. */
@Composable
fun BankSyncScreen(onBack: () -> Unit, modifier: Modifier = Modifier, viewModel: BankSyncViewModel = hiltViewModel()) {
    val lines by viewModel.logLines.collectAsStateWithLifecycle()
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isSyncing = state == SyncState.Syncing

    ScreenScaffold(title = stringResource(R.string.bank_sync), onBack = onBack, modifier = modifier) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .readableWidth()
                .padding(16.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Console(lines, state, Modifier.weight(1f))
            Button(
                onClick = viewModel::startSync,
                enabled = !isSyncing,
                modifier = Modifier.fillMaxWidth().height(SyncLayout.buttonHeight),
                shape = RoundedCornerShape(SyncLayout.buttonRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = CarbureColors.Blue,
                    disabledContainerColor = CarbureColors.Gray,
                    disabledContentColor = Color.White,
                ),
            ) {
                if (isSyncing) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(SyncLayout.buttonIconSize),
                    )
                } else {
                    Icon(
                        Icons.Filled.Sync,
                        contentDescription = null,
                        modifier = Modifier.size(SyncLayout.buttonIconSize),
                    )
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    stringResource(if (isSyncing) R.string.syncing else R.string.start_sync),
                    style = CarbureText.actionButton,
                )
            }
        }
    }
}

@Composable
private fun Console(lines: List<LogLine>, state: SyncState, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(SyncLayout.logRadius)
    val listState = rememberLazyListState()
    LaunchedEffect(lines.size) {
        if (lines.isNotEmpty()) listState.animateScrollToItem(lines.lastIndex)
    }

    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), shape)
            .background(MaterialTheme.colorScheme.surface),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = SyncLayout.logPadding, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Terminal, contentDescription = null, tint = CarbureColors.Green)
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.console), style = CarbureText.headline)
            Spacer(Modifier.weight(1f))
            StatusBadge(state)
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(SyncLayout.logPadding),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            if (lines.isEmpty()) {
                item {
                    Text(
                        stringResource(R.string.sync_waiting),
                        style = CarbureText.monospaced,
                        color = secondaryText,
                    )
                }
            } else {
                itemsIndexed(lines) { _, line -> LogLineRow(line) }
            }
        }
    }
}

@Composable
private fun LogLineRow(line: LogLine) {
    val color = line.type.color()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
        Text(
            line.timestamp,
            style = CarbureText.monospacedCaption,
            color = secondaryText,
            modifier = Modifier.padding(top = 2.dp),
        )
        Icon(
            line.type.icon(),
            contentDescription = null,
            tint = color,
            modifier = Modifier.size(SyncLayout.lineIconSize).padding(top = 2.dp),
        )
        Text(line.message.asString(), style = CarbureText.monospaced, color = color)
    }
}

@Composable
private fun LogLine.Type.color(): Color = when (this) {
    LogLine.Type.Info -> MaterialTheme.colorScheme.onSurface
    LogLine.Type.Success -> CarbureColors.Green
    LogLine.Type.Warning -> CarbureColors.Orange
    LogLine.Type.Error -> CarbureColors.Red
}

private fun LogLine.Type.icon() = when (this) {
    LogLine.Type.Info -> Icons.Filled.Info
    LogLine.Type.Success -> Icons.Filled.CheckCircle
    LogLine.Type.Warning -> Icons.Filled.Warning
    LogLine.Type.Error -> Icons.Filled.Cancel
}

@Composable
private fun StatusBadge(state: SyncState) {
    val (text, color) = when (state) {
        SyncState.Idle -> stringResource(R.string.sync_ready) to secondaryText
        SyncState.Syncing -> stringResource(R.string.syncing) to CarbureColors.Blue
        SyncState.Completed -> stringResource(R.string.sync_completed) to CarbureColors.Green
        SyncState.Failed -> stringResource(R.string.sync_failed) to CarbureColors.Red
    }
    Row(
        modifier = Modifier
            .background(color.copy(alpha = 0.15f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (state == SyncState.Syncing) {
            CircularProgressIndicator(strokeWidth = 1.5.dp, color = color, modifier = Modifier.size(12.dp))
        }
        Text(text, style = CarbureText.caption2.copy(fontWeight = FontWeight.Medium), color = color)
    }
}
