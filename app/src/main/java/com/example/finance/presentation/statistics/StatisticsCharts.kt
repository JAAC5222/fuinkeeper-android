package com.example.finance.presentation.statistics

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.finance.util.formatCompact
import com.example.finance.util.formatMoney
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.roundToInt

class DonutSlice(val label: String, val value: Double, val color: Color)

/** Cuánto del trazado se ha dibujado, de 0 a 1; la animación se reinicia cuando cambian [keys]. */
@Composable
private fun rememberReveal(vararg keys: Any?): Float {
    val progress = remember(keys.contentHashCode()) { Animatable(0f) }
    LaunchedEffect(progress) { progress.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) }
    return progress.value
}

/**
 * Gráfica de dona. Al tocar un segmento se muestra su nombre e importe en el centro;
 * al tocar otra vez, o fuera de la dona, vuelve al total.
 */
@Composable
fun DonutChart(
    slices: List<DonutSlice>,
    selected: Int?,
    onSelect: (Int?) -> Unit,
    centerLabel: String,
    modifier: Modifier = Modifier
) {
    val total = slices.sumOf { it.value }
    val reveal = rememberReveal(slices.size, total)
    val description = slices.joinToString { "${it.label} ${formatMoney(it.value)}" }
    val strokeWidth = 30.dp
    val gap = if (slices.size > 1) 2f else 0f

    Box(
        modifier = modifier
            .size(200.dp)
            .semantics { contentDescription = description }
            .pointerInput(slices) {
                detectTapGestures { tap ->
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val dx = tap.x - center.x
                    val dy = tap.y - center.y
                    val radius = (minOf(size.width, size.height) - strokeWidth.toPx()) / 2f
                    val distance = hypot(dx, dy)
                    if (kotlin.math.abs(distance - radius) > strokeWidth.toPx()) {
                        onSelect(null)
                        return@detectTapGestures
                    }
                    // 0° arriba, en el sentido de las manecillas del reloj.
                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                    if (angle < 0f) angle += 360f
                    var start = 0f
                    val hit = slices.indexOfFirst { slice ->
                        val sweep = (slice.value / total * 360.0).toFloat()
                        (angle >= start && angle < start + sweep).also { start += sweep }
                    }
                    onSelect(if (hit == selected || hit < 0) null else hit)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.size(200.dp)) {
            val width = strokeWidth.toPx()
            val diameter = size.minDimension - width
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            var start = -90f
            slices.forEachIndexed { index, slice ->
                val sweep = (slice.value / total * 360.0).toFloat() * reveal
                val isSelected = index == selected
                val extra = if (isSelected) 8.dp.toPx() else 0f
                drawArc(
                    color = slice.color.copy(alpha = if (selected == null || isSelected) 1f else 0.35f),
                    startAngle = start + gap / 2f,
                    sweepAngle = (sweep - gap).coerceAtLeast(0.5f),
                    useCenter = false,
                    topLeft = topLeft - Offset(extra / 2f, extra / 2f),
                    size = Size(diameter + extra, diameter + extra),
                    style = Stroke(width = width)
                )
                start += sweep
            }
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.size(120.dp)
        ) {
            val slice = selected?.let { slices.getOrNull(it) }
            Text(
                slice?.label ?: centerLabel,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                formatMoney(slice?.value ?: total),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            if (slice != null && total > 0) {
                Text(
                    "${(slice.value / total * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = slice.color
                )
            }
        }
    }
}

/** Barras de ingresos y gastos por mes; la última es el mes elegido. */
@Composable
fun MonthlyBarChart(
    months: List<MonthTotals>,
    labelFor: (MonthTotals) -> String,
    incomeColor: Color,
    expenseColor: Color,
    modifier: Modifier = Modifier
) {
    val maxValue = months.maxOfOrNull { max(it.income, it.expense) }?.takeIf { it > 0 } ?: 1.0
    val reveal = rememberReveal(months)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val description = months.joinToString { "${labelFor(it)}: ${formatMoney(it.income)} / ${formatMoney(it.expense)}" }

    Column(modifier.semantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            formatCompact(maxValue),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val slot = size.width / months.size
            val barWidth = slot * 0.3f
            val radius = CornerRadius(4.dp.toPx())
            drawLine(gridColor, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            drawLine(gridColor.copy(alpha = 0.5f), Offset(0f, 0f), Offset(size.width, 0f), 1.dp.toPx())
            months.forEachIndexed { index, item ->
                val left = slot * index + (slot - barWidth * 2 - 3.dp.toPx()) / 2f
                listOf(item.income to incomeColor, item.expense to expenseColor).forEachIndexed { i, (value, color) ->
                    val barHeight = (value / maxValue).toFloat() * size.height * reveal
                    if (barHeight > 0f) {
                        drawRoundRect(
                            color = color,
                            topLeft = Offset(left + i * (barWidth + 3.dp.toPx()), size.height - barHeight),
                            size = Size(barWidth, barHeight),
                            cornerRadius = radius
                        )
                    }
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            months.forEachIndexed { index, item ->
                Text(
                    labelFor(item),
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (index == months.lastIndex) FontWeight.Bold else FontWeight.Normal,
                    color = if (index == months.lastIndex) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Línea del gasto acumulado día a día durante el mes. */
@Composable
fun CumulativeLineChart(
    values: List<Double>,
    color: Color,
    modifier: Modifier = Modifier
) {
    val maxValue = values.maxOrNull()?.takeIf { it > 0 } ?: 1.0
    val reveal = rememberReveal(values)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val description = formatMoney(values.lastOrNull() ?: 0.0)

    Column(modifier.semantics { contentDescription = description }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            formatCompact(maxValue),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val stepX = if (values.size > 1) size.width / (values.size - 1) else size.width
            fun point(index: Int) = Offset(
                index * stepX,
                size.height - (values[index] / maxValue).toFloat() * size.height
            )
            listOf(0f, 0.5f, 1f).forEach { fraction ->
                val y = size.height * fraction
                drawLine(gridColor.copy(alpha = if (fraction == 1f) 1f else 0.5f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            if (values.isEmpty()) return@Canvas
            val line = Path().apply {
                moveTo(point(0).x, point(0).y)
                for (i in 1 until values.size) lineTo(point(i).x, point(i).y)
            }
            val area = Path().apply {
                addPath(line)
                lineTo(point(values.lastIndex).x, size.height)
                lineTo(0f, size.height)
                close()
            }
            clipRect(right = size.width * reveal) {
                drawPath(area, Brush.verticalGradient(listOf(color.copy(alpha = 0.3f), Color.Transparent)))
                drawPath(line, color, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val last = values.size
            listOf(1, (last + 1) / 2, last).distinct().forEach {
                Text(
                    "$it",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Punto de color más texto, para las leyendas. */
@Composable
fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
