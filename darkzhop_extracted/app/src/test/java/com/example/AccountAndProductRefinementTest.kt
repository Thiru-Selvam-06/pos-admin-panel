package com.example

import com.example.data.model.ProductPromotionEntity
import com.example.data.repository.PromotionCalculationEngine
import com.example.ui.screens.account.AccountVersionHelper
import com.example.ui.screens.catalog.PricingPreviewCalculator
import com.example.ui.screens.catalog.ProductFormTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Focused regression tests for Workstream 1 (Account Page Redesign) and
 * Workstream 2 (Add/Edit Product Refinement).
 */
class AccountAndProductRefinementTest {

    @Test
    fun accountVersionHelper_usesDynamicBuildConfigVersion_notHardcodedMockVersion() {
        val formatted = AccountVersionHelper.formattedAppVersion()
        assertEquals("v${BuildConfig.VERSION_NAME}", formatted)
        assertNotEquals("v5.2.0", formatted)
        assertEquals("v2.4.1", AccountVersionHelper.formattedAppVersion("2.4.1"))
        assertEquals("v3.0", AccountVersionHelper.formattedAppVersion("v3.0"))
        assertEquals("v1.0", AccountVersionHelper.formattedAppVersion("   "))
    }

    @Test
    fun accountVersionHelper_resolvesStaffRoleDynamically() {
        val roles = mapOf(
            "Ananya" to "Store Manager",
            "Ravi" to "Cashier"
        )
        assertEquals("Store Manager", AccountVersionHelper.resolveDisplayRole("ananya", roles))
        assertEquals("Cashier", AccountVersionHelper.resolveDisplayRole("  RAVI ", roles))
        assertEquals("Priya", AccountVersionHelper.resolveDisplayRole("Priya", roles))
        assertEquals("Staff", AccountVersionHelper.resolveDisplayRole("   ", roles))
    }

    @Test
    fun pricingPreviewCalculator_computesTaxExcludedAndIncludedAccurately() {
        val excluded = PricingPreviewCalculator.computeTax(
            sellingPrice = 100.0,
            taxPercent = 18.0,
            isWithTax = false
        )
        assertEquals(100.0, excluded.basePrice, 0.01)
        assertEquals(18.0, excluded.gstAmount, 0.01)
        assertEquals(118.0, excluded.customerPrice, 0.01)

        val included = PricingPreviewCalculator.computeTax(
            sellingPrice = 118.0,
            taxPercent = 18.0,
            isWithTax = true
        )
        assertEquals(100.0, included.basePrice, 0.01)
        assertEquals(18.0, included.gstAmount, 0.01)
        assertEquals(118.0, included.customerPrice, 0.01)

        val zeroPrice = PricingPreviewCalculator.computeTax(0.0, 18.0, true)
        assertEquals(0.0, zeroPrice.customerPrice, 0.01)
    }

    @Test
    fun pricingPreviewCalculator_doesNotShowMisleadingMarginWhenCostOrSellingMissing() {
        val missingCost = PricingPreviewCalculator.computeProfit(
            basePrice = 100.0,
            costPrice = 0.0,
            sellingPrice = 100.0
        )
        assertFalse(missingCost.hasValidCostAndPrice)

        val missingSelling = PricingPreviewCalculator.computeProfit(
            basePrice = 0.0,
            costPrice = 60.0,
            sellingPrice = 0.0
        )
        assertFalse(missingSelling.hasValidCostAndPrice)

        val valid = PricingPreviewCalculator.computeProfit(
            basePrice = 100.0,
            costPrice = 75.0,
            sellingPrice = 118.0
        )
        assertTrue(valid.hasValidCostAndPrice)
        assertEquals(25.0, valid.profitPerUnit, 0.01)
        assertEquals(25.0, valid.marginPercent, 0.01)

        val loss = PricingPreviewCalculator.computeProfit(
            basePrice = 80.0,
            costPrice = 100.0,
            sellingPrice = 80.0
        )
        assertTrue(loss.hasValidCostAndPrice)
        assertEquals(-20.0, loss.profitPerUnit, 0.01)
        assertEquals(-25.0, loss.marginPercent, 0.01)
    }

    @Test
    fun promotionValidation_blocksFalseActiveBadgeOnEmptyOrIncompleteOffers() {
        val emptyVoucher = ProductPromotionEntity(
            productId = 1L,
            isActive = true,
            promotionType = "VOUCHER",
            offerName = "",
            voucherCode = "",
            discountType = "PERCENT",
            discountValue = 0.0
        )
        assertNotNull(PromotionCalculationEngine.validatePromotion(emptyVoucher))

        val validDiscount = ProductPromotionEntity(
            productId = 1L,
            isActive = true,
            promotionType = "DISCOUNT",
            offerName = "Festive 10% Off",
            discountType = "PERCENT",
            discountValue = 10.0,
            startDate = "2026-11-01",
            endDate = "2026-12-31"
        )
        assertNull(PromotionCalculationEngine.validatePromotion(validDiscount))
    }

    @Test
    fun productFormTabs_coverAllFourContinuousSectionsInOrder() {
        val tabs = ProductFormTab.entries
        assertEquals(4, tabs.size)
        assertEquals(listOf("Basic Info", "Pricing", "Stock & Recipe", "Advanced"), tabs.map { it.label })
        assertEquals(listOf(0, 1, 2, 3), tabs.map { it.index })
    }
}
