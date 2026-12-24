package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// ---------------------------------------------------------------------------
// Raw palette: petrol blue on cool, petrol-tinted neutrals ("Mist"), and marigold for money
// still owed. Text/background pairings used by the theme are checked by ThemeTest.
// ---------------------------------------------------------------------------
object Palette {
    val Mist50 = Color(0xFFF6F9F9)
    val Mist100 = Color(0xFFEDF2F3)
    val Mist200 = Color(0xFFDCE5E7)
    val Mist300 = Color(0xFFC3D0D3)
    val Mist400 = Color(0xFF9DB1B6)
    val Mist600 = Color(0xFF4A5C61)
    val Mist700 = Color(0xFF35474C)
    val Mist750 = Color(0xFF273A3F)
    val Mist800 = Color(0xFF1F2F34)
    val Mist850 = Color(0xFF19272B)
    val Mist900 = Color(0xFF142024)
    val Mist950 = Color(0xFF0B1417)
    val Ink = Color(0xFF0E1C20)

    val Petrol50 = Color(0xFFDDEEF1)
    val Petrol200 = Color(0xFFD0EDF2)
    val Petrol300 = Color(0xFF6CC5D3)
    val Petrol600 = Color(0xFF0F5563)
    val Petrol800 = Color(0xFF123F4A)
    val Petrol900 = Color(0xFF0A3A44)
    val Petrol950 = Color(0xFF06262C)

    val Marigold = Color(0xFFF6B93B)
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
    val cardShadow: Color,
    /** Fill of the main figure card on Home, and what goes on it. */
    val hero: Color,
    val onHero: Color,
    /** The part of a sum still owed, on the hero card. */
    val heroOwed: Color,
    val isDark: Boolean
)

val LightStatusColors = StatusColors(
    success = Color(0xFF15803D),          // 5.0:1 on white
    onSuccess = Color.White,
    successContainer = Color(0xFFDCFCE7),
    onSuccessContainer = Color(0xFF14532D),
    warning = Color(0xFFB45309),          // 5.0:1 on white
    onWarning = Color.White,
    warningContainer = Color(0xFFFEF3C7),
    onWarningContainer = Color(0xFF78350F),
    danger = Color(0xFFDC2626),           // 4.8:1 on white
    onDanger = Color.White,
    dangerContainer = Color(0xFFFEE2E2),
    onDangerContainer = Color(0xFF7F1D1D),
    info = Color(0xFF1D4ED8),
    infoContainer = Color(0xFFDBEAFE),
    onInfoContainer = Color(0xFF1E3A8A),
    whatsApp = Color(0xFF128C4A),
    cardBorder = Palette.Mist200,
    cardShadow = Color(0x660E3A44),
    hero = Palette.Petrol600,
    onHero = Color.White,
    heroOwed = Palette.Marigold,
    isDark = false
)

val DarkStatusColors = StatusColors(
    success = Color(0xFF4ADE80),          // 10:1 on the dark card
    onSuccess = Color(0xFF052E16),
    successContainer = Color(0xFF0B2E1A),
    onSuccessContainer = Color(0xFFBBF7D0),
    warning = Color(0xFFFBBF24),
    onWarning = Color(0xFF451A03),
    warningContainer = Color(0xFF3A2306),
    onWarningContainer = Color(0xFFFDE68A),
    danger = Color(0xFFF87171),           // 6.6:1 on the dark card
    onDanger = Color(0xFF450A0A),
    dangerContainer = Color(0xFF3B1212),
    onDangerContainer = Color(0xFFFECACA),
    info = Color(0xFF60A5FA),
    infoContainer = Color(0xFF172554),
    onInfoContainer = Color(0xFFBFDBFE),
    whatsApp = Color(0xFF25D366),
    cardBorder = Palette.Mist750,
    cardShadow = Color.Transparent,
    hero = Palette.Petrol800,
    onHero = Palette.Petrol200,
    heroOwed = Palette.Marigold,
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
