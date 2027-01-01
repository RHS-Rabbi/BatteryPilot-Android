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
 * Top header for primary bottom-tab screens (24sp/32sp bold title + 12sp/16sp subtitle).
 */
@Composable
fun PageHeader(
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = if (trailing != null) 12.dp else 0.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(2.dp))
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
 * Top header for secondary screens enforcing a >= 48dp back button target.
 */
@Composable
fun SecondaryTopBar(
    title: String,
    subtitle: String? = null,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = PrimaryButtonShape,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, LocalBpColors.current.cardBorder)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(BpDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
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
 * Full-width primary action button: 52dp min height, fully rounded pill, 15sp/20sp Bold.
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
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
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

/**
 * Outlined secondary action button matching pill geometry and >= 48dp touch target.
 */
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
        border = BorderStroke(1.dp, LocalBpColors.current.cardBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            contentColor = MaterialTheme.colorScheme.onSurface
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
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
 * Reusable 190dp circular BatteryRing with 44sp/52sp bold tabular value and optional liquid wave.
 * Stops animating when hidden, when system "remove animations" is enabled, or when toggled off.
 * Safely adapts inner font scale when system font scale exceeds 1.35x so text never clips the ring.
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

    // Inside a fixed 190dp geometric ring, moderate extreme 200% font scaling so digits fit cleanly.
    val basePrimaryStyle = MaterialTheme.typography.displaySmall
    val ringTextStyle = if (primaryText.length >= 6 || fontScale > 1.35f) {
        val scaledSp = (32f / fontScale.coerceAtLeast(1f) * fontScale.coerceAtMost(1.25f)).coerceIn(22f, 36f)
        basePrimaryStyle.copy(fontSize = scaledSp.sp, lineHeight = (scaledSp + 8f).sp)
    } else {
        basePrimaryStyle
    }

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = BpDimens.RingStroke.toPx()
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
 * Reusable 2-column grid StatTile: 12sp/16sp label, 20sp/28sp bold tabular value, 20dp radius.
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    caption: String? = null,
    isWarning: Boolean = false,
    animateValue: Boolean = false,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val bpColors = LocalBpColors.current
    val valueColor = if (isWarning) bpColors.warningOrange else MaterialTheme.colorScheme.onSurface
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
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, bpColors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(BpDimens.TilePadding),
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
                    color = valueColor,
                    maxLines = 2
                )
            } else {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleLarge,
                    color = valueColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!caption.isNullOrBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Equal-height 2-column grid row using IntrinsicSize.Max and 12dp gutter.
 */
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
 * Reusable ChartCard container supporting bar charts and line charts with unified 20dp radius and 16dp padding.
 */
@Composable
fun ChartCard(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    CleanSectionCard(title = title, meta = subtitle, modifier = modifier, content = content)
}

/**
 * Reusable animated BarChartCard built on ChartCard (260ms draw-in reveal animation).
 */
@Composable
fun BarChartCard(
    title: String,
    subtitle: String? = null,
    data: List<BarDatum>,
    unitLabel: String,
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
                    .heightIn(min = 104.dp)
                    .padding(vertical = 12.dp),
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Peak ${String.format(Locale.US, "%.1f", maxVal)} $unitLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${data.size} points",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
            ) {
                val count = data.size
                val slotW = size.width / count
                val barW = (slotW * 0.56f).coerceIn(8f, 36.dp.toPx())
                val drawableH = size.height - 6.dp.toPx()
                data.forEachIndexed { idx, datum ->
                    val norm = (datum.value / maxVal).coerceIn(0f, 1f) * progress
                    val h = drawableH * norm
                    val x = idx * slotW + (slotW - barW) / 2f
                    drawRoundRect(
                        color = bpColors.ringTrack.copy(alpha = 0.45f),
                        topLeft = Offset(x, 0f),
                        size = Size(barW, drawableH),
                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                    )
                    if (h > 2f) {
                        drawRoundRect(
                            color = resolvedColor,
                            topLeft = Offset(x, drawableH - h),
                            size = Size(barW, h),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val shown = if (data.size <= 6) data else listOf(data.first(), data[data.size / 2], data.last())
                shown.forEach { datum ->
                    Text(
                        text = datum.label,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Reusable SettingRow enforcing >= 48dp touch target, generous vertical padding, and 200% font scale safety.
 */
@Composable
fun SettingRow(
    title: String,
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
                .padding(end = if (trailing != null) 12.dp else 0.dp),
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
        trailing?.invoke()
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
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f).padding(end = if (meta != null) 8.dp else 0.dp)
                        )
                    }
                    if (meta != null) {
                        Text(
                            text = meta,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.End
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
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp)
        ) {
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
        val valueStyle = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
        if (animateValue) {
            SmoothNumberText(
                text = value,
                style = valueStyle,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.End,
                maxLines = 2
            )
        } else {
            Text(
                text = value,
                style = valueStyle,
                color = MaterialTheme.colorScheme.onSurface,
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
                .heightIn(min = 104.dp)
                .padding(vertical = 12.dp),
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
                .height(128.dp)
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
                style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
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
