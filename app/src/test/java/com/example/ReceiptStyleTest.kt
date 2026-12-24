package com.example

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.core.graphics.ColorUtils
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.model.CustomerEntity
import com.example.data.model.AppSettingsEntity
import com.example.data.model.SaleOrderEntity
import com.example.util.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/** Receipt colours and seasonal greetings: readable, the same as on the web, and safe to upgrade to. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class ReceiptStyleTest {

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val christmas = AppSettingsEntity().withReceiptLook(ReceiptLook(greetingOn = true))

    @Test fun every_colour_is_readable() = ReceiptColor.entries.forEach { color ->
        val white = 0xFFFFFFFF.toInt()
        assertTrue("${color.label}: white header text", ColorUtils.calculateContrast(white, color.argb) >= 4.5)
        assertTrue("${color.label}: greeting on white", ColorUtils.calculateContrast(color.argb, white) >= 4.5)
        assertTrue("${color.label}: Paid label", ColorUtils.calculateContrast(color.onTint, color.tint) >= 4.5)
    }

    @Test fun web_dashboard_has_the_same_colours_greetings_and_hat() {
        val php = File("src/main/assets/cpanel_backend/biztrack_core.php").readText()
        val colours = Regex("'([A-Z_]+)' => \\['([^']+)', '(#[0-9A-F]{6})'\\]").findAll(php).map { it.groupValues.drop(1) }.toList()
        assertEquals(ReceiptColor.entries.map { listOf(it.name, it.label, "#%06X".format(it.argb and 0xFFFFFF)) }, colours)
        val occasions = Regex("'([A-Z_]+)' => \\['([^']+)', '([^'#]+)'\\]").findAll(php).map { it.groupValues.drop(1) }.toList()
        assertEquals(SeasonalOccasion.entries.map { listOf(it.name, it.label, it.greeting) }, occasions)
        val hat = Regex("\"(M\\d[^\"]+)\"").findAll(File("src/main/java/com/example/util/ReceiptStyle.kt").readText()).map { it.groupValues[1] }.toList()
        assertEquals(3, hat.size)
        hat.forEach { assertTrue("hat shape $it", php.contains(it)) }
    }

    @Test fun unknown_or_missing_choices_use_the_defaults() {
        assertEquals(ReceiptLook(), AppSettingsEntity().receiptLook())
        assertEquals(ReceiptLook(), AppSettingsEntity(receiptColor = "PURPLE", seasonalOccasion = "DIWALI").receiptLook())
        assertNull("off by default", ReceiptLook().greeting)
        assertFalse("hat is for Christmas only", ReceiptLook(greetingOn = true, occasion = SeasonalOccasion.EID).santaHat)
    }

    @Test fun whatsapp_text_carries_the_greeting_only_when_on() {
        val sale = SaleOrderEntity(invoiceNumber = "INV-1", customerId = 0, customerName = "Ama", customerPhone = "", customerWhatsapp = "",
            itemsJson = "[]", totalAmount = 5.0, amountPaid = 5.0, balanceDue = 0.0, paymentStatus = "PAID", paymentMethod = "CASH")
        assertTrue(Formatters.buildWhatsAppReceipt(sale, christmas).endsWith("\n*Merry Christmas!*\n_Thank YOU for choosing OUR PRODUCT._"))
        assertFalse(Formatters.buildWhatsAppReceipt(sale, christmas.copy(seasonalGreeting = false)).contains("Christmas"))
        val statement = Formatters.buildWhatsAppCustomerStatement(CustomerEntity(name = "Ama", phone = "024", currentBalance = 5.0), listOf(sale), christmas)
        for (text in listOf(Formatters.buildWhatsAppReceipt(sale, christmas), statement)) {
            assertFalse("no emoji in: $text", text.codePoints().anyMatch { it >= 0x1F000 || it in 0x2600..0x27BF })
        }
    }

    /** A phone still on database version 8 keeps its settings, and Room accepts the upgraded tables. */
    @Test fun upgrade_from_version_8_keeps_settings() = runBlocking {
        val file = context.getDatabasePath("upgrade_test").apply { parentFile!!.mkdirs(); delete() }
        val v8 = JSONObject(File("schemas/com.example.data.local.AppDatabase/8.json").readText()).getJSONObject("database")
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            val tables = v8.getJSONArray("entities")
            for (i in 0 until tables.length()) tables.getJSONObject(i).let { db.execSQL(it.getString("createSql").replace("\${TABLE_NAME}", it.getString("tableName"))) }
            val setup = v8.getJSONArray("setupQueries")
            for (i in 0 until setup.length()) db.execSQL(setup.getString(i))
            db.execSQL("INSERT INTO app_settings (id, businessName, businessTagline, businessPhone, businessLocation, momoPaymentDetails, smsApiKey, smsSenderId, " +
                "smsAutoSendOnSale, smsAutoSendOnPayment, currencySymbol, cloudSyncUrl, cloudSyncSecretKey, cloudAutoSyncOnSale, lastCloudSyncTime, lastCloudSyncStatus, updatedAt) " +
                "VALUES (1, 'Ama''s Shop', 'Fair prices', '024', 'Osu', 'MoMo 024', 'k', 'AMA', 0, 1, 'GH₵', 'https://x', 's', 1, 5, 'ok', 77)")
            db.version = 8
        }
        val room = Room.databaseBuilder(context, AppDatabase::class.java, "upgrade_test").addMigrations(AppDatabase.MIGRATION_8_9).allowMainThreadQueries().build()
        try {
            val before = AppSettingsEntity(1, "Ama's Shop", "Fair prices", "024", "Osu", "MoMo 024", "k", "AMA", false, true, "GH₵", "https://x", "s", true, 5, "ok", 77)
            assertEquals(before, room.appSettingsDao().getSettingsDirect())
            val after = before.withReceiptLook(ReceiptLook(ReceiptColor.RED, true, SeasonalOccasion.EASTER, "Hi"))
            room.appSettingsDao().saveSettings(after)
            assertEquals(after, room.appSettingsDao().getSettingsDirect())
        } finally { room.close(); file.delete() }
    }
}
