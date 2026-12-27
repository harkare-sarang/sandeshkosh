package com.sandeshkosh.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

object SandeshRadius {
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val card = 20.dp
}

val SandeshShapes = Shapes(
    small = RoundedCornerShape(SandeshRadius.sm),
    medium = RoundedCornerShape(SandeshRadius.md),
    large = RoundedCornerShape(SandeshRadius.lg),
    extraLarge = RoundedCornerShape(SandeshRadius.card),
)
