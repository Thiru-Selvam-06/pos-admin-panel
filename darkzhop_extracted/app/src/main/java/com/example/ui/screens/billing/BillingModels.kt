package com.example.ui.screens.billing

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.ui.graphics.Color
import com.example.data.model.CartItem
import com.example.data.model.SaleWithItems

/**
 * Order Type configuration model.
 */
data class OrderTypeConfig(
    val id: String,
    val name: String,
    val isEnabled: Boolean = true,
    val sortOrder: Int = 0
)

/**
 * Attendee / Server configuration model.
 */
data class AttendeeConfig(
    val isEnabled: Boolean = true,
    val isRequired: Boolean = false,
    val attendees: List<String> = emptyList()
)

/**
 * Bill-level or auto-applied charge item.
 */
data class BillChargeItem(
    val id: String,
    val name: String,
    val amount: Double,
    val isPercentage: Boolean = false,
    val isAvailable: Boolean = true,
    val autoApply: Boolean = false,
    val applicableOrderTypes: List<String> = emptyList(), // e.g. ["Dine-In"]
    val canModify: Boolean = true,
    val canRemove: Boolean = true,
    val isSelected: Boolean = false
)

/**
 * Discount configuration and target.
 */
enum class DiscountTarget {
    ENTIRE_BILL,
    SPECIFIC_ITEM
}

data class BillDiscountState(
    val target: DiscountTarget = DiscountTarget.ENTIRE_BILL,
    val isPercentage: Boolean = false,
    val value: Double = 0.0,
    val targetItemId: Long? = null // productId if specific item
)

/**
 * Supported payment methods in unified checkout.
 */
enum class PaymentMethodType(val code: String, val displayName: String) {
    CASH("CASH", "Cash"),
    UPI("UPI", "UPI"),
    CARD("CARD", "Card"),
    CREDIT("CREDIT", "Credit")
}

/**
 * Item in a split payment allocation.
 */
data class SplitAllocationItem(
    val id: String,
    val method: PaymentMethodType,
    val amount: Double,
    val reference: String = ""
)

/**
 * Item add-on / charge configuration.
 */
data class ItemAddOn(
    val id: String,
    val name: String,
    val price: Double
)

/**
 * Canonical calculation line item.
 */
data class CanonicalLineCalculation(
    val item: CartItem,
    val baseUnitPrice: Double,
    val effectiveUnitPrice: Double,
    val lineGross: Double,
    val itemDiscountAmount: Double,
    val itemAddOnAmount: Double,
    val taxableAmount: Double,
    val taxRatePercent: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val totalTax: Double,
    val lineTotal: Double
)

/**
 * Canonical bill calculation result object.
 * Driving Checkout summary, Preview, Final Bill, and Receipt identically.
 */
data class CanonicalBillCalculationResult(
    val subtotal: Double,
    val itemDiscountsTotal: Double,
    val overallDiscountTotal: Double,
    val activeCharges: List<Pair<String, Double>>,
    val chargesTotal: Double,
    val taxableAmount: Double,
    val gstRatePercent: Double,
    val cgstAmount: Double,
    val sgstAmount: Double,
    val totalTax: Double,
    val grandTotal: Double,
    val lineItems: List<CanonicalLineCalculation>
)

/**
 * Result of completing a bill.
 */
data class BillCompletionResult(
    val billNumber: String,
    val isSuccess: Boolean,
    val totalAmount: Double,
    val orderType: String,
    val attendee: String,
    val table: String,
    val customerName: String,
    val customerPhone: String,
    val paymentSummary: String,
    val printSuccess: Boolean,
    val errorMessage: String? = null,
    val completedSale: SaleWithItems? = null,
    val loyaltyPointsAwarded: Int = 0,
    val loyaltyNewBalance: Int = 0,
    val customerId: String = ""
)

/**
 * Helper to manage Billing preferences and defaults.
 */
object BillingConfigManager {
    private const val PREFS_NAME = "pos_billing_prefs"

    // Default Order Types
    val DEFAULT_ORDER_TYPES = listOf(
        OrderTypeConfig("sale", "Sale", true, 0),
        OrderTypeConfig("dine_in", "Dine-In", true, 1),
        OrderTypeConfig("takeaway", "Takeaway", true, 2),
        OrderTypeConfig("delivery", "Delivery", false, 3),
        OrderTypeConfig("retail", "Retail & Wholesale", false, 4),
        OrderTypeConfig("appointment", "Appointment", false, 5),
        OrderTypeConfig("walk_in", "Walk-In", false, 6),
        OrderTypeConfig("home_service", "Home Service", false, 7),
        OrderTypeConfig("shipping", "Shipping", false, 8),
        OrderTypeConfig("pickup", "In-Store Pickup", false, 9),
        OrderTypeConfig("digital", "Digital Download", false, 10)
    )

    // Default Charges
    val DEFAULT_CHARGES = listOf(
        BillChargeItem(
            id = "service_charge",
            name = "Service Charge",
            amount = 20.0,
            isPercentage = false,
            isAvailable = true,
            autoApply = true,
            applicableOrderTypes = listOf("Dine-In"),
            canModify = true,
            canRemove = true,
            isSelected = false
        ),
        BillChargeItem(
            id = "delivery_charge",
            name = "Delivery Charge",
            amount = 50.0,
            isPercentage = false,
            isAvailable = true,
            autoApply = true,
            applicableOrderTypes = listOf("Delivery"),
            canModify = true,
            canRemove = true,
            isSelected = false
        ),
        BillChargeItem(
            id = "packaging_charge",
            name = "Packaging Charge",
            amount = 10.0,
            isPercentage = false,
            isAvailable = true,
            autoApply = false,
            applicableOrderTypes = listOf("Takeaway", "Delivery"),
            canModify = true,
            canRemove = true,
            isSelected = false
        )
    )

    fun getOrderTypes(context: Context): List<OrderTypeConfig> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return DEFAULT_ORDER_TYPES.map { def ->
            val enabled = prefs.getBoolean("order_type_enabled_${def.id}", def.isEnabled)
            def.copy(isEnabled = enabled)
        }
    }

    fun getAttendeeConfig(context: Context): AttendeeConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val isEnabled = prefs.getBoolean("attendee_feature_enabled", true)
        val isRequired = prefs.getBoolean("attendee_feature_required", false)
        return AttendeeConfig(isEnabled = isEnabled, isRequired = isRequired)
    }

    fun getAvailableCharges(): List<BillChargeItem> {
        return DEFAULT_CHARGES
    }
}
