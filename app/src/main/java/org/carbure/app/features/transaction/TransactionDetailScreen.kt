package org.carbure.app.features.transaction

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import org.carbure.app.R
import org.carbure.app.features.category.model.Category
import org.carbure.app.features.transaction.model.Transaction
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.CategoryIcons
import org.carbure.app.shared.components.CategoryIconBadge
import org.carbure.app.shared.components.ReadOnlyNotice
import org.carbure.app.shared.components.glassPanel
import org.carbure.app.shared.components.readableWidth
import org.carbure.app.shared.formatApiDate
import org.carbure.app.shared.playSuccessFeedback
import org.carbure.app.shared.theme.CarbureColors
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.forTheme
import org.carbure.app.shared.theme.groupedBackground
import org.carbure.app.shared.theme.secondaryText
import kotlin.math.abs

private object DetailLayout {
    val iconSize = 36.dp
    val iconContainer = 60.dp
    val iconRadius = 16.dp
    val cardRadius = 16.dp
    val cardPadding = 16.dp
    val cardSpacing = 10.dp
    val sectionSpacing = 12.dp
    val buttonRadius = 12.dp
    val buttonHeight = 46.dp
    val horizontalPadding = 16.dp
    const val BACKGROUND_TINT = 0.15f
    const val POINTED_OPACITY = 0.6f
}

/** Detail of a transaction, with the actions to point it and to change its category, hidden when read-only. */
@Composable
fun TransactionDetailScreen(
    transactionId: Int,
    onBack: () -> Unit,
    onCategorize: (Int) -> Unit,
    contentBottomPadding: Dp,
    modifier: Modifier = Modifier,
    viewModel: TransactionViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val readOnly by viewModel.readOnly.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val transaction = state.transactions.firstOrNull { it.id == transactionId }
    val scope = rememberCoroutineScope()
    val view = LocalView.current

    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(transaction == null) {
        if (transaction == null) currentOnBack()
    }
    if (transaction == null) return

    val category = state.categories.category(transaction.category)
    val color = state.categories.color(category).forTheme()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val point: () -> Unit = {
        scope.launch {
            if (viewModel.pointTransaction(transaction)) {
                view.playSuccessFeedback()
                onBack()
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(color.copy(alpha = DetailLayout.BACKGROUND_TINT), groupedBackground)),
            )
            .readableWidth()
            .padding(horizontal = DetailLayout.horizontalPadding),
        verticalArrangement = Arrangement.spacedBy(DetailLayout.sectionSpacing),
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        TransactionDetails(transaction, category, color, Modifier.weight(1f))
        val actionsPadding = Modifier.padding(
            bottom = DetailLayout.horizontalPadding + contentBottomPadding + bottomInset,
        )
        if (readOnly) {
            ReadOnlyNotice(actionsPadding.fillMaxWidth())
        } else {
            TransactionActions(
                transaction = transaction,
                color = color,
                pointEnabled = !transaction.isPointed && !isSaving,
                onCategorize = { onCategorize(transaction.id) },
                onPoint = point,
                modifier = actionsPadding,
            )
        }
    }
}

/** The category, the amount, and the description, date and card of the transaction; scrolled. */
@Composable
private fun TransactionDetails(
    transaction: Transaction,
    category: Category,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val formattedAmount = AmountFormatter.currency(abs(transaction.amount))
    val amountLabel = stringResource(R.string.amount_format, formattedAmount)
    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(DetailLayout.sectionSpacing),
    ) {
        CategoryHeader(
            name = category.name,
            icon = CategoryIcons.forSymbol(category.displayIcon),
            color = color,
        )

        DetailCard(color) {
            Text(
                formattedAmount,
                style = CarbureText.detailAmount,
                color = if (transaction.amount >= 0) CarbureColors.Green else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .semantics { contentDescription = amountLabel }
                    .padding(vertical = 4.dp),
                textAlign = TextAlign.Center,
            )
        }

        DetailCard(color) {
            Column(verticalArrangement = Arrangement.spacedBy(DetailLayout.cardSpacing)) {
                DetailRow(
                    stringResource(R.string.description),
                    transaction.label,
                    Icons.AutoMirrored.Filled.Notes,
                    color,
                )
                HorizontalDivider(color = secondaryText.copy(alpha = 0.3f))
                DetailRow(
                    stringResource(R.string.date),
                    formatApiDate(transaction.date),
                    Icons.Filled.CalendarToday,
                    color,
                )
                if (transaction.card.isNotEmpty()) {
                    HorizontalDivider(color = secondaryText.copy(alpha = 0.3f))
                    DetailRow(stringResource(R.string.card), transaction.card, Icons.Filled.CreditCard, color)
                }
            }
        }
    }
}

/** Change the category, and point the transaction (once, then greyed). */
@Composable
private fun TransactionActions(
    transaction: Transaction,
    color: Color,
    pointEnabled: Boolean,
    onCategorize: () -> Unit,
    onPoint: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(DetailLayout.cardSpacing)) {
        ActionButton(
            label = stringResource(R.string.categorize),
            icon = Icons.Filled.Layers,
            color = color,
            enabled = true,
            onClick = onCategorize,
            modifier = Modifier.weight(1f),
        )
        ActionButton(
            label = stringResource(R.string.point),
            icon = Icons.Filled.CheckBox,
            color = if (transaction.isPointed) CarbureColors.Gray else color,
            enabled = pointEnabled,
            onClick = onPoint,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun CategoryHeader(name: String, icon: ImageVector, color: Color) {
    val label = stringResource(R.string.category_format, name)
    Column(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).semantics(mergeDescendants = true) {
            contentDescription = label
        },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CategoryIconBadge(
            icon = icon,
            color = color,
            size = DetailLayout.iconContainer,
            iconSize = DetailLayout.iconSize,
            cornerRadius = DetailLayout.iconRadius,
            modifier = Modifier.shadow(10.dp, RoundedCornerShape(DetailLayout.iconRadius), spotColor = color),
        )
        Text(name, style = CarbureText.headline, color = color)
    }
}

@Composable
private fun DetailCard(tint: Color, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(DetailLayout.cardRadius))
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(DetailLayout.cardRadius))
            .glassPanel(
                tint,
                DetailLayout.cardRadius,
                baseOpacity = 0.04f,
                trailingBaseOpacity = 0.02f,
                borderWidth = 0.5.dp,
            )
            .padding(DetailLayout.cardPadding),
    ) {
        content()
    }
}

@Composable
private fun DetailRow(title: String, value: String, icon: ImageVector, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = CarbureText.detail, color = secondaryText)
            Text(value, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun ActionButton(
    label: String,
    icon: ImageVector,
    color: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(DetailLayout.buttonRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = color.copy(alpha = 0.85f),
            contentColor = Color.White,
            disabledContainerColor = color.copy(alpha = 0.85f * DetailLayout.POINTED_OPACITY),
            disabledContentColor = Color.White.copy(alpha = DetailLayout.POINTED_OPACITY),
        ),
        modifier = modifier
            .height(DetailLayout.buttonHeight)
            .shadow(if (enabled) 8.dp else 0.dp, RoundedCornerShape(DetailLayout.buttonRadius), spotColor = color),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = CarbureText.actionButton)
    }
}
