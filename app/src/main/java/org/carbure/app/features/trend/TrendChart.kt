package org.carbure.app.features.trend

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import org.carbure.app.features.trend.model.MonthlyTrend
import org.carbure.app.shared.AmountFormatter
import org.carbure.app.shared.axisLabel
import org.carbure.app.shared.theme.CarbureText
import org.carbure.app.shared.theme.secondaryText
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private object ChartLayout {
    val zeroLineWidth = 1.dp
    val areaLineWidth = 1.5.dp
    val balanceLineWidth = 2.dp
    val selectionLineWidth = 1.dp
    val gridLineWidth = 0.5.dp
    val selectionDash = 3.dp
    val axisLabelWidth = 44.dp
    val axisLabelHeight = 18.dp
    val tickLabelGap = 4.dp
    val monthLabelGap = 2.dp
    const val AREA_OPACITY_TOP = 0.34f
    const val AREA_OPACITY_BOTTOM = 0.04f
    const val BALANCE_AREA_OPACITY_TOP = 0.55f
    const val BALANCE_AREA_OPACITY_BOTTOM = 0.18f
    const val BALANCE_LINE_OPACITY = 0.45f
    const val GRID_OPACITY = 0.25f
    const val AXIS_MONTH_STRIDE = 3
    const val TARGET_TICKS = 4
}

/**
 * Income above the axis in green, spending mirrored below in red, and the balance running
 * between them, filled blue when the month was kept and orange when it was overspent.
 * Dragging across the chart reports the month under the finger.
 */
@Composable
fun TrendChart(
    stats: TrendStats,
    visibleSeries: Set<TrendSeries>,
    focusedTrend: MonthlyTrend?,
    onScrub: (Double?) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    val trends = stats.populated
    val range = stats.valueRange(visibleSeries)
    val ticks = niceTicks(range.start, range.endInclusive, ChartLayout.TARGET_TICKS)
    val labels = AxisLabels(rememberTextMeasurer(), CarbureText.caption2.copy(color = secondaryText))
    val lineColor = MaterialTheme.colorScheme.onSurface
    val firstX = trends.firstOrNull()?.month?.axisPosition() ?: 0.0
    val lastX = trends.lastOrNull()?.month?.axisPosition() ?: 1.0
    val xSpan = max(lastX - firstX, 1.0)

    Canvas(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .scrubbing(trends, firstX, xSpan, onScrub),
    ) {
        val scale = ChartScale(
            firstX = firstX,
            xSpan = xSpan,
            plotWidth = size.width - ChartLayout.axisLabelWidth.toPx(),
            plotHeight = size.height - ChartLayout.axisLabelHeight.toPx(),
            minY = min(range.start, ticks.firstOrNull() ?: range.start),
            maxY = max(range.endInclusive, ticks.lastOrNull() ?: range.endInclusive),
        )
        drawGrid(scale, ticks, trends, labels)
        listOf(TrendSeries.Credit, TrendSeries.Debit).filter { it in visibleSeries }.forEach { series ->
            val points = trends.map { Offset(scale.x(it.month.axisPosition()), scale.y(series.plottedValue(it))) }
            drawMirroredArea(points, scale.zeroY, series)
        }
        if (TrendSeries.Balance in visibleSeries) drawBalance(stats.balancePoints, scale, lineColor)
        focusedTrend?.let { drawSelection(scale.x(it.month.axisPosition()), scale.plotHeight, labels.style.color) }
    }
}

/** From the values of the chart to the pixels of its plot, which leaves room for the axis labels. */
private class ChartScale(
    private val firstX: Double,
    private val xSpan: Double,
    val plotWidth: Float,
    val plotHeight: Float,
    private val minY: Double,
    private val maxY: Double,
) {
    fun x(value: Double): Float = ((value - firstX) / xSpan * plotWidth).toFloat()

    fun y(value: Double): Float = ((maxY - value) / (maxY - minY) * plotHeight).toFloat()

    val zeroY: Float get() = y(0.0)
}

/** How the labels of the axes are measured and drawn. */
private class AxisLabels(val measurer: TextMeasurer, val style: TextStyle)

/** Reports to [onScrub] the position on the x axis under the finger while it moves, then null when it lifts. */
private fun Modifier.scrubbing(key: Any, firstX: Double, xSpan: Double, onScrub: (Double?) -> Unit): Modifier =
    pointerInput(key) {
        val labelWidth = ChartLayout.axisLabelWidth.toPx()
        fun xToValue(px: Float) = firstX + (px / (size.width - labelWidth)).coerceIn(0f, 1f) * xSpan
        awaitEachGesture {
            val down = awaitFirstDown()
            onScrub(xToValue(down.position.x))
            down.consume()
            do {
                val event = awaitPointerEvent()
                event.changes.firstOrNull { it.pressed }?.let { change ->
                    onScrub(xToValue(change.position.x))
                    change.consume()
                }
            } while (event.changes.any { it.pressed })
            onScrub(null)
        }
    }

/** Amount ticks on the right, a month every [ChartLayout.AXIS_MONTH_STRIDE] at the bottom, and the zero line. */
private fun DrawScope.drawGrid(scale: ChartScale, ticks: List<Double>, trends: List<MonthlyTrend>, labels: AxisLabels) {
    val labelColor = labels.style.color
    val gridColor = labelColor.copy(alpha = ChartLayout.GRID_OPACITY)
    val gridWidth = ChartLayout.gridLineWidth.toPx()
    ticks.forEach { tick ->
        val y = scale.y(tick)
        drawLine(gridColor, Offset(0f, y), Offset(scale.plotWidth, y), gridWidth)
        drawLabel(
            labels,
            AmountFormatter.compactCurrency(tick),
            Offset(scale.plotWidth + ChartLayout.tickLabelGap.toPx(), y),
            centerVertically = true,
        )
    }
    val monthLabelGap = ChartLayout.monthLabelGap.toPx()
    trends.forEachIndexed { index, trend ->
        if (index % ChartLayout.AXIS_MONTH_STRIDE != 0) return@forEachIndexed
        val x = scale.x(trend.month.axisPosition())
        drawLine(gridColor, Offset(x, 0f), Offset(x, scale.plotHeight), gridWidth)
        drawLabel(labels, trend.month.axisLabel(), Offset(x + monthLabelGap, scale.plotHeight + monthLabelGap))
    }
    drawLine(
        labelColor,
        Offset(0f, scale.zeroY),
        Offset(scale.plotWidth, scale.zeroY),
        ChartLayout.zeroLineWidth.toPx(),
    )
}

/** The balance: its gains filled above zero, its losses below, and its curve in [lineColor]. */
private fun DrawScope.drawBalance(points: List<BalancePoint>, scale: ChartScale, lineColor: Color) {
    if (points.isEmpty()) return
    val zeroY = scale.zeroY
    val gain = points.map { Offset(scale.x(it.x), scale.y(max(it.value, 0.0))) }
    val loss = points.map { Offset(scale.x(it.x), scale.y(min(it.value, 0.0))) }
    drawPath(
        areaPath(gain, zeroY),
        Brush.verticalGradient(
            listOf(
                TrendSeries.GainColor.copy(alpha = ChartLayout.BALANCE_AREA_OPACITY_BOTTOM),
                TrendSeries.GainColor.copy(alpha = ChartLayout.BALANCE_AREA_OPACITY_TOP),
            ),
            startY = gain.minOf { it.y },
            endY = zeroY,
        ),
    )
    drawPath(
        areaPath(loss, zeroY),
        Brush.verticalGradient(
            listOf(
                TrendSeries.LossColor.copy(alpha = ChartLayout.BALANCE_AREA_OPACITY_TOP),
                TrendSeries.LossColor.copy(alpha = ChartLayout.BALANCE_AREA_OPACITY_BOTTOM),
            ),
            startY = zeroY,
            endY = max(loss.maxOf { it.y }, zeroY + 1f),
        ),
    )
    drawPath(
        linePath(points.map { Offset(scale.x(it.x), scale.y(it.value)) }),
        lineColor.copy(alpha = ChartLayout.BALANCE_LINE_OPACITY),
        style = Stroke(ChartLayout.balanceLineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}

/** The dashed vertical line of the month under the finger. */
private fun DrawScope.drawSelection(x: Float, plotHeight: Float, color: Color) {
    val dash = ChartLayout.selectionDash.toPx()
    drawLine(
        color,
        Offset(x, 0f),
        Offset(x, plotHeight),
        ChartLayout.selectionLineWidth.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
    )
}

private fun DrawScope.drawMirroredArea(points: List<Offset>, zeroY: Float, series: TrendSeries) {
    if (points.isEmpty()) return
    val farEdge = if (series == TrendSeries.Credit) points.minOf { it.y } else points.maxOf { it.y }
    val strong = series.color.copy(alpha = ChartLayout.AREA_OPACITY_TOP)
    val faint = series.color.copy(alpha = ChartLayout.AREA_OPACITY_BOTTOM)
    val brush = if (series == TrendSeries.Credit) {
        Brush.verticalGradient(listOf(strong, faint), startY = farEdge, endY = zeroY)
    } else {
        Brush.verticalGradient(listOf(faint, strong), startY = zeroY, endY = max(farEdge, zeroY + 1f))
    }
    drawPath(areaPath(points, zeroY), brush)
    drawPath(
        linePath(points),
        series.color,
        style = Stroke(ChartLayout.areaLineWidth.toPx(), join = StrokeJoin.Round),
    )
}

private fun linePath(points: List<Offset>) = Path().apply {
    points.forEachIndexed { index, point -> if (index == 0) moveTo(point.x, point.y) else lineTo(point.x, point.y) }
}

private fun areaPath(points: List<Offset>, baseline: Float) = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points.first().x, baseline)
    points.forEach { lineTo(it.x, it.y) }
    lineTo(points.last().x, baseline)
    close()
}

private fun DrawScope.drawLabel(labels: AxisLabels, text: String, topLeft: Offset, centerVertically: Boolean = false) {
    val layout = labels.measurer.measure(text, labels.style)
    val y = if (centerVertically) topLeft.y - layout.size.height / 2f else topLeft.y
    if (y < 0 || y + layout.size.height > size.height) return
    drawText(layout, topLeft = Offset(topLeft.x, y))
}
