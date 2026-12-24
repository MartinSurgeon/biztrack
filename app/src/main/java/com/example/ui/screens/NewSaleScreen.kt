package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.*
import com.example.ui.components.*
import com.example.ui.theme.AppTheme
import com.example.ui.theme.Palette
import com.example.ui.viewmodel.FarmViewModel
import com.example.util.Formatters

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewSaleScreen(
    viewModel: FarmViewModel,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    settings: AppSettingsEntity,
    cart: Map<Long, CartItem>,
    cartTotal: Double,
    onSaleCompleted: (SaleOrderEntity) -> Unit
) {
    val currency = settings.currencySymbol
    var selectedCategoryFilter by remember { mutableStateOf("ALL") }
    var productQuery by remember { mutableStateOf("") }
    var showCustomerPicker by remember { mutableStateOf(false) }
    var showClearCartConfirm by remember { mutableStateOf(false) }
    var showPayment by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf(false) }
    var showWhatsappField by remember { mutableStateOf(false) }

    val customerName by viewModel.customCustomerName.collectAsState()
    val customerPhone by viewModel.customCustomerPhone.collectAsState()
    val customerWhatsapp by viewModel.customCustomerWhatsapp.collectAsState()
    val discountInput by viewModel.discountInput.collectAsState()
    val amountPaidInput by viewModel.amountPaidInput.collectAsState()
    val paymentMethod by viewModel.paymentMethod.collectAsState()
    val notes by viewModel.saleNotes.collectAsState()
    val selectedCustomer by viewModel.selectedCustomer.collectAsState()

    val subtotal = cartTotal
    val discountDouble = (discountInput.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
    val discountedTotal = (subtotal - discountDouble).coerceAtLeast(0.0)
    val amountPaidDouble = amountPaidInput.toDoubleOrNull() ?: discountedTotal
    val calculatedBalanceDue = (discountedTotal - amountPaidDouble).coerceAtLeast(0.0)
    val changeDue = if (amountPaidInput.isNotBlank() && (amountPaidInput.toDoubleOrNull() ?: 0.0) > discountedTotal) {
        ((amountPaidInput.toDoubleOrNull() ?: 0.0) - discountedTotal).coerceAtLeast(0.0)
    } else 0.0
    val isOverpaid = changeDue > 0.0
    val totalItemsInCart = cart.values.sumOf { it.quantity }

    // Categories come from the catalog itself, so any kind of business gets relevant filters.
    val categories = remember(products) { products.map { it.category }.distinct().sortedBy { ProductCategory.labelFor(it) } }
    val filteredProducts = remember(products, selectedCategoryFilter, productQuery) {
        val q = productQuery.trim().lowercase()
        products.filter { p ->
            (selectedCategoryFilter == "ALL" || p.category == selectedCategoryFilter) &&
                (q.isEmpty() || p.name.lowercase().contains(q) || p.description.lowercase().contains(q))
        }
    }

    Box(modifier = Modifier.fillMaxSize().screenBackground()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = SIDE, end = SIDE, top = 10.dp, bottom = if (cart.isNotEmpty()) 112.dp else 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScreenHeader(title = "New sale", subtitle = "Tap products to add them") {
                    if (cart.isNotEmpty()) {
                        CircleIconButton(Icons.Outlined.DeleteSweep, "Clear cart", { showClearCartConfirm = true }, tone = Tone.DANGER)
                    }
                }
            }

            // Customer
            item {
                val existingDebt = selectedCustomer?.currentBalance ?: 0.0
                AppCard(
                    onClick = if (editingCustomer) null else ({ editingCustomer = true }),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (customerName.isNotBlank()) Avatar(customerName, size = 44.dp)
                        else IconBadge(AppIcons.AddUser, size = 44.dp, shape = CircleShape)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(customerName.ifBlank { "Who is buying?" }, style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                text = buildAnnotatedString {
                                    append(when { customerName.isBlank() -> "Choose a customer or type a name"; customerPhone.isBlank() -> "No phone number"; else -> customerPhone })
                                    if (customerName.isNotBlank() && existingDebt > 0) {
                                        append(", ")
                                        withStyle(SpanStyle(color = AppTheme.status.danger)) { append("owes ${Formatters.formatCurrency(existingDebt, currency)}") }
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(onClick = { editingCustomer = !editingCustomer }, modifier = Modifier.testTag("change_customer_button")) {
                            Text(if (editingCustomer) "Done" else if (customerName.isBlank()) "Add" else "Change",
                                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        }
                    }

                    AnimatedVisibility(editingCustomer) {
                        Column {
                            if (customers.isNotEmpty()) {
                                Spacer(Modifier.height(12.dp))
                                ChipRow {
                                    PillChip("All saved", selected = false, onClick = { showCustomerPicker = true }, icon = AppIcons.Search,
                                        modifier = Modifier.testTag("select_existing_customer_button"))
                                    customers.take(6).forEach { cust ->
                                        PillChip(cust.name, selected = false, onClick = { viewModel.selectCustomer(cust); editingCustomer = false })
                                    }
                                }
                            }

                            Spacer(Modifier.height(14.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                AppTextField(
                                    value = customerName,
                                    onValueChange = {
                                        viewModel.customCustomerName.value = it
                                        if (selectedCustomer != null && selectedCustomer!!.name != it) viewModel.selectedCustomer.value = null
                                    },
                                    label = "Name",
                                    placeholder = "e.g. Ama / Walk-in",
                                    modifier = Modifier.weight(1f),
                                    fieldModifier = Modifier.testTag("customer_name_input")
                                )
                                AppTextField(
                                    value = customerPhone,
                                    onValueChange = { viewModel.customCustomerPhone.value = it },
                                    label = "Phone",
                                    placeholder = "0244 123 456",
                                    keyboardType = KeyboardType.Phone,
                                    modifier = Modifier.weight(1f),
                                    fieldModifier = Modifier.testTag("customer_phone_input")
                                )
                            }

                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = if (showWhatsappField) "Hide WhatsApp number" else "+ Different WhatsApp number",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { showWhatsappField = !showWhatsappField }.padding(4.dp)
                            )
                            AnimatedVisibility(showWhatsappField) {
                                AppTextField(
                                    value = customerWhatsapp,
                                    onValueChange = { viewModel.customCustomerWhatsapp.value = it },
                                    placeholder = "Leave empty to use the phone number",
                                    leadingIcon = Icons.Outlined.Chat,
                                    keyboardType = KeyboardType.Phone,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Products
            item {
                Column(Modifier.padding(top = 4.dp, bottom = 2.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (products.size > 6) {
                        SearchField(productQuery, { productQuery = it }, "Search products")
                    }
                    if (categories.size > 1) {
                        ChipRow {
                            PillChip("All", selectedCategoryFilter == "ALL", { selectedCategoryFilter = "ALL" })
                            categories.forEach { key ->
                                PillChip(
                                    ProductCategory.labelFor(key),
                                    selectedCategoryFilter == key,
                                    { selectedCategoryFilter = key }
                                )
                            }
                        }
                    }
                }
            }

            if (products.isEmpty()) {
                item {
                    AppCard {
                        EmptyState(
                            icon = AppIcons.Box,
                            title = "Your catalog is empty",
                            message = "Add products or services in the Products tab, then come back to sell them.",
                            tone = Tone.PRIMARY
                        )
                    }
                }
            } else if (filteredProducts.isEmpty()) {
                item {
                    Text("No products match your search.", style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.fillMaxWidth().padding(16.dp),
                        textAlign = TextAlign.Center)
                }
            }

            items(filteredProducts.chunked(2), key = { it.first().id }) { pair ->
                TileRow(pair) { product, tile ->
                    ProductSellTile(
                        product = product,
                        currencySymbol = currency,
                        currentQty = cart[product.id]?.quantity ?: 0.0,
                        onAdd = { viewModel.updateCartItemQuantity(product, 1.0) },
                        onDecrease = { viewModel.updateCartItemQuantity(product, -1.0) },
                        modifier = tile
                    )
                }
            }

        }

        // Cart bar, floating above the list
        if (cart.isNotEmpty()) {
            Row(
                Modifier.align(Alignment.BottomCenter).padding(horizontal = 14.dp, vertical = 12.dp).fillMaxWidth()
                    .floatingShadow(22.dp).background(Palette.Violet900, RoundedCornerShape(22.dp))
                    .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("${formatQty(totalItemsInCart)} ${if (totalItemsInCart == 1.0) "item" else "items"}",
                        style = MaterialTheme.typography.bodySmall, color = Palette.Violet100)
                    Text(Formatters.formatCurrency(discountedTotal, currency), style = MaterialTheme.typography.titleLarge, color = Color.White,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(
                    Modifier.clip(RoundedCornerShape(14.dp)).background(Color.White).clickable { showPayment = true }
                        .padding(start = 18.dp, end = 14.dp, top = 13.dp, bottom = 13.dp).testTag("take_payment_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Take payment", style = MaterialTheme.typography.labelLarge, color = Palette.Violet700)
                    Spacer(Modifier.width(4.dp))
                    Icon(AppIcons.ChevronRight, contentDescription = null, tint = Palette.Violet700, modifier = Modifier.size(17.dp))
                }
            }
        }
    }

    if (showCustomerPicker) {
        CustomerPickerSheet(
            customers = customers,
            currency = currency,
            onDismiss = { showCustomerPicker = false },
            onPick = {
                viewModel.selectCustomer(it)
                showCustomerPicker = false
            }
        )
    }

    if (showClearCartConfirm) {
        ConfirmationDialog(
            title = "Clear cart?",
            message = "Remove all ${formatQty(totalItemsInCart)} item(s) from this sale?",
            confirmButtonText = "Clear",
            cancelButtonText = "Keep",
            isDestructive = true,
            onConfirm = {
                viewModel.clearCart()
                showClearCartConfirm = false
            },
            onDismiss = { showClearCartConfirm = false }
        )
    }

    // Everything about the money, checked here before the sale is recorded.
    if (showPayment && cart.isNotEmpty()) {
        val askName = remember { customerName.isBlank() } // stays while the name is being typed
        ModalBottomSheet(
            onDismissRequest = { showPayment = false },
            containerColor = MaterialTheme.colorScheme.surface,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).imePadding().padding(horizontal = SIDE).padding(bottom = 24.dp)) {
                Text("Take payment", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
                Text(
                    listOf(customerName, "${formatQty(totalItemsInCart)} ${if (totalItemsInCart == 1.0) "item" else "items"}").filter { it.isNotBlank() }.joinToString(", "),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                if (askName) {
                    AppTextField(
                        value = customerName,
                        onValueChange = {
                            viewModel.customCustomerName.value = it
                            if (selectedCustomer != null && selectedCustomer!!.name != it) viewModel.selectedCustomer.value = null
                        },
                        label = "Who is buying?", placeholder = "e.g. Ama / Walk-in",
                        supportingText = if (customerName.isBlank()) "A name is needed to record the sale" else null
                    )
                    Spacer(Modifier.height(16.dp))
                }
                if (discountDouble > 0) {
                    SummaryLine("Subtotal", Formatters.formatCurrency(subtotal, currency))
                    Spacer(Modifier.height(6.dp))
                    SummaryLine("Discount", "−${Formatters.formatCurrency(discountDouble, currency)}", valueColor = AppTheme.status.warning)
                    Spacer(Modifier.height(8.dp))
                }
                SummaryLine("Total", Formatters.formatCurrency(discountedTotal, currency), emphasize = true)

                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppTextField(
                        value = discountInput,
                        onValueChange = { viewModel.discountInput.value = it },
                        label = "Discount ($currency)",
                        placeholder = "0.00",
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                        fieldModifier = Modifier.testTag("discount_input")
                    )
                    AppTextField(
                        value = amountPaidInput,
                        onValueChange = { viewModel.amountPaidInput.value = it },
                        label = "Amount paid ($currency)",
                        placeholder = Formatters.formatCurrency(discountedTotal, ""),
                        keyboardType = KeyboardType.Decimal,
                        modifier = Modifier.weight(1f),
                        fieldModifier = Modifier.testTag("amount_paid_input")
                    )
                }

                Spacer(Modifier.height(12.dp))
                ChipRow {
                    PillChip("Paid in full", amountPaidInput == discountedTotal.toString() || (amountPaidInput.isBlank() && discountedTotal > 0),
                        { viewModel.amountPaidInput.value = discountedTotal.toString() })
                    PillChip("50% deposit", amountPaidInput == (discountedTotal / 2.0).toString(),
                        { viewModel.amountPaidInput.value = (discountedTotal / 2.0).toString() })
                    PillChip("On credit", amountPaidInput == "0", { viewModel.amountPaidInput.value = "0" })
                }

                Spacer(Modifier.height(12.dp))
                when {
                    calculatedBalanceDue > 0 -> {
                        val totalOwed = (selectedCustomer?.currentBalance ?: 0.0) + calculatedBalanceDue
                        Banner(
                            text = "Balance due ${Formatters.formatCurrency(calculatedBalanceDue, currency)}" +
                                if ((selectedCustomer?.currentBalance ?: 0.0) > 0) " · total owed becomes ${Formatters.formatCurrency(totalOwed, currency)}"
                                else " · tracked under Customers",
                            tone = Tone.DANGER,
                            icon = Icons.Outlined.Schedule
                        )
                    }
                    isOverpaid -> Banner(
                        text = "Give change ${Formatters.formatCurrency(changeDue, currency)}",
                        tone = Tone.WARNING,
                        icon = Icons.Outlined.Payments,
                        trailing = {
                            Text("Set exact", style = MaterialTheme.typography.labelLarge, color = toneColors(Tone.WARNING).onContainer,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { viewModel.amountPaidInput.value = discountedTotal.toString() }.padding(6.dp))
                        }
                    )
                    else -> Banner("Paid in full", tone = Tone.SUCCESS, icon = Icons.Outlined.CheckCircle)
                }

                Spacer(Modifier.height(16.dp))
                Caption("Payment method")
                Spacer(Modifier.height(8.dp))
                SegmentedControl(
                    options = PaymentMethod.entries,
                    selected = paymentMethod,
                    onSelect = { viewModel.paymentMethod.value = it },
                    label = { paymentMethodShortLabel(it) }
                )

                Spacer(Modifier.height(14.dp))
                AppTextField(
                    value = notes,
                    onValueChange = { viewModel.saleNotes.value = it },
                    label = "Notes",
                    placeholder = "Delivery details, special instructions…",
                    leadingIcon = Icons.Outlined.Notes
                )

                Spacer(Modifier.height(20.dp))
                AppButton(
                    text = if (calculatedBalanceDue > 0) "Record credit sale" else "Record sale",
                    icon = Icons.Outlined.CheckCircle,
                    onClick = {
                        showPayment = false
                        editingCustomer = false
                        viewModel.completeSale { savedOrder -> onSaleCompleted(savedOrder) }
                    },
                    enabled = customerName.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().testTag("complete_sale_button")
                )
            }
        }
    }
}

/** Soft shadow drawn by hand: the system's leaves a pale strip under a bar this low on the screen. */
private fun Modifier.floatingShadow(corner: Dp): Modifier = drawBehind {
    for (i in 1..12) {
        val spread = i * 0.9f.dp.toPx()
        drawRoundRect(
            Palette.Violet900.copy(alpha = 0.018f), Offset(-spread, 3.dp.toPx() - spread),
            Size(size.width + 2 * spread, size.height + 2 * spread), CornerRadius(corner.toPx() + spread)
        )
    }
}

fun paymentMethodShortLabel(method: PaymentMethod): String = when (method) {
    PaymentMethod.CASH -> "Cash"
    PaymentMethod.MOMO -> "Mobile money"
    PaymentMethod.BANK_TRANSFER -> "Bank"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerPickerSheet(
    customers: List<CustomerEntity>,
    currency: String,
    onDismiss: () -> Unit,
    onPick: (CustomerEntity) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(customers, query) {
        customers.filter { query.isBlank() || it.name.contains(query, true) || it.phone.contains(query) }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Text("Choose customer", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(12.dp))
            SearchField(query, { query = it }, "Search name or phone")
            Spacer(Modifier.height(8.dp))
        }
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            items(filtered, key = { it.id }) { cust ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { onPick(cust) }.padding(vertical = 10.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Avatar(cust.name, size = 40.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cust.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
                        Text(cust.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (cust.currentBalance > 0) {
                        StatusBadge("Owes ${Formatters.formatCurrency(cust.currentBalance, currency)}", Tone.DANGER)
                    }
                }
                HairlineDivider()
            }
        }
    }
}

/** A product to sell. Tapping it adds one; once in the cart it gets a violet edge and minus and plus buttons. */
@Composable
fun ProductSellTile(
    product: ProductEntity,
    currencySymbol: String,
    currentQty: Double,
    onAdd: () -> Unit,
    onDecrease: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inCart = currentQty > 0
    val isOut = product.stockQuantity <= 0 || !product.inStock
    val isLow = !isOut && product.stockQuantity <= product.minStockThreshold
    val c = MaterialTheme.colorScheme

    AppCard(
        onClick = if (inCart) null else onAdd,
        borderColor = if (inCart) c.primary else null,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 13.dp),
        modifier = modifier.testTag("product_item_${product.id}")
    ) {
        Row(Modifier.fillMaxWidth()) {
            ProductThumbnail(product.imageUri, product.category, product.name, size = 58.dp, fallbackUrl = product.remoteImageOrBlank)
            Spacer(Modifier.weight(1f))
            if (!isOut) Text("${formatQty(product.stockQuantity)} left", style = MaterialTheme.typography.labelMedium,
                color = if (isLow) AppTheme.status.warning else c.onSurfaceVariant, maxLines = 1)
        }
        Spacer(Modifier.height(8.dp))
        Text(product.name, style = MaterialTheme.typography.titleSmall, color = c.onSurface, maxLines = 2, overflow = TextOverflow.Ellipsis)
        UnitPrice(product, currencySymbol)
        // Buttons line up along the bottom when the name beside this one takes two lines.
        Spacer(Modifier.weight(1f).heightIn(min = 8.dp))
        if (inCart) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                StepperButton(AppIcons.Minus, "Decrease quantity", onDecrease)
                Text(formatQty(currentQty), style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                StepperButton(AppIcons.Plus, "Increase quantity", onAdd)
            }
        } else {
            Box(
                Modifier.fillMaxWidth().height(38.dp).clip(RoundedCornerShape(12.dp)).background(if (isOut) Color.Transparent else c.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Text(if (isOut) "Out of stock" else "Add", style = MaterialTheme.typography.labelLarge, color = if (isOut) c.onSurfaceVariant else c.primary)
            }
        }
    }
}

@Composable
private fun StepperButton(icon: ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp, 38.dp).clip(RoundedCornerShape(12.dp)).background(AppTheme.status.brand).pressable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = AppTheme.status.onBrand, modifier = Modifier.size(18.dp))
    }
}
