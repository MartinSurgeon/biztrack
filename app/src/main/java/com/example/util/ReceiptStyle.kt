package com.example.util

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.PathParser
import androidx.core.graphics.withSave
import com.example.data.model.AppSettingsEntity

/**
 * The receipt's one accent colour; everything else on it is black, white or grey.
 * White text on each of these is at least 4.5:1. Same list as BT_RECEIPT_COLORS in biztrack_core.php.
 */
enum class ReceiptColor(val label: String, val argb: Int) {
    INDIGO("Indigo", 0xFF4F46E5.toInt()),
    BLUE("Blue", 0xFF0369A1.toInt()),
    GREEN("Green", 0xFF047857.toInt()),
    RED("Red", 0xFFBE123C.toInt()),
    ORANGE("Orange", 0xFFB45309.toInt()),
    BLACK("Black", 0xFF27272A.toInt());

    /** Pale version: the page behind the receipt, the logo and the "Paid" label. */
    val tint: Int get() = ColorUtils.blendARGB(0xFFFFFFFF.toInt(), argb, 0.10f)

    /** Darker version, for small text on [tint]. */
    val onTint: Int get() = ColorUtils.blendARGB(argb, 0xFF000000.toInt(), 0.25f)
}

/** Occasions with a ready-made greeting. Same list as BT_OCCASIONS in biztrack_core.php. */
enum class SeasonalOccasion(val label: String, val greeting: String, val emoji: String) {
    CHRISTMAS("Christmas", "Merry Christmas!", "🎄"),
    NEW_YEAR("New Year", "Happy New Year!", "🎉"),
    EASTER("Easter", "Happy Easter!", "🐣"),
    EID("Eid", "Eid Mubarak!", "🌙")
}

/** How the owner wants receipts to look, with defaults filled in for anything not chosen yet. */
data class ReceiptLook(
    val color: ReceiptColor = ReceiptColor.INDIGO,
    val greetingOn: Boolean = false,
    val occasion: SeasonalOccasion = SeasonalOccasion.CHRISTMAS,
    /** The owner's own wording; blank uses the occasion's greeting. */
    val message: String = ""
) {
    /** What the greeting says, whether or not it is switched on. */
    val wording: String get() = message.trim().ifEmpty { occasion.greeting }

    /** The greeting to print, or null when it is switched off. */
    val greeting: String? get() = if (greetingOn) wording else null
    val santaHat: Boolean get() = greetingOn && occasion == SeasonalOccasion.CHRISTMAS

    /** As it is saved: no stray spaces around the message. */
    fun trimmed() = copy(message = message.trim())

    companion object {
        const val MAX_MESSAGE = 60
    }
}

/** Up to two initials, standing in for the business's logo. */
fun logoInitials(businessName: String): String = businessName.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.take(2)
    .joinToString("") { it.first().uppercase() }.ifEmpty { "B" }

fun AppSettingsEntity.receiptLook() = ReceiptLook(
    color = ReceiptColor.entries.firstOrNull { it.name == receiptColor } ?: ReceiptColor.INDIGO,
    greetingOn = seasonalGreeting == true,
    occasion = SeasonalOccasion.entries.firstOrNull { it.name == seasonalOccasion } ?: SeasonalOccasion.CHRISTMAS,
    message = seasonalMessage.orEmpty()
)

fun AppSettingsEntity.withReceiptLook(look: ReceiptLook) = copy(
    receiptColor = look.color.name,
    seasonalGreeting = look.greetingOn,
    seasonalOccasion = look.occasion.name,
    seasonalMessage = look.message.trim()
)

/**
 * Santa hat for the business logo. Drawn as shapes rather than a picture so it stays sharp in
 * the PDF; bt_santa_hat() in biztrack_core.php uses the same shapes on the web.
 */
object SantaHat {
    private val cone = PathParser.createPathFromPathData("M14 58 C15 32 30 8 54 6 C78 4 94 20 97 46 L82 58 Q48 46 14 58 Z")
    private val fold = PathParser.createPathFromPathData("M97 46 C88 31 70 21 50 21 C63 28 71 41 73 56 L82 58 L97 48 Z")
    private val brim = PathParser.createPathFromPathData("M12 62 Q48 50 84 62")

    private const val RED = 0xFFD62839.toInt()
    private const val DARK_RED = 0xFFA91D2D.toInt()
    private const val WHITE = 0xFFFFFFFF.toInt()
    private const val SHADE = 0xFFC9D1E0.toInt()

    /** Puts the hat, slightly tilted, on a round logo centred at ([cx], [cy]) with radius [r]. */
    fun draw(canvas: Canvas, cx: Float, cy: Float, r: Float) = canvas.withSave {
        translate(cx + 0.166f * r, cy - 0.783f * r)
        rotate(12f)
        scale(r * 0.0196f, r * 0.0196f)
        translate(-48f, -58f) // middle of the brim

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
        fun fill(path: Path, color: Int) = drawPath(path, paint.apply { this.color = color; style = Paint.Style.FILL })
        fun line(path: Path, color: Int, width: Float) =
            drawPath(path, paint.apply { this.color = color; style = Paint.Style.STROKE; strokeWidth = width })
        fun ball(y: Float, radius: Float, color: Int) =
            drawCircle(98f, y, radius, paint.apply { this.color = color; style = Paint.Style.FILL })

        // White edge all round, so the hat stands out on any receipt colour, red included.
        line(cone, WHITE, 6f); line(brim, WHITE, 21f); ball(50f, 12f, WHITE)
        fill(cone, RED); fill(fold, DARK_RED)
        withSave { translate(0f, 2.6f); line(brim, SHADE, 15f) }
        line(brim, WHITE, 15f)
        ball(52f, 9f, SHADE); ball(50f, 8.8f, WHITE)
    }
}
