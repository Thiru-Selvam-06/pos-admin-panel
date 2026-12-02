package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "store_settings")
data class StoreSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val storeName: String = "My POS Store",
    val storeAddress: String = "",
    val storePhone: String = "",
    val storeEmail: String = "",
    val taxId: String = "",
    val currencySymbol: String = "₹",
    val defaultTaxRate: Double = 0.0, // percent
    val receiptHeader: String = "Thank you for shopping with us!",
    val receiptFooter: String = "Thank you! Visit again.",
    val enableSoundHaptics: Boolean = true,
    val cashierName: String = "Owner",
    val trackProductStock: Boolean = true,
    val enableRawMaterial: Boolean = true,
    val lowStockThreshold: Int = 5,
    val lowStockAlertEnabled: Boolean = true,
    val orderManagementEnabled: Boolean = true,
    val defaultFirstSlotName: String = "T1",
    val slotBehaviourAfterBilling: String = "LOCKED", // "LOCKED" (Keep slots after billing) or "AUTO_REMOVE" (Auto-remove slot after billing)
    val allowRenamingSlots: Boolean = true,
    val allowDeleteSlot: Boolean = true,
    val lockSlotsByDefault: Boolean = false,
    val autoApplyVendorCredit: Boolean = true,
    // Master Update v17 fields
    val languageCode: String = "en",
    val receiptLanguageCode: String = "en",
    val onboardingCompleted: Boolean = false,
    val tutorialSeen: Boolean = false,
    val pricingPolicyMode: String = "MANUAL", // "MANUAL", "MARKUP_PERCENT", "MARGIN_PERCENT"
    val defaultMarkupPercent: Double = 25.0,
    val defaultTargetMarginPercent: Double = 20.0,
    val minMarginPercent: Double = 10.0,
    val roundingIncrement: Double = 1.0,
    val savedPrinterName: String = "",
    val savedPrinterAddress: String = "",
    val savedPrinterType: String = "NONE",
    val paperWidthMm: Int = 58,
    val autoPrintOnCheckout: Boolean = true,
    val autoKickCashDrawer: Boolean = false,
    val hasAutoCutter: Boolean = false,
    // Product Management Modernization (v19) — Store-level Product Settings
    val enableProductPhoto: Boolean = true,
    val enableBrand: Boolean = true,
    val enableBarcodeIdentification: Boolean = true,
    val enableFavoritesQuickAccess: Boolean = true,
    val enableMultipleVariants: Boolean = false,
    val enableSubcategories: Boolean = false,
    val enableMrp: Boolean = false,
    val enableWholesalePricing: Boolean = false,
    val enableTaxCompliance: Boolean = true,
    val enableMinMaxStock: Boolean = true,
    val allowOutOfStockBilling: Boolean = false,
    val enableExpiryTracking: Boolean = true,
    val enableWarranty: Boolean = false,
    val enableCashierQuickAdd: Boolean = true,
    // Product Management Modernization (v20) — Promotions, Discounts & Vouchers
    val enablePromotionsOffers: Boolean = true
)
