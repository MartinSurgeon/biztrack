package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isPopup
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.*
import com.github.takahirom.roborazzi.captureScreenRoboImage
import com.example.ui.components.FigurePrivacy
import com.example.ui.screens.CustomersDebtScreen
import com.example.ui.screens.NewSaleScreen
import com.example.ui.viewmodel.FarmViewModel
import com.example.ui.screens.ProductsCatalogScreen
import com.example.ui.screens.SalesDashboardScreen
import com.example.ui.components.screenBackground
import com.example.ui.theme.MyApplicationTheme
import com.example.util.Formatters
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the main screens in light and dark theme to check layout and contrast. */
@OptIn(com.github.takahirom.roborazzi.ExperimentalRoborazziApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [35])
class ScreensScreenshotTest {

    @get:Rule val composeTestRule = createComposeRule()

    private val settings = AppSettingsEntity(businessName = "Ama's Corner Shop", currencySymbol = "GH₵")

    private val products = listOf(
        ProductEntity(id = 1, name = "Bottled Water 500ml", category = ProductCategory.FOOD_DRINKS.name, unit = "Bottle", unitPrice = 3.5, stockQuantity = 120.0),
        ProductEntity(id = 2, name = "Rice 5kg Bag", category = ProductCategory.GROCERIES.name, unit = "Bag", unitPrice = 95.0, stockQuantity = 4.0),
        ProductEntity(id = 3, name = "Phone Charger", category = ProductCategory.ELECTRONICS.name, unit = "Piece", unitPrice = 45.0, stockQuantity = 0.0),
        ProductEntity(id = 4, name = "Haircut", category = ProductCategory.SERVICES.name, unit = "Service", unitPrice = 30.0, stockQuantity = 999.0),
        ProductEntity(id = 5, name = "Fresh Eggs (Crate)", category = ProductCategory.EGGS.name, unit = "Crate", unitPrice = 55.0, stockQuantity = 30.0)
    )

    private val customers = listOf(
        CustomerEntity(id = 1, name = "Kwame Mensah", phone = "0244123456", totalPurchases = 950.0, totalPaid = 550.0, currentBalance = 400.0),
        CustomerEntity(id = 2, name = "Efua Boateng", phone = "0201234567", totalPurchases = 300.0, totalPaid = 300.0, currentBalance = 0.0)
    )

    private val orders = listOf(
        order(1, "Kwame Mensah", 1, total = 550.0, paid = 150.0, status = "PARTIAL"),
        order(2, "Efua Boateng", 2, total = 120.0, paid = 120.0, status = "PAID"),
        order(3, "Walk-in", 0, total = 45.0, paid = 0.0, status = "UNPAID")
    )

    private fun order(id: Long, name: String, customerId: Long, total: Double, paid: Double, status: String) = SaleOrderEntity(
        id = id,
        invoiceNumber = "INV-1000$id",
        customerId = customerId,
        customerName = name,
        customerPhone = "0244000000",
        customerWhatsapp = "",
        itemsJson = Formatters.serializeCartItems(
            listOf(CartItem(1, "Bottled Water 500ml", ProductCategory.FOOD_DRINKS.name, "Bottle", 3.5, 10.0, 35.0))
        ),
        totalAmount = total,
        amountPaid = paid,
        balanceDue = total - paid,
        paymentStatus = status,
        paymentMethod = PaymentMethod.CASH.name
    )

    private fun capture(name: String, dark: Boolean, shown: Boolean = false, content: @Composable () -> Unit) {
        FigurePrivacy.resetForTests(shownValue = shown) // amounts start hidden, as on a fresh install
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = dark) {
                Box(Modifier.fillMaxSize().screenBackground()) { content() }
            }
        }
        composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/${name}_${if (dark) "dark" else "light"}.png")
    }

    @Composable
    private fun Dashboard(orders: List<SaleOrderEntity> = this.orders) = SalesDashboardScreen(
        orders = orders, debtors = customers.take(1), totalDebt = 400.0, totalRevenue = 715.0, totalCollected = 270.0,
        customers = customers,
        payments = listOf(PaymentEntity(customerId = 1, customerName = "Kwame Mensah", amount = 270.0, paymentMethod = PaymentMethod.CASH.name)),
        settings = settings, onNavigateToNewSale = {}, onNavigateToDebtors = {}, onNavigateToProducts = {},
        onSelectOrderReceipt = {}, onSendSms = {}, onEditOrder = {}, onVoidOrder = {}, products = products
    )

    @Composable
    private fun Products() = ProductsCatalogScreen(
        products = products, settings = settings,
        onSaveProduct = {}, onDeleteProduct = {}, onAdjustStock = { _, _, _, _ -> }
    )

    /** The whole sale from the owner's side: add, see the cart bar, then the payment sheet. */
    @Test fun selling_goes_through_the_payment_sheet() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val viewModel = FarmViewModel(app)
        composeTestRule.setContent {
            MyApplicationTheme(darkTheme = false) {
                val cart by viewModel.cart.collectAsState()
                NewSaleScreen(viewModel, products, customers, settings, cart, cart.values.sumOf { it.lineTotal }, onSaleCompleted = {})
            }
        }
        composeTestRule.onAllNodesWithTag("take_payment_button").assertCountEquals(0)
        composeTestRule.onNodeWithTag("product_item_1").performClick()
        composeTestRule.onNodeWithTag("product_item_2").performClick()
        composeTestRule.onNodeWithTag("take_payment_button").performClick()
        composeTestRule.onNodeWithTag("complete_sale_button").assertIsNotEnabled() // nobody named yet
        composeTestRule.runOnIdle { viewModel.selectCustomer(customers[0]) }
        composeTestRule.onNodeWithTag("complete_sale_button").assertIsEnabled()
        composeTestRule.onNodeWithTag("discount_input").assertExists()
        composeTestRule.onNodeWithTag("amount_paid_input").assertExists()
        captureScreenRoboImage("src/test/screenshots/sell_payment_light.png")
    }

    private fun captureCart(dark: Boolean) {
        val viewModel = FarmViewModel(ApplicationProvider.getApplicationContext())
        viewModel.selectCustomer(customers[0])
        repeat(4) { viewModel.updateCartItemQuantity(products[0], 1.0) }
        repeat(2) { viewModel.updateCartItemQuantity(products[1], 1.0) }
        capture("sell_cart", dark) {
            val cart by viewModel.cart.collectAsState()
            NewSaleScreen(viewModel, products, customers, settings, cart, cart.values.sumOf { it.lineTotal }, onSaleCompleted = {})
        }
    }
    @Test fun sell_cart_light() = captureCart(false)
    @Test fun sell_cart_dark() = captureCart(true)

    @Composable
    private fun Customers() = CustomersDebtScreen(
        customers = customers, debtors = customers.take(1), totalDebt = 400.0, settings = settings, orders = orders,
        onRecordPayment = {}, onSendReminderSms = {}, onSaveCustomer = {}, onDeleteCustomer = {}, onAddCustomer = {}
    )

    @Test fun dashboard_light() = capture("dashboard", false) { Dashboard() }
    @Test fun dashboard_dark() = capture("dashboard", true) { Dashboard() }
    @Test fun dashboard_shown_light() = capture("dashboard_shown", false, shown = true) { Dashboard() }
    @Test fun dashboard_shown_dark() = capture("dashboard_shown", true, shown = true) { Dashboard() }

    @Test fun eye_shows_and_hides_amounts() {
        FigurePrivacy.resetForTests(shownValue = false)
        composeTestRule.setContent { MyApplicationTheme(darkTheme = false) { Dashboard() } }
        // All sample sales are from today, so "Total sales" and "Sales today" are both GH₵ 715.00.
        val total = Formatters.formatCurrency(715.0, "GH₵")
        composeTestRule.onAllNodesWithText(total).assertCountEquals(0)
        composeTestRule.onAllNodesWithText(Formatters.formatCurrency(400.0, "GH₵")).assertCountEquals(0)
        composeTestRule.onNodeWithTag("figures_toggle").performClick()
        composeTestRule.onAllNodesWithText(total).assertCountEquals(2)
        // "Owed to you" is on the first card and is the second card itself.
        composeTestRule.onAllNodesWithText(Formatters.formatCurrency(400.0, "GH₵")).assertCountEquals(2)
        composeTestRule.onNodeWithTag("figures_toggle").performClick()
        composeTestRule.onAllNodesWithText(total).assertCountEquals(0)
    }

    @Test fun see_all_opens_search_filters_and_the_sale_menu() {
        composeTestRule.setContent { MyApplicationTheme(darkTheme = false) { Dashboard() } }
        composeTestRule.onAllNodesWithTag("sales_search_input").assertCountEquals(0)
        composeTestRule.onNodeWithText("See all").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("sales_search_input").performTextInput("Efua")
        composeTestRule.onAllNodesWithTag("sale_order_card_1").assertCountEquals(0)
        composeTestRule.onNodeWithTag("debt_hero_card").performTouchInput { swipeUp() }
        composeTestRule.onNodeWithTag("sale_menu_2").performClick()
        composeTestRule.onNodeWithTag("edit_order_button_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("void_order_button_2").assertIsDisplayed()
    }

    @Test fun products_light() = capture("products", false) { Products() }
    @Test fun products_dark() = capture("products", true) { Products() }
    @Test fun customers_light() = capture("customers", false, shown = true) { Customers() }
    @Test fun customers_dark() = capture("customers", true, shown = true) { Customers() }

    private val categoryOrders = listOf(
        order(101, "Kwame Mensah", 1, total = 262.0, paid = 262.0, status = "PAID").copy(
            itemsJson = Formatters.serializeCartItems(
                listOf(
                    CartItem(1, "Bottled Water 500ml", ProductCategory.FOOD_DRINKS.name, "Bottle", 3.5, 12.0, 42.0),
                    CartItem(2, "Rice 5kg Bag", ProductCategory.GROCERIES.name, "Bag", 95.0, 2.0, 190.0),
                    CartItem(4, "Haircut", ProductCategory.SERVICES.name, "Service", 30.0, 1.0, 30.0)
                )
            )
        ),
        order(102, "Efua Boateng", 2, total = 140.0, paid = 140.0, status = "PAID").copy(
            itemsJson = Formatters.serializeCartItems(
                listOf(
                    CartItem(1, "Bottled Water 500ml", ProductCategory.FOOD_DRINKS.name, "Pack", 35.0, 4.0, 140.0)
                )
            )
        )
    )

    /** Category sales is a sheet over Home, so the picture is of the whole screen. */
    private fun captureCategorySales(dark: Boolean) {
        FigurePrivacy.resetForTests(shownValue = true)
        composeTestRule.setContent { MyApplicationTheme(darkTheme = dark) { Dashboard(categoryOrders) } }
        composeTestRule.onNodeWithTag("total_sales_card").performClick()
        composeTestRule.onNodeWithTag("category_sales_card").assertIsDisplayed()
        captureScreenRoboImage("src/test/screenshots/category_sales_${if (dark) "dark" else "light"}.png")
    }
    @Test fun category_sales_light() = captureCategorySales(false)
    @Test fun category_sales_dark() = captureCategorySales(true)

    @Test fun tapping_total_sales_opens_sales_by_period_and_client() {
        FigurePrivacy.resetForTests(shownValue = false)
        composeTestRule.setContent { MyApplicationTheme(darkTheme = false) { Dashboard(categoryOrders) } }
        // The eye on the card only shows and hides amounts.
        composeTestRule.onNodeWithTag("figures_toggle").performClick()
        composeTestRule.onNodeWithTag("figures_toggle").performClick()
        composeTestRule.onAllNodesWithTag("category_sales_card").assertCountEquals(0)

        composeTestRule.onNodeWithTag("total_sales_card").performClick()
        composeTestRule.onNodeWithTag("category_sales_card").assertIsDisplayed()
        listOf("Daily", "Weekly", "Monthly", "Quarterly").forEach { composeTestRule.onNodeWithText(it).assertIsDisplayed() }
        val everyone = Formatters.formatCurrency(402.0, "GH₵")
        val inSheet = hasAnyAncestor(hasTestTag("category_sales_card"))
        composeTestRule.onAllNodes(hasText(everyone) and inSheet).assertCountEquals(0) // still hidden
        composeTestRule.onNodeWithTag("category_value_toggle").performClick()
        composeTestRule.onNode(hasText(everyone) and inSheet).assertIsDisplayed()

        composeTestRule.onNodeWithText("Daily").performClick()
        composeTestRule.onNodeWithTag("category_client_filter").performClick()
        composeTestRule.onNode(hasText("Efua Boateng") and hasClickAction() and hasAnyAncestor(isPopup())).performClick()
        composeTestRule.onNodeWithText("Client: Efua Boateng").assertIsDisplayed()
        composeTestRule.onAllNodes(hasText(everyone) and inSheet).assertCountEquals(0)
        composeTestRule.onNode(hasTestTag("category_value_toggle") and hasText(Formatters.formatCurrency(140.0, "GH₵"))).assertIsDisplayed()
    }
}
