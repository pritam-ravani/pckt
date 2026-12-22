package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.util.Formatters
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot

data class BarChartPoint(
    val label: String,
    val value: Double
)

@Composable
fun PointerLineChart(
    points: List<BarChartPoint>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 230.dp,
    scrollable: Boolean = false
) {
    if (points.isEmpty() || points.all { it.value <= 0.0 }) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(chartHeight),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No spend recorded in this period",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var selectedIndex by remember(points) {
        mutableIntStateOf(points.indexOfLast { it.value > 0.0 }.coerceAtLeast(0))
    }
    val maxValue = remember(points) { points.maxOf { it.value }.coerceAtLeast(1.0) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
    val surfaceBg = MaterialTheme.colorScheme.background
    val textMeasurer = rememberTextMeasurer()

    val selected = points.getOrNull(selectedIndex)
    val scrollState = rememberScrollState()

    Column(modifier = modifier.fillMaxWidth()) {
        if (selected != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selected.label} Spend",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = Formatters.formatInr(selected.value, showDecimals = true),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = primaryColor
                    )
                }
            }
        }

        val perSlotWidth = 66.dp
        val chartModifier = if (scrollable && points.size > 5) {
            Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
        } else {
            Modifier.fillMaxWidth()
        }

        Box(modifier = chartModifier) {
            val canvasModifier = if (scrollable && points.size > 5) {
                Modifier
                    .width(perSlotWidth * points.size)
                    .height(chartHeight)
            } else {
                Modifier
                    .fillMaxWidth()
                    .height(chartHeight)
            }

            Canvas(
                modifier = canvasModifier.pointerInput(points) {
                    detectTapGestures { offset ->
                        val hPad = 28.dp.toPx()
                        val usableW = (size.width - hPad * 2).coerceAtLeast(1f)
                        val step = if (points.size > 1) usableW / (points.size - 1) else usableW
                        val idx = if (points.size > 1) {
                            ((offset.x - hPad + step / 2f) / step).toInt().coerceIn(0, points.lastIndex)
                        } else {
                            0
                        }
                        selectedIndex = idx
                    }
                }
            ) {
                val hPad = 28.dp.toPx()
                val topPad = 32.dp.toPx()
                val bottomPad = 30.dp.toPx()
                val plotW = (size.width - hPad * 2).coerceAtLeast(1f)
                val plotH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
                val baseY = topPad + plotH

                // Dashed horizontal reference lines
                val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                for (i in 0..3) {
                    val y = topPad + plotH * (i / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(hPad * 0.4f, y),
                        end = Offset(size.width - hPad * 0.4f, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = if (i < 3) dash else null
                    )
                }

                val coords = points.mapIndexed { idx, pt ->
                    val x = if (points.size > 1) hPad + plotW * idx / (points.size - 1) else size.width / 2f
                    val ratio = (pt.value / maxValue).toFloat().coerceIn(0f, 1f)
                    val y = baseY - (ratio * (plotH - 8.dp.toPx()))
                    Offset(x, y)
                }

                // Vertical highlight line on selected pointer
                coords.getOrNull(selectedIndex)?.let { sel ->
                    drawLine(
                        color = primaryColor.copy(alpha = 0.35f),
                        start = Offset(sel.x, topPad),
                        end = Offset(sel.x, baseY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = dash
                    )
                }

                // Smooth cubic Bezier curve + soft emerald area gradient
                if (coords.size > 1) {
                    val linePath = Path().apply {
                        moveTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                    }
                    val areaPath = Path().apply {
                        moveTo(coords.first().x, baseY)
                        lineTo(coords.first().x, coords.first().y)
                        for (i in 0 until coords.lastIndex) {
                            val p0 = coords[i]
                            val p1 = coords[i + 1]
                            val cx = (p0.x + p1.x) / 2f
                            cubicTo(cx, p0.y, cx, p1.y, p1.x, p1.y)
                        }
                        lineTo(coords.last().x, baseY)
                        close()
                    }
                    drawPath(
                        path = areaPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(primaryColor.copy(alpha = 0.28f), primaryColor.copy(alpha = 0.02f)),
                            startY = topPad,
                            endY = baseY
                        )
                    )
                    drawPath(
                        path = linePath,
                        color = primaryColor,
                        style = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }

                // Pointer markers + exact amount pointer label on EVERY month/point
                coords.forEachIndexed { idx, pt ->
                    val isSelected = idx == selectedIndex
                    val valueLabel = Formatters.formatCompactInr(points[idx].value)

                    // Outer halo ring
                    if (isSelected) {
                        drawCircle(
                            color = primaryColor.copy(alpha = 0.22f),
                            radius = 12.dp.toPx(),
                            center = pt
                        )
                    }
                    // Pointer dot
                    drawCircle(
                        color = if (isSelected) primaryColor else surfaceBg,
                        radius = if (isSelected) 6.dp.toPx() else 5.dp.toPx(),
                        center = pt
                    )
                    drawCircle(
                        color = primaryColor,
                        radius = if (isSelected) 6.dp.toPx() else 5.dp.toPx(),
                        center = pt,
                        style = Stroke(width = 2.5.dp.toPx())
                    )

                    // Amount label anchored directly above pointer
                    val amountMeasured = textMeasurer.measure(
                        text = valueLabel,
                        style = TextStyle(
                            fontFamily = SpaceGroteskFontFamily,
                            fontSize = if (isSelected) 11.5.sp else 10.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) primaryColor else onSurface
                        )
                    )
                    val labelX = (pt.x - amountMeasured.size.width / 2f)
                        .coerceIn(2f, (size.width - amountMeasured.size.width - 2f).coerceAtLeast(2f))
                    val labelY = (pt.y - amountMeasured.size.height - 9.dp.toPx()).coerceAtLeast(2f)
                    drawText(
                        textLayoutResult = amountMeasured,
                        topLeft = Offset(labelX, labelY)
                    )

                    // Month / Week label below X-axis
                    val axisMeasured = textMeasurer.measure(
                        text = points[idx].label,
                        style = TextStyle(
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) primaryColor else mutedColor
                        )
                    )
                    val axisX = (pt.x - axisMeasured.size.width / 2f)
                        .coerceIn(2f, (size.width - axisMeasured.size.width - 2f).coerceAtLeast(2f))
                    drawText(
                        textLayoutResult = axisMeasured,
                        topLeft = Offset(axisX, baseY + 8.dp.toPx())
                    )
                }
            }
        }
        if (scrollable && points.size > 5) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Swipe horizontally to view all months · Tap any pointer",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun InteractiveBarChart(
    points: List<BarChartPoint>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 190.dp
) {
    if (points.isEmpty() || points.all { it.value <= 0.0 }) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(chartHeight),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No spending recorded in this period",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    var selectedIndex by remember(points) {
        mutableIntStateOf(points.indexOfLast { it.value > 0.0 }.coerceAtLeast(0))
    }
    val maxValue = remember(points) { points.maxOf { it.value }.coerceAtLeast(1.0) }
    val primaryColor = MaterialTheme.colorScheme.primary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val inactiveBarColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.36f)
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val textMeasurer = rememberTextMeasurer()

    Column(modifier = modifier.fillMaxWidth()) {
        val selected = points.getOrNull(selectedIndex)
        if (selected != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${selected.label} Total",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = Formatters.formatInr(selected.value, showDecimals = true),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = primaryColor
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight - 24.dp)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val slotWidth = size.width.toFloat() / points.size.coerceAtLeast(1)
                        val idx = (offset.x / slotWidth).toInt().coerceIn(0, points.lastIndex)
                        selectedIndex = idx
                    }
                }
        ) {
            val canvasWidth = size.width
            val topPad = 24.dp.toPx()
            val canvasHeight = size.height
            val usableH = (canvasHeight - topPad).coerceAtLeast(1f)

            // Dashed horizontal guide lines
            val dash = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
            for (i in 0..3) {
                val y = topPad + usableH * (i / 3f)
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(canvasWidth, y),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = if (i < 3) dash else null
                )
            }

            val slotWidth = canvasWidth / points.size
            val barWidth = (slotWidth * 0.50f).coerceIn(14.dp.toPx(), 54.dp.toPx())

            points.forEachIndexed { index, point ->
                val isSelected = index == selectedIndex
                val ratio = (point.value / maxValue).toFloat().coerceIn(0f, 1f)
                val barHeight = (ratio * (usableH - 6.dp.toPx())).coerceAtLeast(
                    if (point.value > 0.0) 8.dp.toPx() else 2.dp.toPx()
                )
                val left = index * slotWidth + (slotWidth - barWidth) / 2f
                val top = canvasHeight - barHeight
                val brush = if (isSelected) {
                    Brush.verticalGradient(
                        colors = listOf(primaryColor, tertiaryColor),
                        startY = top,
                        endY = canvasHeight
                    )
                } else {
                    Brush.verticalGradient(
                        colors = listOf(inactiveBarColor.copy(alpha = 0.65f), inactiveBarColor.copy(alpha = 0.22f)),
                        startY = top,
                        endY = canvasHeight
                    )
                }
                drawRoundRect(
                    brush = brush,
                    topLeft = Offset(left, top),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx())
                )

                // Draw amount value pointer directly above every bar
                val valText = Formatters.formatCompactInr(point.value)
                val measured = textMeasurer.measure(
                    text = valText,
                    style = TextStyle(
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = if (isSelected) 12.sp else 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isSelected) primaryColor else onSurface
                    )
                )
                val labelX = (index * slotWidth + (slotWidth - measured.size.width) / 2f)
                    .coerceIn(2f, (canvasWidth - measured.size.width - 2f).coerceAtLeast(2f))
                val labelY = (top - measured.size.height - 6.dp.toPx()).coerceAtLeast(0f)
                drawText(measured, topLeft = Offset(labelX, labelY))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            val showEvery = if (points.size > 8) 2 else 1
            points.forEachIndexed { idx, p ->
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    if (idx % showEvery == 0 || idx == selectedIndex || idx == points.lastIndex) {
                        Text(
                            text = p.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (idx == selectedIndex) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }
        }
    }
}

data class DonutSlice(
    val label: String,
    val value: Double,
    val color: Color
)

@Composable
fun InteractiveDonutChart(
    slices: List<DonutSlice>,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    size: Dp = 196.dp
) {
    val nonZero = remember(slices) { slices.filter { it.value > 0.0 } }
    val total = remember(nonZero) { nonZero.sumOf { it.value } }
    var selectedIdx by remember(nonZero) { mutableIntStateOf(-1) }
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    val progress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(stiffness = 220f),
        label = "donut_sweep"
    )

    val selected = nonZero.getOrNull(selectedIdx)

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .size(size)
                .pointerInput(nonZero) {
                    if (nonZero.isEmpty()) return@pointerInput
                    detectTapGestures { offset ->
                        val cx = this.size.width / 2f
                        val cy = this.size.height / 2f
                        val dx = offset.x - cx
                        val dy = offset.y - cy
                        val dist = hypot(dx, dy)
                        if (dist < cx * 0.45f) {
                            selectedIdx = -1
                            return@detectTapGestures
                        }
                        var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                        if (angle < 0f) angle += 360f
                        var acc = 0f
                        nonZero.forEachIndexed { index, slice ->
                            val sweep = ((slice.value / total) * 360.0).toFloat()
                            if (angle in acc..(acc + sweep)) {
                                selectedIdx = if (selectedIdx == index) -1 else index
                                return@detectTapGestures
                            }
                            acc += sweep
                        }
                    }
                }
        ) {
            val strokePx = 24.dp.toPx()
            val inset = strokePx / 2f + 4.dp.toPx()
            val arcSize = Size(this.size.width - inset * 2, this.size.height - inset * 2)

            if (nonZero.isEmpty() || total <= 0.0) {
                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            } else {
                var start = -90f
                val gap = if (nonZero.size > 1) 2.5f else 0f
                nonZero.forEachIndexed { idx, slice ->
                    val rawSweep = ((slice.value / total) * 360.0).toFloat() * progress
                    val sweep = (rawSweep - gap).coerceAtLeast(1f)
                    val isSelected = idx == selectedIdx
                    drawArc(
                        color = slice.color,
                        startAngle = start + gap / 2f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(
                            width = if (isSelected) strokePx + 6.dp.toPx() else strokePx,
                            cap = StrokeCap.Butt
                        )
                    )
                    start += rawSweep
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = selected?.label ?: centerSubtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = Formatters.formatCompactInr(selected?.value ?: total),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (selected != null && total > 0.0) {
                Text(
                    text = "${((selected.value / total) * 100).toInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = selected.color
                )
            }
        }
    }
}
