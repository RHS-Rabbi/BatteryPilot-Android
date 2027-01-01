package com.batterypilot.app.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object BpDimens {
    val ScreenHorizontalPadding = 16.dp
    val ScreenVerticalPadding = 16.dp
    val SectionSpacing = 12.dp
    val CardPadding = 16.dp
    val CardRadius = 20.dp
    val TilePadding = 14.dp
    val TileGap = 12.dp
    val RingSize = 190.dp
    val RingStroke = 12.dp
    val PrimaryButtonHeight = 52.dp
    val MinTouchTarget = 48.dp
}

val BatteryPilotShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

val PrimaryButtonShape = RoundedCornerShape(percent = 50)
