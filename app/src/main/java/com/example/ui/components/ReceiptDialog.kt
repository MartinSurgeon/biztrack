package com.example.ui.components

import android.widget.Toast
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.AppSettingsEntity
import com.example.data.model.SaleOrderEntity
import com.example.data.remote.SmsService
import com.example.ui.theme.AppTheme
import com.example.ui.theme.WhatsAppSolid
import com.example.util.DigitalReceiptGenerator
import com.example.util.Formatters
import com.example.util.ReceiptLook
import com.example.util.SantaHat
import com.example.util.logoInitials
import com.example.util.receiptLook
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class ShareFormat(val label: String) { IMAGE("Image"), PDF("PDF"), TEXT("Text") }

@Composable
fun ReceiptDialog(
    order: SaleOrderEntity,
    settings: AppSettingsEntity,
    onDismiss: () -> Unit,
    onSendSms: (SaleOrderEntity) -> Unit,
    onEditOrder: ((SaleOrderEntity) -> Unit)? = null,
    onRecordPayment: ((SaleOrderEntity) -> Unit)? = null,
    onToggleSeasonalGreeting: ((Boolean) -> Unit)? = null
) {
    val context = LocalContext.current
    val items = remember(order.itemsJson) { Formatters.parseCartItems(order.itemsJson) }
    var format by remember { mutableStateOf(ShareFormat.IMAGE) }
    val targetPhone = order.customerWhatsapp.ifBlank { order.customerPhone }
    val cur = settings.currencySymbol
    val c = MaterialTheme.colorScheme
    val look = settings.receiptLook()
    val owing = order.balanceDue > 0.009
    fun money(amount: Double) = Formatters.formatCurrency(amount, cur)

    fun share(viaWhatsApp: Boolean) {
        when (format) {
            ShareFormat.IMAGE -> {
                val file = DigitalReceiptGenerator.generateReceiptBitmap(context, order, settings)
                if (file == null) Toast.makeText(context, "Could not create the receipt image", Toast.LENGTH_SHORT).show()
                else DigitalReceiptGenerator.shareDigitalFile(context, file, "image/png",
                    "Receipt #${order.invoiceNumber} from ${settings.businessName}", targetPhone, viaWhatsApp)
            }
            ShareFormat.PDF -> {
                val file = DigitalReceiptGenerator.generateReceiptPdf(context, order, settings)
                if (file == null) Toast.makeText(context, "Could not create the PDF", Toast.LENGTH_SHORT).show()
                else DigitalReceiptGenerator.shareDigitalFile(context, file, "application/pdf",
                    "Receipt #${order.invoiceNumber} from ${settings.businessName}", targetPhone, viaWhatsApp)
            }
            ShareFormat.TEXT -> SmsService.shareViaWhatsApp(context, targetPhone, Formatters.buildWhatsAppReceipt(order, settings))
        }
    }

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.Center) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .raised(RoundedCornerShape(28.dp), c.surface)
                    .clip(RoundedCornerShape(28.dp))
                    .testTag("receipt_dialog_card")
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                // Title bar
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Receipt", style = MaterialTheme.typography.headlineSmall, color = c.onSurface)
                        Text("#${order.invoiceNumber}", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (onEditOrder != null) {
                        CircleIconButton(Icons.Outlined.Edit, "Edit invoice", { onDismiss(); onEditOrder(order) },
                            modifier = Modifier.testTag("receipt_edit_invoice_button"))
                        Spacer(Modifier.width(8.dp))
                    }
                    CircleIconButton(Icons.Outlined.Close, "Close receipt", onDismiss, modifier = Modifier.testTag("close_receipt_button"))
                }

                Spacer(Modifier.height(16.dp))

                // Ticket: same structure and colour as the shared image/PDF.
                TicketHeader(settings, look)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp))
                        .background(c.surfaceVariant.copy(alpha = if (AppTheme.status.isDark) 0.6f else 0.7f))
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Total", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Text(money(order.totalAmount), style = MaterialTheme.typography.headlineLarge, color = c.onSurface, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(6.dp))
                    when {
                        !owing -> TicketPill("Paid", Color(look.color.tint), Color(look.color.onTint))
                        order.amountPaid > 0.009 -> TicketPill("Part paid · ${money(order.balanceDue)} due", c.onSurface, c.surface)
                        else -> TicketPill("Unpaid", c.onSurface, c.surface)
                    }

                    DashedDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        SummaryLine("Date", SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(order.timestamp)))
                        SummaryLine("Customer", order.customerName.ifBlank { "Walk-in customer" })
                        SummaryLine("Payment", methodLabel(order.paymentMethod))
                    }

                    DashedDivider()

                    items.forEachIndexed { i, item ->
                        if (i > 0) Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f)) {
                                Text(item.productName, style = MaterialTheme.typography.titleSmall, color = c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${formatItemQty(item.quantity)} × ${Formatters.formatCurrency(item.unitPrice, cur)}" + if (item.unit.isNotBlank()) " / ${item.unit}" else "",
                                    style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(Formatters.formatCurrency(item.lineTotal, cur), style = MaterialTheme.typography.titleSmall, color = c.onSurface)
                        }
                    }

                    if (items.isNotEmpty()) DashedDivider()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (order.discountAmount > 0.009) {
                            SummaryLine("Subtotal", money(items.sumOf { it.lineTotal }))
                            SummaryLine("Discount", "− ${money(order.discountAmount)}")
                        }
                        SummaryLine("Total", money(order.totalAmount), emphasize = true)
                        SummaryLine("Paid", money(order.amountPaid))
                    }

                    if (owing) {
                        Spacer(Modifier.height(14.dp))
                        PayBlock(money(order.balanceDue), settings.momoPaymentDetails)
                    }

                    Spacer(Modifier.height(18.dp))
                    look.greeting?.let {
                        // The receipt colour is too dark for a dark ticket, so it is lightened there.
                        val color = Color(look.color.argb).let { accent -> if (AppTheme.status.isDark) lerp(accent, Color.White, 0.6f) else accent }
                        Text(it, fontFamily = FontFamily.Cursive, fontWeight = FontWeight.Bold, fontSize = if (it.length > 24) 21.sp else 28.sp,
                            lineHeight = 30.sp, color = color, textAlign = TextAlign.Center, modifier = Modifier.testTag("receipt_greeting"))
                        Spacer(Modifier.height(4.dp))
                    }
                    Text("Thank YOU for choosing OUR PRODUCT.", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant, textAlign = TextAlign.Center)
                }

                if (onToggleSeasonalGreeting != null) {
                    Spacer(Modifier.height(8.dp))
                    ListRow(
                        "Seasonal greeting",
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .toggleable(look.greetingOn, role = Role.Switch, onValueChange = onToggleSeasonalGreeting)
                            .testTag("seasonal_greeting_switch"),
                        subtitle = "“${look.wording}” on all receipts. Change the wording in Settings.",
                        icon = Icons.Outlined.Celebration,
                        trailing = { Switch(look.greetingOn, onCheckedChange = null) }
                    )
                }

                if (owing && onRecordPayment != null) {
                    Spacer(Modifier.height(12.dp))
                    AppButton(
                        "Record a payment", { onRecordPayment(order) }, variant = ButtonVariant.SUCCESS, icon = Icons.Outlined.Payments,
                        modifier = Modifier.fillMaxWidth().testTag("receipt_record_installment_button")
                    )
                }

                Spacer(Modifier.height(16.dp))
                Caption("Send as")
                Spacer(Modifier.height(8.dp))
                SegmentedControl(ShareFormat.entries, format, { format = it }, label = { it.label })

                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { share(viaWhatsApp = true) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag(
                            when (format) {
                                ShareFormat.IMAGE -> "share_digital_image_whatsapp_button"
                                ShareFormat.PDF -> "share_pdf_invoice_button"
                                ShareFormat.TEXT -> "share_whatsapp_receipt_button"
                            }
                        ),
                    colors = ButtonDefaults.buttonColors(containerColor = WhatsAppSolid, contentColor = Color.White),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Outlined.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Send on WhatsApp", style = MaterialTheme.typography.labelLarge)
                }

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppButton("SMS", { onSendSms(order) }, variant = ButtonVariant.SECONDARY, icon = Icons.Outlined.Sms, height = 46.dp,
                        modifier = Modifier.weight(1f).testTag("send_sms_receipt_button"))
                    AppButton("Other apps", { if (format == ShareFormat.TEXT) format = ShareFormat.IMAGE; share(viaWhatsApp = false) },
                        variant = ButtonVariant.SECONDARY, icon = Icons.Outlined.Share, height = 46.dp, modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/** Logo and business details on the receipt colour: the same in light and dark mode, like the shared image. */
@Composable
private fun TicketHeader(settings: AppSettingsEntity, look: ReceiptLook) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
            .background(Color(look.color.argb))
            .padding(start = 16.dp, end = 16.dp, top = if (look.santaHat) 34.dp else 18.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(48.dp)
                .drawWithContent {
                    drawContent()
                    if (look.santaHat) drawIntoCanvas { SantaHat.draw(it.nativeCanvas, center.x, center.y, size.minDimension / 2) }
                }
                .background(Color(look.color.tint), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(logoInitials(settings.businessName), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color(look.color.argb))
        }
        Spacer(Modifier.height(8.dp))
        Text(settings.businessName, style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        val contact = listOf(settings.businessPhone, settings.businessLocation).filter { it.isNotBlank() }.joinToString(" · ")
        if (contact.isNotBlank()) Text(contact, style = MaterialTheme.typography.bodySmall, color = Color.White, textAlign = TextAlign.Center,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun TicketPill(text: String, background: Color, color: Color) {
    Text(text, style = MaterialTheme.typography.labelMedium, color = color,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(background).padding(horizontal = 12.dp, vertical = 5.dp))
}

/** What is owed and how to pay it: the only solid block in the ticket, because it is the only thing left to do. */
@Composable
private fun PayBlock(amount: String, howToPay: String) {
    val c = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.onSurface).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Balance due", style = MaterialTheme.typography.titleSmall, color = c.surface, modifier = Modifier.weight(1f))
            Text(amount, style = MaterialTheme.typography.titleLarge, color = c.surface)
        }
        if (howToPay.isNotBlank()) {
            HorizontalDivider(Modifier.padding(vertical = 10.dp), thickness = 1.dp, color = c.surface.copy(alpha = 0.2f))
            Text("How to pay", style = MaterialTheme.typography.bodySmall, color = c.surface.copy(alpha = 0.8f))
            Text(howToPay, style = MaterialTheme.typography.titleSmall, color = c.surface)
        }
    }
}

/** Dashed tear line, echoing the perforation on the shared receipt. */
@Composable
private fun DashedDivider() {
    val color = MaterialTheme.colorScheme.outline
    Canvas(Modifier.fillMaxWidth().padding(vertical = 14.dp).height(1.dp)) {
        drawLine(color, Offset(0f, 0f), Offset(size.width, 0f), strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 4.dp.toPx())))
    }
}

private fun formatItemQty(q: Double) = if (q % 1.0 == 0.0) q.toInt().toString() else q.toString()

private fun methodLabel(method: String) = when (method.uppercase()) {
    "CASH" -> "Cash"
    "MOMO" -> "Mobile money"
    "BANK_TRANSFER", "BANK" -> "Bank"
    else -> method.lowercase().replaceFirstChar { it.uppercase() }
}

