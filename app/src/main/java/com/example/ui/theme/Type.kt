package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R

// Plus Jakarta Sans, one file per weight: variable fonts only work from Android 8, and these
// files (unlike the shortened variable one) include the cedi sign. Their space is widened from 0.17 to
// 0.24 em, or words and phone numbers run together. Licence in assets/licenses.
val AppSansFamily = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold)
)

private fun style(size: Double, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = AppSansFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp
)

val Typography = Typography(
    displayLarge = style(40.0, 48, FontWeight.Bold, -1.2),
    displayMedium = style(33.0, 42, FontWeight.Bold, -1.0),    // the figure on a colour card
    displaySmall = style(24.0, 32, FontWeight.Bold, -0.5),     // screen titles
    headlineLarge = style(28.0, 36, FontWeight.Bold, -0.7),
    headlineMedium = style(24.0, 32, FontWeight.Bold, -0.5),
    headlineSmall = style(21.0, 28, FontWeight.Bold, -0.4),
    titleLarge = style(18.0, 25, FontWeight.Bold, -0.3),
    titleMedium = style(16.0, 22, FontWeight.Bold, -0.2),
    titleSmall = style(15.0, 20, FontWeight.SemiBold, -0.1),
    bodyLarge = style(15.0, 22, FontWeight.Normal),
    bodyMedium = style(14.0, 20, FontWeight.Normal),
    bodySmall = style(12.5, 18, FontWeight.Normal),
    labelLarge = style(14.0, 20, FontWeight.SemiBold),
    labelMedium = style(12.5, 17, FontWeight.SemiBold),
    labelSmall = style(11.5, 15, FontWeight.Medium)
)
