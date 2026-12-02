package com.example

import com.example.data.model.PurchaseEntity
import com.example.data.model.VendorCreditActionType
import com.example.data.model.VendorCreditTransactionEntity
import com.example.data.repository.InventoryCostingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PurchaseExpenseAndCostingUnitTest {

    @Test
    fun testEggMovingWeightedAverageCost() {
        // Phase 10 Egg Test Case:
        // 10 eggs @ ₹10 (carrying value ₹100)
        // Receive 10 eggs @ ₹20 (purchase value ₹200)
        // Expected average cost: (100 + 200) / 20 = ₹15.00
        val newAvgCost = InventoryCostingEngine.calculateMovingAverageCost(
            currentStockQuantity = 10.0,
            currentAverageCost = 10.0,
            purchasedQuantity = 10.0,
            purchaseUnitCost = 20.0
        )
        assertEquals(15.0, newAvgCost, 0.001)

        val valuation = InventoryCostingEngine.calculateInventoryValuation(
            stockQuantity = 20.0,
            averageCost = newAvgCost
        )
        assertEquals(300.0, valuation, 0.001)
    }

    @Test
    fun testZeroStockInitialReceiptCost() {
        // From 0 stock, receiving 10 units at ₹25 should result in average cost ₹25
        val newAvgCost = InventoryCostingEngine.calculateMovingAverageCost(
            currentStockQuantity = 0.0,
            currentAverageCost = 0.0,
            purchasedQuantity = 10.0,
            purchaseUnitCost = 25.0
        )
        assertEquals(25.0, newAvgCost, 0.001)
    }

    @Test
    fun testVendorCreditCreationOnExcessPayment() {
        // Phase 3 & 6/7: Purchase of ₹10 with payment of ₹200
        val totalAmount = 10.0
        val paidNow = 200.0

        val directPaidForInvoice = paidNow.coerceIn(0.0, totalAmount)
        val excessPaidAsCredit = (paidNow - totalAmount).coerceAtLeast(0.0)
        val remainingDue = (totalAmount - directPaidForInvoice).coerceAtLeast(0.0)

        assertEquals(10.0, directPaidForInvoice, 0.001)
        assertEquals(190.0, excessPaidAsCredit, 0.001)
        assertEquals(0.0, remainingDue, 0.001)

        // Credit transaction
        val tx = VendorCreditTransactionEntity(
            vendorId = "VEND-LULU",
            vendorName = "Lulu",
            amount = excessPaidAsCredit,
            transactionType = VendorCreditActionType.CREATED_EXCESS_PAYMENT
        )
        val availableCredit = InventoryCostingEngine.computeAvailableVendorCredit(listOf(tx))
        assertEquals(190.0, availableCredit, 0.001)
    }

    @Test
    fun testOldestFirstSettlementAllocation() {
        // Invoices: Inv 1 (older, due 500), Inv 2 (newer, due 310)
        val now = System.currentTimeMillis()
        val inv1 = PurchaseEntity(
            id = 1,
            purchaseNumber = "EXP-103",
            supplierName = "Lulu",
            vendorId = "VEND-LULU",
            invoiceDate = now - 86400000L * 3,
            totalAmount = 1000.0,
            paidAmount = 500.0
        )
        val inv2 = PurchaseEntity(
            id = 2,
            purchaseNumber = "EXP-104",
            supplierName = "Lulu",
            vendorId = "VEND-LULU",
            invoiceDate = now - 86400000L * 2,
            totalAmount = 310.0,
            paidAmount = 0.0
        )

        val preview = InventoryCostingEngine.computeSettlementAllocation(
            vendorId = "VEND-LULU",
            vendorName = "Lulu",
            pendingInvoices = listOf(inv2, inv1), // intentionally unsorted to test sorting
            paymentAmount = 500.0,
            vendorCreditUsed = 0.0
        )

        assertEquals(500.0, preview.totalApplied, 0.001)
        assertEquals(0.0, preview.unallocatedRemaining, 0.001)
        assertEquals(2, preview.allocations.size)

        // Inv 1 should be first and fully allocated
        val alloc1 = preview.allocations.first { it.invoiceId == 1L }
        assertEquals(500.0, alloc1.allocatedAmount, 0.001)
        assertEquals(0.0, alloc1.remainingDueAfter, 0.001)

        // Inv 2 should receive 0
        val alloc2 = preview.allocations.first { it.invoiceId == 2L }
        assertEquals(0.0, alloc2.allocatedAmount, 0.001)
        assertEquals(310.0, alloc2.remainingDueAfter, 0.001)
    }

    @Test
    fun testVendorCreditApplicationInSettlement() {
        val now = System.currentTimeMillis()
        val inv = PurchaseEntity(
            id = 1,
            purchaseNumber = "EXP-103",
            supplierName = "Lulu",
            vendorId = "VEND-LULU",
            invoiceDate = now - 86400000L,
            totalAmount = 500.0,
            paidAmount = 0.0
        )

        // Pay ₹300 cash + ₹200 vendor credit
        val preview = InventoryCostingEngine.computeSettlementAllocation(
            vendorId = "VEND-LULU",
            vendorName = "Lulu",
            pendingInvoices = listOf(inv),
            paymentAmount = 300.0,
            vendorCreditUsed = 200.0
        )

        assertEquals(500.0, preview.totalApplied, 0.001)
        assertEquals(0.0, preview.allocations[0].remainingDueAfter, 0.001)
    }

    @Test
    fun testVendorSummaryAndNetBalance() {
        val now = System.currentTimeMillis()
        val purchases = listOf(
            PurchaseEntity(id = 1, purchaseNumber = "P1", supplierName = "Lulu", vendorId = "VEND-LULU", invoiceDate = now, totalAmount = 1000.0, paidAmount = 500.0),
            PurchaseEntity(id = 2, purchaseNumber = "P2", supplierName = "Lulu", vendorId = "VEND-LULU", invoiceDate = now, totalAmount = 310.0, paidAmount = 0.0)
        )
        val txs = listOf(
            VendorCreditTransactionEntity(vendorId = "VEND-LULU", vendorName = "Lulu", amount = 190.0, transactionType = VendorCreditActionType.CREATED_EXCESS_PAYMENT)
        )

        val summary = InventoryCostingEngine.buildVendorSummary(
            vendorId = "VEND-LULU",
            vendorName = "Lulu",
            purchases = purchases,
            transactions = txs
        )

        assertEquals(1310.0, summary.totalPurchases, 0.001)
        assertEquals(500.0, summary.totalPaid, 0.001)
        assertEquals(810.0, summary.totalDue, 0.001)
        assertEquals(190.0, summary.availableCredit, 0.001)
        // Net balance: 810 due - 190 credit = 620 net due
        assertEquals(620.0, summary.netBalance, 0.001)
    }

    @Test
    fun testRefundReceivedDecreasesAvailableCredit() {
        val txs = listOf(
            VendorCreditTransactionEntity(vendorId = "V1", vendorName = "Spices Mart", amount = 250.0, transactionType = VendorCreditActionType.CREATED_EXCESS_PAYMENT),
            VendorCreditTransactionEntity(vendorId = "V1", vendorName = "Spices Mart", amount = 100.0, transactionType = VendorCreditActionType.REFUND_RECEIVED)
        )
        val credit = InventoryCostingEngine.computeAvailableVendorCredit(txs)
        assertEquals(150.0, credit, 0.001)
    }
}
