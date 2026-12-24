package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.CustomerEntity
import com.example.data.model.ProductCategory
import com.example.data.model.ProductEntity
import com.example.data.model.SaleOrderEntity
import com.example.ui.theme.AppTheme
import com.example.util.Formatters
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToLong

enum class CategorySalesPeriod(val label: String) {
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    QUARTERLY("Quarterly")
}

data class PeriodRange(
    val startMs: Long,
    val endMs: Long,
    val label: String
)

data class ClientFilterOption(
    val key: String,
    val label: String,
    val customerId: Long? = null,
    val fallbackName: String? = null
) {
    companion object {
        val ALL = ClientFilterOption(key = "all", label = "All clients")
    }
}

data class CategorySaleRow(
    val categoryKey: String,
    val categoryLabel: String,
    val totalQuantity: Double,
    val totalAmount: Double,
    val orderCount: Int,
    val unitBreakdown: List<Pair<String, Double>>
)

data class CategorySalesSummary(
    val period: CategorySalesPeriod,
    val range: PeriodRange,
    val clientLabel: String,
    val totalUnitsSold: Double,
    val totalRevenue: Double,
    val matchingOrderCount: Int,
    val rows: List<CategorySaleRow>
)

/** Clean quantity display without trailing zeros (rounds fractional noise to 2 decimals). */
fun formatCategoryQty(qty: Double): String {
    val rounded = (qty * 100.0).roundToLong() / 100.0
    if (abs(rounded - rounded.toLong()) < 1e-6) return rounded.toLong().toString()
    val s = String.format(Locale.US, "%.2f", rounded).trimEnd('0').trimEnd('.')
    return s
}

/** Formats mixed unit counts such as "12 Bottle · 2 Bag". */
fun formatUnitSummary(breakdown: List<Pair<String, Double>>): String {
    if (breakdown.isEmpty()) return ""
    return breakdown.joinToString(" · ") { (unit, qty) ->
        if (unit.isBlank()) formatCategoryQty(qty) else "${formatCategoryQty(qty)} $unit"
    }
}

/**
 * Computes exact calendar boundaries for [period] shifted by [offset] (0 = current,
 * -1 = previous, etc.). Weeks start on Monday to match ISO weeks and the web dashboard.
 */
fun computePeriodRange(
    period: CategorySalesPeriod,
    offset: Int = 0,
    nowMillis: Long = System.currentTimeMillis(),
    timeZone: TimeZone = TimeZone.getDefault(),
    locale: Locale = Locale.getDefault()
): PeriodRange {
    fun resetTime(cal: Calendar) {
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
    }

    val start = Calendar.getInstance(timeZone, locale).apply {
        firstDayOfWeek = Calendar.MONDAY
        timeInMillis = nowMillis
        resetTime(this)
    }
    val end = start.clone() as Calendar

    val label = when (period) {
        CategorySalesPeriod.DAILY -> {
            start.add(Calendar.DAY_OF_YEAR, offset)
            end.timeInMillis = start.timeInMillis
            end.add(Calendar.DAY_OF_YEAR, 1)
            val dateText = SimpleDateFormat("d MMM yyyy", locale).apply { this.timeZone = timeZone }.format(start.time)
            when (offset) {
                0 -> "Today · $dateText"
                -1 -> "Yesterday · $dateText"
                else -> dateText
            }
        }
        CategorySalesPeriod.WEEKLY -> {
            val dow = start.get(Calendar.DAY_OF_WEEK)
            val daysFromMonday = (dow - Calendar.MONDAY + 7) % 7
            start.add(Calendar.DAY_OF_YEAR, -daysFromMonday + offset * 7)
            end.timeInMillis = start.timeInMillis
            end.add(Calendar.DAY_OF_YEAR, 7)
            val lastDay = (end.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
            val startFmt = SimpleDateFormat(
                if (start.get(Calendar.MONTH) == lastDay.get(Calendar.MONTH)) "d" else "d MMM",
                locale
            ).apply { this.timeZone = timeZone }
            val endFmt = SimpleDateFormat("d MMM yyyy", locale).apply { this.timeZone = timeZone }
            val span = "${startFmt.format(start.time)}–${endFmt.format(lastDay.time)}"
            if (offset == 0) "This week · $span" else span
        }
        CategorySalesPeriod.MONTHLY -> {
            start.set(Calendar.DAY_OF_MONTH, 1)
            start.add(Calendar.MONTH, offset)
            end.timeInMillis = start.timeInMillis
            end.add(Calendar.MONTH, 1)
            SimpleDateFormat("MMMM yyyy", locale).apply { this.timeZone = timeZone }.format(start.time)
        }
        CategorySalesPeriod.QUARTERLY -> {
            val currentQuarterStartMonth = (start.get(Calendar.MONTH) / 3) * 3
            start.set(Calendar.DAY_OF_MONTH, 1)
            start.set(Calendar.MONTH, currentQuarterStartMonth)
            start.add(Calendar.MONTH, offset * 3)
            end.timeInMillis = start.timeInMillis
            end.add(Calendar.MONTH, 3)
            val q = (start.get(Calendar.MONTH) / 3) + 1
            val year = start.get(Calendar.YEAR)
            val qMonths = when (q) {
                1 -> "Jan–Mar"
                2 -> "Apr–Jun"
                3 -> "Jul–Sep"
                else -> "Oct–Dec"
            }
            "Q$q $year ($qMonths)"
        }
    }

    return PeriodRange(startMs = start.timeInMillis, endMs = end.timeInMillis, label = label)
}

/** Builds the client dropdown options: All clients, saved customers, plus any walk-in names from orders. */
fun buildClientFilterOptions(
    customers: List<CustomerEntity>,
    orders: List<SaleOrderEntity>
): List<ClientFilterOption> {
    val savedIds = customers.map { it.id }.toSet()
    val savedOptions = customers
        .distinctBy { it.id }
        .sortedBy { it.name.lowercase(Locale.ROOT) }
        .map { ClientFilterOption(key = "id:${it.id}", label = it.name.ifBlank { "Customer #${it.id}" }, customerId = it.id) }

    val extraOrders = orders.filter { it.customerId <= 0L || it.customerId !in savedIds }
    val extraByName = linkedMapOf<String, ClientFilterOption>()
    extraOrders.forEach { order ->
        val display = order.customerName.trim().ifBlank { "Walk-in customer" }
        val norm = display.lowercase(Locale.ROOT)
        if (norm !in extraByName) {
            extraByName[norm] = ClientFilterOption(key = "name:$norm", label = display, fallbackName = norm)
        }
    }

    return buildList {
        add(ClientFilterOption.ALL)
        addAll(savedOptions)
        addAll(extraByName.values.sortedBy { it.label.lowercase(Locale.ROOT) })
    }
}

/** Aggregates quantities, unit breakdowns, order counts, and revenue per category for a period and client. */
fun summarizeCategorySales(
    orders: List<SaleOrderEntity>,
    products: List<ProductEntity>,
    period: CategorySalesPeriod,
    range: PeriodRange,
    client: ClientFilterOption = ClientFilterOption.ALL,
    savedCustomerIds: Set<Long> = emptySet()
): CategorySalesSummary {
    val productsById = products.associateBy { it.id }

    val matchingOrders = orders.filter { order ->
        val inPeriod = order.timestamp >= range.startMs && order.timestamp < range.endMs
        val matchesClient = when {
            client.key == ClientFilterOption.ALL.key -> true
            client.customerId != null -> order.customerId == client.customerId
            client.fallbackName != null -> {
                val isExtra = order.customerId <= 0L || order.customerId !in savedCustomerIds
                val norm = order.customerName.trim().ifBlank { "Walk-in customer" }.lowercase(Locale.ROOT)
                isExtra && norm == client.fallbackName
            }
            else -> true
        }
        inPeriod && matchesClient
    }

    class MutableBucket(
        val key: String,
        val label: String,
        var totalQuantity: Double = 0.0,
        var totalAmount: Double = 0.0,
        val orderIds: MutableSet<Long> = mutableSetOf(),
        val units: MutableMap<String, Double> = linkedMapOf()
    )

    val buckets = linkedMapOf<String, MutableBucket>()
    var totalUnits = 0.0
    var totalRevenue = 0.0

    matchingOrders.forEachIndexed { orderIdx, order ->
        val items = Formatters.parseCartItems(order.itemsJson)
        val orderToken = if (order.id != 0L) order.id else -(orderIdx.toLong() + 1L)
        if (items.isEmpty()) return@forEachIndexed
        items.forEach { item ->
            val rawCat = item.category.trim()
                .ifBlank { productsById[item.productId]?.category?.trim().orEmpty() }
                .ifBlank { ProductCategory.GENERAL.name }
            val canonicalKey = ProductCategory.fromKey(rawCat)?.name ?: rawCat
            val bucketId = canonicalKey.lowercase(Locale.ROOT)
            val bucket = buckets.getOrPut(bucketId) {
                MutableBucket(key = canonicalKey, label = ProductCategory.labelFor(canonicalKey))
            }
            val qty = item.quantity
            val lineAmt = if (item.lineTotal != 0.0 || item.unitPrice == 0.0) item.lineTotal else qty * item.unitPrice
            bucket.totalQuantity += qty
            bucket.totalAmount += lineAmt
            bucket.orderIds.add(orderToken)
            val unitKey = item.unit.trim()
            bucket.units[unitKey] = (bucket.units[unitKey] ?: 0.0) + qty
            totalUnits += qty
            totalRevenue += lineAmt
        }
    }

    val rows = buckets.values
        .map { b ->
            CategorySaleRow(
                categoryKey = b.key,
                categoryLabel = b.label,
                totalQuantity = b.totalQuantity,
                totalAmount = b.totalAmount,
                orderCount = b.orderIds.size,
                unitBreakdown = b.units.entries
                    .filter { it.value > 0.0 }
                    .sortedByDescending { it.value }
                    .map { it.key to it.value }
            )
        }
        .sortedWith(
            compareByDescending<CategorySaleRow> { it.totalQuantity }
                .thenByDescending { it.totalAmount }
                .thenBy { it.categoryLabel.lowercase(Locale.ROOT) }
        )

    return CategorySalesSummary(
        period = period,
        range = range,
        clientLabel = client.label,
        totalUnitsSold = totalUnits,
        totalRevenue = totalRevenue,
        matchingOrderCount = matchingOrders.size,
        rows = rows
    )
}

/** Category sales over Home, opened by tapping "Total sales". */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategorySalesSheet(
    orders: List<SaleOrderEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    currency: String,
    onDismiss: () -> Unit
) {
    val c = MaterialTheme.colorScheme
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = c.background,
        dragHandle = null, // part of the content below, so the grain runs behind it too
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        // Always the same height, so the period buttons don't move when a period has more or fewer categories.
        Column(Modifier.fillMaxWidth().fillMaxHeight(0.92f).grain().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 24.dp)) {
            BottomSheetDefaults.DragHandle(Modifier.align(Alignment.CenterHorizontally))
            Text("Category sales", style = MaterialTheme.typography.headlineSmall, color = c.onBackground)
            Text("How much you sold in each category", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            CategorySalesCard(orders, products, customers, currency)
        }
    }
}

/** Units and value sold per category. The sheet around it supplies the title. */
@Composable
fun CategorySalesCard(
    orders: List<SaleOrderEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    currency: String,
    modifier: Modifier = Modifier
) {
    val c = MaterialTheme.colorScheme
    val context = LocalContext.current
    val shown = figuresShown()

    var selectedPeriod by remember { mutableStateOf(CategorySalesPeriod.MONTHLY) }
    var periodOffset by remember { mutableIntStateOf(0) }
    var selectedClientKey by remember { mutableStateOf(ClientFilterOption.ALL.key) }
    var clientMenuExpanded by remember { mutableStateOf(false) }

    val clientOptions = remember(customers, orders) { buildClientFilterOptions(customers, orders) }
    val selectedClient = clientOptions.firstOrNull { it.key == selectedClientKey } ?: ClientFilterOption.ALL
    val savedCustomerIds = remember(customers) { customers.map { it.id }.toSet() }

    val range = remember(selectedPeriod, periodOffset) {
        computePeriodRange(selectedPeriod, periodOffset)
    }
    val summary = remember(orders, products, selectedPeriod, range, selectedClient, savedCustomerIds) {
        summarizeCategorySales(orders, products, selectedPeriod, range, selectedClient, savedCustomerIds)
    }
    val maxQty = summary.rows.maxOfOrNull { it.totalQuantity }?.coerceAtLeast(1.0) ?: 1.0

    AppCard(
        modifier = modifier.testTag("category_sales_card"),
        contentPadding = PaddingValues(16.dp)
    ) {
        // Header + period navigation
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(range.label, style = MaterialTheme.typography.titleMedium, color = c.onSurface, modifier = Modifier.weight(1f))
            IconButton(
                onClick = { periodOffset -= 1 },
                modifier = Modifier.size(34.dp).testTag("category_period_prev")
            ) {
                Icon(Icons.Outlined.ChevronLeft, contentDescription = "Previous period", tint = c.onSurface)
            }
            IconButton(
                onClick = { if (periodOffset < 0) periodOffset += 1 },
                enabled = periodOffset < 0,
                modifier = Modifier.size(34.dp).testTag("category_period_next")
            ) {
                Icon(
                    Icons.Outlined.ChevronRight,
                    contentDescription = "Next period",
                    tint = if (periodOffset < 0) c.onSurface else c.onSurfaceVariant.copy(alpha = 0.35f)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Period selector
        SegmentedControl(
            options = CategorySalesPeriod.entries,
            selected = selectedPeriod,
            onSelect = {
                selectedPeriod = it
                periodOffset = 0
            },
            label = { it.label }
        )

        Spacer(Modifier.height(10.dp))

        // Client selector dropdown
        Box(Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surfaceVariant.copy(alpha = if (AppTheme.status.isDark) 0.7f else 0.9f))
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(12.dp))
                    .clickable { clientMenuExpanded = true }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .testTag("category_client_filter"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Client: ${selectedClient.label}",
                    style = MaterialTheme.typography.labelLarge,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(Icons.Outlined.ArrowDropDown, contentDescription = "Choose client", tint = c.onSurfaceVariant)
            }

            DropdownMenu(
                expanded = clientMenuExpanded,
                onDismissRequest = { clientMenuExpanded = false }
            ) {
                clientOptions.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                option.label,
                                fontWeight = if (option.key == selectedClient.key) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = if (option.key == selectedClient.key) {
                            { Icon(Icons.Outlined.Check, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp)) }
                        } else null,
                        onClick = {
                            selectedClientKey = option.key
                            clientMenuExpanded = false
                        }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Summary strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(c.surfaceVariant)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Total sold", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                Text(
                    "${formatCategoryQty(summary.totalUnitsSold)} ${if (abs(summary.totalUnitsSold - 1.0) < 1e-6) "unit" else "units"}",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${summary.matchingOrderCount} ${if (summary.matchingOrderCount == 1) "sale" else "sales"} · ${summary.rows.size} ${if (summary.rows.size == 1) "category" else "categories"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = c.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { FigurePrivacy.toggle(context) }
                    .testTag("category_value_toggle"),
                horizontalAlignment = Alignment.End
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Value", style = MaterialTheme.typography.labelMedium, color = c.onSurfaceVariant)
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (shown) AppIcons.EyeOff else AppIcons.Eye,
                        contentDescription = if (shown) "Hide amounts" else "Show amounts",
                        tint = c.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    if (shown) Formatters.formatCurrency(summary.totalRevenue, currency) else maskedAmount(currency),
                    style = MaterialTheme.typography.titleMedium,
                    color = c.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.maskedSemantics(!shown)
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        if (summary.rows.isEmpty()) {
            Text(
                "No category sales for ${selectedClient.label} in this period.",
                style = MaterialTheme.typography.bodySmall,
                color = c.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                summary.rows.forEachIndexed { idx, row ->
                    if (idx > 0) HairlineDivider()
                    val sharePct = if (summary.totalUnitsSold > 0.0) {
                        ((row.totalQuantity / summary.totalUnitsSold) * 100.0).roundToLong().coerceIn(0, 100)
                    } else 0L
                    val barFraction = (row.totalQuantity / maxQty).toFloat().coerceIn(0.03f, 1f)
                    val unitText = formatUnitSummary(row.unitBreakdown)

                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                row.categoryLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = c.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "${formatCategoryQty(row.totalQuantity)} sold",
                                style = MaterialTheme.typography.titleSmall,
                                color = c.onSurface
                            )
                        }
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(50))
                                .background(c.surfaceVariant)
                        ) {
                            Box(
                                Modifier
                                    .fillMaxWidth(barFraction)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(50))
                                    .background(c.primary)
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            val leftMeta = buildList {
                                if (unitText.isNotBlank()) add(unitText)
                                add("$sharePct%")
                                add("${row.orderCount} ${if (row.orderCount == 1) "order" else "orders"}")
                            }.joinToString(" · ")
                            Text(
                                leftMeta,
                                style = MaterialTheme.typography.bodySmall,
                                color = c.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (shown) Formatters.formatCurrency(row.totalAmount, currency) else maskedAmount(currency),
                                style = MaterialTheme.typography.labelLarge,
                                color = c.onSurfaceVariant,
                                modifier = Modifier.maskedSemantics(!shown)
                            )
                        }
                    }
                }
            }
        }
    }
}
