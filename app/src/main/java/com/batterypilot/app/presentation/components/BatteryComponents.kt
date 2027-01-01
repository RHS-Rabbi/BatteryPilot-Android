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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.batterypilot.app.domain.model.DataSourceTag
import com.batterypilot.app.domain.model.HistoryPoint
import com.batterypilot.app.presentation.theme.BpDimens
import com.batterypilot.app.presentation.theme.LocalBpColors
import com.batterypilot.app.presentation.theme.PrimaryButtonShape
import com.batterypilot.app.service.battery.MobileInfo
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

val CardRadius: Dp = BpDimens.CardRadius

/**
 * Clean minimal screen header matching the reference screenshots:
 * bold 24sp/32sp title directly above muted 12sp/16sp subtitle.
 */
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
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null) 8.dp else 0.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
    }
}

/**
 * Secondary screen header with subtle borderless >=48dp back arrow.
 */
@Composable
fun SecondaryTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.size(BpDimens.MinTouchTarget)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                contentDescription = "Back",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Full-width primary pill CTA matching Alerts / Report / Overnight / Onboarding screenshots.
 */
@Composable
fun PrimaryPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = PrimaryButtonShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = LocalBpColors.current.accentGreen,
            contentColor = MaterialTheme.colorScheme.onPrimary
        ),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BpDimens.PrimaryButtonHeight)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun SecondaryPillButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = PrimaryButtonShape,
        border = null,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = BpDimens.MinTouchTarget)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Reusable 190dp circular BatteryRing matching the exact thick butt-cap ring in the screenshots.
 * Sits directly on the background (not wrapped inside a card). Includes a gentle liquid wave while charging.
 */
@Composable
fun BatteryRing(
    progress: Float,
    primaryText: String,
    secondaryText: String,
    isCharging: Boolean = false,
    isWarning: Boolean = false,
    size: Dp = BpDimens.RingSize,
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    val animationsActive = LocalAnimationsActive.current
    val clamped = progress.coerceIn(0f, 1f)
    val fontScale = LocalDensity.current.fontScale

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

    val basePrimaryStyle = MaterialTheme.typography.displaySmall
    val ringTextStyle = if (primaryText.length >= 6 || fontScale > 1.3f) {
        val scaledSp = (34f / fontScale.coerceAtLeast(1f) * fontScale.coerceAtMost(1.22f)).coerceIn(22f, 38f)
        basePrimaryStyle.copy(fontSize = scaledSp.sp, lineHeight = (scaledSp + 8f).sp)
    } else {
        basePrimaryStyle
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = BpDimens.RingStroke.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)

            if (isCharging && animationsActive) {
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
                    val amplitude = 5.dp.toPx()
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
                    drawPath(wavePath, color = activeColor.copy(alpha = 0.14f))
                }
            }

            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = animatedSweep,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            SmoothNumberText(
                text = primaryText,
                style = ringTextStyle,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = secondaryText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Clean borderless 2-column StatTile matching reference screenshots:
 * muted 12sp label on top, bold 20sp tabular value below, optional custom valueColor (green/orange).
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    caption: String? = null,
    isWarning: Boolean = false,
    valueColor: Color? = null,
    animateValue: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    val resolvedValueColor = valueColor
        ?: if (isWarning) bpColors.warningOrange else MaterialTheme.colorScheme.onSurface
    val cardMod = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .heightIn(min = BpDimens.MinTouchTarget)
            .clickable(onClick = onClick)
    } else {
        modifier.fillMaxWidth()
    }

    Surface(
        modifier = cardMod,
        shape = RoundedCornerShape(CardRadius),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier.padding(horizontal = BpDimens.TilePadding, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (animateValue) {
                SmoothNumberText(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = resolvedValueColor,
                    maxLines = 2
                )
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = resolvedValueColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun StatTileRow(
    left: @Composable (Modifier) -> Unit,
    right: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(BpDimens.TileGap)
    ) {
        left(Modifier.weight(1f).fillMaxHeight())
        right(Modifier.weight(1f).fillMaxHeight())
    }
}

data class BarDatum(
    val label: String,
    val value: Float
)

/**
 * Borderless ChartCard container matching Health, Charging, Temperature, and Statistics screenshots.
 */
@Composable
fun ChartCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CardRadius),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(BpDimens.CardPadding)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

/**
 * Clean solid rounded BarChartCard matching the exact screenshot style:
 * wide rounded solid green/orange bars, no track slots, no noisy peak header.
 */
@Composable
fun BarChartCard(
    title: String,
    subtitle: String? = null,
    data: List<BarDatum>,
    unitLabel: String = "",
    barColor: Color? = null,
    emptyText: String = "Not available — more readings needed",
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

    ChartCard(title = title, subtitle = subtitle, modifier = modifier) {
        if (data.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = emptyText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            val maxVal = data.maxOf { it.value }.coerceAtLeast(1f)
            val cornerPx = BpDimens.BarCornerRadius
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
            ) {
                val gap = 10.dp.toPx()
                val count = data.size
                val barW = ((size.width - gap * (count - 1)) / count).coerceAtLeast(8f)
                val r = cornerPx.toPx()
                data.forEachIndexed { idx, datum ->
                    val norm = (datum.value / maxVal).coerceIn(0.18f, 1f) * progress
                    val h = (size.height * norm).coerceAtLeast(6.dp.toPx())
                    val x = idx * (barW + gap)
                    drawRoundRect(
                        color = resolvedColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(r, r)
                    )
                }
            }
        }
    }
}

/**
 * Clean borderless grouped SettingRow matching Settings, Alerts, Report, and Onboarding screenshots.
 * Primary label on left, muted value or trailing Switch on right, no harsh divider lines, >=48dp touch target.
 */
@Composable
fun SettingRow(
    title: String,
    valueText: String? = null,
    subtitle: String? = null,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val rowMod = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .heightIn(min = BpDimens.MinTouchTarget)
            .clickable(onClick = onClick)
    } else {
        modifier
            .fillMaxWidth()
            .heightIn(min = BpDimens.MinTouchTarget)
    }

    Row(
        modifier = rowMod.padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null || valueText != null) 12.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        when {
            trailing != null -> trailing()
            valueText != null -> Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End
            )
        }
    }
}

@Composable
fun SmoothNumberText(
    text: String,
    style: TextStyle,
    color: Color,
    textAlign: TextAlign = TextAlign.Start,
    maxLines: Int = 1,
    modifier: Modifier = Modifier
) {
    val animationsActive = LocalAnimationsActive.current
    if (!animationsActive) {
        Text(
            text = text,
            style = style,
            color = color,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = modifier
        )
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
        Text(
            text = target,
            style = style,
            color = color,
            textAlign = textAlign,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Borderless flat card matching every screenshot's surface style (no harsh border stroke).
 * Small muted section label on top (e.g. "Today", "Charging", "Summary", "Permissions").
 */
@Composable
fun CleanSectionCard(
    title: String? = null,
    meta: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(CardRadius),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(BpDimens.CardPadding)) {
            if (title != null || meta != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (title != null) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(end = if (meta != null) 8.dp else 0.dp)
                        )
                    }
                    if (meta != null) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                            textAlign = TextAlign.End
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            content()
        }
    }
}

/**
 * Clean minimal key-value row matching Today / Result / Summary / Battery cards in the screenshots.
 */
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
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (sourceTag != null) {
                Text(
                    text = sourceTag.name.lowercase().replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }
        }
        val valueStyle = MaterialTheme.typography.bodyMedium
        if (animateValue) {
            SmoothNumberText(
                text = value,
                style = valueStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2
            )
        } else {
            Text(
                text = value,
                style = valueStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                maxLines = 2
            )
        }
    }
}

@Composable
fun LightweightLineChart(
    points: List<HistoryPoint>,
    unitLabel: String,
    lineColor: Color = LocalBpColors.current.accentGreen,
    emptyText: String = "Not available — more readings needed",
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    if (points.size < 2) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .heightIn(min = 96.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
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
            Text(
                text = "Max ${String.format(Locale.US, "%.1f", maxVal)} $unitLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "Min ${String.format(Locale.US, "%.1f", minVal)} $unitLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            listOf(0f, 0.5f, 1f).forEach { r ->
                drawLine(
                    color = bpColors.ringTrack,
                    start = Offset(0f, size.height * r),
                    end = Offset(size.width, size.height * r),
                    strokeWidth = 1.dp.toPx()
                )
            }
            val visibleCount = (points.size * drawProgress).toInt().coerceIn(2, points.size)
            val path = Path()
            for (i in 0 until visibleCount) {
                val x = (i.toFloat() / (points.size - 1).coerceAtLeast(1)) * size.width
                val yNorm = ((points[i].value - minVal) / range).toFloat().coerceIn(0f, 1f)
                val y = size.height - (yNorm * (size.height - 12f) + 6f)
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = lineColor,
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
fun MobileInfoCard(
    info: MobileInfo,
    batteryTech: String?,
    title: String = "Mobile Information",
    modifier: Modifier = Modifier
) {
    CleanSectionCard(title = title, meta = info.apiLevel, modifier = modifier) {
        MetricRowItem("Brand", "${info.brand} (${info.manufacturer})")
        MetricRowItem("Model", "${info.model} (${info.device})")
        MetricRowItem("Android", "${info.androidVersion} (${info.apiLevel})")
        MetricRowItem("Security patch", info.securityPatch)
        MetricRowItem("Build ID", info.buildDisplay)
        MetricRowItem("Hardware", "${info.hardware} · ${info.board}")
        MetricRowItem("CPU", info.supportedAbis)
        MetricRowItem("RAM", "${info.availableRam} / ${info.totalRam}")
        MetricRowItem("Display", "${info.screenResolution} · ${info.screenDensityDpi}")
        MetricRowItem("Kernel", info.kernelVersion)
        MetricRowItem("Battery tech", batteryTech ?: "Not available")
    }
}
