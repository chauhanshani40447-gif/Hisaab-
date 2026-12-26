package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.CategoryBreakdown
import com.example.domain.CurrencyFormatter
import kotlin.math.max

data class ChartPoint(
    val label: String,
    val value: Double,
    val tooltipTitle: String = label
)

/** Interactive bar chart for monthly, quarterly, or daily series with tap-to-inspect tooltip. */
@Composable
fun InteractiveBarChart(
    points: List<ChartPoint>,
    currencyCode: String,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    highlightColor: Color = MaterialTheme.colorScheme.secondary,
    heightDp: Int = 180
) {
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val maxVal = max(points.maxOfOrNull { it.value } ?: 0.0, 1.0)
    val highestIdx = points.indices.maxByOrNull { points[it].value }?.takeIf { points[it].value > 0.0 }
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        val activePoint = selectedIndex?.let { points.getOrNull(it) } ?: highestIdx?.let { points.getOrNull(it) }
        if (activePoint != null && activePoint.value > 0.0) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(50),
                modifier = Modifier.padding(bottom = 8.dp)
            ) {
                Text(
                    text = "${activePoint.tooltipTitle}: ${CurrencyFormatter.format(activePoint.value, currencyCode)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height((heightDp - 24).dp)
            ) {
                val h = size.height
                val w = size.width
                // Subtle horizontal guidelines
                for (i in 1..3) {
                    val y = h * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx()
                    )
                }
                if (points.isEmpty()) return@Canvas
                val slotW = w / points.size
                val barW = (slotW * 0.56f).coerceIn(4.dp.toPx(), 28.dp.toPx())
                points.forEachIndexed { idx, pt ->
                    val frac = (pt.value / maxVal).toFloat().coerceIn(0f, 1f)
                    val barH = if (pt.value > 0.0) max(frac * (h - 8.dp.toPx()), 4.dp.toPx()) else 0f
                    val x = idx * slotW + (slotW - barW) / 2f
                    val isHighlighted = idx == selectedIndex || (selectedIndex == null && idx == highestIdx)
                    drawRoundRect(
                        color = if (isHighlighted) highlightColor else barColor.copy(alpha = 0.78f),
                        topLeft = Offset(x, h - barH),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                }
            }

            // Invisible touch overlays for bar selection
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heightDp.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                points.forEachIndexed { idx, pt ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(heightDp.dp)
                            .clickable { selectedIndex = idx },
                        verticalArrangement = Arrangement.Bottom,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = pt.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (idx == selectedIndex)
                                MaterialTheme.colorScheme.secondary
                            else
                                MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            textAlign = TextAlign.Center,
                            fontWeight = if (idx == selectedIndex) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

/** Smooth emerald trend area chart for daily spending visualization. */
@Composable
fun DailyTrendLineChart(
    points: List<ChartPoint>,
    currencyCode: String,
    modifier: Modifier = Modifier,
    lineColor: Color = MaterialTheme.colorScheme.secondary,
    heightDp: Int = 160
) {
    val maxVal = max(points.maxOfOrNull { it.value } ?: 0.0, 1.0)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val dotCenterColor = MaterialTheme.colorScheme.surface
    var selectedIndex by remember(points) { mutableStateOf<Int?>(null) }

    Column(modifier = modifier.fillMaxWidth()) {
        val active = selectedIndex?.let { points.getOrNull(it) }
        if (active != null) {
            Text(
                text = "${active.tooltipTitle}: ${CurrencyFormatter.format(active.value, currencyCode)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(bottom = 6.dp)
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height((heightDp - 24).dp)
        ) {
            val w = size.width
            val h = size.height
            val padY = 12.dp.toPx()
            val usableH = h - padY * 2
            drawLine(gridColor, Offset(0f, h - padY), Offset(w, h - padY), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(0f, padY + usableH / 2f), Offset(w, padY + usableH / 2f), strokeWidth = 1.dp.toPx())

            if (points.size < 2) return@Canvas
            val stepX = w / (points.size - 1).coerceAtLeast(1)
            val coords = points.mapIndexed { idx, pt ->
                val x = idx * stepX
                val y = h - padY - ((pt.value / maxVal).toFloat().coerceIn(0f, 1f) * usableH)
                Offset(x, y)
            }

            val linePath = Path().apply {
                moveTo(coords.first().x, coords.first().y)
                for (i in 1 until coords.size) {
                    val prev = coords[i - 1]
                    val curr = coords[i]
                    val cx = (prev.x + curr.x) / 2f
                    cubicTo(cx, prev.y, cx, curr.y, curr.x, curr.y)
                }
            }
            val fillPath = Path().apply {
                addPath(linePath)
                lineTo(coords.last().x, h - padY)
                lineTo(coords.first().x, h - padY)
                close()
            }
            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f)),
                    startY = padY,
                    endY = h - padY
                )
            )
            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
            )
            coords.forEachIndexed { idx, c ->
                val isSel = idx == selectedIndex
                drawCircle(lineColor, radius = if (isSel) 5.5.dp.toPx() else 3.8.dp.toPx(), center = c)
                drawCircle(dotCenterColor, radius = if (isSel) 2.5.dp.toPx() else 1.8.dp.toPx(), center = c)
            }
        }
        Row(modifier = Modifier.fillMaxWidth()) {
            points.forEachIndexed { idx, pt ->
                Text(
                    text = pt.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == selectedIndex) lineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { selectedIndex = idx }
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

/** Category breakdown donut ring chart with crisp legend. */
@Composable
fun CategoryDonutChart(
    items: List<CategoryBreakdown>,
    currencyCode: String,
    modifier: Modifier = Modifier
) {
    val total = items.sumOf { it.total }
    val animProgress by animateFloatAsState(
        targetValue = if (total > 0) 1f else 0f,
        animationSpec = tween(durationMillis = 500),
        label = "donut_anim"
    )
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(132.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(120.dp)) {
                val stroke = Stroke(width = 18.dp.toPx(), cap = StrokeCap.Butt)
                if (total <= 0.0 || items.isEmpty()) {
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = stroke
                    )
                } else {
                    var startAngle = -90f
                    items.forEach { b ->
                        val sweep = ((b.total / total).toFloat() * 360f * animProgress)
                        if (sweep > 0.5f) {
                            drawArc(
                                color = Color(b.category.colorHex),
                                startAngle = startAngle,
                                sweepAngle = sweep - 1.5f.coerceAtMost(sweep / 2f),
                                useCenter = false,
                                style = stroke
                            )
                            startAngle += sweep
                        }
                    }
                }
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = CurrencyFormatter.formatCompact(total, currencyCode),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.take(5).forEach { b ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(Color(b.category.colorHex))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = b.category.name,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${b.sharePercent.toInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

/** Side-by-side comparison bar chart for Year-over-Year monthly expenses. */
@Composable
fun ComparisonBarChart(
    labels: List<String>,
    currentSeries: List<Double>,
    previousSeries: List<Double>,
    currentLabel: String,
    previousLabel: String,
    modifier: Modifier = Modifier
) {
    val maxVal = max(
        max(currentSeries.maxOrNull() ?: 0.0, previousSeries.maxOrNull() ?: 0.0),
        1.0
    )
    val currColor = MaterialTheme.colorScheme.secondary
    val prevColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(color = currColor, label = currentLabel)
            LegendDot(color = prevColor, label = previousLabel)
        }
        Spacer(Modifier.height(10.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val w = size.width
            val h = size.height
            drawLine(gridColor, Offset(0f, h), Offset(w, h), strokeWidth = 1.dp.toPx())
            drawLine(gridColor, Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1.dp.toPx())
            if (labels.isEmpty()) return@Canvas
            val slotW = w / labels.size
            val barW = (slotW * 0.30f).coerceIn(3.dp.toPx(), 12.dp.toPx())
            labels.indices.forEach { i ->
                val pVal = previousSeries.getOrElse(i) { 0.0 }
                val cVal = currentSeries.getOrElse(i) { 0.0 }
                val pH = if (pVal > 0) max((pVal / maxVal).toFloat() * h, 3.dp.toPx()) else 0f
                val cH = if (cVal > 0) max((cVal / maxVal).toFloat() * h, 3.dp.toPx()) else 0f
                val center = i * slotW + slotW / 2f
                drawRoundRect(
                    color = prevColor,
                    topLeft = Offset(center - barW - 1.dp.toPx(), h - pH),
                    size = Size(barW, pH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
                drawRoundRect(
                    color = currColor,
                    topLeft = Offset(center + 1.dp.toPx(), h - cH),
                    size = Size(barW, cH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth()) {
            labels.forEach { lbl ->
                Text(
                    text = lbl.take(1),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
