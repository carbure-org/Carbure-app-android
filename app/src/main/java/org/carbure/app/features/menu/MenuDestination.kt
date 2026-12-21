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
import androidx.compose.material.icons.filled.Person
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
    Profile(R.string.profile, Icons.Filled.Person, CarbureColors.Blue),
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
