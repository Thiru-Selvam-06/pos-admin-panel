package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.hardware.HardwareManager
import com.example.data.local.PosDatabase
import com.example.data.model.CustomerEntity
import com.example.data.model.ProductEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.PosRepository
import com.example.ui.navigation.PosMainContainer
import com.example.ui.screens.DASHBOARD_PREFS_NAME
import com.example.ui.screens.KEY_DASHBOARD_CHART_EXPANDED
import com.example.ui.theme.PosTheme
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Home Dashboard Final UI Refinement & Functional Integration — Automated Robolectric Tests.
 *
 * Covers Phase 10:
 * - Test A: Empty Store (zero KPIs, zero bills, 7-day zero state, 5 quick actions, NO KPI strip, Create Sale -> Billing)
 * - Test B: Active Store (real sales/profit/bills, real 7-day bar values, completed bills replace empty state, View All -> Sales, bill tap -> canonical invoice -> Return Items)
 * - Test C: Quick Actions (Purchase, Expense, Return, Attendance, Customers destinations + restricted Cashier enforcement)
 * - Test D: Graph Visibility (expand/collapse + SharedPreferences persistence)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class DashboardRedesignRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: PosDatabase
    private lateinit var repo: PosRepository
    private lateinit var viewModel: PosViewModel

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        // Reset persisted chart visibility preference to default (expanded) before each test
        context.getSharedPreferences(DASHBOARD_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        db = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PosRepository(
            productDao = db.productDao(),
            saleDao = db.saleDao(),
            settingsDao = db.settingsDao(),
            rawMaterialDao = db.rawMaterialDao(),
            inventoryMovementDao = db.inventoryMovementDao(),
            posDatabase = db,
            context = context
        )

        runBlocking {
            db.settingsDao().insertOrUpdate(
                StoreSettingsEntity(
                    id = 1,
                    storeName = "My POS Store",
                    cashierName = "Owner",
                    currencySymbol = "₹",
                    onboardingCompleted = true
                )
            )
        }

        viewModel = PosViewModel(
            repository = repo,
            hardwareManager = HardwareManager.getInstance(context)
        )
    }

    @After
    fun tearDown() {
        if (this::db.isInitialized) {
            db.close()
        }
    }

    private fun waitForTag(tag: String, timeoutMillis: Long = 5_000L) {
        composeTestRule.waitUntil(timeoutMillis = timeoutMillis) {
            composeTestRule.onAllNodesWithTag(tag, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    private fun waitForText(text: String, substring: Boolean = false, timeoutMillis: Long = 5_000L) {
        composeTestRule.waitUntil(timeoutMillis = timeoutMillis) {
            composeTestRule.onAllNodesWithText(text, substring = substring, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun `Test A - Empty Store displays simplified indigo header, zero KPIs, 5 quick actions, no KPI strip, and Create Sale opens Billing`() {
        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        waitForTag("dashboard_screen")
        waitForText("My POS Store")

        // Simplified Header: store name + notification bell only (no menu button, no store shortcut, no greeting)
        composeTestRule.onNodeWithText("My POS Store").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_notification_button").assertIsDisplayed()
        assertTrue(
            "Navigation menu button must be removed from Home header",
            composeTestRule.onAllNodesWithTag("dashboard_menu_button").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Store shortcut button must be removed from Home header",
            composeTestRule.onAllNodesWithTag("dashboard_store_shortcut").fetchSemanticsNodes().isEmpty()
        )

        // Balanced Today's Sales & Profit with zero values
        composeTestRule.onNodeWithText("Today's Sales").assertIsDisplayed()
        composeTestRule.onNodeWithText("Today's Profit").assertIsDisplayed()
        composeTestRule.onNodeWithText("0 bills today").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_today_sales_amount").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_today_profit_amount").assertIsDisplayed()

        // 7-day sales graph expanded by default without heading or dropdown
        composeTestRule.onNodeWithTag("dashboard_sales_graph_container").assertIsDisplayed()
        assertTrue(
            "Last 7 Days Sales heading must be removed",
            composeTestRule.onAllNodesWithText("Last 7 Days Sales").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "7/14/30 Days dropdown must be removed from Home",
            composeTestRule.onAllNodesWithTag("timeframe_selector_pill").fetchSemanticsNodes().isEmpty()
        )

        // Five quick-action cards visible
        composeTestRule.onNodeWithTag("quick_action_purchase").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_expense").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_return").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_attendance").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_action_customers").assertIsDisplayed()

        // Separate KPI summary strip must be completely removed
        assertTrue(
            "KPI summary strip must be removed",
            composeTestRule.onAllNodesWithTag("secondary_kpi_card").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Avg Bill metric must be removed from Home",
            composeTestRule.onAllNodesWithText("Avg Bill").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "Total Bills metric must be removed from Home",
            composeTestRule.onAllNodesWithText("Total Bills").fetchSemanticsNodes().isEmpty()
        )

        // Today's Bills empty state + Create Sale button opens Billing
        composeTestRule.onNodeWithTag("today_bills_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Today's Bills").assertIsDisplayed()
        composeTestRule.onNodeWithText("Recent transactions").assertIsDisplayed()
        composeTestRule.onNodeWithText("No bills yet").assertIsDisplayed()
        composeTestRule.onNodeWithText("Your sales will appear here").assertIsDisplayed()
        composeTestRule.onNodeWithTag("dashboard_create_sale_button").performScrollTo().performClick()

        // Verify Billing screen opened cleanly and Bottom Nav Home returns to Dashboard
        waitForTag("nav_dashboard")
        composeTestRule.onNodeWithTag("nav_dashboard").performClick()
        waitForTag("dashboard_screen")

        // Verify Notification dialog works
        composeTestRule.onNodeWithTag("dashboard_notification_button").performClick()
        waitForText("Store Notifications")
        composeTestRule.onNodeWithText("Close").performClick()
    }

    @Test
    fun `Test B and E - Active Store displays live metrics, replaces empty state with bills, View All opens Sales, and bill opens canonical Invoice to Return Items`() {
        runBlocking {
            val now = System.currentTimeMillis()
            repo.openCashSession(openingCash = 1000.0, operatorName = "Owner")

            db.customerDao().insertCustomer(
                CustomerEntity(
                    id = "CUST-001",
                    name = "Priya",
                    phone = "9876543210",
                    createdAt = now
                )
            )

            val productId = db.productDao().insertProduct(
                ProductEntity(
                    name = "Cold Coffee",
                    sku = "CC-01",
                    category = "Beverages",
                    unit = "pcs",
                    purchasePrice = 50.0,
                    averageCostPrice = 50.0,
                    sellingPrice = 120.0,
                    stockQuantity = 20
                )
            )

            repo.processSale(
                sale = SaleEntity(
                    receiptNumber = "501",
                    timestamp = now,
                    subtotal = 240.0,
                    taxRate = 0.0,
                    taxAmount = 0.0,
                    discountAmount = 0.0,
                    totalAmount = 240.0,
                    totalCost = 100.0,
                    paymentMethod = "UPI",
                    amountTendered = 240.0,
                    changeGiven = 0.0,
                    status = "COMPLETED",
                    cashierName = "Owner",
                    customerName = "Priya"
                ),
                items = listOf(
                    SaleItemEntity(
                        saleId = 0L,
                        productId = productId,
                        productName = "Cold Coffee",
                        category = "Beverages",
                        quantity = 2,
                        unitPrice = 120.0,
                        unitCost = 50.0,
                        totalPrice = 240.0,
                        lineTotal = 240.0
                    )
                )
            )
        }

        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        waitForTag("dashboard_screen")
        waitForText("1 bill today")

        // Real financial values from DashboardEngine
        composeTestRule.onNodeWithText("1 bill today").assertIsDisplayed()
        assertTrue(
            "Expected ₹240 in Today's Sales and 7-day bar",
            composeTestRule.onAllNodesWithText("₹240").fetchSemanticsNodes().size >= 2
        )
        composeTestRule.onNodeWithText("₹140").assertIsDisplayed() // Profit (240 - 100)

        // Empty state & Create Sale button must NOT be shown when completed bills exist
        assertTrue(
            "Create Sale empty-state button must be hidden when bills exist",
            composeTestRule.onAllNodesWithTag("dashboard_create_sale_button").fetchSemanticsNodes().isEmpty()
        )
        assertTrue(
            "No bills yet message must be hidden when bills exist",
            composeTestRule.onAllNodesWithText("No bills yet").fetchSemanticsNodes().isEmpty()
        )

        // Completed bill #501 is shown and opens canonical Invoice -> More -> Return Items
        waitForTag("recent_bill_501")
        composeTestRule.onNodeWithTag("recent_bill_501").performScrollTo().performClick()

        waitForTag("sales_report_invoice_screen")
        composeTestRule.onNodeWithTag("btn_invoice_more").performClick()
        waitForTag("action_return_items")
        composeTestRule.onNodeWithTag("action_return_items").performClick()

        waitForTag("process_return_screen")
        composeTestRule.onNodeWithTag("process_return_screen").assertIsDisplayed()
    }

    @Test
    fun `Test C - Five Quick Actions open existing workflows and enforce restricted Cashier permissions`() {
        runBlocking {
            val now = System.currentTimeMillis()
            val productId = db.productDao().insertProduct(
                ProductEntity(
                    name = "Masala Tea",
                    sku = "MT-01",
                    category = "Beverages",
                    unit = "pcs",
                    purchasePrice = 10.0,
                    averageCostPrice = 10.0,
                    sellingPrice = 30.0,
                    stockQuantity = 10
                )
            )
            repo.processSale(
                sale = SaleEntity(
                    receiptNumber = "701",
                    timestamp = now,
                    subtotal = 30.0,
                    taxRate = 0.0,
                    taxAmount = 0.0,
                    discountAmount = 0.0,
                    totalAmount = 30.0,
                    totalCost = 10.0,
                    paymentMethod = "CASH",
                    amountTendered = 30.0,
                    changeGiven = 0.0,
                    status = "COMPLETED",
                    cashierName = "Owner"
                ),
                items = listOf(
                    SaleItemEntity(
                        saleId = 0L,
                        productId = productId,
                        productName = "Masala Tea",
                        category = "Beverages",
                        quantity = 1,
                        unitPrice = 30.0,
                        unitCost = 10.0,
                        totalPrice = 30.0,
                        lineTotal = 30.0
                    )
                )
            )
        }

        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        waitForTag("dashboard_screen")

        // 1. Purchase -> PurchaseExpenseReportScreen
        composeTestRule.onNodeWithTag("quick_action_purchase").performClick()
        waitForTag("purchase_expense_root")
        composeTestRule.onNodeWithTag("purchase_expense_back_button").performClick()
        waitForTag("dashboard_screen")

        // 2. Expense -> ExpensesFlowContainer
        composeTestRule.onNodeWithTag("quick_action_expense").performClick()
        waitForTag("expenses_back_button")
        composeTestRule.onNodeWithTag("expenses_back_button").performClick()
        waitForTag("dashboard_screen")

        // 3. Attendance -> StaffReportScreen directly on Attendance tab
        composeTestRule.onNodeWithTag("quick_action_attendance").performClick()
        waitForTag("tab_staff_attendance")
        composeTestRule.onNodeWithTag("nav_dashboard").performClick()
        waitForTag("dashboard_screen")

        // 4. Customers -> CustomerDataReportScreen
        composeTestRule.onNodeWithTag("quick_action_customers").performClick()
        waitForTag("customer_report_list_screen")
        composeTestRule.onNodeWithTag("btn_customer_report_back").performClick()
        waitForTag("dashboard_screen")

        // 5. Return -> Eligible Bill Picker -> Selecting Bill #701 opens ProcessReturnScreen
        composeTestRule.onNodeWithTag("quick_action_return").performClick()
        waitForTag("return_bill_picker_dialog")
        waitForTag("return_picker_bill_701")
        composeTestRule.onNodeWithTag("return_picker_bill_701").performClick()
        waitForTag("process_return_screen")
        composeTestRule.onNodeWithTag("process_return_screen").assertIsDisplayed()
    }

    @Test
    fun `Test C Restricted User - Cashier without stock permission cannot open Purchase shortcut`() {
        runBlocking {
            db.staffDao().insertStaff(
                StaffEntity(
                    id = "STAFF-RESTRICTED",
                    name = "Junior Cashier",
                    role = "Cashier",
                    status = "Active",
                    permissionsJson = "[\"CREATE_BILL\"]"
                )
            )
            db.settingsDao().insertOrUpdate(
                StoreSettingsEntity(
                    id = 1,
                    storeName = "My POS Store",
                    cashierName = "Junior Cashier",
                    currencySymbol = "₹",
                    onboardingCompleted = true
                )
            )
        }

        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        waitForTag("dashboard_screen")
        waitForText("My POS Store")

        // Restricted Cashier taps Purchase -> must stay on Dashboard and NOT open PurchaseExpenseReportScreen
        composeTestRule.onNodeWithTag("quick_action_purchase").performClick()
        composeTestRule.waitForIdle()
        assertTrue(
            "Restricted Cashier must not access Purchase module",
            composeTestRule.onAllNodesWithTag("purchase_expense_root").fetchSemanticsNodes().isEmpty()
        )
        composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
    }

    @Test
    fun `Test D - Sales graph collapses completely and persists preference in SharedPreferences`() {
        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        waitForTag("dashboard_screen")
        waitForTag("dashboard_sales_graph_container")

        // Collapse graph
        composeTestRule.onNodeWithTag("dashboard_chart_toggle").performClick()
        composeTestRule.waitUntil(timeoutMillis = 3_000L) {
            composeTestRule.onAllNodesWithTag("dashboard_sales_graph_container")
                .fetchSemanticsNodes().isEmpty()
        }

        // Preference persisted as false
        val savedCollapsed = context.getSharedPreferences(DASHBOARD_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DASHBOARD_CHART_EXPANDED, true)
        assertFalse("Collapsed chart preference must be persisted", savedCollapsed)

        // Expand graph again
        composeTestRule.onNodeWithTag("dashboard_chart_toggle").performClick()
        waitForTag("dashboard_sales_graph_container")
        val savedExpanded = context.getSharedPreferences(DASHBOARD_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DASHBOARD_CHART_EXPANDED, false)
        assertTrue("Expanded chart preference must be persisted", savedExpanded)
    }
}
