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
    primary = Palette.Violet600,
    onPrimary = Color.White,
    primaryContainer = Palette.Violet100,
    onPrimaryContainer = Palette.Violet700,
    inversePrimary = Palette.Violet300,
    secondary = Palette.Ink,
    onSecondary = Color.White,
    secondaryContainer = Palette.Lilac50,
    onSecondaryContainer = Palette.Ink,
    tertiary = LightStatusColors.success,
    onTertiary = Color.White,
    tertiaryContainer = LightStatusColors.successContainer,
    onTertiaryContainer = LightStatusColors.onSuccessContainer,
    background = Palette.Lilac50,
    onBackground = Palette.Ink,
    surface = Color.White,
    onSurface = Palette.Ink,
    surfaceVariant = Palette.Lilac50,
    onSurfaceVariant = Palette.Lilac600,
    surfaceTint = Color.Transparent,
    inverseSurface = Palette.Night900,
    inverseOnSurface = Palette.Night50,
    outline = Palette.Lilac200,
    outlineVariant = Palette.Lilac100,
    scrim = Color.Black,
    surfaceBright = Color.White,
    surfaceDim = Palette.Lilac100,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Palette.Lilac100,
    error = LightStatusColors.danger,
    onError = Color.White,
    errorContainer = LightStatusColors.dangerContainer,
    onErrorContainer = LightStatusColors.onDangerContainer
)

private val DarkColorScheme = darkColorScheme(
    primary = Palette.Violet300,
    onPrimary = Palette.Night950,
    primaryContainer = Palette.Violet850,
    onPrimaryContainer = Palette.Violet100,
    inversePrimary = Palette.Violet600,
    secondary = Palette.Night50,
    onSecondary = Palette.Night950,
    secondaryContainer = Palette.Night800,
    onSecondaryContainer = Palette.Night50,
    tertiary = DarkStatusColors.success,
    onTertiary = DarkStatusColors.onSuccess,
    tertiaryContainer = DarkStatusColors.successContainer,
    onTertiaryContainer = DarkStatusColors.onSuccessContainer,
    background = Palette.Night950,
    onBackground = Palette.Night50,
    surface = Palette.Night900,
    onSurface = Palette.Night50,
    surfaceVariant = Palette.Night950,
    onSurfaceVariant = Palette.Night300,
    surfaceTint = Color.Transparent,
    inverseSurface = Palette.Night50,
    inverseOnSurface = Palette.Ink,
    outline = Palette.Night700,
    outlineVariant = Palette.Night800,
    scrim = Color.Black,
    surfaceBright = Palette.Night800,
    surfaceDim = Palette.Night950,
    surfaceContainerLowest = Palette.Night950,
    surfaceContainerLow = Palette.Night900,
    surfaceContainer = Palette.Night900,
    surfaceContainerHigh = Palette.Night900,
    surfaceContainerHighest = Palette.Night800,
    error = DarkStatusColors.danger,
    onError = DarkStatusColors.onDanger,
    errorContainer = DarkStatusColors.dangerContainer,
    onErrorContainer = DarkStatusColors.onDangerContainer
)

val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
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
