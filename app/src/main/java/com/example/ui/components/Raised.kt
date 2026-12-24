package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppTheme

/**
 * A card surface. Light mode lifts it with a small shadow; shadows don't show on a dark
 * background, so dark mode uses a hairline edge instead.
 *
 * Place it before any `clip` in the modifier chain so the shadow isn't clipped.
 */
@Composable
fun Modifier.raised(shape: Shape, color: Color): Modifier {
    val status = AppTheme.status
    return if (status.isDark) {
        // Coloured cards already stand out; an edge would only look like a dark ring around them.
        background(color, shape).then(if (color == MaterialTheme.colorScheme.surface) Modifier.border(1.dp, status.cardBorder, shape) else Modifier)
    } else {
        shadow(3.dp, shape, ambientColor = status.cardShadow, spotColor = status.cardShadow).background(color, shape)
    }
}
