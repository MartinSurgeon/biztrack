package com.example

import com.example.data.model.PaymentEntity
import com.example.data.model.SaleOrderEntity
import com.example.ui.screens.collectedSince
import org.junit.Assert.assertEquals
import org.junit.Test

/** The "Collected today" figure on Home. */
class CollectedTodayTest {
    private val start = 1_000L

    private fun sale(id: Long, time: Long, paid: Double, customer: Long = 7) = SaleOrderEntity(
        id = id, invoiceNumber = "NE-$id", customerId = customer, customerName = "Ama", customerPhone = "", customerWhatsapp = "",
        itemsJson = "[]", totalAmount = 100.0, amountPaid = paid, balanceDue = 100.0 - paid,
        paymentStatus = "PARTIAL", paymentMethod = "CASH", timestamp = time
    )

    private fun payment(id: Long, sale: Long?, amount: Double, time: Long = 1_500L) = PaymentEntity(
        id = id, customerId = 7, customerName = "Ama", saleOrderId = sale, amount = amount, paymentMethod = "CASH", timestamp = time
    )

    private fun collected(orders: List<SaleOrderEntity>, vararg payments: PaymentEntity) = collectedSince(start, orders, payments.toList())

    @Test
    fun counts_payments_for_new_sales_older_sales_and_opening_balances() {
        val orders = listOf(sale(1, 1_200, 60.0), sale(2, 500, 40.0))
        assertEquals(125.0, collected(orders, payment(1, 1, 60.0), payment(2, 2, 40.0), payment(3, null, 25.0)), 0.001)
    }

    @Test
    fun leaves_out_earlier_payments_and_payments_of_a_voided_sale() {
        val orders = listOf(sale(1, 1_200, 60.0))
        assertEquals(60.0, collected(orders, payment(1, 1, 60.0), payment(2, 99, 80.0), payment(3, 1, 10.0, time = 900)), 0.001)
    }

    @Test
    fun counts_a_web_sale_without_a_customer_once() {
        val orders = listOf(sale(1, 1_200, 100.0, customer = 0), sale(2, 500, 100.0, customer = 0))
        // Sale 1 was part-paid and settled later the same day; sale 2 is older and was settled today.
        assertEquals(130.0, collected(orders, payment(1, 1, 70.0), payment(2, 2, 30.0)), 0.001)
    }
}
