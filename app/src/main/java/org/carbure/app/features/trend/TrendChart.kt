package org.carbure.app.features.trend

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

private object ChartLayout {
    val zeroLineWidth = 1.dp
    val areaLineWidth = 1.5.dp
    val balanceLineWidth = 2.dp
    val selectionLineWidth = 1.dp
    val gridLineWidth = 0.5.dp
    val selectionDash = 3.dp
    val axisLabelWidth = 44.dp
    val axisLabelHeight = 18.dp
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
    val balancePoints = stats.balancePoints
    val range = stats.valueRange(visibleSeries)
    val ticks = niceTicks(range.start, range.endInclusive, ChartLayout.TARGET_TICKS)
    val textMeasurer = rememberTextMeasurer()
    val labelColor = secondaryText
    val primary = MaterialTheme.colorScheme.onSurface
    val labelStyle = CarbureText.caption2.copy(color = labelColor)

    val firstX = trends.firstOrNull()?.month?.axisPosition() ?: 0.0
    val lastX = trends.lastOrNull()?.month?.axisPosition() ?: 1.0
    val xSpan = max(lastX - firstX, 1.0)

    fun plotWidth(totalWidth: Float, labelWidth: Float) = totalWidth - labelWidth
    fun xToValue(px: Float, width: Float, labelWidth: Float) =
        firstX + (px / plotWidth(width, labelWidth)).coerceIn(0f, 1f) * xSpan

    Canvas(
        modifier = modifier
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(trends) {
                val labelWidth = ChartLayout.axisLabelWidth.toPx()
                awaitEachGesture {
                    val down = awaitFirstDown()
                    onScrub(xToValue(down.position.x, size.width.toFloat(), labelWidth))
                    down.consume()
                    do {
                        val event = awaitPointerEvent()
                        event.changes.firstOrNull { it.pressed }?.let { change ->
                            onScrub(xToValue(change.position.x, size.width.toFloat(), labelWidth))
                            change.consume()
                        }
                    } while (event.changes.any { it.pressed })
                    onScrub(null)
                }
            },
    ) {
        val labelWidth = ChartLayout.axisLabelWidth.toPx()
        val plotW = plotWidth(size.width, labelWidth)
        val plotH = size.height - ChartLayout.axisLabelHeight.toPx()
        val minY = min(range.start, ticks.firstOrNull() ?: range.start)
        val maxY = max(range.endInclusive, ticks.lastOrNull() ?: range.endInclusive)

        fun px(x: Double) = ((x - firstX) / xSpan * plotW).toFloat()
        fun py(y: Double) = ((maxY - y) / (maxY - minY) * plotH).toFloat()
        val zeroY = py(0.0)

        ticks.forEach { tick ->
            val y = py(tick)
            drawLine(labelColor.copy(alpha = ChartLayout.GRID_OPACITY), Offset(0f, y), Offset(plotW, y), ChartLayout.gridLineWidth.toPx())
            drawLabel(textMeasurer, AmountFormatter.compactCurrency(tick), Offset(plotW + 4.dp.toPx(), y), labelStyle, centerVertically = true)
        }
        trends.forEachIndexed { index, trend ->
            if (index % ChartLayout.AXIS_MONTH_STRIDE != 0) return@forEachIndexed
            val x = px(trend.month.axisPosition())
            drawLine(labelColor.copy(alpha = ChartLayout.GRID_OPACITY), Offset(x, 0f), Offset(x, plotH), ChartLayout.gridLineWidth.toPx())
            drawLabel(textMeasurer, trend.month.axisLabel(), Offset(x + 2.dp.toPx(), plotH + 2.dp.toPx()), labelStyle)
        }

        drawLine(labelColor, Offset(0f, zeroY), Offset(plotW, zeroY), ChartLayout.zeroLineWidth.toPx())

        listOf(TrendSeries.Credit, TrendSeries.Debit).filter { it in visibleSeries }.forEach { series ->
            val points = trends.map { Offset(px(it.month.axisPosition()), py(series.plottedValue(it))) }
            drawMirroredArea(points, zeroY, series)
        }

        if (TrendSeries.Balance in visibleSeries && balancePoints.isNotEmpty()) {
            val gain = balancePoints.map { Offset(px(it.x), py(max(it.value, 0.0))) }
            val loss = balancePoints.map { Offset(px(it.x), py(min(it.value, 0.0))) }
            val highest = gain.minOf { it.y }
            val lowest = loss.maxOf { it.y }
            drawPath(
                areaPath(gain, zeroY),
                Brush.verticalGradient(
                    listOf(
                        TrendSeries.GainColor.copy(alpha = ChartLayout.BALANCE_AREA_OPACITY_BOTTOM),
                        TrendSeries.GainColor.copy(alpha = ChartLayout.BALANCE_AREA_OPACITY_TOP),
                    ),
                    startY = highest,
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
                    endY = max(lowest, zeroY + 1f),
                ),
            )
            val curve = balancePoints.map { Offset(px(it.x), py(it.value)) }
            drawPath(
                linePath(curve),
                primary.copy(alpha = ChartLayout.BALANCE_LINE_OPACITY),
                style = Stroke(ChartLayout.balanceLineWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        focusedTrend?.let { trend ->
            val x = px(trend.month.axisPosition())
            val dash = ChartLayout.selectionDash.toPx()
            drawLine(
                labelColor,
                Offset(x, 0f),
                Offset(x, plotH),
                ChartLayout.selectionLineWidth.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash)),
            )
        }
    }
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

private fun DrawScope.drawLabel(
    measurer: TextMeasurer,
    text: String,
    topLeft: Offset,
    style: TextStyle,
    centerVertically: Boolean = false,
) {
    val layout = measurer.measure(text, style)
    val y = if (centerVertically) topLeft.y - layout.size.height / 2f else topLeft.y
    if (y < 0 || y + layout.size.height > size.height) return
    drawText(layout, topLeft = Offset(topLeft.x, y))
}

/** Round axis values covering [low, high], about [target] of them, always including zero. */
internal fun niceTicks(low: Double, high: Double, target: Int): List<Double> {
    val span = high - low
    if (span <= 0 || target <= 0) return listOf(0.0)
    val rough = span / target
    val magnitude = 10.0.pow(floor(log10(rough)))
    val step = listOf(1.0, 2.0, 5.0, 10.0).map { it * magnitude }.first { it >= rough }
    val first = ceil(low / step) * step
    val ticks = generateSequence(first) { it + step }.takeWhile { it <= high + step * 1e-9 }.toList()
    return ticks.map { if (abs(it) < step * 1e-9) 0.0 else it }
}
