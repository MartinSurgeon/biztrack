package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape

/**
 * A flat card surface, clipped to [shape]. White cards carry the same grain as the screen
 * behind them, so the two blend instead of looking cut out.
 */
@Composable
fun Modifier.raised(shape: Shape, color: Color): Modifier =
    clip(shape).background(color).then(if (color == MaterialTheme.colorScheme.surface) Modifier.grain() else Modifier)
