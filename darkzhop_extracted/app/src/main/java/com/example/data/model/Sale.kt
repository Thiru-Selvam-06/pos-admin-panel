package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val receiptNumber: String,
    val timestamp: Long = System.currentTimeMillis(),
    val subtotal: Double,
    val taxRate: Double,
    val taxAmount: Double,
    val discountAmount: Double,
    val totalAmount: Double,
    val totalCost: Double,
    val paymentMethod: String, // CASH, CARD, QR_UPI, GIFT_CARD
    val amountTendered: Double,
    val changeGiven: Double,
    val status: String = "COMPLETED", // COMPLETED, REFUNDED, CANCELLED, ADJUSTED
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val customerNote: String = "",
    val cashierName: String = "Cashier 01",
    
    // Centralized GST Snapshot fields (v8)
    val invoiceNumber: String = "",
    val invoiceDate: Long = 0L,
    val postingDate: Long = 0L,
    val financialYear: String = "2026-2027",
    val customerGstin: String = "",
    val customerRegistrationStatus: String = "UNREGISTERED", // REGISTERED, UNREGISTERED, COMPOSITION
    val supplierStateCode: String = "",
    val recipientStateCode: String = "",
    val placeOfSupplyStateCode: String = "",
    val supplyType: String = "INTRASTATE", // INTRASTATE, INTERSTATE
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val utgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val cessAmount: Double = 0.0,
    val totalTax: Double = 0.0,
    val invoiceClassification: String = "B2C", // B2B, B2C, NIL_RATED, EXEMPT, NON_GST
    val taxSnapshotVersion: String = "LEGACY", // V1_CENTRAL for new snapshot, LEGACY for old
    val taxDataCompleteness: String = "LEGACY", // COMPLETE, PARTIAL, LEGACY
    val orderType: String = "",
    val attendeeName: String = "",
    val tableName: String = ""
)

fun SaleEntity.resolveOrderType(): String {
    if (orderType.isNotBlank()) return orderType.trim()
    if (customerNote.contains("[OrderType:", ignoreCase = true)) {
        val start = customerNote.indexOf("[OrderType:", ignoreCase = true) + 11
        val end = customerNote.indexOf("]", startIndex = start)
        if (end > start) {
            val extracted = customerNote.substring(start, end).trim()
            if (extracted.isNotBlank()) return extracted
        }
    }
    return "Unassigned"
}

@Entity(tableName = "sale_items")
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val category: String,
    val quantity: Int,
    val unitPrice: Double,
    val unitCost: Double,
    val totalPrice: Double,
    val recipeSnapshot: String = "", // Stores rawMaterialsJson at moment of sale for returns/cancellations
    
    // Centralized GST Line-Level Snapshot fields (v8)
    val hsnSac: String = "",
    val uqc: String = "NOS",
    val gstClassification: String = "TAXABLE", // TAXABLE, NIL_RATED, EXEMPT, NON_GST
    val taxRate: Double = 0.0,
    val pricingMode: String = "INCLUSIVE", // INCLUSIVE, EXCLUSIVE
    val grossValue: Double = 0.0,
    val itemDiscount: Double = 0.0,
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val utgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val cessAmount: Double = 0.0,
    val totalTax: Double = 0.0,
    val lineTotal: Double = 0.0,
    // Product Management Modernization (v19) historical invoice snapshots
    val variantId: Long = 0L,
    val variantName: String = "",
    val pricingRuleApplied: String = "",
    val warrantySummarySnapshot: String = ""
)

data class SaleWithItems(
    @Embedded val sale: SaleEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "saleId"
    )
    val items: List<SaleItemEntity>
) {
    val profit: Double
        get() = sale.totalAmount - sale.taxAmount - sale.totalCost
}
