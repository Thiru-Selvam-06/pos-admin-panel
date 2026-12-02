package com.example

import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudOutletRecord
import com.example.data.cloud.CloudRecordCodec
import com.example.data.cloud.CloudRecordEntityType
import com.example.data.cloud.CloudSyncApplicator
import com.example.data.local.PosDatabase
import com.example.data.model.BalanceSheetPeriodMode
import com.example.data.model.CloudOutboxOperation
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.ExpenseFilterState
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.LoyaltySettingsEntity
import com.example.data.model.MovementType
import com.example.data.model.ProductEntity
import com.example.data.model.ProfitLossTimeframe
import com.example.data.model.PurchaseEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.ReturnItemCondition
import com.example.data.model.ReturnReasonOption
import com.example.data.model.ReturnResolutionType
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StaffMember
import com.example.data.model.StockDisposition
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.VendorCreditActionType
import com.example.data.repository.BalanceSheetEngine
import com.example.data.repository.DashboardEngine
import com.example.data.repository.ExpensesCalculationEngine
import com.example.data.repository.GstReportEngine
import com.example.data.repository.InventoryCostingEngine
import com.example.data.repository.PosRepository
import com.example.data.repository.ProfitLossEngine
import com.example.data.repository.ReturnsRefundsEngine
import com.example.data.repository.StaffReportEngine
import com.example.ui.screens.reports.customer.CustomerReportCalculationEngine
import com.example.ui.screens.reports.ordertype.OrderTypeCalculationEngine
import com.example.ui.screens.reports.ordertype.OrderTypeTimeframe
import com.example.ui.screens.reports.sales.SalesReportCalculationEngine
import com.example.ui.screens.reports.sales.SalesReportDateRange
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CloudPhase7OperationsAndReportsSyncTest {

    @After
    fun tearDown(): Unit {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
        PosDatabase.closeInactiveDatabasesExcept("__none__")
    }

    @Test
    fun phase7Operations_syncAcrossDevicesIdempotentlyAndReconcileAllReportEngines(): Unit = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val scopeA = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_owner_p7",
            businessId = "biz_p7",
            outletId = "out_p7"
        )
        val scopeB = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_dev_b_p7",
            businessId = "biz_p7",
            outletId = "out_p7"
        )

        // Ensure Device B has higher SQLite auto-increment IDs so FK remapping is stressed for every table
        val dbB = PosDatabase.setActiveWorkspaceScope(context, scopeB)
        repeat(7) { idx ->
            val pId = dbB.productDao().insertProduct(
                ProductEntity(sku = "TMP-$idx", name = "Tmp$idx", category = "Tmp", sellingPrice = 10.0)
            )
            dbB.productDao().deleteProduct(pId)
            dbB.saleDao().insertSale(
                SaleEntity(
                    receiptNumber = "TMP-S-$idx",
                    subtotal = 0.0,
                    taxRate = 0.0,
                    taxAmount = 0.0,
                    discountAmount = 0.0,
                    totalAmount = 0.0,
                    totalCost = 0.0,
                    paymentMethod = "CASH",
                    amountTendered = 0.0,
                    changeGiven = 0.0
                )
            )
        }
        dbB.saleDao().clearAllSales()
        repeat(5) { idx ->
            val pId = dbB.purchaseDao().insertPurchase(PurchaseEntity(purchaseNumber = "TMP-P-$idx", supplierName = "Tmp"))
            dbB.purchaseDao().deletePurchase(pId)
        }

        // Activate Device A
        val dbA = PosDatabase.setActiveWorkspaceScope(context, scopeA)
        val repoA = PosRepository(
            productDao = dbA.productDao(),
            saleDao = dbA.saleDao(),
            settingsDao = dbA.settingsDao(),
            rawMaterialDao = dbA.rawMaterialDao(),
            inventoryMovementDao = dbA.inventoryMovementDao(),
            posDatabase = dbA,
            context = context
        )

        val now = System.currentTimeMillis()
        repoA.updateSettings(
            StoreSettingsEntity(
                storeName = "Kaveri Foods",
                taxId = "29ABCDE1234F1Z5",
                pricingPolicyMode = "MANUAL",
                defaultTaxRate = 5.0
            )
        )
        repoA.saveLoyaltySettings(
            LoyaltySettingsEntity(
                isEnabled = true,
                spendAmountForPoint = 100.0,
                pointsAwardedPerThreshold = 2,
                minEligibleBillAmount = 50.0,
                redemptionValuePerPoint = 5.0
            )
        )

        val staff1 = StaffEntity(
            id = "STF-01",
            name = "Priya Nair",
            phone = "+919876500111",
            role = "Cashier",
            status = "Active",
            monthlySalary = 18000.0,
            pinHash = "sha256_opaque_hash_123456"
        )
        repoA.insertStaffMember(staff1)

        repoA.addExpenseVendor(
            name = "Annapurna Wholesale",
            defaultCategory = ExpensePrimaryCategory.PURCHASE_INVOICE.displayName,
            phone = "+919800112233",
            gstin = "29XYZAB5678C1Z2"
        )
        repoA.addExpenseSubcategory(ExpensePrimaryCategory.SHOP_EXPENSE.displayName, "Generator Fuel")

        val rmCoffee = RawMaterialEntity(
            id = "rm_coffee",
            name = "Filter Coffee Powder",
            currentStock = 2000.0,
            unit = "g",
            unitCost = 0.80
        )
        repoA.insertRawMaterial(rmCoffee)

        val prodTeaId = repoA.insertProduct(
            ProductEntity(
                sku = "TEA-500",
                name = "Assam Tea Pack",
                category = "Beverages",
                sellingPrice = 200.0,
                purchasePrice = 100.0,
                averageCostPrice = 100.0,
                stockQuantity = 20,
                taxPercentage = 5.0
            )
        )

        val cust1 = repoA.enrollCustomerInLoyalty(name = "Arjun Rao", phone = "+919900110022")

        // 1. Cash Drawer session open + deposit + withdrawal
        repoA.openCashSession(openingCash = 2000.0, operatorName = "Owner")
        repoA.recordCashDeposit(amount = 500.0, reason = "Petty change top-up", operatorName = "Owner")
        repoA.recordCashWithdrawal(amount = 200.0, reason = "Courier charges", operatorName = "Owner", approvalRef = "APR-1")

        // 2. Inventory Purchase with excess payment -> generates Vendor Credit + Stock Receipt + Direct ITC Purchase
        val purCreateRes = repoA.createExpenseWithInitialPayment(
            dateMillis = now,
            primaryCategory = ExpensePrimaryCategory.PURCHASE_INVOICE,
            subcategory = "Inventory",
            vendorName = "Annapurna Wholesale",
            description = "Restock Assam Tea",
            paymentMethod = "UPI",
            totalAmount = 1200.0,
            paidNow = 1400.0, // 200.0 excess becomes Vendor Credit
            operatorName = "Owner",
            productId = prodTeaId,
            productName = "Assam Tea Pack",
            purchasedQuantity = 10.0,
            itemUnitCost = 120.0
        )
        assertTrue(purCreateRes.isSuccess)

        val stkRecRes = repoA.recordCatalogueStockUpdate(
            productId = prodTeaId,
            quantityChange = 5,
            isPurchaseReceipt = true,
            purchaseUnitCost = 130.0,
            supplierName = "Annapurna Wholesale",
            operatorName = "Owner"
        )
        assertTrue(stkRecRes.isSuccess)

        val gstPurId = repoA.recordPurchase(
            PurchaseEntity(
                purchaseNumber = "GST-PO-001",
                supplierName = "Annapurna Wholesale",
                supplierGstin = "29XYZAB5678C1Z2",
                invoiceDate = now,
                postingDate = now,
                taxableAmount = 1000.0,
                cgstAmount = 25.0,
                sgstAmount = 25.0,
                totalTax = 50.0,
                totalAmount = 1050.0,
                itcEligibility = "ELIGIBLE",
                status = "FINALIZED",
                expenseCategory = "Purchase Invoice"
            )
        )
        repoA.updatePurchaseItcEligibility(gstPurId, "ELIGIBLE")

        // 3. Operating Expense + partial payment + reversal
        val expId = repoA.createExpenseWithInitialPayment(
            dateMillis = now,
            primaryCategory = ExpensePrimaryCategory.SHOP_EXPENSE,
            subcategory = "Generator Fuel",
            vendorName = "City Fuel Station",
            description = "Monthly DG diesel",
            paymentMethod = "Cash",
            totalAmount = 3000.0,
            paidNow = 1000.0,
            operatorName = "Owner"
        ).getOrThrow()

        val expPay2 = repoA.recordExpensePayment(
            expenseId = expId,
            amountPaidNow = 800.0,
            paymentMethod = "UPI",
            recordedBy = "Owner"
        ).getOrThrow()
        val expPay3 = repoA.recordExpensePayment(
            expenseId = expId,
            amountPaidNow = 400.0,
            paymentMethod = "Cash",
            recordedBy = "Owner"
        ).getOrThrow()
        assertTrue(repoA.reverseExpensePayment(expPay3.id, "Duplicate entry", "Owner").isSuccess)
        assertTrue(
            repoA.recordVendorCreditAction(
                vendorId = "VEND-MISC",
                vendorName = "Annapurna Wholesale",
                amount = 50.0,
                transactionType = VendorCreditActionType.CREATED_EXCESS_PAYMENT,
                notes = "Adjustment credit"
            ).isSuccess
        )

        // 4. Staff Attendance & Payroll
        repoA.clockInStaff("STF-01", "Priya Nair", "Cashier", "2026-11-28")
        repoA.clockOutStaff("STF-01")
        assertTrue(
            repoA.recordStaffSalaryDisbursement(
                staffId = "STF-01",
                staffName = "Priya Nair",
                month = "2026-11",
                amount = 18000.0,
                paymentMethod = "Bank Transfer"
            ).isSuccess
        )

        // 5. Sales Checkout + Cash Drawer + Loyalty + Credit Bill + Customer Payments & Reversal
        val prodA = dbA.productDao().getProductById(prodTeaId)!!
        val sale1Id = repoA.processSale(
            sale = SaleEntity(
                receiptNumber = "BILL-P7-001",
                timestamp = now,
                subtotal = 571.43,
                taxRate = 5.0,
                taxAmount = 28.57,
                discountAmount = 0.0,
                totalAmount = 600.0,
                totalCost = prodA.averageCostPrice * 3.0,
                paymentMethod = "CASH",
                amountTendered = 600.0,
                changeGiven = 0.0,
                customerId = cust1.id,
                customerName = cust1.name,
                customerPhone = cust1.phone,
                cashierName = "Priya Nair",
                invoiceNumber = "INV-P7-001",
                invoiceDate = now,
                postingDate = now,
                taxableAmount = 571.43,
                cgstAmount = 14.29,
                sgstAmount = 14.28,
                totalTax = 28.57,
                invoiceClassification = "B2C",
                taxSnapshotVersion = "V1_CENTRAL",
                taxDataCompleteness = "COMPLETE",
                orderType = "Takeaway"
            ),
            items = listOf(
                SaleItemEntity(
                    saleId = 0L,
                    productId = prodTeaId,
                    productName = prodA.name,
                    category = prodA.category,
                    quantity = 3,
                    unitPrice = 200.0,
                    unitCost = prodA.averageCostPrice,
                    totalPrice = 600.0,
                    hsnSac = "0902",
                    taxRate = 5.0,
                    taxableAmount = 571.43,
                    cgstAmount = 14.29,
                    sgstAmount = 14.28,
                    totalTax = 28.57,
                    lineTotal = 600.0
                )
            )
        )
        repoA.recordCashSaleInActiveSession(600.0)
        val awarded = repoA.awardLoyaltyPoints(sale1Id, cust1.id, cust1.phone, "BILL-P7-001", 600.0)
        assertTrue(awarded > 0)
        assertTrue(repoA.redeemLoyaltyPoints(cust1.id, cust1.phone, 4, 20.0, "BILL-P7-002"))

        repoA.recordDirectCreditBill(
            customerId = cust1.id,
            customerName = cust1.name,
            amount = 500.0,
            billNumber = "BILL-P7-CR01",
            notes = "Credit supplies",
            cashierName = "Priya Nair"
        )
        val payOk = repoA.recordCustomerPayment(
            customerId = cust1.id,
            customerName = cust1.name,
            amount = 300.0,
            paymentMethod = "CASH",
            receivedBy = "Priya Nair",
            referenceBillNumber = "BILL-P7-CR01"
        ).getOrThrow()
        val payRev = repoA.recordCustomerPayment(
            customerId = cust1.id,
            customerName = cust1.name,
            amount = 100.0,
            paymentMethod = "UPI",
            receivedBy = "Priya Nair"
        ).getOrThrow()
        assertTrue(repoA.reverseCustomerPayment(payRev.id, "Owner", "Test reversal").isSuccess)

        // 6. Sales Return (Quarantine -> Inspect/Restock + Refund Pending -> Settle + Standalone Refund + Purchase Return)
        val saleItems1 = dbA.saleDao().getSaleItemsBySaleId(sale1Id)
        val retOutcome = repoA.processItemReturn(
            saleId = sale1Id,
            lineRequests = listOf(
                ReturnsRefundsEngine.ReturnLineRequest(
                    saleItem = saleItems1.first(),
                    returnQuantity = 1.0,
                    unit = "pcs",
                    reason = ReturnReasonOption.CUSTOMER_RETURN,
                    condition = ReturnItemCondition.INSPECTION_PENDING,
                    stockDisposition = StockDisposition.QUARANTINE
                )
            ),
            resolutionType = ReturnResolutionType.REFUND_PENDING,
            refundMethod = "CASH",
            operatorName = "Owner",
            operationKey = "RET_P7_001"
        ).getOrThrow()
        assertTrue(repoA.approveInspectionDisposition(retOutcome.salesReturn.items.first().id, restockToSaleable = true, operatorName = "Owner").isSuccess)
        val pendingRefund = retOutcome.refundRecord!!
        assertTrue(repoA.settlePendingRefund(pendingRefund.id, pendingRefund.approvedAmount, "CASH", operatorName = "Owner").isSuccess)

        assertTrue(
            repoA.recordStandaloneRefund(
                saleId = sale1Id,
                amount = 25.0,
                method = "CASH",
                reason = "Goodwill partial refund",
                payImmediately = true,
                operatorName = "Owner",
                operationKey = "SREF_P7_001"
            ).isSuccess
        )

        assertTrue(
            repoA.recordPurchaseReturn(
                productId = prodTeaId,
                supplierName = "Annapurna Wholesale",
                returnedQuantity = 2,
                supplierCreditUnitCost = 120.0,
                referenceNumber = "PR-P7-001",
                reason = "Damaged batch",
                staffName = "Owner"
            ).isSuccess
        )

        repoA.closeAndReconcileCashSession(countedClosingCash = 2675.0, operatorName = "Owner", notes = "Evening shift")

        // Verify expPay2 was also used cleanly without compiler warnings
        assertTrue(expPay2.id > 0L)
        assertTrue(payOk.id > 0L)

        // =========================================================================
        // SIMULATE REAL CLOUD SERVER RELAY (UPSERT + DELETE + TRANSACTIONAL STOCK_DELTA)
        // =========================================================================
        val outboxA = dbA.syncOutboxDao().getActionableOutboxItems()
        assertTrue("Expected rich Phase 7 outbox records, got ${outboxA.size}", outboxA.size >= 25)

        val serverDocs = linkedMapOf<String, CloudOutletRecord>()
        var serverRev = 1L
        outboxA.sortedBy { it.createdAtMs }.forEach { op ->
            val currentRev = serverRev++
            if (op.operationType == CloudOutboxOperation.STOCK_DELTA) {
                val existing = serverDocs[op.canonicalRecordId]
                val basePayload = existing?.payloadJson ?: op.payloadJson
                val deltaRes = CloudRecordCodec.applyStockDeltaToPayloadJson(
                    targetEntityType = CloudRecordEntityType.valueOf(op.entityType),
                    existingPayloadJson = basePayload,
                    delta = op.stockDelta,
                    unitCost = op.stockUnitCost,
                    movementType = op.stockMovementType.ifBlank { "SALE" }
                )
                serverDocs[op.canonicalRecordId] = CloudOutletRecord(
                    id = op.canonicalRecordId,
                    businessId = "biz_p7",
                    outletId = "out_p7",
                    ownerUserId = "uid_owner_p7",
                    authorizedMemberUids = listOf("uid_owner_p7", "uid_dev_b_p7"),
                    entityType = op.entityType,
                    localRecordKey = op.localRecordKey,
                    schemaVersion = 1L,
                    revision = currentRev,
                    deletedFlag = false,
                    updatedByUserId = "uid_owner_p7",
                    deviceId = "dev_a",
                    payloadJson = deltaRes.updatedPayloadJson,
                    payloadHash = deltaRes.updatedPayloadHash,
                    clientUpdatedAtMs = op.updatedAtMs
                )
            } else {
                serverDocs[op.canonicalRecordId] = CloudOutletRecord(
                    id = op.canonicalRecordId,
                    businessId = "biz_p7",
                    outletId = "out_p7",
                    ownerUserId = "uid_owner_p7",
                    authorizedMemberUids = listOf("uid_owner_p7", "uid_dev_b_p7"),
                    entityType = op.entityType,
                    localRecordKey = op.localRecordKey,
                    schemaVersion = 1L,
                    revision = currentRev,
                    deletedFlag = (op.operationType == CloudOutboxOperation.DELETE),
                    updatedByUserId = "uid_owner_p7",
                    deviceId = "dev_a",
                    payloadJson = op.payloadJson,
                    payloadHash = op.payloadHash.ifBlank { CloudRecordCodec.sha256Hex(op.payloadJson) },
                    clientUpdatedAtMs = op.updatedAtMs
                )
            }
        }

        // Apply on Device B (switch active scope to B cleanly)
        PosDatabase.setActiveWorkspaceScope(context, scopeB)
        val applicatorB = CloudSyncApplicator(dbB, localDeviceId = "dev_b")
        // Shuffle to prove dependency-order sorting works across all Phase 7 entities
        val shuffledBatch = serverDocs.values.toList().reversed()
        val firstApply = applicatorB.applyRemoteRecords(shuffledBatch)
        assertEquals("Every server doc must apply with 0 failures", serverDocs.size, firstApply.appliedCount)
        assertEquals("Zero echo outbox writes allowed", 0, dbB.syncOutboxDao().getUnsyncedOutboxCount())

        // Replay exact same cloud snapshot again to prove zero duplicates!
        val replayApply = applicatorB.applyRemoteRecords(shuffledBatch)
        assertEquals(0, replayApply.appliedCount)

        // =========================================================================
        // VERIFY RECONCILIATION ACROSS ALL 14 REPORT ENGINES & LEDGERS (dbA vs dbB)
        // =========================================================================
        val startRange = now - 86_400_000L
        val endRange = now + 86_400_000L

        val salesA = dbA.saleDao().getAllSalesWithItemsSync()
        val salesB = dbB.saleDao().getAllSalesWithItemsSync()
        val custsA = dbA.customerDao().getAllCustomers()
        val custsB = dbB.customerDao().getAllCustomers()
        val cPayA = dbA.customerPaymentDao().getAllPayments()
        val cPayB = dbB.customerPaymentDao().getAllPayments()
        val purchA = dbA.purchaseDao().getAllPurchasesSync()
        val purchB = dbB.purchaseDao().getAllPurchasesSync()
        val expPayA = dbA.purchaseDao().getAllExpensePaymentsSync()
        val expPayB = dbB.purchaseDao().getAllExpensePaymentsSync()
        val vcA = dbA.purchaseDao().getAllVendorCreditTransactionsSync()
        val vcB = dbB.purchaseDao().getAllVendorCreditTransactionsSync()
        val cdnA = dbA.purchaseDao().getAllCreditDebitNotesSync()
        val cdnB = dbB.purchaseDao().getAllCreditDebitNotesSync()
        val retA = dbA.returnsRefundsDao().getAllReturnsWithItemsSync()
        val retB = dbB.returnsRefundsDao().getAllReturnsWithItemsSync()
        val refA = dbA.returnsRefundsDao().getAllRefundsSync()
        val refB = dbB.returnsRefundsDao().getAllRefundsSync()
        val prodsA = dbA.productDao().getAllProductsSync()
        val prodsB = dbB.productDao().getAllProductsSync()

        // Row counts match 1:1 (proves zero duplications)
        assertEquals(salesA.size, salesB.size)
        assertEquals(purchA.size, purchB.size)
        assertEquals(expPayA.size, expPayB.size)
        assertEquals(vcA.size, vcB.size)
        assertEquals(cdnA.size, cdnB.size)
        assertEquals(retA.size, retB.size)
        assertEquals(refA.size, refB.size)
        assertEquals(cPayA.size, cPayB.size)

        // 1. DashboardEngine
        val dashA = DashboardEngine.computeDashboardMetrics(salesA, custsA, cPayA, 7, now, retA, refA)
        val dashB = DashboardEngine.computeDashboardMetrics(salesB, custsB, cPayB, 7, now, retB, refB)
        assertEquals(dashA.todaySales, dashB.todaySales, 0.01)
        assertEquals(dashA.todayProfit, dashB.todayProfit, 0.01)
        assertEquals(dashA.todayBillsCount, dashB.todayBillsCount)

        // 2. ProfitLossEngine
        val plA = ProfitLossEngine.calculateProfitLossReport(
            salesA, purchA, prodsA, ProfitLossTimeframe.TODAY, startRange, endRange, startRange - 86_400_000L, startRange - 1, cdnA
        )
        val plB = ProfitLossEngine.calculateProfitLossReport(
            salesB, purchB, prodsB, ProfitLossTimeframe.TODAY, startRange, endRange, startRange - 86_400_000L, startRange - 1, cdnB
        )
        assertEquals(plA.summary.netRevenue, plB.summary.netRevenue, 0.01)
        assertEquals(plA.summary.grossProfit, plB.summary.grossProfit, 0.01)
        assertEquals(plA.summary.operatingExpenses, plB.summary.operatingExpenses, 0.01)
        assertEquals(plA.summary.netProfit, plB.summary.netProfit, 0.01)

        // 3. BalanceSheetEngine
        val bsA = BalanceSheetEngine.calculateBalanceSheet(
            salesA, purchA, cPayA, BalanceSheetPeriodMode.DAILY, startRange, endRange, "Today", "Today"
        )
        val bsB = BalanceSheetEngine.calculateBalanceSheet(
            salesB, purchB, cPayB, BalanceSheetPeriodMode.DAILY, startRange, endRange, "Today", "Today"
        )
        assertEquals(bsA.kpi.netPosition.toDouble(), bsB.kpi.netPosition.toDouble(), 0.01)
        assertEquals(bsA.kpi.cashCollected.toDouble(), bsB.kpi.cashCollected.toDouble(), 0.01)
        assertEquals(bsA.kpi.expenses.toDouble(), bsB.kpi.expenses.toDouble(), 0.01)

        // 4. GstReportEngine (Summary + GSTR-1 + GSTR-3B)
        val gstSumA = GstReportEngine.compileGstSummary("Today", startRange, endRange, salesA, purchA, cdnA)
        val gstSumB = GstReportEngine.compileGstSummary("Today", startRange, endRange, salesB, purchB, cdnB)
        assertEquals(gstSumA.totalOutputGst, gstSumB.totalOutputGst, 0.01)
        assertEquals(gstSumA.taxableSales, gstSumB.taxableSales, 0.01)
        val gstr1A = GstReportEngine.compileGstr1("Today", startRange, endRange, salesA, cdnA)
        val gstr1B = GstReportEngine.compileGstr1("Today", startRange, endRange, salesB, cdnB)
        assertEquals(gstr1A.taxableValue, gstr1B.taxableValue, 0.01)
        assertEquals(gstr1A.totalOutputGst, gstr1B.totalOutputGst, 0.01)
        val gstr3bA = GstReportEngine.compileGstr3b("Today", startRange, endRange, salesA, purchA, cdnA)
        val gstr3bB = GstReportEngine.compileGstr3b("Today", startRange, endRange, salesB, purchB, cdnB)
        assertEquals(gstr3bA.estimatedNetGst, gstr3bB.estimatedNetGst, 0.01)

        // 5. ExpensesCalculationEngine
        val expOverA = ExpensesCalculationEngine.compileOverviewData(purchA, expPayA, ExpenseFilterState(), now)
        val expOverB = ExpensesCalculationEngine.compileOverviewData(purchB, expPayB, ExpenseFilterState(), now)
        assertEquals(expOverA.totalExpenses, expOverB.totalExpenses, 0.01)
        assertEquals(expOverA.totalPaid, expOverB.totalPaid, 0.01)
        assertEquals(expOverA.totalDue, expOverB.totalDue, 0.01)
        assertEquals(expOverA.periodMatchedRecords.size, expOverB.periodMatchedRecords.size)

        // 6. InventoryCostingEngine (Stock Valuation + Vendor Summary & Credit)
        val valA = prodsA.sumOf { p ->
            InventoryCostingEngine.calculateInventoryValuation(
                stockQuantity = p.stockQuantity.toDouble(),
                averageCost = p.averageCostPrice,
                fallbackPurchasePrice = p.purchasePrice,
                fallbackSellingPrice = p.sellingPrice
            )
        }
        val valB = prodsB.sumOf { p ->
            InventoryCostingEngine.calculateInventoryValuation(
                stockQuantity = p.stockQuantity.toDouble(),
                averageCost = p.averageCostPrice,
                fallbackPurchasePrice = p.purchasePrice,
                fallbackSellingPrice = p.sellingPrice
            )
        }
        assertEquals(valA, valB, 0.01)
        val vendA = dbA.purchaseDao().getAllExpenseVendorsSync().first { it.name == "Annapurna Wholesale" }
        val vendB = dbB.purchaseDao().getAllExpenseVendorsSync().first { it.name == "Annapurna Wholesale" }
        val vendSumA = InventoryCostingEngine.buildVendorSummary(
            vendorId = vendA.id,
            vendorName = vendA.name,
            purchases = purchA,
            transactions = vcA
        )
        val vendSumB = InventoryCostingEngine.buildVendorSummary(
            vendorId = vendB.id,
            vendorName = vendB.name,
            purchases = purchB,
            transactions = vcB
        )
        assertEquals(vendSumA.totalDue, vendSumB.totalDue, 0.01)
        assertEquals(vendSumA.availableCredit, vendSumB.availableCredit, 0.01)

        // 7. StaffReportEngine (+ Attendance & Payroll)
        val staffRepA = StaffReportEngine.generateStaffReport(
            salesA, cPayA, startRange, endRange, "Today", "Today",
            configuredStaff = dbA.staffDao().getAllStaff().map { StaffMember(it.id, it.name, it.role) }
        )
        val staffRepB = StaffReportEngine.generateStaffReport(
            salesB, cPayB, startRange, endRange, "Today", "Today",
            configuredStaff = dbB.staffDao().getAllStaff().map { StaffMember(it.id, it.name, it.role) }
        )
        assertEquals(staffRepA.totalRevenue.toDouble(), staffRepB.totalRevenue.toDouble(), 0.01)
        assertEquals(dbA.staffDao().getAllAttendanceSync().size, dbB.staffDao().getAllAttendanceSync().size)
        assertEquals(dbA.staffDao().getAllPayrollSync().sumOf { it.paidSalary }, dbB.staffDao().getAllPayrollSync().sumOf { it.paidSalary }, 0.01)

        // 8. ReturnsRefundsEngine
        val retMetA = ReturnsRefundsEngine.computeReturnsMetrics(retA)
        val retMetB = ReturnsRefundsEngine.computeReturnsMetrics(retB)
        assertEquals(retMetA.totalReturnValue, retMetB.totalReturnValue, 0.01)
        assertEquals(retMetA.restockedUnits, retMetB.restockedUnits, 0.001)
        val refMetA = ReturnsRefundsEngine.computeRefundsMetrics(refA)
        val refMetB = ReturnsRefundsEngine.computeRefundsMetrics(refB)
        assertEquals(refMetA.refundsPaid, refMetB.refundsPaid, 0.01)
        assertEquals(refMetA.refundsPending, refMetB.refundsPending, 0.01)

        // 9. Loyalty Ledger & Customer Points
        assertEquals(
            dbA.loyaltyDao().getAllTransactionsSync().sumOf { it.points },
            dbB.loyaltyDao().getAllTransactionsSync().sumOf { it.points }
        )
        assertEquals(
            dbA.customerDao().getCustomerById(cust1.id)?.availablePoints,
            dbB.customerDao().getCustomerById(cust1.id)?.availablePoints
        )

        // 10. SalesReportCalculationEngine
        val salesSummaryA = SalesReportCalculationEngine.computeSummaryMetrics(
            sales = salesA,
            payments = cPayA,
            dateRange = SalesReportDateRange.CUSTOM,
            customStartDate = startRange,
            customEndDate = endRange,
            salesReturns = retA,
            refundRecords = refA
        )
        val salesSummaryB = SalesReportCalculationEngine.computeSummaryMetrics(
            sales = salesB,
            payments = cPayB,
            dateRange = SalesReportDateRange.CUSTOM,
            customStartDate = startRange,
            customEndDate = endRange,
            salesReturns = retB,
            refundRecords = refB
        )
        assertEquals(salesSummaryA.totalSales, salesSummaryB.totalSales, 0.01)
        assertEquals(salesSummaryA.distinctBillsCount, salesSummaryB.distinctBillsCount)

        // 11. OrderTypeCalculationEngine
        val orderA = OrderTypeCalculationEngine.calculateOverallReport(salesA, OrderTypeTimeframe.TODAY, startRange, endRange, now)
        val orderB = OrderTypeCalculationEngine.calculateOverallReport(salesB, OrderTypeTimeframe.TODAY, startRange, endRange, now)
        assertEquals(orderA.avgOrderValue, orderB.avgOrderValue, 0.01)
        assertEquals(orderA.totalOrders, orderB.totalOrders)

        // 12. CustomerReportCalculationEngine & CustomerLedgerEngine
        val cListA = CustomerReportCalculationEngine.calculateCustomerList(custsA, salesA, cPayA)
        val cListB = CustomerReportCalculationEngine.calculateCustomerList(custsB, salesB, cPayB)
        assertEquals(
            CustomerReportCalculationEngine.calculateSummaryMetrics(cListA).outstandingAmount,
            CustomerReportCalculationEngine.calculateSummaryMetrics(cListB).outstandingAmount,
            0.01
        )
        val ledgA = CustomerLedgerEngine.calculateAllCustomerOverviews(custsA, salesA, cPayA)
        val ledgB = CustomerLedgerEngine.calculateAllCustomerOverviews(custsB, salesB, cPayB)
        assertEquals(ledgA.sumOf { it.outstandingBalance }, ledgB.sumOf { it.outstandingBalance }, 0.01)

        // 13. Cash Drawer Sessions & Movements Reconciliation
        val sessA = dbA.masterUpdateDao().getAllCashSessionsSync()
        val sessB = dbB.masterUpdateDao().getAllCashSessionsSync()
        assertEquals(sessA.size, sessB.size)
        assertEquals(sessA.sumOf { it.expectedClosingCash }, sessB.sumOf { it.expectedClosingCash }, 0.01)
        assertEquals(sessA.sumOf { it.cashRefunds }, sessB.sumOf { it.cashRefunds }, 0.01)
        assertEquals(
            dbA.masterUpdateDao().getAllCashMovementsSync().size,
            dbB.masterUpdateDao().getAllCashMovementsSync().size
        )

        // 14. Physical Product Stock & Movements Reconciliation
        val latestProdA = dbA.productDao().getProductById(prodTeaId)!!
        val prodB = dbB.productDao().getProductBySkuOrBarcode("TEA-500")!!
        assertEquals(latestProdA.stockQuantity, prodB.stockQuantity)
        assertEquals(latestProdA.averageCostPrice, prodB.averageCostPrice, 0.01)
        assertEquals(
            dbA.inventoryMovementDao().getAllMovementsSync().size,
            dbB.inventoryMovementDao().getAllMovementsSync().size
        )
    }
}
