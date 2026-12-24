package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Celebration
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettingsEntity
import com.example.util.DigitalReceiptGenerator
import com.example.util.ReceiptColor
import com.example.util.ReceiptLook
import com.example.util.SeasonalOccasion
import com.example.util.withReceiptLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Receipt colour and seasonal greeting, with a preview drawn by the code that makes the shared
 * receipt. [settings] are the values on screen, saved or not, so the preview follows them too.
 */
@Composable
fun ReceiptDesignCard(settings: AppSettingsEntity, look: ReceiptLook, onLookChange: (ReceiptLook) -> Unit) {
    val c = MaterialTheme.colorScheme
    AppCard(Modifier.testTag("receipt_design_card")) {
        ListRow("Receipt design", subtitle = "Colour and seasonal greeting for receipts you send", icon = Icons.Outlined.ReceiptLong)

        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            ReceiptColor.entries.forEach { color ->
                val selected = color == look.color
                Box(
                    Modifier
                        .weight(1f)
                        .height(48.dp)
                        .selectable(selected, role = Role.RadioButton) { onLookChange(look.copy(color = color)) }
                        .semantics { contentDescription = color.label }
                        .testTag("receipt_color_${color.name}"),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .size(38.dp)
                            .then(if (selected) Modifier.border(2.dp, c.onSurface, CircleShape) else Modifier)
                            .padding(4.dp)
                            .background(Color(color.argb), CircleShape)
                            .border(1.dp, c.onSurface.copy(alpha = 0.35f), CircleShape), // or black vanishes on the dark card
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) Icon(Icons.Outlined.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        ReceiptPreview(settings.withReceiptLook(look), Modifier.align(Alignment.CenterHorizontally))

        Spacer(Modifier.height(6.dp))
        ListRow(
            "Seasonal greeting",
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .toggleable(look.greetingOn, role = Role.Switch) { onLookChange(look.copy(greetingOn = it)) }
                .testTag("receipt_greeting_switch"),
            subtitle = "Stays on receipts until you turn it off",
            icon = Icons.Outlined.Celebration,
            trailing = { Switch(look.greetingOn, onCheckedChange = null) }
        )
        if (look.greetingOn) {
            Spacer(Modifier.height(4.dp))
            // A message written for one occasion rarely fits the next, so it is cleared.
            SegmentedControl(SeasonalOccasion.entries, look.occasion, { onLookChange(look.copy(occasion = it, message = "")) }, label = { it.label })
            Spacer(Modifier.height(14.dp))
            AppTextField(
                value = look.message,
                onValueChange = { onLookChange(look.copy(message = it.take(ReceiptLook.MAX_MESSAGE))) },
                label = "Your own message (optional)",
                placeholder = look.occasion.greeting,
                supportingText = "${look.message.length} of ${ReceiptLook.MAX_MESSAGE} letters",
                fieldModifier = Modifier.testTag("receipt_greeting_message")
            )
        }
    }
}

/** Sample receipt, drawn off the main thread each time [settings] change. */
@Composable
private fun ReceiptPreview(settings: AppSettingsEntity, modifier: Modifier = Modifier) {
    val preview by produceState<ImageBitmap?>(null, settings) {
        value = withContext(Dispatchers.Default) { DigitalReceiptGenerator.previewReceipt(settings).asImageBitmap() }
    }
    Box(modifier.width(220.dp).heightIn(min = 380.dp).clip(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
        preview?.let { Image(it, contentDescription = "Preview of your receipt", modifier = Modifier.fillMaxWidth().testTag("receipt_preview")) }
    }
}
