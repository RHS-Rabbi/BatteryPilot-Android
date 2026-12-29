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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.presentation.theme.LocalBpColors
import com.batterypilot.app.service.battery.MobileInfo
import kotlin.math.PI
import kotlin.math.sin

val CardRadius = 20.dp

@Composable
fun PageHeader(
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = if (trailing != null) 12.dp else 0.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall, // 24sp bold
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

/**
 * Reusable 190dp circular BatteryRing with optional gentle liquid wave animation while charging.
 * Automatically stops animating when screen is paused, system animations are off, or in-app toggle is off.
 */
@Composable
fun BatteryRing(
    progress: Float,
    primaryText: String,
    secondaryText: String,
    isCharging: Boolean = false,
    isWarning: Boolean = false,
    size: Dp = 190.dp,
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    val animationsActive = LocalAnimationsActive.current
    val clamped = progress.coerceIn(0f, 1f)

    val animatedSweep by animateFloatAsState(
        targetValue = clamped * 360f,
        animationSpec = tween(durationMillis = if (animationsActive) 280 else 0),
        label = "ring_sweep"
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

    val activeColor = if (isWarning) bpColors.warningOrange else bpColors.accentGreen
    val trackColor = bpColors.ringTrack

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = 12.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)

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
                    val baseY = innerRect.bottom - (innerRect.height * clamped)
                    val amplitude = if (animationsActive) 6.dp.toPx() else 0f
                    val wavePath = Path().apply {
                        moveTo(innerRect.left, innerRect.bottom)
                        var x = innerRect.left
                        while (x <= innerRect.right + 6f) {
                            val norm = (x - innerRect.left) / innerRect.width
                            val y = baseY + sin(norm * 2f * PI.toFloat() + wavePhase) * amplitude
                            lineTo(x, y)
                            x += 6f
                        }
                        lineTo(innerRect.right, innerRect.bottom)
                        close()
                    }
                    drawPath(wavePath, color = activeColor.copy(alpha = 0.20f))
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

        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(horizontal = 16.dp)) {
            SmoothNumberText(
                text = primaryText,
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 34.sp),
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Reusable 2-column grid StatTile: 12sp label, 20sp bold value, 20dp corner radius.
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    caption: String? = null,
    isWarning: Boolean = false,
    animateValue: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    val valueColor = if (isWarning) bpColors.warningOrange else MaterialTheme.colorScheme.onSurface

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, bpColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (animateValue) {
                SmoothNumberText(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    color = valueColor
                )
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                    color = valueColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (caption != null) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatTileRow(
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        left(Modifier.weight(1f))
        right(Modifier.weight(1f))
    }
}

data class BarDatum(
    val label: String,
    val value: Float
)

/**
 * Reusable BarChartCard with smooth 260ms draw-in reveal animation.
 */
@Composable
fun BarChartCard(
    title: String,
    subtitle: String? = null,
    data: List<BarDatum>,
    unitLabel: String,
    barColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    val resolvedColor = barColor ?: bpColors.accentGreen
    val animationsActive = LocalAnimationsActive.current
    var target by remember(data) { mutableFloatStateOf(if (animationsActive) 0f else 1f) }
    LaunchedEffect(data, animationsActive) { target = 1f }
    val progress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = if (animationsActive) 260 else 0),
        label = "bar_draw_in"
    )

    CleanSectionCard(title = title, meta = subtitle, modifier = modifier) {
        if (data.isEmpty()) {
            Box(modifier = Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = "Not available — more readings needed",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val maxVal = data.maxOf { it.value }.coerceAtLeast(1f)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Peak ${String.format("%.1f", maxVal)} $unitLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("${data.size} points", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Spacer(modifier = Modifier.height(8.dp))
            Canvas(modifier = Modifier.fillMaxWidth().height(124.dp)) {
                val count = data.size
                val slotW = size.width / count
                val barW = (slotW * 0.56f).coerceIn(8f, 36.dp.toPx())
                data.forEachIndexed { idx, datum ->
                    val norm = (datum.value / maxVal).coerceIn(0f, 1f) * progress
                    val h = (size.height - 6.dp.toPx()) * norm
                    val x = idx * slotW + (slotW - barW) / 2f
                    // Track slot
                    drawRoundRect(
                        color = bpColors.ringTrack.copy(alpha = 0.45f),
                        topLeft = Offset(x, 0f),
                        size = Size(barW, size.height - 6.dp.toPx()),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    // Active bar
                    if (h > 2f) {
                        drawRoundRect(
                            color = resolvedColor,
                            topLeft = Offset(x, size.height - 6.dp.toPx() - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                val shown = if (data.size <= 6) data else listOf(data.first(), data[data.size / 2], data.last())
                shown.forEach { datum ->
                    Text(
                        text = datum.label,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Reusable SettingRow enforcing >= 48dp minimum touch target.
 */
@Composable
fun SettingRow(
    title: String,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val rowMod = if (onClick != null) modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(onClick = onClick)
    else modifier.fillMaxWidth().heightIn(min = 48.dp)

    Row(
        modifier = rowMod.padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = if (trailing != null) 12.dp else 0.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            if (subtitle != null) {
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@Composable
fun SmoothNumberText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier
) {
    val animationsActive = LocalAnimationsActive.current
    if (!animationsActive) {
        Text(text = text, style = style, color = color, maxLines = 1, modifier = modifier)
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
        Text(text = target, style = style, color = color, maxLines = 1)
    }
}

@Composable
fun CleanSectionCard(
    title: String? = null,
    meta: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val bpColors = LocalBpColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CardRadius),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, bpColors.cardBorder)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (title != null || meta != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title != null) {
                        Text(text = title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                    if (meta != null) {
                        Text(text = meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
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
        modifier = modifier.fillMaxWidth().padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (sourceTag != null) {
                Text(
                    text = sourceTag.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                )
            }
        }
        if (animateValue) {
            SmoothNumberText(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
        } else {
            Text(text = value, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold), color = MaterialTheme.colorScheme.onSurface)
        }
    }
}

@Composable
fun LightweightLineChart(
    points: List<HistoryPoint>,
    unitLabel: String,
    lineColor: Color = LocalBpColors.current.accentGreen,
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    if (points.size < 2) {
        Box(modifier = modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
            Text("Not available — more readings needed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    val animationsActive = LocalAnimationsActive.current
    var target by remember(points) { mutableFloatStateOf(if (animationsActive) 0f else 1f) }
    LaunchedEffect(points, animationsActive) { target = 1f }
    val drawProgress by animateFloatAsState(
        targetValue = target,
        animationSpec = tween(durationMillis = if (animationsActive) 260 else 0),
        label = "line_draw_in"
    )
    val minVal = points.minOf { it.value }
    val maxVal = points.maxOf { it.value }
    val range = (maxVal - minVal).takeIf { it > 0.001 } ?: 1.0

    Column(modifier = modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Max ${String.format("%.1f", maxVal)} $unitLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Min ${String.format("%.1f", minVal)} $unitLabel", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.height(6.dp))
        Canvas(modifier = Modifier.fillMaxWidth().height(124.dp)) {
            listOf(0f, 0.5f, 1f).forEach { r ->
                drawLine(color = bpColors.ringTrack, start = Offset(0f, size.height * r), end = Offset(size.width, size.height * r), strokeWidth = 1.dp.toPx())
            }
            val visibleCount = (points.size * drawProgress).toInt().coerceIn(2, points.size)
            val path = Path()
            for (i in 0 until visibleCount) {
                val x = (i.toFloat() / (points.size - 1).coerceAtLeast(1)) * size.width
                val yNorm = ((points[i].value - minVal) / range).toFloat().coerceIn(0f, 1f)
                val y = size.height - (yNorm * (size.height - 12f) + 6f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(path = path, color = lineColor, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
        }
    }
}

@Composable
fun MobileInfoCard(info: MobileInfo, batteryTech: String?, modifier: Modifier = Modifier) {
    CleanSectionCard(title = "Mobile Information", meta = info.apiLevel, modifier = modifier) {
        MetricRowItem("Brand / Manufacturer", "${info.brand} (${info.manufacturer})")
        MetricRowItem("Model / Device", "${info.model} (${info.device})")
        MetricRowItem("Android Version", "${info.androidVersion} (${info.apiLevel})")
        MetricRowItem("Security Patch", info.securityPatch)
        MetricRowItem("Build ID", info.buildDisplay)
        MetricRowItem("Hardware / Board", "${info.hardware} · ${info.board}")
        MetricRowItem("CPU Architectures", info.supportedAbis)
        MetricRowItem("RAM (Available / Total)", "${info.availableRam} / ${info.totalRam}")
        MetricRowItem("Display", "${info.screenResolution} · ${info.screenDensityDpi}")
        MetricRowItem("Kernel Version", info.kernelVersion)
        MetricRowItem("Battery Technology", batteryTech ?: "Not available")
    }
}
