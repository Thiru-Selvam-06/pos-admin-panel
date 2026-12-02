package com.example

import com.example.data.export.ExpensesExporter
import com.example.data.model.ExpenseDatePreset
import com.example.data.model.ExpenseFilterState
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpensePaymentMethod
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.ExpenseSortOption
import com.example.data.model.ExpenseStatusTab
import com.example.data.model.ProfitLossTimeframe
import com.example.data.model.PurchaseEntity
import com.example.data.repository.ExpensesCalculationEngine
import com.example.data.repository.ProfitLossEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class ExpensesModuleUnitTest {

    private val nowMillis = 1760608800000L // Fixed reference timestamp (16 Oct 2025/2026)
    private val dayMs = 86_400_000L

    private fun samplePurchase(
        id: Long,
        number: String = "EXP-00$id",
        vendor: String = "Adam Shop",
        category: String = "Shop Expense",
        subcategory: String = "Shop Rent",
        description: String = "Monthly shop rent",
        totalAmount: Double = 10000.0,
        paidAmount: Double = 10000.0,
        paymentMethod: String = "Cash",
        invoiceDate: Long = nowMillis - dayMs,
        status: String = "FINALIZED"
    ) = PurchaseEntity(
        id = id,
        purchaseNumber = number,
        supplierName = vendor,
        invoiceDate = invoiceDate,
        postingDate = invoiceDate,
        taxableAmount = totalAmount,
        totalAmount = totalAmount,
        expenseCategory = category,
        subcategory = subcategory,
        description = description,
        paidAmount = paidAmount,
        paymentMethod = paymentMethod,
        status = status
    )

    @Test
    fun testEmptyStateKpisAndCategoryCountsAreZero() {
        val overview = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = emptyList(),
            allExpensePayments = emptyList(),
            filterState = ExpenseFilterState(datePreset = ExpenseDatePreset.TODAY),
            referenceNowMillis = nowMillis
        )

        assertEquals(0.0, overview.totalExpenses, 0.001)
        assertEquals(0.0, overview.totalPaid, 0.001)
        assertEquals(0.0, overview.totalDue, 0.001)
        assertEquals(0, overview.outstandingCount)
        assertEquals(0, overview.activeCategoriesCount)
        assertTrue(overview.periodMatchedRecords.isEmpty())
        assertEquals(0, overview.totalDatabaseRecordsCount)
        assertEquals(4, overview.categoryBreakdown.size)
        overview.categoryBreakdown.forEach {
            assertEquals(0.0, it.amount, 0.001)
            assertEquals(0.0, it.percentage, 0.001)
        }
    }

    @Test
    fun testPaymentStatusDerivationFullPartialAndDue() {
        // 1. Fully Paid: Total = 10,000, Paid = 10,000 -> Remaining = 0, Paid, 100%
        val pPaid = samplePurchase(id = 1, totalAmount = 10000.0, paidAmount = 10000.0)
        val pay1 = ExpensePaymentEntity(id = 1, expenseId = 1, amount = 10000.0, paymentMethod = "Cash", paymentDate = nowMillis)
        val uiPaid = ExpensesCalculationEngine.buildExpenseRecordUiModel(pPaid, listOf(pay1))
        assertEquals(ExpensePaymentStatus.PAID, uiPaid.paymentStatus)
        assertEquals(0.0, uiPaid.remainingAmount, 0.001)
        assertEquals(100, uiPaid.paymentProgressPercent)

        // 2. Partially Paid: Total = 10,000, Paid = 6,000 -> Remaining = 4,000, Partially Paid, 60%
        val pPartial = samplePurchase(id = 2, totalAmount = 10000.0, paidAmount = 6000.0)
        val pay2 = ExpensePaymentEntity(id = 2, expenseId = 2, amount = 6000.0, paymentMethod = "Cash", paymentDate = nowMillis)
        val uiPartial = ExpensesCalculationEngine.buildExpenseRecordUiModel(pPartial, listOf(pay2))
        assertEquals(ExpensePaymentStatus.PARTIALLY_PAID, uiPartial.paymentStatus)
        assertEquals(4000.0, uiPartial.remainingAmount, 0.001)
        assertEquals(60, uiPartial.paymentProgressPercent)

        // 3. Partially Paid: Total = 12,000, Paid = 7,000 -> Remaining = 5,000, 58%
        val pPartial58 = samplePurchase(id = 3, totalAmount = 12000.0, paidAmount = 7000.0)
        val pay3 = ExpensePaymentEntity(id = 3, expenseId = 3, amount = 7000.0, paymentMethod = "UPI", paymentDate = nowMillis)
        val uiPartial58 = ExpensesCalculationEngine.buildExpenseRecordUiModel(pPartial58, listOf(pay3))
        assertEquals(ExpensePaymentStatus.PARTIALLY_PAID, uiPartial58.paymentStatus)
        assertEquals(5000.0, uiPartial58.remainingAmount, 0.001)
        assertEquals(58, uiPartial58.paymentProgressPercent)

        // 4. Unpaid / Due: Total = 5,000, Paid = 0 -> Remaining = 5,000, Due, 0%
        val pDue = samplePurchase(id = 4, totalAmount = 5000.0, paidAmount = 0.0)
        val uiDue = ExpensesCalculationEngine.buildExpenseRecordUiModel(pDue, emptyList())
        assertEquals(ExpensePaymentStatus.DUE, uiDue.paymentStatus)
        assertEquals(5000.0, uiDue.remainingAmount, 0.001)
        assertEquals(0, uiDue.paymentProgressPercent)
    }

    @Test
    fun testOverviewKpiAndCategoryBreakdownReconciliation() {
        val purchases = listOf(
            samplePurchase(id = 1, vendor = "Adam Shop", category = "Shop Expense", totalAmount = 36000.0, paidAmount = 26000.0),
            samplePurchase(id = 2, vendor = "Metro Distributors", category = "Purchase Invoice", totalAmount = 22000.0, paidAmount = 14500.0),
            samplePurchase(id = 3, vendor = "October Salaries", category = "Staff Payment", totalAmount = 10000.0, paidAmount = 10000.0),
            samplePurchase(id = 4, vendor = "Office Mart", category = "Other Expense", totalAmount = 4500.0, paidAmount = 4500.0)
        )
        val payments = listOf(
            ExpensePaymentEntity(id = 1, expenseId = 1, amount = 26000.0, paymentMethod = "Cash", paymentDate = nowMillis),
            ExpensePaymentEntity(id = 2, expenseId = 2, amount = 14500.0, paymentMethod = "UPI", paymentDate = nowMillis),
            ExpensePaymentEntity(id = 3, expenseId = 3, amount = 10000.0, paymentMethod = "Bank", paymentDate = nowMillis),
            ExpensePaymentEntity(id = 4, expenseId = 4, amount = 4500.0, paymentMethod = "Card", paymentDate = nowMillis)
        )

        val overview = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(datePreset = ExpenseDatePreset.THIRTY_DAYS),
            referenceNowMillis = nowMillis
        )

        assertEquals(72500.0, overview.totalExpenses, 0.001)
        assertEquals(55000.0, overview.totalPaid, 0.001)
        assertEquals(17500.0, overview.totalDue, 0.001)
        assertEquals(overview.totalExpenses, overview.totalPaid + overview.totalDue, 0.001)
        assertEquals(2, overview.outstandingCount)
        assertEquals(4, overview.activeCategoriesCount)

        val shopCat = overview.categoryBreakdown.first { it.category == ExpensePrimaryCategory.SHOP_EXPENSE }
        val purchaseCat = overview.categoryBreakdown.first { it.category == ExpensePrimaryCategory.PURCHASE_INVOICE }
        val staffCat = overview.categoryBreakdown.first { it.category == ExpensePrimaryCategory.STAFF_PAYMENT }
        val otherCat = overview.categoryBreakdown.first { it.category == ExpensePrimaryCategory.OTHER_EXPENSE }

        assertEquals(36000.0, shopCat.amount, 0.001)
        assertEquals(49.655, shopCat.percentage, 0.05)
        assertEquals(22000.0, purchaseCat.amount, 0.001)
        assertEquals(30.344, purchaseCat.percentage, 0.05)
        assertEquals(10000.0, staffCat.amount, 0.001)
        assertEquals(13.793, staffCat.percentage, 0.05)
        assertEquals(4500.0, otherCat.amount, 0.001)
        assertEquals(6.206, otherCat.percentage, 0.05)
    }

    @Test
    fun testSegmentedTabsAllPaidAndDueFiltering() {
        val purchases = listOf(
            samplePurchase(id = 1, vendor = "Metro Distributors", totalAmount = 10000.0, paidAmount = 10000.0),
            samplePurchase(id = 2, vendor = "Tech Supplies Pvt. Ltd.", totalAmount = 12000.0, paidAmount = 7000.0),
            samplePurchase(id = 3, vendor = "City Properties", totalAmount = 5000.0, paidAmount = 0.0)
        )
        val payments = listOf(
            ExpensePaymentEntity(id = 1, expenseId = 1, amount = 10000.0, paymentMethod = "Cash", paymentDate = nowMillis),
            ExpensePaymentEntity(id = 2, expenseId = 2, amount = 7000.0, paymentMethod = "UPI", paymentDate = nowMillis)
        )

        val allOverview = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(statusTab = ExpenseStatusTab.ALL),
            referenceNowMillis = nowMillis
        )
        assertEquals(3, allOverview.tabFilteredRecords.size)

        val paidOverview = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(statusTab = ExpenseStatusTab.PAID),
            referenceNowMillis = nowMillis
        )
        assertEquals(1, paidOverview.tabFilteredRecords.size)
        assertEquals(ExpensePaymentStatus.PAID, paidOverview.tabFilteredRecords.first().paymentStatus)

        val dueOverview = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(statusTab = ExpenseStatusTab.DUE),
            referenceNowMillis = nowMillis
        )
        assertEquals(2, dueOverview.tabFilteredRecords.size)
        assertTrue(dueOverview.tabFilteredRecords.all { it.remainingAmount > 0.005 })
    }

    @Test
    fun testDateAndTimeRangeValidationAndFiltering() {
        val invalidRange = ExpensesCalculationEngine.validateDateRange(
            startDateMillis = nowMillis,
            endDateMillis = nowMillis - 5 * dayMs
        )
        assertFalse(invalidRange.first)

        val validRange = ExpensesCalculationEngine.validateDateRange(
            startDateMillis = nowMillis - 5 * dayMs,
            endDateMillis = nowMillis,
            fromTimeMinutes = 0,
            toTimeMinutes = 23 * 60 + 59
        )
        assertTrue(validRange.first)

        // Same day with invalid time range (From 6:00 PM to 9:00 AM)
        val invalidTime = ExpensesCalculationEngine.validateDateRange(
            startDateMillis = nowMillis,
            endDateMillis = nowMillis,
            fromTimeMinutes = 18 * 60,
            toTimeMinutes = 9 * 60
        )
        assertFalse(invalidTime.first)
    }

    @Test
    fun testSettlementPaymentAndReversalLifecycle() {
        val expense = samplePurchase(id = 10, vendor = "Tech Supplies Pvt. Ltd.", totalAmount = 12000.0, paidAmount = 7000.0)
        val initialPay = ExpensePaymentEntity(id = 101, expenseId = 10, amount = 7000.0, paymentMethod = "UPI", paymentDate = nowMillis - dayMs)

        // Validate overpayment rejection
        val overpayCheck = ExpensesCalculationEngine.validateSettlementPayment(
            paymentAmount = 6000.0,
            currentRemainingBalance = 5000.0
        )
        assertFalse(overpayCheck.first)

        // Valid settlement of remaining 5,000
        val validCheck = ExpensesCalculationEngine.validateSettlementPayment(
            paymentAmount = 5000.0,
            currentRemainingBalance = 5000.0
        )
        assertTrue(validCheck.first)

        val secondPay = ExpensePaymentEntity(id = 102, expenseId = 10, amount = 5000.0, paymentMethod = "Cash", paymentDate = nowMillis)
        val settledModel = ExpensesCalculationEngine.buildExpenseRecordUiModel(expense, listOf(initialPay, secondPay))
        assertEquals(12000.0, settledModel.paidAmount, 0.001)
        assertEquals(0.0, settledModel.remainingAmount, 0.001)
        assertEquals(ExpensePaymentStatus.PAID, settledModel.paymentStatus)
        assertEquals(100, settledModel.paymentProgressPercent)

        // Reverse second payment -> returns to Partially Paid with 5,000 remaining
        val reversedSecondPay = secondPay.copy(isReversed = true)
        val afterReversalModel = ExpensesCalculationEngine.buildExpenseRecordUiModel(expense, listOf(initialPay, reversedSecondPay))
        assertEquals(7000.0, afterReversalModel.paidAmount, 0.001)
        assertEquals(5000.0, afterReversalModel.remainingAmount, 0.001)
        assertEquals(ExpensePaymentStatus.PARTIALLY_PAID, afterReversalModel.paymentStatus)
        assertEquals(58, afterReversalModel.paymentProgressPercent)
    }

    @Test
    fun testEditExpenseReconciliationValidation() {
        // Reducing total below already paid (7,000) is blocked
        val blockedEdit = ExpensesCalculationEngine.validateEditExpense(
            newTotalAmount = 6000.0,
            alreadyPaidAmount = 7000.0
        )
        assertFalse(blockedEdit.first)

        // Increasing total from 12,000 to 15,000 with 7,000 paid -> valid, new balance 8,000
        val validIncrease = ExpensesCalculationEngine.validateEditExpense(
            newTotalAmount = 15000.0,
            alreadyPaidAmount = 7000.0
        )
        assertTrue(validIncrease.first)

        // Reducing total to exact paid amount (7,000) -> valid, status becomes Paid
        val validExact = ExpensesCalculationEngine.validateEditExpense(
            newTotalAmount = 7000.0,
            alreadyPaidAmount = 7000.0
        )
        assertTrue(validExact.first)
    }

    @Test
    fun testSearchAdvancedFiltersAndSorting() {
        val purchases = listOf(
            samplePurchase(id = 1, vendor = "Adam Shop", category = "Shop Expense", totalAmount = 10000.0, paidAmount = 10000.0, paymentMethod = "Cash", invoiceDate = nowMillis - 3 * dayMs),
            samplePurchase(id = 2, vendor = "Tech Supplies Pvt. Ltd.", category = "Purchase Invoice", description = "Barcode scanner", totalAmount = 12000.0, paidAmount = 7000.0, paymentMethod = "UPI", invoiceDate = nowMillis - 2 * dayMs),
            samplePurchase(id = 3, vendor = "City Properties", category = "Shop Expense", totalAmount = 5000.0, paidAmount = 0.0, paymentMethod = "Bank", invoiceDate = nowMillis - 1 * dayMs)
        )
        val payments = listOf(
            ExpensePaymentEntity(id = 1, expenseId = 1, amount = 10000.0, paymentMethod = "Cash", paymentDate = nowMillis - 3 * dayMs),
            ExpensePaymentEntity(id = 2, expenseId = 2, amount = 7000.0, paymentMethod = "UPI", paymentDate = nowMillis - 2 * dayMs)
        )

        // Search by description keyword "Barcode"
        val searchResult = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(searchQuery = "Barcode"),
            referenceNowMillis = nowMillis
        )
        assertEquals(1, searchResult.tabFilteredRecords.size)
        assertEquals("Tech Supplies Pvt. Ltd.", searchResult.tabFilteredRecords.first().vendorName)

        // Filter by Payment Method = UPI
        val methodResult = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(selectedPaymentMethod = ExpensePaymentMethod.UPI),
            referenceNowMillis = nowMillis
        )
        assertEquals(1, methodResult.tabFilteredRecords.size)

        // Sort by Amount High to Low
        val sortedHighToLow = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(sortOption = ExpenseSortOption.AMOUNT_HIGH_TO_LOW),
            referenceNowMillis = nowMillis
        )
        assertEquals(listOf(12000.0, 10000.0, 5000.0), sortedHighToLow.tabFilteredRecords.map { it.totalAmount })

        // Sort by Outstanding High to Low
        val sortedOutstanding = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(sortOption = ExpenseSortOption.OUTSTANDING_HIGH_TO_LOW),
            referenceNowMillis = nowMillis
        )
        assertEquals(0.0, sortedOutstanding.tabFilteredRecords.last().remainingAmount, 0.001)
    }

    @Test
    fun testCsvExportContainsReconciledSummaryAndRecords() {
        val purchases = listOf(
            samplePurchase(id = 1, vendor = "Adam Shop", category = "Shop Expense", totalAmount = 10000.0, paidAmount = 6000.0)
        )
        val payments = listOf(
            ExpensePaymentEntity(id = 1, expenseId = 1, amount = 6000.0, paymentMethod = "Cash", paymentDate = nowMillis)
        )
        val overview = ExpensesCalculationEngine.compileOverviewData(
            allPurchases = purchases,
            allExpensePayments = payments,
            filterState = ExpenseFilterState(),
            referenceNowMillis = nowMillis
        )

        val csv = ExpensesExporter.generateCsv(overview, storeName = "POS Cafe", currencySymbol = "₹")
        assertTrue(csv.contains("EXPENSES REPORT"))
        assertTrue(csv.contains("Total Expenses (₹),10000.00"))
        assertTrue(csv.contains("Paid (₹),6000.00"))
        assertTrue(csv.contains("Due (₹),4000.00"))
        assertTrue(csv.contains("Adam Shop"))
        assertTrue(csv.contains("Partially Paid"))
    }

    @Test
    fun testProfitLossEngineDoesNotDoubleCountPurchaseInvoicesOrStaffAdvances() {
        val shopRentOpEx = samplePurchase(
            id = 1,
            vendor = "Adam Shop",
            category = "Shop Expense",
            subcategory = "Shop Rent",
            totalAmount = 10000.0
        )
        val inventoryProcurement = samplePurchase(
            id = 2,
            vendor = "Metro Distributors",
            category = "Purchase Invoice",
            subcategory = "Inventory",
            totalAmount = 22000.0
        )
        val staffSalaryOpEx = samplePurchase(
            id = 3,
            vendor = "October Salaries",
            category = "Staff Payment",
            subcategory = "Salary",
            totalAmount = 8000.0
        )
        val staffAdvanceNonOpEx = samplePurchase(
            id = 4,
            vendor = "Ravi Kumar",
            category = "Staff Payment",
            subcategory = "Advance",
            totalAmount = 3000.0
        )

        assertTrue(ProfitLossEngine.isOperatingExpense(shopRentOpEx))
        assertFalse(ProfitLossEngine.isOperatingExpense(inventoryProcurement))
        assertTrue(ProfitLossEngine.isInventoryProcurement(inventoryProcurement))
        assertTrue(ProfitLossEngine.isOperatingExpense(staffSalaryOpEx))
        assertFalse(ProfitLossEngine.isOperatingExpense(staffAdvanceNonOpEx))

        val report = ProfitLossEngine.calculateProfitLossReport(
            salesWithItems = emptyList(),
            purchases = listOf(shopRentOpEx, inventoryProcurement, staffSalaryOpEx, staffAdvanceNonOpEx),
            products = emptyList(),
            timeframe = ProfitLossTimeframe.THIRTY_DAYS,
            startTime = nowMillis - 30 * dayMs,
            endTime = nowMillis + dayMs,
            prevStartTime = nowMillis - 60 * dayMs,
            prevEndTime = nowMillis - 30 * dayMs
        )

        // Operating expenses in P&L must include only Shop Rent (10,000) + Staff Salary (8,000) = 18,000,
        // excluding Purchase Invoice (22,000) and Staff Advance (3,000).
        assertEquals(18000.0, report.summary.totalExpenses, 0.001)
    }
}
