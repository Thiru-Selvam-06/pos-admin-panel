package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * ITC Eligibility categories complying with GST reporting principles.
 * Note: Purchase GST is never automatically assumed to be Eligible ITC.
 */
enum class ItcEligibilityCategory(val label: String) {
    ELIGIBLE("Eligible ITC"),
    INELIGIBLE("Ineligible ITC"),
    BLOCKED("Blocked ITC"),
    REVERSED("ITC Reversed"),
    REQUIRES_REVIEW("Requires Review")
}

enum class AdjustmentNoteType(val label: String) {
    CREDIT_NOTE("Credit Note"),
    DEBIT_NOTE("Debit Note")
}

/**
 * Canonical 4 Primary Expense Categories from the POS Expenses Module specification.
 */
enum class ExpensePrimaryCategory(
    val displayName: String,
    val shortLabel: String,
    val subtitle: String,
    val defaultSubcategories: List<String>
) {
    SHOP_EXPENSE(
        displayName = "Shop Expense",
        shortLabel = "Shop",
        subtitle = "Shop rent, utilities, maintenance, etc.",
        defaultSubcategories = listOf(
            "Shop Rent",
            "Electricity",
            "Water",
            "Internet",
            "Cleaning",
            "Maintenance",
            "Repairs",
            "Other"
        )
    ),
    PURCHASE_INVOICE(
        displayName = "Purchase Invoice",
        shortLabel = "Purchase",
        subtitle = "Inventory, raw materials, stock purchase, etc.",
        defaultSubcategories = listOf(
            "Inventory",
            "Raw Materials",
            "Packaging & Supplies",
            "POS Hardware",
            "Dairy & Ingredients",
            "Beverages & Syrups",
            "Equipment"
        )
    ),
    STAFF_PAYMENT(
        displayName = "Staff Payment",
        shortLabel = "Staff",
        subtitle = "Salaries, wages, bonuses, etc.",
        defaultSubcategories = listOf(
            "Salary",
            "Wages",
            "Bonus",
            "Reimbursement",
            "Advance",
            "Overtime",
            "Staff Welfare"
        )
    ),
    OTHER_EXPENSE(
        displayName = "Other Expense",
        shortLabel = "Other",
        subtitle = "Miscellaneous business expenses.",
        defaultSubcategories = listOf(
            "Marketing",
            "Office Supplies",
            "Transport & Freight",
            "Professional Fees",
            "Subscriptions",
            "Miscellaneous"
        )
    );

    companion object {
        fun fromLabel(label: String): ExpensePrimaryCategory {
            val normalized = label.trim().lowercase()
            return when {
                normalized.contains("purchase") || normalized.contains("inventory") || normalized.contains("procurement") -> PURCHASE_INVOICE
                normalized.contains("staff") || normalized.contains("salary") || normalized.contains("salaries") || normalized.contains("wage") || normalized.contains("payroll") -> STAFF_PAYMENT
                normalized.contains("shop") || normalized.contains("rent") || normalized.contains("electric") || normalized.contains("utilit") || normalized.contains("mainten") -> SHOP_EXPENSE
                normalized.contains("other") || normalized.contains("misc") || normalized.contains("market") -> OTHER_EXPENSE
                else -> SHOP_EXPENSE
            }
        }
    }
}

enum class ExpensePaymentStatus(
    val displayLabel: String,
    val compactLabel: String
) {
    PAID("Paid", "Paid"),
    PARTIALLY_PAID("Partially Paid", "Partial"),
    DUE("Due", "Due"),
    VOIDED("Voided", "Voided")
}

enum class ExpensePaymentMethod(val displayName: String) {
    CASH("Cash"),
    UPI("UPI"),
    CARD("Card"),
    BANK("Bank");

    companion object {
        fun fromString(value: String): ExpensePaymentMethod {
            return entries.firstOrNull { it.displayName.equals(value.trim(), ignoreCase = true) || it.name.equals(value.trim(), ignoreCase = true) }
                ?: CASH
        }
    }
}

enum class ExpenseDatePreset(val label: String) {
    TODAY("Today"),
    SEVEN_DAYS("7 Days"),
    THIRTY_DAYS("30 Days"),
    THIS_MONTH("This Month"),
    CUSTOM("Custom")
}

enum class ExpenseStatusTab(val label: String) {
    ALL("All"),
    PAID("Paid"),
    DUE("Due")
}

enum class ExpenseSortOption(val label: String) {
    LATEST_FIRST("Latest First"),
    OLDEST_FIRST("Oldest First"),
    AMOUNT_HIGH_TO_LOW("Amount (High to Low)"),
    AMOUNT_LOW_TO_HIGH("Amount (Low to High)"),
    OUTSTANDING_HIGH_TO_LOW("Outstanding (High to Low)")
}

data class ExpenseFilterState(
    val datePreset: ExpenseDatePreset = ExpenseDatePreset.THIRTY_DAYS,
    val customStartDateMillis: Long? = null,
    val customEndDateMillis: Long? = null,
    val fromTimeMinutes: Int = 0, // 00:00 (12:00 AM)
    val toTimeMinutes: Int = 23 * 60 + 59, // 23:59 (11:59 PM)
    val selectedCategory: ExpensePrimaryCategory? = null,
    val selectedStatus: ExpensePaymentStatus? = null,
    val selectedPaymentMethod: ExpensePaymentMethod? = null,
    val selectedVendor: String? = null,
    val searchQuery: String = "",
    val sortOption: ExpenseSortOption = ExpenseSortOption.LATEST_FIRST,
    val statusTab: ExpenseStatusTab = ExpenseStatusTab.ALL
) {
    val hasAdvancedFilters: Boolean
        get() = selectedCategory != null ||
            selectedStatus != null ||
            selectedPaymentMethod != null ||
            !selectedVendor.isNullOrBlank() ||
            searchQuery.isNotBlank() ||
            sortOption != ExpenseSortOption.LATEST_FIRST
}

@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseNumber: String,
    val supplierName: String,
    val supplierGstin: String = "",
    val supplierStateCode: String = "",
    val invoiceDate: Long = System.currentTimeMillis(),
    val postingDate: Long = System.currentTimeMillis(),
    val financialYear: String = "2026-2027",
    val placeOfSupplyStateCode: String = "",
    val taxableAmount: Double = 0.0,
    val cgstAmount: Double = 0.0,
    val sgstAmount: Double = 0.0,
    val utgstAmount: Double = 0.0,
    val igstAmount: Double = 0.0,
    val cessAmount: Double = 0.0,
    val totalTax: Double = 0.0,
    val totalAmount: Double = 0.0,
    val itcEligibility: String = ItcEligibilityCategory.REQUIRES_REVIEW.name,
    val itcReversalReason: String = "",
    val notes: String = "",
    val status: String = "FINALIZED", // DRAFT, FINALIZED, CANCELLED
    val createdAt: Long = System.currentTimeMillis(),
    // Extended POS Expense & Procurement Management fields (backward-compatible defaults)
    val expenseCategory: String = "",
    val subcategory: String = "",
    val vendorId: String = "",
    val description: String = "",
    val paidAmount: Double = 0.0,
    val paymentMethod: String = "Cash",
    val attachmentUri: String = "",
    val attachmentName: String = "",
    val attachmentSize: Long = 0L,
    val operatorName: String = "Admin",
    // Procurement & Stock receipt linkage
    val productId: Long = 0L,
    val productName: String = "",
    val purchasedQuantity: Double = 0.0,
    val itemUnitCost: Double = 0.0,
    val isRawMaterialPurchase: Boolean = false,
    val rawMaterialId: String = "",
    val vendorCreditApplied: Double = 0.0,
    val vendorCreditCreated: Double = 0.0
)

@Entity(tableName = "expense_payments")
data class ExpensePaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val expenseId: Long,
    val paymentNumber: String = "",
    val amount: Double,
    val paymentMethod: String = "Cash",
    val paymentDate: Long = System.currentTimeMillis(),
    val notes: String = "",
    val recordedBy: String = "Admin",
    val isReversed: Boolean = false,
    val reversedAt: Long? = null,
    val reversalReason: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "expense_vendors")
data class ExpenseVendorEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String = "",
    val gstin: String = "",
    val defaultCategory: String = "",
    val address: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "expense_subcategories")
data class ExpenseSubcategoryEntity(
    @PrimaryKey val id: String,
    val primaryCategory: String,
    val name: String,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

data class ExpenseRecordUiModel(
    val purchase: PurchaseEntity,
    val primaryCategory: ExpensePrimaryCategory,
    val subcategoryLabel: String,
    val vendorName: String,
    val descriptionText: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val remainingAmount: Double,
    val paymentStatus: ExpensePaymentStatus,
    val paymentProgress: Float, // 0f..1f
    val paymentProgressPercent: Int, // 0..100
    val primaryPaymentMethod: String,
    val formattedDate: String,
    val formattedDateTime: String,
    val payments: List<ExpensePaymentEntity>,
    val validPayments: List<ExpensePaymentEntity>
)

data class ExpenseCategoryBreakdownItem(
    val category: ExpensePrimaryCategory,
    val amount: Double,
    val percentage: Double,
    val recordCount: Int
)

data class ExpensesOverviewData(
    val filterState: ExpenseFilterState,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val formattedDateRange: String,
    val totalExpenses: Double,
    val totalPaid: Double,
    val totalDue: Double,
    val outstandingCount: Int,
    val activeCategoriesCount: Int,
    val categoryBreakdown: List<ExpenseCategoryBreakdownItem>,
    val periodMatchedRecords: List<ExpenseRecordUiModel>,
    val tabFilteredRecords: List<ExpenseRecordUiModel>,
    val totalDatabaseRecordsCount: Int
)

@Entity(tableName = "credit_debit_notes")
data class CreditDebitNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteNumber: String,
    val originalReceiptNumber: String,
    val noteType: String = AdjustmentNoteType.CREDIT_NOTE.name,
    val timestamp: Long = System.currentTimeMillis(),
    val reason: String = "Sales Return",
    val taxableAdjustment: Double = 0.0,
    val cgstAdjustment: Double = 0.0,
    val sgstAdjustment: Double = 0.0,
    val utgstAdjustment: Double = 0.0,
    val igstAdjustment: Double = 0.0,
    val cessAdjustment: Double = 0.0,
    val totalTaxAdjustment: Double = 0.0,
    val totalAmountAdjustment: Double = 0.0,
    val customerName: String = "",
    val customerGstin: String = "",
    val staffName: String = "Admin"
)

/**
 * Tracks credit accrued with vendors from excess payments or manual credit adjustments,
 * and tracks when credits are applied to new invoices or refunded.
 */
@Entity(tableName = "vendor_credit_transactions")
data class VendorCreditTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val vendorId: String,
    val vendorName: String,
    val amount: Double,
    val transactionType: String, // CREATED_EXCESS_PAYMENT, APPLIED_TO_INVOICE, REFUND_REQUESTED, REFUND_RECEIVED
    val referenceInvoiceId: Long? = null,
    val referenceInvoiceNumber: String = "",
    val notes: String = "",
    val recordedBy: String = "Admin",
    val timestamp: Long = System.currentTimeMillis()
)

object VendorCreditActionType {
    const val CREATED_EXCESS_PAYMENT = "CREATED_EXCESS_PAYMENT"
    const val APPLIED_TO_INVOICE = "APPLIED_TO_INVOICE"
    const val REFUND_REQUESTED = "REFUND_REQUESTED"
    const val REFUND_RECEIVED = "REFUND_RECEIVED"
}

data class VendorSettlementAllocation(
    val invoiceId: Long,
    val invoiceNumber: String,
    val invoiceDate: Long,
    val totalAmount: Double,
    val currentDue: Double,
    val allocatedAmount: Double,
    val remainingDueAfter: Double
)

data class VendorSettlementPreview(
    val vendorId: String,
    val vendorName: String,
    val totalSelectedDue: Double,
    val paymentAmount: Double,
    val vendorCreditUsed: Double,
    val totalApplied: Double,
    val unallocatedRemaining: Double,
    val allocations: List<VendorSettlementAllocation>
)

data class VendorCreditSummary(
    val vendorId: String,
    val vendorName: String,
    val totalPurchases: Double,
    val totalPaid: Double,
    val totalDue: Double,
    val availableCredit: Double,
    val netBalance: Double, // positive means we owe vendor (Due), negative means vendor owes us (Credit)
    val invoiceCount: Int,
    val paymentProgress: Float
)

