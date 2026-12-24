package com.example

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.foundation.layout.Column
import androidx.test.core.app.ApplicationProvider
import com.example.ui.components.AppearanceCard
import com.example.ui.components.CardSkin
import com.example.ui.components.PaidBar
import com.example.ui.theme.AppTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.StatusColors
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ThemeTest {

    @get:Rule val rule = createComposeRule()
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Before @After fun reset() = ThemePreference.resetForTests()

    @Test fun light_text_is_readable() = checkContrast(dark = false)
    @Test fun dark_text_is_readable() = checkContrast(dark = true)

    /** WCAG AA: 4.5:1 for text, 3:1 for shapes that carry meaning. */
    private fun checkContrast(dark: Boolean) {
        lateinit var c: ColorScheme
        lateinit var s: StatusColors
        rule.setContent { MyApplicationTheme(darkTheme = dark) { c = MaterialTheme.colorScheme; s = AppTheme.status } }
        rule.waitForIdle()

        val text = buildList {
            for ((name, bg) in listOf("background" to c.background, "surface" to c.surface, "surfaceVariant" to c.surfaceVariant)) {
                add(Triple("onSurface on $name", c.onSurface, bg))
                add(Triple("onSurfaceVariant on $name", c.onSurfaceVariant, bg))
                add(Triple("primary on $name", c.primary, bg))
            }
            add(Triple("button and selected chip", s.onBrand, s.brand))
            add(Triple("tab bar", c.onSurfaceVariant, s.navBar)); add(Triple("current tab", c.primary, s.navBar))
            add(Triple("onPrimary", c.onPrimary, c.primary))
            add(Triple("onPrimaryContainer", c.onPrimaryContainer, c.primaryContainer))
            add(Triple("primary on its container", c.primary, c.primaryContainer))
            add(Triple("inverse", c.inverseOnSurface, c.inverseSurface))
            add(Triple("success", s.success, c.surface)); add(Triple("onSuccess", s.onSuccess, s.success))
            add(Triple("onSuccessContainer", s.onSuccessContainer, s.successContainer))
            add(Triple("warning", s.warning, c.surface)); add(Triple("onWarning", s.onWarning, s.warning))
            add(Triple("onWarningContainer", s.onWarningContainer, s.warningContainer))
            add(Triple("danger", s.danger, c.surface)); add(Triple("onDanger", s.onDanger, s.danger))
            add(Triple("onDangerContainer", s.onDangerContainer, s.dangerContainer))
            add(Triple("info", s.info, c.surface)); add(Triple("onInfoContainer", s.onInfoContainer, s.infoContainer))
            for (k in CardSkin.entries) {
                // The small labels never reach the innermost circle; the title does not either.
                for ((part, bg) in listOf("base" to k.base, "outer circle" to k.outer)) {
                    add(Triple("${k.name} label on $part", k.label, bg)); add(Triple("${k.name} text on $part", k.text, bg))
                }
            }
        }
        val shapes = listOf(
            Triple("edge of a product in the cart", c.primary, c.background)
        ) + CardSkin.entries.map { Triple("${it.name} large amount and eye on the inner circle", it.text, it.inner) }
        val failures = text.filter { ratio(it.second, it.third) < 4.5 }.map { "${it.first} ${ratio(it.second, it.third)}" } +
            shapes.filter { ratio(it.second, it.third) < 3.0 }.map { "${it.first} ${ratio(it.second, it.third)}" }
        assertTrue("Too little contrast (dark=$dark): $failures", failures.isEmpty())
    }

    private fun ratio(fg: Color, bg: Color): Double {
        val a = fg.compositeOver(bg).luminance() + 0.05
        val b = bg.luminance() + 0.05
        return maxOf(a, b).toDouble() / minOf(a, b)
    }

    @Test fun choice_applies_at_once_and_survives_a_restart() {
        var dark: Boolean? = null
        rule.setContent { MyApplicationTheme { dark = AppTheme.status.isDark; AppearanceCard() } }
        rule.runOnIdle { assertEquals("follows the phone at first", false, dark) }
        rule.onNodeWithText("Dark").performClick()
        rule.runOnIdle { assertEquals(true, dark) }

        ThemePreference.resetForTests()
        ThemePreference.init(context)
        assertEquals(ThemeMode.DARK, ThemePreference.mode)
    }

    @Test @Config(qualifiers = "night") fun light_choice_wins_over_a_dark_phone() {
        var dark: Boolean? = null
        rule.setContent { MyApplicationTheme { dark = AppTheme.status.isDark; AppearanceCard() } }
        rule.runOnIdle { assertEquals("follows the phone at first", true, dark) }
        rule.onNodeWithText("Light").performClick()
        rule.runOnIdle { assertEquals(false, dark) }
    }

    @Test fun paid_bar_gives_nothing_away_while_amounts_are_hidden() {
        rule.setContent {
            MyApplicationTheme(darkTheme = false) { Column { PaidBar(75.0, 25.0); PaidBar(60.0, 40.0, masked = true) } }
        }
        rule.onAllNodesWithContentDescription("75% paid").assertCountEquals(1)
        rule.onAllNodesWithContentDescription("60% paid").assertCountEquals(0)
        rule.onAllNodesWithContentDescription("Amount hidden").assertCountEquals(1)
    }
}
