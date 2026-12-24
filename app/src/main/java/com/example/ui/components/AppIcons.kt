package com.example.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/** The app's own line icons for the main screens; the web dashboard draws the same shapes. */
object AppIcons {
    val Home by icon("M3 11 12 3l9 8v9a1 1 0 0 1-1 1h-5v-7H9v7H4a1 1 0 0 1-1-1z")
    val Users by icon("M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M9 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8M22 21v-2a4 4 0 0 0-3-3.87M16 3.13a4 4 0 0 1 0 7.75")
    val AddUser by icon("M15 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2M8.5 11a4 4 0 1 0 0-8 4 4 0 0 0 0 8M19 8v6M22 11h-6")
    val Box by icon("M21 8v8a2 2 0 0 1-1 1.73l-7 4a2 2 0 0 1-2 0l-7-4A2 2 0 0 1 3 16V8a2 2 0 0 1 1-1.73l7-4a2 2 0 0 1 2 0l7 4A2 2 0 0 1 21 8zM3.3 7 12 12l8.7-5M12 22V12")
    val Sliders by icon("M4 21v-7M4 10V3M12 21v-9M12 8V3M20 21v-5M20 12V3M1 14h6M9 8h6M17 16h6")
    val Plus by icon("M12 5v14M5 12h14", 2.3f)
    val Minus by icon("M5 12h14", 2.3f)
    val Eye by icon("M2 12s3.5-7 10-7 10 7 10 7-3.5 7-10 7S2 12 2 12zM12 15a3 3 0 1 0 0-6 3 3 0 0 0 0 6")
    val EyeOff by icon("M10.7 5.1A10.700 10.700 0 0 1 12 5c6.500 0 10 7 10 7a17 17 0 0 1-2.300 3.200M6.600 6.600A16.500 16.500 0 0 0 2 12s3.500 7 10 7a10 10 0 0 0 5.400-1.600M9.900 9.900a3 3 0 0 0 4.200 4.200M3 3l18 18")
    val Collect by icon("M12 4v13M6 11l6 6 6-6M4 21h16")
    val Cart by icon("M8 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2M19 21a1 1 0 1 0 0-2 1 1 0 0 0 0 2M2 3h3l2.7 12.4a2 2 0 0 0 2 1.6h8.7a2 2 0 0 0 2-1.6L22 7H6")
    val ChevronRight by icon("m9 6 6 6-6 6", 2.2f)
    val Alert by icon("M12 9v4M12 17h.01M10.3 3.9 1.8 18a2 2 0 0 0 1.7 3h17a2 2 0 0 0 1.7-3L13.7 3.9a2 2 0 0 0-3.4 0z")
    val Search by icon("M11 19a8 8 0 1 0 0-16 8 8 0 0 0 0 16M21 21l-4.350-4.350")
    val Message by icon("M21 12a8 8 0 0 1-8 8H4l2-3a8 8 0 1 1 15-5z")
    val More by icon("M12 6h.01M12 12h.01M12 18h.01", 2.800f)

    /** Stroked 24 x 24 shape; the colour comes from the Icon's tint. */
    private fun icon(path: String, width: Float = 1.9f): Lazy<ImageVector> = lazy {
        ImageVector.Builder(defaultWidth = 24.dp, defaultHeight = 24.dp, viewportWidth = 24f, viewportHeight = 24f)
            .addPath(
                pathData = addPathNodes(path), stroke = SolidColor(Color.Black), strokeLineWidth = width,
                strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round
            )
            .build()
    }
}
