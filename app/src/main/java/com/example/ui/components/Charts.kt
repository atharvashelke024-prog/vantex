package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.Currency
import com.example.model.DailyPnlPoint
import com.example.model.EquityPoint
import com.example.model.formatMoney
import com.example.ui.theme.LocalTradeVaultColors
import com.example.ui.theme.MonoLarge
import com.example.ui.theme.MonoSmall
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun EquityCurveChart(
    points: List<EquityPoint>,
    currency: Currency,
    modifier: Modifier = Modifier,
    height: Dp = 190.dp,
) {
    val semantic = LocalTradeVaultColors.current
    var selectedPoint by remember(points) { mutableStateOf<EquityPoint?>(null) }

    val lineColor = if ((points.lastOrNull()?.cumulativePnl ?: 0.0) >= 0.0) {
        semantic.profit
    } else {
        semantic.loss
    }
    val gridColor = semantic.cardBorder.copy(alpha = 0.6f)

    Column(modifier = modifier.fillMaxWidth()) {
        if (points.size < 2) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(height)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "Log at least 1 trade to plot your equity curve",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            return
        }

        val activePoint = selectedPoint ?: points.last()
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = if (selectedPoint != null) "${activePoint.label} • ${activePoint.symbol}" else "Cumulative Equity Curve",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = formatMoney(activePoint.cumulativePnl, currency, showSign = true),
                    style = MonoSmall.copy(fontWeight = FontWeight.Bold),
                    color = if (activePoint.cumulativePnl >= 0) semantic.profit else semantic.loss,
                )
            }
            if (selectedPoint != null) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                ) {
                    Text(
                        text = "Tap to clear",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
                .pointerInput(points) {
                    detectTapGestures { offset ->
                        val ratio = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val idx = (ratio * (points.size - 1)).roundToInt().coerceIn(0, points.lastIndex)
                        selectedPoint = if (selectedPoint?.index == idx) null else points[idx]
                    }
                },
        ) {
            val padH = 12f
            val padV = 16f
            val chartW = size.width - padH * 2
            val chartH = size.height - padV * 2

            val minVal = points.minOf { it.cumulativePnl }.coerceAtMost(0.0)
            val maxVal = points.maxOf { it.cumulativePnl }.coerceAtLeast(0.0)
            val span = max(maxVal - minVal, 1.0)

            fun xAt(i: Int): Float = padH + (i.toFloat() / (points.size - 1).coerceAtLeast(1)) * chartW
            fun yAt(v: Double): Float = padV + ((maxVal - v) / span).toFloat() * chartH

            // Subtle horizontal grid lines
            for (g in 0..3) {
                val gy = padV + (chartH / 3f) * g
                drawLine(
                    color = gridColor,
                    start = Offset(padH, gy),
                    end = Offset(size.width - padH, gy),
                    strokeWidth = 1f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
                )
            }

            // Zero baseline
            val zeroY = yAt(0.0)
            drawLine(
                color = semantic.neutral.copy(alpha = 0.6f),
                start = Offset(padH, zeroY),
                end = Offset(size.width - padH, zeroY),
                strokeWidth = 1.5f,
            )

            // Smooth line path + gradient fill
            val linePath = Path()
            val fillPath = Path()
            points.forEachIndexed { idx, pt ->
                val x = xAt(idx)
                val y = yAt(pt.cumulativePnl)
                if (idx == 0) {
                    linePath.moveTo(x, y)
                    fillPath.moveTo(x, zeroY)
                    fillPath.lineTo(x, y)
                } else {
                    val prevX = xAt(idx - 1)
                    val prevY = yAt(points[idx - 1].cumulativePnl)
                    val midX = (prevX + x) / 2f
                    linePath.cubicTo(midX, prevY, midX, y, x, y)
                    fillPath.cubicTo(midX, prevY, midX, y, x, y)
                }
            }
            fillPath.lineTo(xAt(points.lastIndex), zeroY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        lineColor.copy(alpha = 0.28f),
                        lineColor.copy(alpha = 0.02f),
                    ),
                    startY = padV,
                    endY = size.height - padV,
                ),
            )

            drawPath(
                path = linePath,
                color = lineColor,
                style = Stroke(width = 4.5f, cap = StrokeCap.Round),
            )

            // Active point marker
            val sel = selectedPoint ?: points.last()
            val sx = xAt(sel.index)
            val sy = yAt(sel.cumulativePnl)
            drawLine(
                color = lineColor.copy(alpha = 0.35f),
                start = Offset(sx, padV),
                end = Offset(sx, size.height - padV),
                strokeWidth = 2f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 5f)),
            )
            drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 14f, center = Offset(sx, sy))
            drawCircle(color = lineColor, radius = 6.5f, center = Offset(sx, sy))
        }
    }
}

@Composable
fun WinRateDonutChart(
    winRate: Double,
    wins: Int,
    losses: Int,
    breakevens: Int,
    modifier: Modifier = Modifier,
    size: Dp = 156.dp,
) {
    val semantic = LocalTradeVaultColors.current
    var play by remember { mutableStateOf(false) }
    LaunchedEffect(winRate) { play = true }
    val total = (wins + losses + breakevens).coerceAtLeast(1)
    val winSweep by animateFloatAsState(
        targetValue = if (play && (wins + losses + breakevens) > 0) (wins.toFloat() / total) * 360f else 0f,
        animationSpec = tween(650),
        label = "winSweep",
    )
    val lossSweep by animateFloatAsState(
        targetValue = if (play && (wins + losses + breakevens) > 0) (losses.toFloat() / total) * 360f else 0f,
        animationSpec = tween(650),
        label = "lossSweep",
    )
    val beSweep by animateFloatAsState(
        targetValue = if (play && (wins + losses + breakevens) > 0) (breakevens.toFloat() / total) * 360f else 0f,
        animationSpec = tween(650),
        label = "beSweep",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(10.dp)) {
            val strokeW = 24f
            drawArc(
                color = trackColor,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeW, cap = StrokeCap.Round),
            )
            var start = -90f
            if (winSweep > 0f) {
                drawArc(
                    color = semantic.profit,
                    startAngle = start,
                    sweepAngle = winSweep,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                )
                start += winSweep
            }
            if (beSweep > 0f) {
                drawArc(
                    color = semantic.neutral,
                    startAngle = start,
                    sweepAngle = beSweep,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                )
                start += beSweep
            }
            if (lossSweep > 0f) {
                drawArc(
                    color = semantic.loss,
                    startAngle = start,
                    sweepAngle = lossSweep,
                    useCenter = false,
                    style = Stroke(width = strokeW, cap = StrokeCap.Butt),
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = String.format("%.1f%%", winRate),
                style = MonoLarge.copy(fontWeight = FontWeight.Bold),
                color = if (winRate >= 50.0) semantic.profit else if ((wins + losses + breakevens) == 0) MaterialTheme.colorScheme.onSurfaceVariant else semantic.loss,
            )
            Text(
                text = "WIN RATE",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun DailyPnlBarChart(
    points: List<DailyPnlPoint>,
    currency: Currency,
    modifier: Modifier = Modifier,
    height: Dp = 160.dp,
) {
    val semantic = LocalTradeVaultColors.current
    val visible = points.takeLast(14)

    if (visible.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(height)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "No daily PnL records in selected range",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val maxAbs = max(visible.maxOf { abs(it.netPnl) }, 1.0)
    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height),
        ) {
            val midY = size.height / 2f
            drawLine(
                color = semantic.neutral.copy(alpha = 0.5f),
                start = Offset(0f, midY),
                end = Offset(size.width, midY),
                strokeWidth = 1.5f,
            )
            val slotW = size.width / visible.size.toFloat()
            val barW = (slotW * 0.58f).coerceIn(10f, 44f)
            val maxBarH = (size.height / 2f) - 16f

            visible.forEachIndexed { idx, pt ->
                val cx = slotW * idx + slotW / 2f
                val ratio = (abs(pt.netPnl) / maxAbs).toFloat().coerceIn(0.06f, 1f)
                val barH = ratio * maxBarH
                val color = when {
                    pt.netPnl > 0 -> semantic.profit
                    pt.netPnl < 0 -> semantic.loss
                    else -> semantic.neutral
                }
                val top = if (pt.netPnl >= 0) midY - barH else midY
                drawRoundRect(
                    color = color,
                    topLeft = Offset(cx - barW / 2f, top),
                    size = Size(barW, barH),
                    cornerRadius = CornerRadius(6f, 6f),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = visible.first().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Best day: ${formatMoney(visible.maxOf { it.netPnl }, currency)}",
                style = MonoSmall,
                color = semantic.profit,
            )
            Text(
                text = visible.last().label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun HorizontalMetricBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val animated by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(500),
        label = "barFrac",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHighest),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(animated)
                .height(8.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(color),
        )
    }
}
