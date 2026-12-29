package com.batterypilot.app.presentation.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.batterypilot.app.domain.model.BatteryChargeStatus
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.presentation.theme.StatusAmber
import com.batterypilot.app.presentation.theme.StatusCrimson
import kotlin.math.PI
import kotlin.math.sin

/**
 * Circular battery indicator with a gentle liquid wave while charging.
 * Automatically stops wave animation when screen is paused, system animations are off,
 * or the user disables in-app animations.
 */
@Composable
fun BatteryRingIndicator(
    levelPercent: Int,
    status: BatteryChargeStatus,
    subtitle: String,
    size: Dp = 208.dp,
    modifier: Modifier = Modifier
) {
    val animationsActive = LocalAnimationsActive.current
    val isCharging = status == BatteryChargeStatus.CHARGING
    val targetSweep = (levelPercent.coerceIn(0, 100) / 100f) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(durationMillis = if (animationsActive) 280 else 0),
        label = "battery_arc"
    )

    val wavePhase = if (isCharging && animationsActive) {
        val transition = rememberInfiniteTransition(label = "liquid_wave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "wave_phase"
        ).value
    } else 0f

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activeColor = when {
        levelPercent <= 15 && !isCharging -> StatusCrimson
        levelPercent <= 25 && !isCharging -> StatusAmber
        else -> MaterialTheme.colorScheme.primary
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 12.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)

            // Gentle liquid fill clipped to inner circle while charging
            if (isCharging) {
                val innerInset = strokePx + 6.dp.toPx()
                val innerRect = Rect(
                    left = innerInset,
                    top = innerInset,
                    right = this.size.width - innerInset,
                    bottom = this.size.height - innerInset
                )
                val clipCircle = Path().apply { addOval(innerRect) }
                clipPath(clipCircle) {
                    val fillRatio = levelPercent.coerceIn(0, 100) / 100f
                    val baseY = innerRect.bottom - (innerRect.height * fillRatio)
                    val amplitude = if (animationsActive) 7.dp.toPx() else 0f
                    val wavePath = Path().apply {
                        moveTo(innerRect.left, innerRect.bottom)
                        var x = innerRect.left
                        val step = 6f
                        while (x <= innerRect.right + step) {
                            val norm = (x - innerRect.left) / innerRect.width
                            val y = baseY + sin(norm * 2f * PI.toFloat() + wavePhase) * amplitude
                            lineTo(x, y)
                            x += step
                        }
                        lineTo(innerRect.right, innerRect.bottom)
                        close()
                    }
                    drawPath(path = wavePath, color = activeColor.copy(alpha = 0.20f))
                }
            }

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            SmoothNumberText(
                text = "$levelPercent%",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Smooth 220ms vertical slide + fade number transition for percentage, current, and temperature.
 */
@Composable
fun SmoothNumberText(
    text: String,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val animationsActive = LocalAnimationsActive.current
    if (!animationsActive) {
        Text(text = text, style = style, color = color, modifier = modifier)
        return
    }
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 })
                .togetherWith(fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 4 })
        },
        label = "smooth_number",
        modifier = modifier
    ) { target ->
        Text(text = target, style = style, color = color)
    }
}

@Composable
fun CleanSectionCard(
    title: String? = null,
    meta: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null || meta != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (meta != null) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
            content()
        }
    }
}

@Composable
fun MetricRowItem(
    label: String,
    value: String,
    sourceTag: DataSourceTag? = null,
    animateValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (sourceTag != null) {
                Text(
                    text = sourceTag.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        }
        if (animateValue) {
            SmoothNumberText(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/**
 * Lightweight Compose Canvas chart with 280ms draw-in reveal animation.
 */
@Composable
fun LightweightLineChart(
    points: List<HistoryPoint>,
    unitLabel: String,
    lineColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    if (points.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "Not enough data points yet for trend graph.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    val animationsActive = LocalAnimationsActive.current
    var targetProgress by remember(points) { mutableFloatStateOf(if (animationsActive) 0f else 1f) }
    LaunchedEffect(points, animationsActive) { targetProgress = 1f }
    val drawProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (animationsActive) 280 else 0),
        label = "chart_draw_in"
    )

    val minVal = points.minOf { it.value }
    val maxVal = points.maxOf { it.value }
    val range = (maxVal - minVal).takeIf { it > 0.001 } ?: 1.0
    val gridColor = MaterialTheme.colorScheme.outline

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Max ${String.format("%.1f", maxVal)} $unitLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Min ${String.format("%.1f", minVal)} $unitLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(132.dp)
        ) {
            val w = size.width
            val h = size.height
            listOf(0f, 0.5f, 1f).forEach { ratio ->
                drawLine(
                    color = gridColor,
                    start = Offset(0f, h * ratio),
                    end = Offset(w, h * ratio),
                    strokeWidth = 1.dp.toPx()
                )
            }
            val visibleCount = (points.size * drawProgress).toInt().coerceIn(2, points.size)
            val path = Path()
            for (idx in 0 until visibleCount) {
                val pt = points[idx]
                val x = (idx.toFloat() / (points.size - 1).coerceAtLeast(1)) * w
                val yNorm = ((pt.value - minVal) / range).toFloat().coerceIn(0f, 1f)
                val y = h - (yNorm * (h - 12f) + 6f)
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
