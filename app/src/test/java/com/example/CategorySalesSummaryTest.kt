package com.example

import com.example.data.model.CartItem
import com.example.data.model.CustomerEntity
import com.example.data.model.PaymentMethod
import com.example.data.model.ProductCategory
import com.example.data.model.ProductEntity
import com.example.data.model.SaleOrderEntity
import com.example.ui.components.CategorySalesPeriod
import com.example.ui.components.ClientFilterOption
import com.example.ui.components.buildClientFilterOptions
import com.example.ui.components.computePeriodRange
import com.example.ui.components.formatCategoryQty
import com.example.ui.components.formatUnitSummary
import com.example.ui.components.summarizeCategorySales
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class CategorySalesSummaryTest {

    private val utc = TimeZone.getTimeZone("UTC")
    private val enUs = Locale.US

    private fun ms(year: Int, month1Based: Int, day: Int, hour: Int = 10, minute: Int = 0): Long {
        return Calendar.getInstance(utc, enUs).apply {
            set(year, month1Based - 1, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    private fun order(
        id: Long,
        customerId: Long,
        customerName: String,
        timestamp: Long,
        items: List<CartItem>
    ): SaleOrderEntity {
        val total = items.sumOf { it.lineTotal }
        return SaleOrderEntity(
            id = id,
            invoiceNumber = "INV-$id",
            customerId = customerId,
            customerName = customerName,
            customerPhone = "",
            customerWhatsapp = "",
            itemsJson = Formatters.serializeCartItems(items),
            totalAmount = total,
            amountPaid = total,
            balanceDue = 0.0,
            paymentStatus = "PAID",
            paymentMethod = PaymentMethod.CASH.name,
            timestamp = timestamp
        )
    }

    @Test
    fun periodRanges_computeExactCalendarBounds() {
        // Tuesday, 22 Dec 2026
        val now = ms(2026, 12, 22, 14, 30)

        val daily = computePeriodRange(CategorySalesPeriod.DAILY, offset = 0, nowMillis = now, timeZone = utc, locale = enUs)
        assertEquals(ms(2026, 12, 22, 0, 0), daily.startMs)
        assertEquals(ms(2026, 12, 23, 0, 0), daily.endMs)
        assertEquals("Today · 22 Dec 2026", daily.label)

        val yesterday = computePeriodRange(CategorySalesPeriod.DAILY, offset = -1, nowMillis = now, timeZone = utc, locale = enUs)
        assertEquals(ms(2026, 12, 21, 0, 0), yesterday.startMs)
        assertEquals(ms(2026, 12, 22, 0, 0), yesterday.endMs)
        assertEquals("Yesterday · 21 Dec 2026", yesterday.label)

        // Monday 21 Dec .. Monday 28 Dec (exclusive)
        val weekly = computePeriodRange(CategorySalesPeriod.WEEKLY, offset = 0, nowMillis = now, timeZone = utc, locale = enUs)
        assertEquals(ms(2026, 12, 21, 0, 0), weekly.startMs)
        assertEquals(ms(2026, 12, 28, 0, 0), weekly.endMs)
        assertEquals("This week · 21–27 Dec 2026", weekly.label)

        val monthly = computePeriodRange(CategorySalesPeriod.MONTHLY, offset = 0, nowMillis = now, timeZone = utc, locale = enUs)
        assertEquals(ms(2026, 12, 1, 0, 0), monthly.startMs)
        assertEquals(ms(2027, 1, 1, 0, 0), monthly.endMs)
        assertEquals("December 2026", monthly.label)

        val quarterly = computePeriodRange(CategorySalesPeriod.QUARTERLY, offset = 0, nowMillis = now, timeZone = utc, locale = enUs)
        assertEquals(ms(2026, 10, 1, 0, 0), quarterly.startMs)
        assertEquals(ms(2027, 1, 1, 0, 0), quarterly.endMs)
        assertEquals("Q4 2026 (Oct–Dec)", quarterly.label)

        val prevQuarter = computePeriodRange(CategorySalesPeriod.QUARTERLY, offset = -1, nowMillis = now, timeZone = utc, locale = enUs)
        assertEquals(ms(2026, 7, 1, 0, 0), prevQuarter.startMs)
        assertEquals(ms(2026, 10, 1, 0, 0), prevQuarter.endMs)
        assertEquals("Q3 2026 (Jul–Sep)", prevQuarter.label)
    }

    @Test
    fun summarizeCategorySales_filtersByPeriodAndClient_andMergesCategories() {
        val now = ms(2026, 12, 22, 15, 0)
        val products = listOf(
            ProductEntity(id = 10, name = "Milk", category = ProductCategory.FOOD_DRINKS.name, unit = "Bottle", unitPrice = 5.0),
            ProductEntity(id = 20, name = "Soap", category = "Home Care", unit = "Bar", unitPrice = 8.0)
        )
        val customers = listOf(
            CustomerEntity(id = 1, name = "Kwame", phone = "0244000001"),
            CustomerEntity(id = 2, name = "Ama", phone = "0244000002")
        )
        val orders = listOf(
            // Today, Kwame: food_drinks (lowercase key) + blank category resolved from product #20
            order(1, 1, "Kwame", ms(2026, 12, 22, 9, 0), listOf(
                CartItem(10, "Milk", "food_drinks", "Bottle", 5.0, 4.0, 20.0),
                CartItem(20, "Soap", "", "Bar", 8.0, 2.0, 16.0)
            )),
            // This week (Monday 21 Dec), Ama: FOOD_DRINKS + GROCERIES
            order(2, 2, "Ama", ms(2026, 12, 21, 11, 0), listOf(
                CartItem(10, "Milk", "FOOD_DRINKS", "Pack", 25.0, 1.5, 37.5),
                CartItem(30, "Rice", "GROCERIES", "Bag", 100.0, 3.0, 300.0)
            )),
            // Earlier in Q4 (October), Walk-in
            order(3, 0, "Walk-in customer", ms(2026, 10, 15, 10, 0), listOf(
                CartItem(10, "Milk", "FOOD_DRINKS", "Bottle", 5.0, 10.0, 50.0)
            )),
            // Outside Q4 (September)
            order(4, 1, "Kwame", ms(2026, 9, 30, 23, 59), listOf(
                CartItem(30, "Rice", "GROCERIES", "Bag", 100.0, 9.0, 900.0)
            ))
        )
        val savedIds = customers.map { it.id }.toSet()

        // Quarterly, All clients -> orders 1, 2, 3
        val qRange = computePeriodRange(CategorySalesPeriod.QUARTERLY, 0, now, utc, enUs)
        val qAll = summarizeCategorySales(orders, products, CategorySalesPeriod.QUARTERLY, qRange, ClientFilterOption.ALL, savedIds)
        assertEquals(3, qAll.matchingOrderCount)
        assertEquals(20.5, qAll.totalUnitsSold, 1e-6)
        assertEquals(423.5, qAll.totalRevenue, 1e-6)
        assertEquals(3, qAll.rows.size)
        assertEquals("Food & Drinks", qAll.rows[0].categoryLabel)
        assertEquals(15.5, qAll.rows[0].totalQuantity, 1e-6)
        assertEquals(3, qAll.rows[0].orderCount)
        assertEquals("14 Bottle · 1.5 Pack", formatUnitSummary(qAll.rows[0].unitBreakdown))

        // Daily, Kwame only -> order 1
        val dRange = computePeriodRange(CategorySalesPeriod.DAILY, 0, now, utc, enUs)
        val clientOptions = buildClientFilterOptions(customers, orders)
        val kwame = clientOptions.first { it.customerId == 1L }
        val dKwame = summarizeCategorySales(orders, products, CategorySalesPeriod.DAILY, dRange, kwame, savedIds)
        assertEquals(1, dKwame.matchingOrderCount)
        assertEquals(6.0, dKwame.totalUnitsSold, 1e-6)
        assertEquals(2, dKwame.rows.size)
        assertTrue(dKwame.rows.any { it.categoryLabel == "Home Care" && it.totalQuantity == 2.0 })

        // Quarterly, Walk-in only -> order 3
        val walkIn = clientOptions.first { it.fallbackName == "walk-in customer" }
        val qWalkIn = summarizeCategorySales(orders, products, CategorySalesPeriod.QUARTERLY, qRange, walkIn, savedIds)
        assertEquals(1, qWalkIn.matchingOrderCount)
        assertEquals(10.0, qWalkIn.totalUnitsSold, 1e-6)
        assertEquals("10", formatCategoryQty(qWalkIn.rows[0].totalQuantity))
    }
}
