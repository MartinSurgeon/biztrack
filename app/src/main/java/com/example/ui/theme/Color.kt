package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Raw palette: violet from the app icon, on cool lilac-tinted neutrals. Orange is for money
// owed and green for money in. Text/background pairings are checked by ThemeTest.
// ---------------------------------------------------------------------------
object Palette {
    val Lilac50 = Color(0xFFF4F3FA)
    val Lilac100 = Color(0xFFE8E5F3)
    val Lilac200 = Color(0xFFD5D0E6)
    val Lilac600 = Color(0xFF5F5A75)
    val Ink = Color(0xFF17132B)

    val Night950 = Color(0xFF100D1D)
    val Night925 = Color(0xFF15112A)
    val Night900 = Color(0xFF1C182E)
    val Night800 = Color(0xFF28223F)
    val Night700 = Color(0xFF3D3659)
    val Night300 = Color(0xFFA39DBD)
    val Night50 = Color(0xFFF6F4FF)

    val Violet100 = Color(0xFFDFD8FF)
    val Violet300 = Color(0xFFA898FF)
    val Violet600 = Color(0xFF4B32C9)
    val Violet700 = Color(0xFF3A22B0)
    val Violet850 = Color(0xFF2E2460)
    val Violet900 = Color(0xFF231663)
}

/**
 * Semantic status colours that Material's ColorScheme has no slot for.
 * `x` is for text/icons on surfaces, `onX` for text on a solid `x` fill,
 * `xContainer`/`onXContainer` for tinted badges and banners.
 */
@Immutable
data class StatusColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val danger: Color,
    val onDanger: Color,
    val dangerContainer: Color,
    val onDangerContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val whatsApp: Color,
    val cardBorder: Color,
    /** Fill of main buttons and selected chips. The same in both modes, unlike `primary`, which is for text and icons. */
    val brand: Color,
    val onBrand: Color,
    /** The filled part of a "how much is paid" bar. */
    val progress: Color,
    val navBar: Color,
    val isDark: Boolean
)

val LightStatusColors = StatusColors(
    success = Color(0xFF0B7A55),
    onSuccess = Color.White,
    successContainer = Color(0xFFCDEEDD),
    onSuccessContainer = Color(0xFF075238),
    warning = Color(0xFF8F5300),
    onWarning = Color.White,
    warningContainer = Color(0xFFFFE9C9),
    onWarningContainer = Color(0xFF5E3500),
    danger = Color(0xFFB3380F),
    onDanger = Color.White,
    dangerContainer = Color(0xFFFFDCCF),
    onDangerContainer = Color(0xFF8D2C07),
    info = Color(0xFF1F5FD0),
    infoContainer = Color(0xFFDBE7FF),
    onInfoContainer = Color(0xFF123A86),
    whatsApp = Color(0xFF0F7A41),
    cardBorder = Palette.Lilac100,
    brand = Palette.Violet600,
    onBrand = Color.White,
    progress = Color(0xFF2FB583),
    navBar = Color.White,
    isDark = false
)

val DarkStatusColors = StatusColors(
    success = Color(0xFF55D6A2),
    onSuccess = Color(0xFF04281A),
    successContainer = Color(0xFF12382B),
    onSuccessContainer = Color(0xFFB5F0D6),
    warning = Color(0xFFFFC46B),
    onWarning = Color(0xFF2F1C00),
    warningContainer = Color(0xFF36260F),
    onWarningContainer = Color(0xFFFFD592),
    danger = Color(0xFFFFA07D),
    onDanger = Color(0xFF2E0F00),
    dangerContainer = Color(0xFF43200F),
    onDangerContainer = Color(0xFFFFD3C2),
    info = Color(0xFF8DB8FF),
    infoContainer = Color(0xFF16274A),
    onInfoContainer = Color(0xFFCFE0FF),
    whatsApp = Color(0xFF25D366),
    cardBorder = Palette.Night800,
    brand = Palette.Violet600,
    onBrand = Color.White,
    progress = Color(0xFF2FB583),
    navBar = Palette.Night925,
    isDark = true
)

val LocalStatusColors = staticCompositionLocalOf { LightStatusColors }

object AppTheme {
    val status: StatusColors
        @Composable @ReadOnlyComposable get() = LocalStatusColors.current
}

// ---------------------------------------------------------------------------
// Legacy token names. They used to be fixed light-mode colours, which broke
// contrast in dark mode; they now resolve against the active theme so every
// existing call site gets accessible colours automatically.
// ---------------------------------------------------------------------------
val FarmGreen: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.success
val FarmGreenContainer: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.successContainer
val DebtRed: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.danger
val DebtRedContainer: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.dangerContainer
val WarningAmber: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.warning
val WarningAmberContainer: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.warningContainer
val BrandAmberGold: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.warning
val BrandAmberGoldContainer: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.warningContainer
val WhatsAppGreen: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.whatsApp
val StripeCardBorder: Color @Composable @ReadOnlyComposable get() = LocalStatusColors.current.cardBorder

// The old "brand green" was used for primary actions; map it to the theme primary.
val BrandGreenPrimary: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.primary
val BrandGreenPrimaryDark: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.primary
val PastelMauve: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.secondaryContainer
val PastelSkyLight: Color @Composable @ReadOnlyComposable get() = androidx.compose.material3.MaterialTheme.colorScheme.primaryContainer

/** Solid WhatsApp-green fill that keeps white text at >= 4.5:1 in both themes. */
val WhatsAppSolid = Color(0xFF128C4A)
