package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettingsEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.PaymentEntity
import com.example.data.model.SaleOrderEntity
import com.example.data.remote.SmsService
import com.example.ui.components.*
import com.example.ui.theme.AppTheme
import com.example.util.DigitalReceiptGenerator
import com.example.util.Formatters

private enum class CustomerTab(val label: String) { DEBTORS("Owing"), ALL("All") }

@Composable
fun CustomersDebtScreen(
    customers: List<CustomerEntity>,
    debtors: List<CustomerEntity>,
    totalDebt: Double,
    settings: AppSettingsEntity,
    orders: List<SaleOrderEntity> = emptyList(),
    payments: List<PaymentEntity> = emptyList(),
    onRecordPayment: (CustomerEntity) -> Unit,
    onSendReminderSms: (CustomerEntity) -> Unit,
    onSaveCustomer: (CustomerEntity) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onAddCustomer: () -> Unit,
    onRecordOrderPayment: ((SaleOrderEntity) -> Unit)? = null,
    onViewReceipt: ((SaleOrderEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    // Open on "All" when nobody owes, so the default list is never empty for no reason.
    var selectedTab by remember { mutableStateOf(if (debtors.isNotEmpty()) CustomerTab.DEBTORS else CustomerTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var customerToEdit by remember { mutableStateOf<CustomerEntity?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var customerForHistoryDialog by remember { mutableStateOf<CustomerEntity?>(null) }

    val listToDisplay = if (selectedTab == CustomerTab.DEBTORS) debtors.sortedByDescending { it.currentBalance } else customers
    val filteredList = if (searchQuery.isBlank()) listToDisplay else listToDisplay.filter {
        it.name.contains(searchQuery, ignoreCase = true) || it.phone.contains(searchQuery)
    }

    Box(Modifier.fillMaxSize().screenBackground()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = SIDE, end = SIDE, top = 10.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ScreenHeader(title = "Customers") {
                    CircleIconButton(AppIcons.AddUser, "Add customer", { showAddDialog = true }, tone = Tone.PRIMARY, size = 44.dp, solid = true,
                        modifier = Modifier.testTag("add_customer_fab"))
                }
            }

            item { OwedCard(totalDebt, debtors, customers.size, settings.currencySymbol) }

            item {
                Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SearchField(searchQuery, { searchQuery = it }, "Name or phone", Modifier.testTag("customer_search_input"))
                    ChipRow {
                        CustomerTab.entries.forEach { t ->
                            PillChip(t.label, selectedTab == t, { selectedTab = t }, count = if (t == CustomerTab.DEBTORS) debtors.size else customers.size)
                        }
                    }
                }
            }

            if (filteredList.isEmpty()) {
                item {
                    AppCard {
                        when {
                            searchQuery.isNotBlank() -> EmptyState(Icons.Outlined.PersonSearch, "No matches", "No customer matches \"$searchQuery\".")
                            selectedTab == CustomerTab.DEBTORS -> EmptyState(
                                Icons.Outlined.CheckCircle, "Nobody owes you", "Every customer has cleared their balance.", tone = Tone.SUCCESS
                            )
                            else -> EmptyState(
                                Icons.Outlined.People, "No customers yet",
                                "Customers are saved automatically when you make a sale, or you can add one now.",
                                tone = Tone.PRIMARY, actionText = "Add customer", onAction = { showAddDialog = true }
                            )
                        }
                    }
                }
            } else {
                items(filteredList, key = { it.id }) { customer ->
                    val customerOrders = remember(orders, customer.id) { orders.filter { it.customerId == customer.id } }
                    CustomerCard(
                        customer = customer,
                        orders = customerOrders,
                        settings = settings,
                        onRecordPayment = { onRecordPayment(customer) },
                        onSendReminderSms = { onSendReminderSms(customer) },
                        onEditCustomer = { customerToEdit = customer },
                        onViewPaymentHistory = { customerForHistoryDialog = customer },
                        onShareWhatsAppStatement = { shareStatement(context, customer, customerOrders, settings) }
                    )
                }
            }
        }
    }

    if (showAddDialog || customerToEdit != null) {
        CustomerFormDialog(
            customer = customerToEdit,
            currencySymbol = settings.currencySymbol,
            onDismiss = {
                showAddDialog = false
                customerToEdit = null
            },
            onSaveCustomer = { updated ->
                onSaveCustomer(updated)
                showAddDialog = false
                customerToEdit = null
            },
            onDeleteCustomer = { toDelete ->
                onDeleteCustomer(toDelete)
                showAddDialog = false
                customerToEdit = null
            }
        )
    }

    customerForHistoryDialog?.let { targetCustomer ->
        val custOrders = remember(orders, targetCustomer.id) { orders.filter { it.customerId == targetCustomer.id } }
        val custPayments = remember(payments, targetCustomer.id) { payments.filter { it.customerId == targetCustomer.id } }
        CustomerPaymentHistoryDialog(
            customer = targetCustomer,
            orders = custOrders,
            payments = custPayments,
            settings = settings,
            onDismiss = { customerForHistoryDialog = null },
            onRecordPayment = { cust ->
                customerForHistoryDialog = null
                onRecordPayment(cust)
            },
            onRecordOrderPayment = { order ->
                customerForHistoryDialog = null
                onRecordOrderPayment?.invoke(order)
            },
            onViewReceipt = { order ->
                customerForHistoryDialog = null
                onViewReceipt?.invoke(order)
            },
            onShareStatement = { cust -> shareStatement(context, cust, custOrders, settings) }
        )
    }
}

private fun shareStatement(
    context: android.content.Context,
    customer: CustomerEntity,
    orders: List<SaleOrderEntity>,
    settings: AppSettingsEntity
) {
    val phone = customer.whatsapp.ifBlank { customer.phone }
    val imageFile = DigitalReceiptGenerator.generateCustomerStatementBitmap(context, customer, orders, settings)
    if (imageFile != null) {
        DigitalReceiptGenerator.shareDigitalFile(
            context = context,
            file = imageFile,
            mimeType = "image/png",
            captionText = "Account statement for ${customer.name} from ${settings.businessName}",
            recipientPhone = phone,
            preferWhatsApp = true
        )
    } else {
        SmsService.shareViaWhatsApp(context, phone, Formatters.buildWhatsAppCustomerStatement(customer, orders, settings))
    }
}

/** One customer: what they owe, how much is paid, and Collect. Tapping the name opens their history. */
@Composable
fun CustomerCard(
    customer: CustomerEntity,
    orders: List<SaleOrderEntity>,
    settings: AppSettingsEntity,
    onRecordPayment: () -> Unit,
    onSendReminderSms: () -> Unit,
    onEditCustomer: () -> Unit,
    onViewPaymentHistory: () -> Unit,
    onShareWhatsAppStatement: () -> Unit
) {
    val debt = maxOf(customer.currentBalance, orders.sumOf { it.balanceDue.coerceAtLeast(0.0) })
    val owesMoney = debt > 0.009
    val c = MaterialTheme.colorScheme

    AppCard(
        onClick = onViewPaymentHistory,
        contentPadding = PaddingValues(start = 14.dp, top = 12.dp, bottom = 12.dp),
        modifier = Modifier.testTag("customer_debt_card_${customer.id}")
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(customer.name)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(customer.name, style = MaterialTheme.typography.titleSmall, color = c.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(customer.phone.ifBlank { "No phone" }, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 1)
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    Formatters.formatCurrency(if (owesMoney) debt else customer.totalPurchases, settings.currencySymbol),
                    style = MaterialTheme.typography.titleMedium, color = c.onSurface
                )
                if (owesMoney) {
                    val paid = (customer.totalPaid / (customer.totalPaid + debt) * 100).toInt().coerceIn(0, 99)
                    Text("$paid% paid", style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant)
                } else {
                    Text("All paid", style = MaterialTheme.typography.bodySmall, color = AppTheme.status.success)
                }
            }
            RowMenu("More for ${customer.name}", Modifier.width(40.dp).testTag("customer_menu_${customer.id}")) { close ->
                RowMenuItem("Payment history", Icons.Outlined.History, { close(); onViewPaymentHistory() }, Modifier.testTag("payment_history_button_${customer.id}"))
                RowMenuItem("Share statement on WhatsApp", Icons.Outlined.Share, { close(); onShareWhatsAppStatement() }, Modifier.testTag("whatsapp_statement_button_${customer.id}"))
                RowMenuItem("Edit customer", Icons.Outlined.Edit, { close(); onEditCustomer() })
            }
        }

        if (customer.notes.isNotBlank()) {
            Text(customer.notes, style = MaterialTheme.typography.bodySmall, color = c.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, end = 14.dp))
        }

        if (owesMoney) {
            Row(Modifier.padding(top = 10.dp, end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                PaidBar(paid = customer.totalPaid, owed = debt, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(16.dp))
                CircleIconButton(
                    AppIcons.Message, "Send SMS reminder", onSendReminderSms, shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("sms_reminder_button_${customer.id}")
                )
                Spacer(Modifier.width(8.dp))
                AppButton("Collect", onRecordPayment, height = 40.dp, modifier = Modifier.testTag("pay_debt_button_${customer.id}"))
            }
        }
    }
}
