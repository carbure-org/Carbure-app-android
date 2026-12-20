package org.carbure.app.features.menu

import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.carbure.app.BuildConfig
import org.carbure.app.R
import org.carbure.app.shared.components.GroupedDivider
import org.carbure.app.shared.components.GroupedRow
import org.carbure.app.shared.components.GroupedSection
import org.carbure.app.shared.components.IconTile
import org.carbure.app.shared.components.ScreenScaffold
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText

/** Entries of the menu; [writes] ones are hidden from a read-only member. */
enum class MenuDestination(
    @StringRes val title: Int,
    val icon: ImageVector,
    val color: Color,
    val writes: Boolean = false,
) {
    Trend(R.string.trend, Icons.AutoMirrored.Filled.ShowChart, CarbureColors.Orange),
    BankSync(R.string.sync, Icons.Filled.Sync, CarbureColors.Green, writes = true),
    Settings(R.string.settings, Icons.Filled.Settings, CarbureColors.Blue),
    About(R.string.about, Icons.Filled.Info, CarbureColors.Purple),
    Logout(R.string.logout, Icons.AutoMirrored.Filled.Logout, CarbureColors.Red),
    ;

    companion object {
        /** The entries shown to the user, without the ones that write for a read-only member. */
        fun visible(readOnly: Boolean): List<MenuDestination> = entries.filter { !readOnly || !it.writes }
    }
}

private val versionLabel = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})"

/** Menu of the secondary screens; the actions that write are hidden when [readOnly]. */
@Composable
fun MenuScreen(onClose: () -> Unit, onNavigate: (MenuDestination) -> Unit, readOnly: Boolean = false) {
    val context = LocalContext.current
    ScreenScaffold(
        title = stringResource(R.string.menu),
        onBack = onClose,
        navigationIcon = Icons.Filled.Close,
        navigationLabel = stringResource(R.string.close),
    ) { padding ->
        ScrollingColumn(Modifier.padding(padding)) {
            GroupedSection {
                GroupedRow(Modifier.padding(vertical = 8.dp)) {
                    AppIcon(60.dp, 14.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(stringResource(R.string.app_name), fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text(stringResource(R.string.slogan), style = CarbureText.label, color = secondaryText)
                        Text(versionLabel, style = CarbureText.caption2, color = secondaryText.copy(alpha = 0.7f))
                        if (readOnly) {
                            Text(
                                stringResource(R.string.read_only_account),
                                style = CarbureText.caption2,
                                color = secondaryText,
                            )
                        }
                    }
                }
            }
            GroupedSection {
                MenuDestination.visible(readOnly).forEachIndexed { index, destination ->
                    if (index > 0) GroupedDivider()
                    GroupedRow(onClick = { onNavigate(destination) }) {
                        IconTile(destination.icon, destination.color, size = 36.dp)
                        Text(stringResource(destination.title), modifier = Modifier.weight(1f))
                        Icon(
                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = secondaryText,
                        )
                    }
                }
            }
            // On its own, as on iOS: it opens the share sheet, not a screen (no chevron)
            GroupedSection {
                GroupedRow(onClick = { shareApp(context) }, onClickLabel = stringResource(R.string.share_app_action)) {
                    IconTile(Icons.Filled.Share, CarbureColors.Pink, size = 36.dp)
                    Text(stringResource(R.string.share_app), modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Opens the share sheet of the system with the [AppInvitation], in the language of the app. */
private fun shareApp(context: Context) {
    val language = context.resources.configuration.locales[0].language
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, context.getString(R.string.share_subject))
        putExtra(Intent.EXTRA_TITLE, context.getString(R.string.share_subject))
        putExtra(Intent.EXTRA_TEXT, AppInvitation.text(context.getString(R.string.share_message), language))
    }
    context.startActivity(Intent.createChooser(send, context.getString(R.string.share_app)))
}

/** About the app: its version and where to find out more. */
@Composable
fun AboutScreen(onBack: () -> Unit) {
    ScreenScaffold(title = stringResource(R.string.about), onBack = onBack) { padding ->
        ScrollingColumn(Modifier.padding(padding)) {
            GroupedSection {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    AppIcon(100.dp, 22.dp)
                    Text(stringResource(R.string.app_name), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                    Text(versionLabel, style = CarbureText.label, color = secondaryText)
                    Text(stringResource(R.string.slogan), color = secondaryText, textAlign = TextAlign.Center)
                }
            }
            GroupedSection {
                Column(
                    Modifier.fillMaxWidth().padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(stringResource(R.string.credits), style = CarbureText.label)
                    Text(
                        stringResource(R.string.copyright),
                        style = CarbureText.caption2,
                        color = secondaryText.copy(alpha = 0.7f),
                    )
                }
            }
        }
    }
}

/** Asks the user to confirm the logout. */
@Composable
fun LogoutScreen(onLogout: () -> Unit, onCancel: () -> Unit) {
    ScreenScaffold(title = stringResource(R.string.logout), onBack = onCancel) { padding ->
        ScrollingColumn(Modifier.padding(padding)) {
            GroupedSection {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 20.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Spacer(Modifier.size(4.dp))
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = CarbureColors.Red,
                        modifier = Modifier.size(60.dp),
                    )
                    Text(
                        stringResource(R.string.logout_message),
                        style = CarbureText.headline,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        stringResource(R.string.logout_description),
                        style = CarbureText.label,
                        color = secondaryText,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            GroupedSection {
                GroupedRow(onClick = onLogout) {
                    Text(
                        stringResource(R.string.log_out),
                        color = CarbureColors.Red,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            GroupedSection {
                GroupedRow(onClick = onCancel) {
                    Text(
                        stringResource(R.string.cancel),
                        color = MaterialTheme.colorScheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrollingColumn(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .verticalScroll(rememberScrollState())
            .readableWidth()
            .padding(16.dp)
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) { content() }
}

@Composable
private fun AppIcon(size: Dp, radius: Dp) {
    val shape = RoundedCornerShape(radius)
    Image(
        painter = painterResource(R.drawable.app_logo),
        contentDescription = null,
        modifier = Modifier.size(size).shadow(4.dp, shape).clip(shape),
    )
}
