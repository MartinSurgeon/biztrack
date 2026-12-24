package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val LightColorScheme = lightColorScheme(
    primary = Palette.Petrol600,
    onPrimary = Color.White,
    primaryContainer = Palette.Petrol50,
    onPrimaryContainer = Palette.Petrol900,
    inversePrimary = Palette.Petrol300,
    secondary = Palette.Mist900,
    onSecondary = Color.White,
    secondaryContainer = Palette.Mist100,
    onSecondaryContainer = Palette.Mist900,
    tertiary = Color(0xFF0F766E),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF134E4A),
    background = Palette.Mist100,
    onBackground = Palette.Ink,
    surface = Color.White,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Mist100,
    onSurfaceVariant = Palette.Mist600,
    surfaceTint = Color.Transparent,
    inverseSurface = Palette.Mist900,
    inverseOnSurface = Palette.Mist50,
    outline = Palette.Mist300,
    outlineVariant = Palette.Mist200,
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Palette.Mist200,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Palette.Mist50,
    surfaceContainerHighest = Palette.Mist100,
    error = LightStatusColors.danger,
    onError = Color.White,
    errorContainer = LightStatusColors.dangerContainer,
    onErrorContainer = LightStatusColors.onDangerContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = Palette.Petrol300,
    onPrimary = Palette.Petrol950,
    primaryContainer = Palette.Petrol800,
    onPrimaryContainer = Palette.Petrol200,
    inversePrimary = Palette.Petrol600,
    secondary = Palette.Mist100,
    onSecondary = Palette.Mist950,
    secondaryContainer = Palette.Mist800,
    onSecondaryContainer = Palette.Mist50,
    tertiary = Color(0xFF5EEAD4),
    onTertiary = Color(0xFF042F2E),
    tertiaryContainer = Color(0xFF134E4A),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = Palette.Mist950,
    onBackground = Palette.Mist50,
    surface = Palette.Mist900,
    onSurface = Palette.Mist50,
    surfaceVariant = Palette.Mist800,
    onSurfaceVariant = Palette.Mist400,
    surfaceTint = Color.Transparent,
    inverseSurface = Palette.Mist100,
    inverseOnSurface = Palette.Mist900,
    outline = Palette.Mist700,
    outlineVariant = Palette.Mist750,
    scrim = Color.Black,
    surfaceBright = Palette.Mist800,
    surfaceDim = Palette.Mist950,
    surfaceContainerLowest = Palette.Mist950,
    surfaceContainerLow = Palette.Mist900,
    surfaceContainer = Palette.Mist900,
    surfaceContainerHigh = Palette.Mist850,
    surfaceContainerHighest = Palette.Mist800,
    error = DarkStatusColors.danger,
    onError = DarkStatusColors.onDanger,
    errorContainer = DarkStatusColors.dangerContainer,
    onErrorContainer = DarkStatusColors.onDangerContainer
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = appInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val statusColors = if (darkTheme) DarkStatusColors else LightStatusColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(LocalStatusColors provides statusColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
