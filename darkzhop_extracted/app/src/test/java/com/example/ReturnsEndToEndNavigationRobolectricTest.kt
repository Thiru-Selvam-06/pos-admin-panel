package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.hardware.HardwareManager
import com.example.data.local.PosDatabase
import com.example.data.model.ProductEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.PosRepository
import com.example.ui.navigation.PosMainContainer
import com.example.ui.navigation.PosScreen
import com.example.ui.theme.PosTheme
import com.example.ui.viewmodel.PosViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Genuine End-to-End Compose + Robolectric Navigation Tests (Phase 9 & Phase 10).
 *
 * Mounts the REAL PosMainContainer(viewModel) backed by an in-memory Room v18 database
 * and exercises real user taps from:
 * - Home (Today's Bills) -> Completed Bill -> Invoice Details -> More -> Return Items ->
 *   Return Products -> Review & Confirm -> Return Recorded Successfully -> Reopened Original
 *   Invoice Return History -> Reports -> Returns & Refunds (Returns & Refunds tabs).
 * - Home -> View All (Sales History) -> Completed Bill -> Invoice Details -> More -> Return Items.
 * - Ineligible (already Voided) bill -> More -> Return Items clearly disabled with reason.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class ReturnsEndToEndNavigationRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: PosDatabase
    private lateinit var repo: PosRepository
    private lateinit var viewModel: PosViewModel

    private var productId: Long = 0L
    private var saleId: Long = 0L
    private var saleItemId: Long = 0L

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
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
            // Skip first-install onboarding so the app lands directly on Home (DashboardScreen)
            db.settingsDao().insertOrUpdate(
                StoreSettingsEntity(
                    id = 1,
                    storeName = "Cracker Shop",
                    cashierName = "Hema",
                    currencySymbol = "₹",
                    onboardingCompleted = true
                )
            )
            // Open cash session with ₹1,000.00
            repo.openCashSession(openingCash = 1000.0, operatorName = "Hema")

            // Seed Flower Pot (stock 10, price ₹75, cost ₹40)
            productId = db.productDao().insertProduct(
                ProductEntity(
                    name = "Flower Pot",
                    sku = "FP-01",
                    category = "Festive",
                    unit = "pcs",
                    purchasePrice = 40.0,
                    averageCostPrice = 40.0,
                    sellingPrice = 75.0,
                    stockQuantity = 10
                )
            )

            // Complete Bill #266: 3 x ₹75.00 = ₹225.00 Cash
            saleId = repo.processSale(
                sale = SaleEntity(
                    receiptNumber = "266",
                    timestamp = System.currentTimeMillis(),
                    subtotal = 225.0,
                    taxRate = 0.0,
                    taxAmount = 0.0,
                    discountAmount = 0.0,
                    totalAmount = 225.0,
                    totalCost = 120.0,
                    paymentMethod = "CASH",
                    amountTendered = 225.0,
                    changeGiven = 0.0,
                    status = "COMPLETED",
                    cashierName = "Hema"
                ),
                items = listOf(
                    SaleItemEntity(
                        saleId = 0L,
                        productId = productId,
                        productName = "Flower Pot",
                        category = "Festive",
                        quantity = 3,
                        unitPrice = 75.0,
                        unitCost = 40.0,
                        totalPrice = 225.0,
                        lineTotal = 225.0
                    )
                )
            )
            repo.recordCashSaleInActiveSession(225.0)
            saleItemId = db.saleDao().getSaleWithItemsById(saleId)!!.items.first().id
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
    fun `Test A B C E G - Home to Completed Bill to More to Return Items to Confirm to Success to Reopened Invoice and Reports`() {
        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        // 1. Land on Home (DashboardScreen) and confirm saved Bill #266 appears in Today's Bills
        waitForTag("dashboard_screen")
        waitForTag("recent_bill_266")

        // 2. Tap completed Bill #266 directly on Home
        composeTestRule.onNodeWithTag("recent_bill_266").performScrollTo().performClick()

        // 3. Canonical full-screen Invoice Details opens with saved Room items & ₹225.00 total
        waitForTag("sales_report_invoice_screen")
        composeTestRule.onNodeWithText("#266").assertIsDisplayed()
        composeTestRule.onNodeWithText("Flower Pot", substring = true).performScrollTo().assertIsDisplayed()

        // 4. Tap More -> Return Items
        composeTestRule.onNodeWithTag("btn_invoice_more").performScrollTo().performClick()
        waitForTag("action_return_items")
        composeTestRule.onNodeWithTag("action_return_items").assertIsEnabled().performClick()

        // 5. Return Products form opens for Bill #266 with Flower Pot and remaining qty 3
        waitForTag("process_return_screen")
        composeTestRule.onNodeWithText("Return Products").assertIsDisplayed()
        composeTestRule.onNodeWithText("Bill #266").assertIsDisplayed()
        composeTestRule.onNodeWithText("Flower Pot").assertIsDisplayed()
        composeTestRule.onNodeWithText("Purchased: 3 pcs", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithText("Available to Return: 3", substring = true).assertIsDisplayed()

        // 6. Select return quantity = 1, Manufacturing Defect, Defective (Not Restocked), Cash Refund Now
        composeTestRule.onNodeWithTag("btn_qty_inc_$saleItemId").performScrollTo().performClick()
        composeTestRule.onNodeWithText("Return Value: ₹75.00").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("btn_review_process_return").assertIsEnabled().performClick()

        // 7. Review & Confirm modal appears -> Confirm Return
        waitForTag("btn_confirm_return_submit")
        composeTestRule.onNodeWithTag("btn_confirm_return_submit").performClick()

        // 8. Return Recorded Successfully screen appears with RET-266-01 & ₹75.00
        waitForTag("return_success_screen")
        composeTestRule.onNodeWithText("Return Recorded Successfully").assertIsDisplayed()
        composeTestRule.onNodeWithText("RET-266-01").assertIsDisplayed()
        composeTestRule.onAllNodesWithText("₹75.00", substring = true)[0].assertIsDisplayed()

        // 9. Verify real Room persistence, stock & cash drawer reconciliation
        runBlocking {
            val savedReturns = db.returnsRefundsDao().getAllReturnsWithItemsSync()
            val savedRefunds = db.returnsRefundsDao().getAllRefundsSync()
            assertEquals(1, savedReturns.size)
            assertEquals("RET-266-01", savedReturns.first().salesReturn.returnNumber)
            assertEquals(75.0, savedReturns.first().salesReturn.totalReturnValue, 0.001)
            assertEquals(1, savedRefunds.size)
            assertEquals("REF-266-01", savedRefunds.first().refundNumber)
            assertEquals("PAID", savedRefunds.first().status)
            // Defective item NOT restocked (10 - 3 sold = 7)
            assertEquals(7, db.productDao().getProductById(productId)!!.stockQuantity)
            // Cash drawer: 1000 + 225 sale - 75 cash refund = 1150
            assertEquals(1150.0, db.masterUpdateDao().getActiveCashSessionSync()!!.expectedClosingCash, 0.001)
            // Original invoice preserved untouched at ₹225.00
            assertEquals(225.0, db.saleDao().getSaleWithItemsById(saleId)!!.sale.totalAmount, 0.001)
        }

        // 10. Done -> Reopens Original Invoice showing Return & Refund History (Original ₹225, Net ₹150, RET-266-01)
        composeTestRule.onNodeWithTag("btn_success_done").performClick()
        waitForTag("sales_report_invoice_screen")
        waitForTag("invoice_link_return_RET-266-01")
        composeTestRule.onNodeWithTag("invoice_link_return_RET-266-01").performScrollTo().assertIsDisplayed()
        composeTestRule.onAllNodesWithText("₹150.00", substring = true)[0].performScrollTo().assertIsDisplayed()

        // 11. Back to Home -> Open Reports -> Returns & Refunds -> verify RET-266-01 & REF-266-01
        composeTestRule.onNodeWithTag("btn_invoice_back").performScrollTo().performClick()
        waitForTag("dashboard_screen")

        composeTestRule.onNodeWithTag(PosScreen.REPORTS.testTag).performClick()
        waitForTag("reports_screen")
        repeat(4) {
            if (composeTestRule.onAllNodesWithTag("all_report_return_report", useUnmergedTree = true)
                    .fetchSemanticsNodes().isEmpty()
            ) {
                composeTestRule.onNodeWithTag("reports_screen").performTouchInput { swipeUp() }
                composeTestRule.waitForIdle()
            }
        }
        waitForTag("all_report_return_report")
        composeTestRule.onNodeWithTag("all_report_return_report").performClick()

        waitForTag("returns_and_refunds_screen")
        waitForTag("return_card_RET-266-01")
        composeTestRule.onNodeWithTag("return_card_RET-266-01").assertIsDisplayed()

        composeTestRule.onNodeWithTag("tab_refunds").performClick()
        waitForTag("refund_card_REF-266-01")
        composeTestRule.onNodeWithTag("refund_card_REF-266-01").assertIsDisplayed()
    }

    @Test
    fun `Test E - Home View All Sales History opens canonical Invoice and Return Products form`() {
        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        waitForTag("dashboard_screen")
        composeTestRule.onNodeWithTag("dashboard_view_all_bills").performScrollTo().performClick()

        waitForTag("sales_screen")
        waitForTag("sale_card_266")
        composeTestRule.onNodeWithTag("sale_card_266").performClick()

        waitForTag("sales_report_invoice_screen")
        composeTestRule.onNodeWithTag("btn_invoice_more").performClick()
        waitForTag("action_return_items")
        composeTestRule.onNodeWithTag("action_return_items").performClick()

        waitForTag("process_return_screen")
        composeTestRule.onNodeWithText("Return Products").assertIsDisplayed()
        composeTestRule.onNodeWithText("Flower Pot").assertIsDisplayed()
    }

    @Test
    fun `Test D - Voided bill clearly displays disabled Return Items reason instead of silently failing`() {
        runBlocking {
            repo.voidSale(saleId, reason = "Duplicate entry", staffName = "Hema")
        }

        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }

        waitForTag("dashboard_screen")
        composeTestRule.onNodeWithTag("dashboard_view_all_bills").performScrollTo().performClick()
        waitForTag("sale_card_266")
        composeTestRule.onNodeWithTag("sale_card_266").performClick()

        waitForTag("sales_report_invoice_screen")
        composeTestRule.onNodeWithTag("btn_invoice_more").performClick()
        waitForTag("action_return_items_unavailable")
        composeTestRule.onNodeWithTag("action_return_items_unavailable").assertIsNotEnabled()
        waitForText("Unavailable — this bill is already voided", substring = true)
    }
}
