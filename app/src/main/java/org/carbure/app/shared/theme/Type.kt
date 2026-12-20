package org.carbure.app.shared.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Material typography; the texts of the app use the styles of [CarbureText]. */
val CarbureTypography = Typography()

/**
 * App-specific text tokens, mirroring the iOS `Typography` struct. Screens use these
 * instead of building styles inline. Sizes are in `sp`, so they follow the system font scale.
 */
object CarbureText {
    private val geometric = FontFamily.SansSerif

    val monthName = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold)

    val splashTitle = TextStyle(fontFamily = geometric, fontSize = 35.sp, fontWeight = FontWeight.Bold)
    val splashVersion = TextStyle(fontFamily = geometric, fontSize = 18.sp, fontWeight = FontWeight.Medium)
    val splashFooter = TextStyle(fontFamily = geometric, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    val splashBuild = TextStyle(
        fontFamily = geometric,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        fontStyle = FontStyle.Italic,
    )

    val categoryName = TextStyle(fontFamily = geometric, fontSize = 16.sp)
    val progressBold = TextStyle(fontFamily = geometric, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    val amountBold = TextStyle(fontFamily = geometric, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    val amountRegular = TextStyle(fontFamily = geometric, fontSize = 12.sp)
    val categoryLabel = TextStyle(fontFamily = geometric, fontSize = 13.sp, fontWeight = FontWeight.Bold)

    val rowLabel = TextStyle(fontSize = 12.sp)
    val rowDate = TextStyle(fontSize = 11.sp, fontStyle = FontStyle.Italic)
    val rowAmount = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold)

    val detail = TextStyle(fontSize = 12.sp)
    val detailAmount = TextStyle(fontSize = 34.sp, fontWeight = FontWeight.Bold)
    val actionButton = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    val emptyMessage = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Medium)

    val budgetRowName = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    val budgetRowAmount = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold)
    val caption2 = TextStyle(fontSize = 11.sp)

    val insightName = TextStyle(fontSize = 12.sp)
    val insightAmount = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val headline = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    val label = TextStyle(fontSize = 15.sp)

    val monospaced = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)
    val monospacedCaption = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 11.sp)
}
