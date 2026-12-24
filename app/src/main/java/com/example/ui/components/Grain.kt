package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Matrix
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.ShaderBrush
import com.example.ui.theme.AppTheme
import kotlin.random.Random

private const val TILE = 128

/** Speckle that repeats across the screen: mostly nothing, with specks of violet-black at up to 7%. */
private val grainTile: Bitmap by lazy {
    val random = Random(7) // always the same specks, so screens and test pictures don't change
    val pixels = IntArray(TILE * TILE) {
        val alpha = (random.nextFloat() * random.nextFloat() * 18f).toInt()
        (alpha shl 24) or 0x2A1F5C
    }
    Bitmap.createBitmap(pixels, TILE, TILE, Bitmap.Config.ARGB_8888)
}

/** Fine paper-like grain, drawn over whatever is behind it. Only light mode has it. */
@Composable
fun Modifier.grain(): Modifier = if (AppTheme.status.isDark) this else drawWithCache {
    val brush = ShaderBrush(BitmapShader(grainTile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
        // Specks keep the same size on every phone, however sharp its screen is.
        setLocalMatrix(Matrix().apply { setScale(density * 0.6f, density * 0.6f) })
    })
    onDrawBehind { drawRect(brush) }
}

/** What every screen sits on. */
@Composable
fun Modifier.screenBackground(): Modifier = background(MaterialTheme.colorScheme.background).grain()
