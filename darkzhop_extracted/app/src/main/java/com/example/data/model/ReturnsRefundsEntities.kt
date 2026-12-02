package com.example.data.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

/**
 * Canonical Room entities for Customer Sales Returns and Financial Refunds (Room v18).
 *
 * Design principles:
 * - Physical product returns ([SalesReturnEntity] + [SalesReturnItemEntity]) and financial payouts
 *   ([RefundRecordEntity]) are distinct first-class ledgers linked by saleId and optional returnId.
 * - Supports partial returns, multiple returns against a single original invoice (RET-266-01, -02),
 *   pending refunds settled later, and standalone goodwill/payment refunds without fake product returns.
 * - Enforces idempotency via unique [operationKey] columns so repeated confirmation clicks or retries
 *   never duplicate returns, stock movements, cash drawer payouts, or loyalty reversals.
 * - Preserves original invoice snapshots so later product price/name edits or deactivations never
 *   corrupt historical return accounting.
 */

enum class ReturnReasonOption(val code: String, val label: String, val defaultCondition: ReturnItemCondition) {
    MANUFACTURING_DEFECT("MANUFACTURING_DEFECT", "Manufacturing Defect", ReturnItemCondition.DEFECTIVE),
    DAMAGED_PRODUCT("DAMAGED_PRODUCT", "Damaged Product", ReturnItemCondition.DEFECTIVE),
    EXPIRED_PRODUCT("EXPIRED_PRODUCT", "Expired Product", ReturnItemCondition.DEFECTIVE),
    WRONG_ITEM("WRONG_ITEM", "Wrong Item Supplied", ReturnItemCondition.RESALEABLE),
    CUSTOMER_RETURN("CUSTOMER_RETURN", "Customer Return", ReturnItemCondition.RESALEABLE),
    OTHER("OTHER", "Other", ReturnItemCondition.INSPECTION_PENDING);

    companion object {
        fun fromCode(code: String?): ReturnReasonOption {
            return entries.firstOrNull {
                it.code.equals(code?.trim(), ignoreCase = true) ||
                    it.label.equals(code?.trim(), ignoreCase = true)
            } ?: OTHER
        }
    }
}

enum class ReturnItemCondition(val code: String, val label: String) {
    DEFECTIVE("DEFECTIVE", "Defective / Not Resaleable"),
    RESALEABLE("RESALEABLE", "Resaleable"),
    INSPECTION_PENDING("INSPECTION_PENDING", "Inspection Pending");

    companion object {
        fun fromCode(code: String?): ReturnItemCondition =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: DEFECTIVE
    }
}

enum class StockDisposition(val code: String, val label: String) {
    NOT_RESTOCKED("NOT_RESTOCKED", "Defective — Not Restocked"),
    RESTOCKED("RESTOCKED", "Saleable — Restocked"),
    QUARANTINE("QUARANTINE", "Pending Inspection — Quarantined");

    companion object {
        fun fromCode(code: String?): StockDisposition =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: NOT_RESTOCKED

        fun defaultForCondition(condition: ReturnItemCondition): StockDisposition = when (condition) {
            ReturnItemCondition.DEFECTIVE -> NOT_RESTOCKED
            ReturnItemCondition.RESALEABLE -> RESTOCKED
            ReturnItemCondition.INSPECTION_PENDING -> QUARANTINE
        }
    }
}

enum class ReturnResolutionType(val code: String, val label: String) {
    REFUND_CASH_NOW("REFUND_CASH_NOW", "Cash Refund (Paid Now)"),
    REFUND_PENDING("REFUND_PENDING", "Refund Pending (Pay Later)"),
    REFUND_UPI_MANUAL("REFUND_UPI_MANUAL", "Manual UPI / Bank Refund"),
    CREDIT_ADJUSTMENT("CREDIT_ADJUSTMENT", "Reduce Unpaid Credit Balance"),
    STORE_CREDIT("STORE_CREDIT", "Store Credit (Deferred)"),
    EXCHANGE("EXCHANGE", "Exchange (Deferred)");

    companion object {
        fun fromCode(code: String?): ReturnResolutionType =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: REFUND_PENDING
    }
}

enum class ReturnDocumentStatus(val code: String, val label: String) {
    RECORDED("RECORDED", "Recorded"),
    PENDING_REVIEW("PENDING_REVIEW", "Pending Review"),
    COMPLETED("COMPLETED", "Completed"),
    REVERSED("REVERSED", "Reversed");

    companion object {
        fun fromCode(code: String?): ReturnDocumentStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: RECORDED
    }
}

enum class RefundSettlementStatus(val code: String, val label: String) {
    PENDING("PENDING", "Pending"),
    PARTIALLY_PAID("PARTIALLY_PAID", "Partially Paid"),
    PAID("PAID", "Paid"),
    FAILED("FAILED", "Failed"),
    REVERSED("REVERSED", "Reversed");

    companion object {
        fun fromCode(code: String?): RefundSettlementStatus =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) } ?: PENDING
    }
}

enum class InvoiceReturnState(val code: String, val label: String) {
    NO_RETURNS("NO_RETURNS", "No Returns"),
    PARTIALLY_RETURNED("PARTIALLY_RETURNED", "Partially Returned"),
    FULLY_RETURNED("FULLY_RETURNED", "Fully Returned")
}

@Entity(
    tableName = "sales_returns",
    indices = [
        Index(value = ["returnNumber"], unique = true),
        Index(value = ["operationKey"], unique = true),
        Index(value = ["saleId"]),
        Index(value = ["timestamp"])
    ]
)
data class SalesReturnEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val returnNumber: String,
    val operationKey: String,
    val saleId: Long,
    val originalReceiptNumber: String,
    val customerId: String = "",
    val customerName: String = "",
    val customerPhone: String = "",
    val timestamp: Long = System.currentTimeMillis(),
    val status: String = ReturnDocumentStatus.COMPLETED.code,
    val primaryReason: String = ReturnReasonOption.CUSTOMER_RETURN.code,
    val notes: String = "",
    val operatorName: String = "Owner",
    val subtotalReturned: Double = 0.0,
    val itemDiscountAdjustment: Double = 0.0,
    val billDiscountAdjustment: Double = 0.0,
    val taxAdjustment: Double = 0.0,
    val totalReturnValue: Double = 0.0,
    val totalReturnedUnits: Double = 0.0,
    val defectiveUnits: Double = 0.0,
    val resolutionType: String = ReturnResolutionType.REFUND_CASH_NOW.code,
    val creditBalanceReduced: Double = 0.0
)

@Entity(
    tableName = "sales_return_items",
    indices = [
        Index(value = ["returnId"]),
        Index(value = ["saleId"]),
        Index(value = ["saleItemId"]),
        Index(value = ["productId"])
    ]
)
data class SalesReturnItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val returnId: Long,
    val saleId: Long,
    val saleItemId: Long,
    val productId: Long,
    val productName: String,
    val category: String = "",
    val unit: String = "pcs",
    val originalQuantity: Double = 0.0,
    val returnedQuantity: Double = 0.0,
    val unitPriceSnapshot: Double = 0.0,
    val unitCostSnapshot: Double = 0.0,
    val itemDiscountAllocated: Double = 0.0,
    val billDiscountAllocated: Double = 0.0,
    val taxRateSnapshot: Double = 0.0,
    val pricingModeSnapshot: String = "INCLUSIVE",
    val taxAdjustment: Double = 0.0,
    val lineReturnValue: Double = 0.0,
    val reason: String = ReturnReasonOption.CUSTOMER_RETURN.code,
    val itemCondition: String = ReturnItemCondition.DEFECTIVE.code,
    val stockDisposition: String = StockDisposition.NOT_RESTOCKED.code,
    val wasRecipeProduct: Boolean = false
)

@Entity(
    tableName = "refund_records",
    indices = [
        Index(value = ["refundNumber"], unique = true),
        Index(value = ["operationKey"], unique = true),
        Index(value = ["saleId"]),
        Index(value = ["returnId"]),
        Index(value = ["createdAt"])
    ]
)
data class RefundRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val refundNumber: String,
    val operationKey: String,
    val saleId: Long,
    val originalReceiptNumber: String,
    val returnId: Long? = null,
    val returnNumber: String = "",
    val customerId: String = "",
    val customerName: String = "",
    val approvedAmount: Double = 0.0,
    val paidAmount: Double = 0.0,
    val method: String = "CASH", // CASH, UPI, BANK, CARD, CREDIT_ADJUSTMENT
    val status: String = RefundSettlementStatus.PENDING.code,
    val reason: String = "",
    val paymentReference: String = "",
    val operatorName: String = "Owner",
    val approvedBy: String = "Owner",
    val settledBy: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val settledAt: Long? = null,
    val isPaymentReversal: Boolean = false,
    val notes: String = ""
) {
    val remainingPayable: Double
        get() = (approvedAmount - paidAmount).coerceAtLeast(0.0)
}

data class SalesReturnWithItems(
    @Embedded val salesReturn: SalesReturnEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "returnId"
    )
    val items: List<SalesReturnItemEntity>
)
