package com.example.data.repository

import com.example.data.model.PurchaseEntity
import com.example.data.model.VendorCreditActionType
import com.example.data.model.VendorCreditSummary
import com.example.data.model.VendorCreditTransactionEntity
import com.example.data.model.VendorSettlementAllocation
import com.example.data.model.VendorSettlementPreview
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Domain engine for Moving Weighted-Average Inventory Costing and Vendor Credit / Settlement Allocation.
 *
 * Implements strict, verifiable accounting rules:
 * 1. Moving Weighted Average Cost:
 *    New Quantity = Old Quantity + Purchased Quantity
 *    New Value = (Old Quantity * Old Avg Cost) + (Purchased Quantity * Purchase Unit Cost)
 *    New Avg Cost = New Value / New Quantity
 *    Prevents the "Egg Bug" where existing inventory is falsely revalued at the newest purchase price.
 * 2. Vendor Credit & Settlement:
 *    Excess payments create Vendor Credit (Due = 0, never negative or >100% paid).
 *    Settlements follow "Oldest outstanding invoice first".
 */
object InventoryCostingEngine {

    private const val EPSILON = 0.005

    /**
     * Computes the new moving weighted average cost when new stock is received.
     *
     * Example (Egg Test):
     * 10 eggs @ ₹10 (carrying value ₹100) + 10 eggs @ ₹20 (purchase value ₹200)
     * -> 20 eggs @ ₹15 average cost (carrying value ₹300).
     */
    fun calculateMovingAverageCost(
        currentStockQuantity: Double,
        currentAverageCost: Double,
        purchasedQuantity: Double,
        purchaseUnitCost: Double
    ): Double {
        if (purchasedQuantity <= 0.0) {
            return currentAverageCost.coerceAtLeast(0.0)
        }
        if (purchaseUnitCost <= 0.0) {
            return currentAverageCost.coerceAtLeast(0.0)
        }
        if (currentStockQuantity <= 0.0) {
            return purchaseUnitCost
        }

        val effectiveOldCost = if (currentAverageCost > 0.0) currentAverageCost else purchaseUnitCost
        val oldCarryingValue = currentStockQuantity * effectiveOldCost
        val newPurchaseValue = purchasedQuantity * purchaseUnitCost
        val totalQuantity = currentStockQuantity + purchasedQuantity

        if (totalQuantity <= 0.0) return purchaseUnitCost

        val rawAverage = (oldCarryingValue + newPurchaseValue) / totalQuantity
        // Round to 2 decimal places for financial stability
        return ((rawAverage * 100.0).roundToInt()) / 100.0
    }

    /**
     * Calculates stock valuation using moving average cost when available.
     */
    fun calculateInventoryValuation(
        stockQuantity: Double,
        averageCost: Double,
        fallbackPurchasePrice: Double = 0.0,
        fallbackSellingPrice: Double = 0.0
    ): Double {
        if (stockQuantity <= 0.0) return 0.0
        val unitCost = when {
            averageCost > 0.0 -> averageCost
            fallbackPurchasePrice > 0.0 -> fallbackPurchasePrice
            else -> fallbackSellingPrice * 0.4
        }
        return stockQuantity * unitCost
    }

    /**
     * Computes available unallocated vendor credit from credit transactions.
     */
    fun computeAvailableVendorCredit(
        transactions: List<VendorCreditTransactionEntity>
    ): Double {
        var credit = 0.0
        for (tx in transactions) {
            when (tx.transactionType) {
                VendorCreditActionType.CREATED_EXCESS_PAYMENT -> credit += tx.amount
                VendorCreditActionType.APPLIED_TO_INVOICE -> credit -= tx.amount
                VendorCreditActionType.REFUND_RECEIVED -> credit -= tx.amount
                // REFUND_REQUESTED does not decrease available credit until received
            }
        }
        return credit.coerceAtLeast(0.0)
    }

    /**
     * Previews oldest-first settlement allocation across a list of vendor purchases.
     */
    fun computeSettlementAllocation(
        vendorId: String,
        vendorName: String,
        pendingInvoices: List<PurchaseEntity>,
        paymentAmount: Double,
        vendorCreditUsed: Double
    ): VendorSettlementPreview {
        // Sort oldest first
        val sorted = pendingInvoices.sortedWith(
            compareBy<PurchaseEntity> { it.invoiceDate }.thenBy { it.id }
        )

        val totalFunds = (paymentAmount.coerceAtLeast(0.0) + vendorCreditUsed.coerceAtLeast(0.0))
        var remainingFunds = totalFunds
        val allocations = mutableListOf<VendorSettlementAllocation>()
        var totalSelectedDue = 0.0

        for (inv in sorted) {
            val due = (inv.totalAmount - inv.paidAmount).coerceAtLeast(0.0)
            totalSelectedDue += due
            if (due > EPSILON && remainingFunds > EPSILON) {
                val allocate = due.coerceAtMost(remainingFunds)
                val remainingDueAfter = (due - allocate).coerceAtLeast(0.0)
                allocations.add(
                    VendorSettlementAllocation(
                        invoiceId = inv.id,
                        invoiceNumber = inv.purchaseNumber,
                        invoiceDate = inv.invoiceDate,
                        totalAmount = inv.totalAmount,
                        currentDue = due,
                        allocatedAmount = allocate,
                        remainingDueAfter = remainingDueAfter
                    )
                )
                remainingFunds -= allocate
            } else if (due > EPSILON) {
                allocations.add(
                    VendorSettlementAllocation(
                        invoiceId = inv.id,
                        invoiceNumber = inv.purchaseNumber,
                        invoiceDate = inv.invoiceDate,
                        totalAmount = inv.totalAmount,
                        currentDue = due,
                        allocatedAmount = 0.0,
                        remainingDueAfter = due
                    )
                )
            }
        }

        val totalApplied = totalFunds - remainingFunds.coerceAtLeast(0.0)

        return VendorSettlementPreview(
            vendorId = vendorId,
            vendorName = vendorName,
            totalSelectedDue = totalSelectedDue,
            paymentAmount = paymentAmount,
            vendorCreditUsed = vendorCreditUsed,
            totalApplied = totalApplied,
            unallocatedRemaining = remainingFunds.coerceAtLeast(0.0),
            allocations = allocations
        )
    }

    /**
     * Builds summary for a vendor including total purchases, paid, due, available credit, and net balance.
     */
    fun buildVendorSummary(
        vendorId: String,
        vendorName: String,
        purchases: List<PurchaseEntity>,
        transactions: List<VendorCreditTransactionEntity>
    ): VendorCreditSummary {
        val vendorPurchases = purchases.filter {
            it.vendorId == vendorId || it.supplierName.equals(vendorName, ignoreCase = true)
        }
        val totalPurchases = vendorPurchases.sumOf { it.totalAmount }
        val totalPaid = vendorPurchases.sumOf { it.paidAmount }
        val totalDue = (totalPurchases - totalPaid).coerceAtLeast(0.0)

        val vendorTxs = transactions.filter {
            it.vendorId == vendorId || it.vendorName.equals(vendorName, ignoreCase = true)
        }
        val availableCredit = computeAvailableVendorCredit(vendorTxs)
        val netBalance = totalDue - availableCredit

        val progress = if (totalPurchases > EPSILON) {
            (totalPaid / totalPurchases).toFloat().coerceIn(0f, 1f)
        } else 1f

        return VendorCreditSummary(
            vendorId = vendorId,
            vendorName = vendorName,
            totalPurchases = totalPurchases,
            totalPaid = totalPaid,
            totalDue = totalDue,
            availableCredit = availableCredit,
            netBalance = netBalance,
            invoiceCount = vendorPurchases.size,
            paymentProgress = progress
        )
    }
}
