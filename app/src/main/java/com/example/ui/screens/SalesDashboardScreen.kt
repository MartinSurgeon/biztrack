package com.example.ui.screens

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettingsEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.ProductEntity
import com.example.data.model.SaleOrderEntity
import com.example.data.remote.SmsService
import com.example.ui.components.*
import com.example.ui.theme.AppTheme
import com.example.util.DigitalReceiptGenerator
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Space between the screen edge and what is on it. */
val SIDE = 20.dp
private const val RECENT_SALES = 6

enum class DateRangeFilter(val label: String) {
    ALL("All"),
    TODAY("Today"),
    THIS_WEEK("Week"),
    THIS_MONTH("Month")
}

enum class PaymentStatusFilter(val label: String) {
    ALL("All"),
    PAID("Paid"),
    PARTIAL("Partial"),
    UNPAID("Unpaid")
}

private fun startOfToday(): Long = Calendar.getInstance().apply {
    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
}.timeInMillis

/**
 * Money received since [start], for new sales and for older debts. Payments of a voided sale stay in the
 * records but don't count, and web sales without a customer have no payment record, so theirs is read from the sale.
 */
fun collectedSince(start: Long, orders: List<SaleOrderEntity>, payments: List<PaymentEntity>): Double {
    val orderIds = orders.mapTo(HashSet()) { it.id }
    val walkIns = orders.filter { it.timestamp >= start && it.customerId <= 0 }
    val walkInIds = walkIns.mapTo(HashSet()) { it.id }
    return walkIns.sumOf { it.amountPaid } + payments.filter { p ->
        val sale = p.saleOrderId ?: 0L
        p.timestamp >= start && (sale <= 0 || (sale in orderIds && sale !in walkInIds))
    }.sumOf { it.amount }
}

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 0..11 -> "Good morning"
    in 12..16 -> "Good afternoon"
    else -> "Good evening"
}

@Composable
fun SalesDashboardScreen(
    orders: List<SaleOrderEntity>,
    debtors: List<CustomerEntity>,
    totalDebt: Double,
    totalRevenue: Double,
    totalCollected: Double,
    customers: List<CustomerEntity>,
    payments: List<PaymentEntity>,
    settings: AppSettingsEntity,
    onNavigateToNewSale: () -> Unit,
    onNavigateToDebtors: () -> Unit,
    onNavigateToProducts: () -> Unit,
    onSelectOrderReceipt: (SaleOrderEntity) -> Unit,
    onSendSms: (SaleOrderEntity) -> Unit,
    onEditOrder: ((SaleOrderEntity) -> Unit)? = null,
    onVoidOrder: ((SaleOrderEntity) -> Unit)? = null,
    products: List<ProductEntity> = emptyList()
) {
    val context = LocalContext.current
    val currency = settings.currencySymbol
    var orderToVoid by remember { mutableStateOf<SaleOrderEntity?>(null) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedDateRange by remember { mutableStateOf(DateRangeFilter.ALL) }
    var selectedStatus by remember { mutableStateOf(PaymentStatusFilter.ALL) }

    val todayStart = remember(orders) { startOfToday() }
    val todayOrders = remember(orders, todayStart) { orders.filter { it.timestamp >= todayStart } }
    val collectedToday = remember(payments, orders, todayStart) { collectedSince(todayStart, orders, payments) }
    // Home stays short: the last few sales, until "See all" opens the search, the filters and every sale.
    var showAll by rememberSaveable { mutableStateOf(false) }
    var showCategorySales by rememberSaveable { mutableStateOf(false) }
    val lowStock = remember(products) { products.filter { it.stockQuantity <= it.minStockThreshold } }

    val filteredOrders = remember(orders, searchQuery, selectedDateRange, selectedStatus) {
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfToday()
        val startOfDay = cal.timeInMillis
        cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
        val startOfWeek = cal.timeInMillis
        cal.timeInMillis = startOfDay
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val startOfMonth = cal.timeInMillis
        val query = searchQuery.trim().lowercase()

        orders.filter { order ->
            val matchesSearch = query.isEmpty() ||
                order.customerName.lowercase().contains(query) ||
                order.invoiceNumber.lowercase().contains(query) ||
                order.customerPhone.contains(query) ||
                order.itemsJson.lowercase().contains(query) ||
                order.notes.lowercase().contains(query)
            val matchesDate = when (selectedDateRange) {
                DateRangeFilter.ALL -> true
                DateRangeFilter.TODAY -> order.timestamp >= startOfDay
                DateRangeFilter.THIS_WEEK -> order.timestamp >= startOfWeek
                DateRangeFilter.THIS_MONTH -> order.timestamp >= startOfMonth
            }
            val matchesStatus = selectedStatus == PaymentStatusFilter.ALL || order.paymentStatus == selectedStatus.name
            matchesSearch && matchesDate && matchesStatus
        }
    }

    val resetFilters = { searchQuery = ""; selectedDateRange = DateRangeFilter.ALL; selectedStatus = PaymentStatusFilter.ALL }
    val listedOrders = if (showAll) filteredOrders else orders.take(RECENT_SALES)

    LazyColumn(
        modifier = Modifier.fillMaxSize().screenBackground(),
        contentPadding = PaddingValues(top = 10.dp, bottom = 28.dp)
    ) {
        item {
            ScreenHeader(
                title = settings.businessName.ifBlank { "My Business" },
                eyebrow = greeting(),
                modifier = Modifier.padding(horizontal = SIDE).testTag("farm_header_card")
            )
        }

        item {
            FigureCards(
                totalRevenue = totalRevenue, totalCollected = totalCollected, totalDebt = totalDebt,
                debtors = debtors, customerCount = customers.size,
                todaySales = todayOrders.sumOf { it.totalAmount }, todayCount = todayOrders.size, collectedToday = collectedToday,
                currency = currency, onTotalClick = { showCategorySales = true }
            )
        }

        item {
            // Both tiles take the height of the taller one, even when a line wraps.
            Row(Modifier.padding(horizontal = SIDE).height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionTile("New sale", "Sell and send a receipt", AppIcons.Cart, MaterialTheme.colorScheme.primary,
                    Modifier.weight(1f).fillMaxHeight().testTag("dashboard_new_sale_button"), onNavigateToNewSale)
                ActionTile("Collect money",
                    when (debtors.size) { 0 -> "Nobody owes you"; 1 -> "1 customer owes you"; else -> "${debtors.size} customers owe you" },
                    AppIcons.Collect, AppTheme.status.danger,
                    Modifier.weight(1f).fillMaxHeight().testTag("dashboard_debtors_button"), onNavigateToDebtors)
            }
        }

        if (lowStock.isNotEmpty()) {
            item {
                val s = AppTheme.status
                Row(
                    Modifier.padding(start = SIDE, end = SIDE, top = 12.dp).fillMaxWidth().clip(RoundedCornerShape(18.dp))
                        .background(s.warningContainer).clickable(onClick = onNavigateToProducts).padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.Alert, contentDescription = null, tint = s.onWarningContainer, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("${lowStock.size} ${if (lowStock.size == 1) "product" else "products"} running low",
                        style = MaterialTheme.typography.titleSmall, color = s.onWarningContainer, modifier = Modifier.weight(1f))
                    Icon(AppIcons.ChevronRight, contentDescription = null, tint = s.onWarningContainer, modifier = Modifier.size(18.dp))
                }
            }
        }

        item {
            Column(Modifier.padding(start = SIDE, end = SIDE, top = 10.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = if (showAll) "All sales" else "Recent sales",
                    trailing = when { orders.isEmpty() -> null; showAll -> "Show less"; else -> "See all" },
                    onTrailingClick = { if (showAll) resetFilters(); showAll = !showAll }
                )
                if (showAll) {
                    SearchField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = "Customer, invoice or product",
                        modifier = Modifier.testTag("sales_search_input")
                    )
                    SegmentedControl(
                        options = DateRangeFilter.entries,
                        selected = selectedDateRange,
                        onSelect = { selectedDateRange = it },
                        label = { it.label }
                    )
                    ChipRow {
                        PaymentStatusFilter.entries.forEach { f ->
                            PillChip(
                                text = f.label,
                                selected = selectedStatus == f,
                                onClick = { selectedStatus = f },
                                count = if (f == PaymentStatusFilter.ALL) null else orders.count { it.paymentStatus == f.name }
                            )
                        }
                    }
                }
            }
        }

        when {
            orders.isEmpty() -> item {
                AppCard(Modifier.padding(horizontal = SIDE)) {
                    EmptyState(
                        icon = AppIcons.Cart,
                        title = "No sales yet",
                        message = "Record your first sale and it will show up here with its receipt.",
                        tone = Tone.PRIMARY,
                        actionText = "Start a sale",
                        onAction = onNavigateToNewSale
                    )
                }
            }
            listedOrders.isEmpty() -> item {
                AppCard(Modifier.padding(horizontal = SIDE)) {
                    EmptyState(
                        icon = AppIcons.Search,
                        title = "No matching sales",
                        message = "Try a different search, date range or payment status.",
                        actionText = "Clear filters",
                        onAction = resetFilters
                    )
                }
            }
            else -> itemsIndexed(listedOrders, key = { _, it -> it.id }) { index, order ->
                // One rounded surface around the whole list: only its first and last row have round corners.
                val top = if (index == 0) 22.dp else 0.dp
                val bottom = if (index == listedOrders.lastIndex) 22.dp else 0.dp
                Box(
                    Modifier.padding(horizontal = SIDE).raised(RoundedCornerShape(top, top, bottom, bottom), MaterialTheme.colorScheme.surface)
                        .padding(top = if (index == 0) 5.dp else 0.dp, bottom = if (index == listedOrders.lastIndex) 5.dp else 0.dp)
                ) {
                    SaleRow(
                        order = order,
                        settings = settings,
                        isToday = order.timestamp >= todayStart,
                        onClickReceipt = { onSelectOrderReceipt(order) },
                        onWhatsAppShare = {
                            val phone = order.customerWhatsapp.ifBlank { order.customerPhone }
                            val imageFile = DigitalReceiptGenerator.generateReceiptBitmap(context, order, settings)
                            if (imageFile != null) {
                                DigitalReceiptGenerator.shareDigitalFile(
                                    context = context,
                                    file = imageFile,
                                    mimeType = "image/png",
                                    captionText = "Receipt #${order.invoiceNumber} from ${settings.businessName}",
                                    recipientPhone = phone,
                                    preferWhatsApp = true
                                )
                            } else {
                                SmsService.shareViaWhatsApp(context, phone, Formatters.buildWhatsAppReceipt(order, settings))
                            }
                        },
                        onSendSms = { onSendSms(order) },
                        onEditOrder = onEditOrder?.let { { it(order) } },
                        onVoidOrder = onVoidOrder?.let { { orderToVoid = order } }
                    )
                }
            }
        }
    }

    if (showCategorySales) CategorySalesSheet(orders, products, customers, currency, onDismiss = { showCategorySales = false })

    val target = orderToVoid
    if (target != null && onVoidOrder != null) {
        val debtMsg = if (target.balanceDue > 0) "\n• Reverse the customer's balance of ${Formatters.formatCurrency(target.balanceDue, currency)}" else ""
        ConfirmationDialog(
            title = "Void this sale?",
            message = "Invoice #${target.invoiceNumber} for ${target.customerName} will be removed.\n\n• Return all items to stock$debtMsg",
            confirmButtonText = "Void sale",
            cancelButtonText = "Keep",
            isDestructive = true,
            onConfirm = {
                orderToVoid = null
                onVoidOrder(target)
            },
            onDismiss = { orderToVoid = null }
        )
    }
}

/** The three cards you swipe through: all sales (tap it for sales by category, period and client), money owed, and today. */
@Composable
private fun FigureCards(
    totalRevenue: Double, totalCollected: Double, totalDebt: Double,
    debtors: List<CustomerEntity>, customerCount: Int,
    todaySales: Double, todayCount: Int, collectedToday: Double,
    currency: String, onTotalClick: () -> Unit
) {
    val shown = figuresShown()
    val money = { amount: Double -> if (shown) Formatters.formatCurrency(amount, currency) else maskedAmount(currency) }
    val pager = rememberPagerState { 3 }
    Column {
        HorizontalPager(
            state = pager,
            contentPadding = PaddingValues(start = SIDE, end = 44.dp),
            pageSpacing = 12.dp,
            beyondViewportPageCount = 2,
            modifier = Modifier.padding(top = 8.dp).testTag("debt_hero_card")
        ) { page ->
            when (page) {
                0 -> ColorCard(CardSkin.VIOLET, "Total sales", money(totalRevenue), !shown,
                    listOf(CardFact("Collected", money(totalCollected), !shown), CardFact("Owed to you", money(totalDebt), !shown)),
                    Modifier.testTag("total_sales_card"), minHeight = 192.dp, eyeTag = "figures_toggle",
                    onClick = onTotalClick, onClickLabel = "See category sales")
                1 -> OwedCard(totalDebt, debtors, customerCount, currency, minHeight = 192.dp)
                else -> ColorCard(CardSkin.GREEN, "Sales today", money(todaySales), !shown,
                    listOf(CardFact("Sales", todayCount.toString()), CardFact("Collected today", money(collectedToday), !shown)), minHeight = 192.dp)
            }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
            repeat(3) { i ->
                val on = pager.currentPage == i
                val width by animateDpAsState(if (on) 20.dp else 7.dp, label = "dot")
                Box(Modifier.size(width, 7.dp).clip(CircleShape).background(
                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)))
            }
        }
    }
}

/** Money customers owe, on Home and at the top of Customers. */
@Composable
fun OwedCard(totalDebt: Double, debtors: List<CustomerEntity>, customerCount: Int, currency: String, modifier: Modifier = Modifier, minHeight: Dp = 158.dp) {
    val shown = figuresShown()
    val largest = debtors.maxByOrNull { it.currentBalance }
    ColorCard(
        CardSkin.ORANGE, "Owed to you", if (shown) Formatters.formatCurrency(totalDebt, currency) else maskedAmount(currency), !shown,
        listOfNotNull(
            CardFact("Customers owing", "${debtors.size} of $customerCount"),
            largest?.let {
                val name = it.name.trim().substringBefore(' ')
                CardFact("Largest", if (shown) "$name, ${Formatters.formatCurrency(it.currentBalance, "").trim()}" else name)
            }
        ),
        modifier, minHeight
    )
}

@Composable
private fun ActionTile(title: String, note: String, icon: ImageVector, iconColor: Color, modifier: Modifier, onClick: () -> Unit) {
    AppCard(onClick = onClick, modifier = modifier) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(24.dp))
        Spacer(Modifier.height(12.dp))
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
        Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

fun formatQty(qty: Double): String = if (qty % 1.0 == 0.0) qty.toInt().toString() else qty.toString()

/** One sale in the list. Tapping it opens the receipt; everything else is in the three-dot menu. */
@Composable
fun SaleRow(
    order: SaleOrderEntity,
    settings: AppSettingsEntity,
    isToday: Boolean,
    onClickReceipt: () -> Unit,
    onWhatsAppShare: () -> Unit,
    onSendSms: () -> Unit,
    onEditOrder: (() -> Unit)? = null,
    onVoidOrder: (() -> Unit)? = null
) {
    val itemCount = remember(order.itemsJson) { Formatters.parseCartItems(order.itemsJson).size }
    val c = MaterialTheme.colorScheme
    val time = remember(order.timestamp, isToday) { SimpleDateFormat(if (isToday) "HH:mm" else "d MMM yyyy", Locale.getDefault()).format(Date(order.timestamp)) }

    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClickReceipt).padding(start = 14.dp, top = 8.dp, bottom = 8.dp)
            .testTag("sale_order_card_${order.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Avatar(order.customerName, size = 44.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(order.customerName, style = MaterialTheme.typography.titleSmall, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("$time, $itemCount ${if (itemCount == 1) "item" else "items"}",
                style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            Text(Formatters.formatCurrency(order.totalAmount, settings.currencySymbol), style = MaterialTheme.typography.titleSmall, color = c.onSurface)
            val owes = order.balanceDue > 0
            Text(if (owes) "Owes ${Formatters.formatCurrency(order.balanceDue, "").trim()}" else "Paid",
                style = MaterialTheme.typography.bodySmall, color = if (owes) AppTheme.status.danger else AppTheme.status.success)
        }
        RowMenu("More for sale ${order.invoiceNumber}", Modifier.width(40.dp).testTag("sale_menu_${order.id}")) { close ->
            RowMenuItem("Share on WhatsApp", Icons.Outlined.Share, { close(); onWhatsAppShare() }, Modifier.testTag("whatsapp_order_button_${order.id}"))
            RowMenuItem("Send SMS", AppIcons.Message, { close(); onSendSms() }, Modifier.testTag("sms_order_button_${order.id}"))
            if (onEditOrder != null) RowMenuItem("Edit sale", Icons.Outlined.Edit, { close(); onEditOrder() }, Modifier.testTag("edit_order_button_${order.id}"))
            if (onVoidOrder != null) RowMenuItem("Void sale", Icons.Outlined.Delete, { close(); onVoidOrder() }, Modifier.testTag("void_order_button_${order.id}"), danger = true)
        }
    }
}
