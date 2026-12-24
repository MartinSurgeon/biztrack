package com.example

import android.graphics.BitmapFactory
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.*
import com.example.ui.components.ReceiptDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.util.DigitalReceiptGenerator
import com.example.util.Formatters
import com.example.util.ReceiptColor
import com.example.util.ReceiptLook
import com.example.util.SeasonalOccasion
import com.example.util.receiptLook
import com.example.util.withReceiptLook
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureScreenRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders the shareable receipt/statement exactly as customers receive them, plus the
 * in-app receipt dialog, into src/test/screenshots for visual review.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [35])
class ReceiptRenderTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val context get() = ApplicationProvider.getApplicationContext<android.content.Context>()

    private val settings = AppSettingsEntity(
        businessName = "Ama's Corner Shop",
        businessTagline = "Everyday essentials, fair prices",
        businessPhone = "024 555 0101",
        businessLocation = "Osu, Accra",
        momoPaymentDetails = "MTN MoMo 024 555 0101 (Ama Mensah)",
        currencySymbol = "GH₵"
    )

    private val items = listOf(
        CartItem(1, "Bottled Water 500ml", ProductCategory.FOOD_DRINKS.name, "Bottle", 3.5, 12.0, 42.0),
        CartItem(2, "Rice 5kg Bag (Premium long grain jasmine, imported)", ProductCategory.GROCERIES.name, "Bag", 95.0, 2.0, 190.0),
        CartItem(3, "Haircut", ProductCategory.SERVICES.name, "Service", 30.0, 1.0, 30.0)
    )

    private fun order(paid: Double, discount: Double = 10.0): SaleOrderEntity {
        val total = items.sumOf { it.lineTotal } - discount
        return SaleOrderEntity(
            id = 7, invoiceNumber = "INV-261019-4821", customerId = 1, customerName = "Kwame Mensah",
            customerPhone = "0244123456", customerWhatsapp = "", itemsJson = Formatters.serializeCartItems(items),
            totalAmount = total, discountAmount = discount, amountPaid = paid, balanceDue = (total - paid).coerceAtLeast(0.0),
            paymentStatus = if (paid >= total) "PAID" else if (paid > 0) "PARTIAL" else "UNPAID",
            paymentMethod = PaymentMethod.MOMO.name, timestamp = 1_792_000_000_000L
        )
    }

    private fun keep(file: File?, name: String): File {
        assertNotNull("generator returned null", file)
        val out = File("src/test/screenshots/$name")
        file!!.copyTo(out, overwrite = true)
        return out
    }

    @Test fun receipt_image_paid() {
        val out = keep(DigitalReceiptGenerator.generateReceiptBitmap(context, order(paid = 252.0), settings), "receipt_paid.png")
        val bmp = BitmapFactory.decodeFile(out.path)
        assertEquals(1080, bmp.width) // 360pt at 3x
    }

    @Test fun receipt_image_part_paid() {
        keep(DigitalReceiptGenerator.generateReceiptBitmap(context, order(paid = 100.0), settings), "receipt_part_paid.png")
    }

    @Test fun receipt_image_christmas() {
        val look = ReceiptLook(color = ReceiptColor.GREEN, greetingOn = true)
        keep(DigitalReceiptGenerator.generateReceiptBitmap(context, order(paid = 252.0), settings.withReceiptLook(look)), "receipt_christmas.png")
    }

    /** Worst case: a red receipt under a red hat, with long names, a long greeting and a large balance. */
    @Test fun receipt_image_christmas_owing() {
        val look = ReceiptLook(ReceiptColor.RED, greetingOn = true, message = "Merry Christmas and a prosperous New Year from all of us")
        val busy = settings.copy(businessName = "Nana Akosua & Daughters Provisions and General Merchandise",
            momoPaymentDetails = "MTN MoMo 024 555 0101 (Nana Akosua Mensah), use the receipt number as reference").withReceiptLook(look)
        val big = order(paid = 0.0, discount = 0.0).copy(customerName = "Kwame Mensah Boateng Trading Enterprise, Kumasi",
            totalAmount = 1_234_567.5, amountPaid = 234_567.5, balanceDue = 1_000_000.0)
        keep(DigitalReceiptGenerator.generateReceiptBitmap(context, big, busy), "receipt_christmas_owing.png")
    }

    @Test fun statement_image() {
        val customer = CustomerEntity(id = 1, name = "Kwame Mensah", phone = "0244123456", totalPurchases = 1450.0, totalPaid = 1050.0, currentBalance = 400.0)
        val orders = listOf(order(100.0), order(252.0).copy(id = 8, invoiceNumber = "INV-261012-1007"), order(0.0).copy(id = 9, invoiceNumber = "INV-261003-0042"))
        keep(DigitalReceiptGenerator.generateCustomerStatementBitmap(context, customer, orders, settings), "statement.png")
    }

    // The PDF shares this exact layout (1x, no drop shadow), but Robolectric has no native
    // PdfDocument backend, so it can only be checked on a device.

    @OptIn(ExperimentalRoborazziApi::class)
    private fun dialog(name: String, dark: Boolean, look: ReceiptLook = ReceiptLook(), customer: String = "Kwame Mensah", scrollTo: String? = null) {
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = dark) {
                ReceiptDialog(order = order(paid = 100.0).copy(customerName = customer), settings = settings.withReceiptLook(look), onDismiss = {}, onSendSms = {}, onEditOrder = {},
                    onRecordPayment = {}, onToggleSeasonalGreeting = {})
            }
        }
        scrollTo?.let { composeTestRule.onNodeWithTag(it).performScrollTo() }
        captureScreenRoboImage("src/test/screenshots/${name}_${if (dark) "dark" else "light"}.png")
    }

    @Test fun receipt_dialog_light() = dialog("receipt_dialog", false)
    @Test fun receipt_dialog_dark() = dialog("receipt_dialog", true)
    @Test fun receipt_dialog_christmas_light() = dialog("receipt_dialog_christmas", false, ReceiptLook(ReceiptColor.GREEN, greetingOn = true))
    @Test fun receipt_dialog_christmas_dark() =
        dialog("receipt_dialog_christmas", true, ReceiptLook(ReceiptColor.GREEN, greetingOn = true),
            customer = "Kwame Mensah Boateng Trading Enterprise, Kumasi", scrollTo = "send_sms_receipt_button")

    @Test fun greeting_switch_changes_the_receipt() {
        var current by mutableStateOf(settings)
        composeTestRule.setContent {
            MyApplicationTheme {
                ReceiptDialog(order = order(paid = 252.0), settings = current, onDismiss = {}, onSendSms = {},
                    onToggleSeasonalGreeting = { current = current.copy(seasonalGreeting = it) })
            }
        }
        composeTestRule.onNodeWithTag("receipt_greeting").assertDoesNotExist()
        composeTestRule.onNodeWithTag("seasonal_greeting_switch").performScrollTo().performClick().assertIsOn()
        composeTestRule.onNodeWithTag("receipt_greeting").assertTextEquals("Merry Christmas!")
        composeTestRule.onNodeWithTag("seasonal_greeting_switch").performClick().assertIsOff()
        composeTestRule.onNodeWithTag("receipt_greeting").assertDoesNotExist()
    }

    private fun showSettings(start: AppSettingsEntity, dark: Boolean = false, onSave: (AppSettingsEntity) -> Unit = {}) {
        composeTestRule.setContent { MyApplicationTheme(darkTheme = dark) { SettingsScreen(settings = start, onSaveSettings = onSave) } }
        composeTestRule.onNodeWithTag("receipt_greeting_switch").performScrollTo()
        composeTestRule.waitUntil(20_000) { composeTestRule.onAllNodesWithTag("receipt_preview").fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun settings_card_saves_colour_and_greeting() {
        var saved: AppSettingsEntity? = null
        showSettings(settings) { saved = it }
        composeTestRule.onNodeWithTag("save_settings_button").assertDoesNotExist()
        composeTestRule.onNodeWithTag("receipt_color_GREEN").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("receipt_greeting_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithText("New Year").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("receipt_greeting_message").performScrollTo().performTextInput("  Cheers to 2027! ")
        composeTestRule.onNodeWithTag("save_settings_button").performClick()
        assertEquals(ReceiptLook(ReceiptColor.GREEN, true, SeasonalOccasion.NEW_YEAR, "Cheers to 2027!"), saved!!.receiptLook())
        assertEquals("nothing else changes", settings, saved!!.copy(receiptColor = null, seasonalGreeting = null, seasonalOccasion = null, seasonalMessage = null))
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun settingsCard(dark: Boolean) {
        showSettings(settings.withReceiptLook(ReceiptLook(ReceiptColor.GREEN, greetingOn = true)), dark)
        composeTestRule.onNodeWithTag("receipt_greeting_message").performScrollTo()
        captureScreenRoboImage("src/test/screenshots/settings_receipt_${if (dark) "dark" else "light"}.png")
    }

    @Test fun settings_receipt_light() = settingsCard(false)
    @Test fun settings_receipt_dark() = settingsCard(true)
}
