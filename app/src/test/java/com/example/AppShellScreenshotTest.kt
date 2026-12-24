package com.example

import android.Manifest
import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.FarmViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole app with its tab bar, on the screens that need the real view model. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [35])
class AppShellScreenshotTest {

    @get:Rule val rule = createComposeRule()

    private fun capture(tab: String, name: String, dark: Boolean) {
        val app = ApplicationProvider.getApplicationContext<Application>()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        if (!WorkManager.isInitialized()) WorkManager.initialize(app, Configuration.Builder().build()) // the manifest leaves this to the app
        val viewModel = FarmViewModel(app)
        rule.setContent { MyApplicationTheme(darkTheme = dark) { MainAppContent(viewModel) } }
        rule.onNodeWithTag("nav_item_$tab").performClick()
        rule.waitForIdle()
        rule.onRoot().captureRoboImage(filePath = "src/test/screenshots/${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun settings_light() = capture("settings", "settings", false)
    @Test fun settings_dark() = capture("settings", "settings", true)
    @Test fun sell_light() = capture("new_sale", "sell", false)
    @Test fun sell_dark() = capture("new_sale", "sell", true)
}
