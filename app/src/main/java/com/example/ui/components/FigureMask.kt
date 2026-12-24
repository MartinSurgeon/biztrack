package com.example.ui.components

import android.content.Context
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp

/**
 * Whether money on the figure cards is visible. Hidden until the owner taps the eye, and
 * remembered on this phone, so figures stay private when someone looks at the screen.
 */
object FigurePrivacy {
    private const val PREFS = "ui_prefs"
    private const val KEY_SHOWN = "figures_shown"
    private var loaded = false

    var shown by mutableStateOf(false)
        private set

    fun init(context: Context) {
        if (loaded) return
        shown = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_SHOWN, false)
        loaded = true
    }

    fun toggle(context: Context) {
        shown = !shown
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_SHOWN, shown).apply()
    }

    /** For tests: set visibility directly, without reading the saved choice. */
    internal fun resetForTests(shownValue: Boolean = false) {
        loaded = true
        shown = shownValue
    }
}

/** Current visibility of card figures (reads the saved choice the first time). */
@Composable
fun figuresShown(): Boolean {
    FigurePrivacy.init(LocalContext.current)
    return FigurePrivacy.shown
}

/** Text shown in place of an amount while figures are hidden, e.g. "GH₵ •••••". */
fun maskedAmount(currency: String): String = "${currency.trim()} •••••".trim()

/** Read "Amount hidden" instead of the dots when a screen reader reaches a masked figure. */
fun Modifier.maskedSemantics(masked: Boolean): Modifier =
    if (masked) semantics { contentDescription = "Amount hidden" } else this

/** Eye button that shows or hides every card figure at once. */
@Composable
fun FiguresToggleButton(tint: Color, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val shown = figuresShown()
    IconButton(onClick = { FigurePrivacy.toggle(context) }, modifier = modifier) {
        Icon(
            imageVector = if (shown) AppIcons.EyeOff else AppIcons.Eye,
            contentDescription = if (shown) "Hide amounts" else "Show amounts",
            tint = tint,
            modifier = Modifier.size(21.dp)
        )
    }
}
