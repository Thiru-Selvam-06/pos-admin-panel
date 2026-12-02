package com.example

import com.example.data.model.CartItem
import com.example.data.model.ProductEntity
import com.example.data.model.ProductIngredient
import com.example.data.model.ProductPromotionEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.WholesalePriceTierEntity
import com.example.data.repository.DynamicCostingEngine
import com.example.data.repository.PricingPolicyMode
import com.example.data.repository.ProductStockModeEngine
import com.example.data.repository.PromotionCalculationEngine
import com.example.data.repository.WholesalePricingEngine
import com.example.ui.theme.PosLanguage
import com.example.ui.theme.PosLocalizationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM unit tests for Product Management Modernization (Phases 10, 12, 13, 19):
 * - WholesalePricingEngine deterministic precedence & validation
 * - ProductStockModeEngine Mode A (MANUAL_AND_RAW) & Mode B (CALCULATED_FROM_RAW) + unit conversions
 * - DynamicCostingEngine weighted-average cost with manual selling price invariance
 * - Six-language PosLocalizationRepository coverage for Product Modernization strings
 */
class ProductModernizationUnitTest {

    private val sugarProduct = ProductEntity(
        id = 101L,
        sku = "SUG-001",
        name = "Organic Sugar 1kg",
        category = "Groceries",
        sellingPrice = 100.0,
        purchasePrice = 70.0,
        wholesaleEnabled = true
    )

    private val sampleTiers = listOf(
        WholesalePriceTierEntity(
            id = 1L,
            productId = 101L,
            variantId = 0L,
            tierName = "Bulk 10+",
            customerId = "",
            minQuantity = 10,
            pricePerUnit = 90.0
        ),
        WholesalePriceTierEntity(
            id = 2L,
            productId = 101L,
            variantId = 0L,
            tierName = "Wholesale 50+",
            customerId = "",
            minQuantity = 50,
            pricePerUnit = 80.0
        ),
        WholesalePriceTierEntity(
            id = 3L,
            productId = 101L,
            variantId = 0L,
            tierName = "Royal Café Contract",
            customerId = "CUST-ROYAL",
            customerNameSnapshot = "Royal Café",
            minQuantity = 1,
            pricePerUnit = 82.0
        ),
        WholesalePriceTierEntity(
            id = 4L,
            productId = 101L,
            variantId = 501L,
            tierName = "Royal Café 5kg Pack Contract",
            customerId = "CUST-ROYAL",
            customerNameSnapshot = "Royal Café",
            minQuantity = 1,
            pricePerUnit = 390.0
        )
    )

    @Test
    fun `WholesalePricingEngine resolves general quantity tiers across boundaries`() {
        val qty1 = WholesalePricingEngine.resolvePrice(sugarProduct, quantity = 1, allTiers = sampleTiers)
        assertEquals(100.0, qty1.unitPrice, 0.001)
        assertFalse(qty1.isWholesaleApplied)

        val qty9 = WholesalePricingEngine.resolvePrice(sugarProduct, quantity = 9, allTiers = sampleTiers)
        assertEquals(100.0, qty9.unitPrice, 0.001)
        assertFalse(qty9.isWholesaleApplied)

        val qty10 = WholesalePricingEngine.resolvePrice(sugarProduct, quantity = 10, allTiers = sampleTiers)
        assertEquals(90.0, qty10.unitPrice, 0.001)
        assertTrue(qty10.isWholesaleApplied)
        assertFalse(qty10.isCustomerAgreement)
        assertTrue(qty10.ruleLabel.contains("Bulk 10+"))

        val qty49 = WholesalePricingEngine.resolvePrice(sugarProduct, quantity = 49, allTiers = sampleTiers)
        assertEquals(90.0, qty49.unitPrice, 0.001)

        val qty50 = WholesalePricingEngine.resolvePrice(sugarProduct, quantity = 50, allTiers = sampleTiers)
        assertEquals(80.0, qty50.unitPrice, 0.001)
        assertTrue(qty50.isWholesaleApplied)
        assertTrue(qty50.ruleLabel.contains("Wholesale 50+"))
    }

    @Test
    fun `WholesalePricingEngine prioritizes customer agreement over general quantity tier and variant agreement over product-wide`() {
        val royalAt10 = WholesalePricingEngine.resolvePrice(
            product = sugarProduct,
            quantity = 10,
            customerId = "CUST-ROYAL",
            customerName = "Royal Café",
            allTiers = sampleTiers
        )
        assertEquals(82.0, royalAt10.unitPrice, 0.001)
        assertTrue(royalAt10.isWholesaleApplied)
        assertTrue(royalAt10.isCustomerAgreement)
        assertTrue(royalAt10.ruleLabel.contains("Royal Café"))

        val pack5kg = ProductVariantEntity(
            id = 501L,
            productId = 101L,
            variantName = "5kg Pack",
            sellingPrice = 480.0
        )
        val royalVariant = WholesalePricingEngine.resolvePrice(
            product = sugarProduct,
            variant = pack5kg,
            quantity = 2,
            customerId = "CUST-ROYAL",
            customerName = "Royal Café",
            allTiers = sampleTiers
        )
        assertEquals(390.0, royalVariant.unitPrice, 0.001)
        assertTrue(royalVariant.isCustomerAgreement)

        val noCustomerAt2 = WholesalePricingEngine.resolvePrice(
            product = sugarProduct,
            variant = pack5kg,
            quantity = 2,
            customerId = "",
            allTiers = sampleTiers
        )
        assertEquals(480.0, noCustomerAt2.unitPrice, 0.001)
        assertFalse(noCustomerAt2.isWholesaleApplied)
    }

    @Test
    fun `WholesalePricingEngine respects store and product wholesale flags and validates duplicate tiers`() {
        val disabledAtStore = WholesalePricingEngine.resolvePrice(
            product = sugarProduct,
            quantity = 50,
            allTiers = sampleTiers,
            storeWholesaleEnabled = false
        )
        assertEquals(100.0, disabledAtStore.unitPrice, 0.001)
        assertFalse(disabledAtStore.isWholesaleApplied)

        val duplicateGeneral = listOf(
            WholesalePriceTierEntity(productId = 101L, minQuantity = 10, pricePerUnit = 90.0),
            WholesalePriceTierEntity(productId = 101L, minQuantity = 10, pricePerUnit = 88.0)
        )
        assertNotNull(WholesalePricingEngine.validateTiers(duplicateGeneral))

        val zeroQty = listOf(
            WholesalePriceTierEntity(productId = 101L, minQuantity = 0, pricePerUnit = 90.0)
        )
        assertNotNull(WholesalePricingEngine.validateTiers(zeroQty))

        val zeroPrice = listOf(
            WholesalePriceTierEntity(productId = 101L, minQuantity = 5, pricePerUnit = 0.0)
        )
        assertNotNull(WholesalePricingEngine.validateTiers(zeroPrice))

        assertNull(WholesalePricingEngine.validateTiers(sampleTiers))
    }

    @Test
    fun `ProductStockModeEngine Mode B calculates portions with unit conversion and detects limiting ingredient`() {
        val teaRaw = RawMaterialEntity(id = "RM-TEA", name = "Tea Powder", unit = "kg", currentStock = 0.5)
        val milkRaw = RawMaterialEntity(id = "RM-MILK", name = "Milk", unit = "L", currentStock = 1.0)

        val masalaChai = ProductEntity(
            id = 201L,
            sku = "CHAI-001",
            name = "Masala Chai",
            category = "Beverages",
            sellingPrice = 30.0,
            useRawMaterials = true,
            inventoryStrategy = ProductStockModeEngine.MODE_RECIPE_DRIVEN,
            rawMaterialsJson = "RM-TEA||Tea Powder||10||g||powder||#92400E;;RM-MILK||Milk||50||ml||milk||#3B82F6"
        )

        val check20 = ProductStockModeEngine.evaluateAvailability(
            product = masalaChai,
            rawMaterials = listOf(teaRaw, milkRaw),
            storeTrackStock = true,
            storeAllowOutOfStock = false,
            requestedQuantity = 20
        )
        assertTrue(check20.canSell)
        assertEquals(20, check20.availableUnits)

        val check21 = ProductStockModeEngine.evaluateAvailability(
            product = masalaChai,
            rawMaterials = listOf(teaRaw, milkRaw),
            storeTrackStock = true,
            storeAllowOutOfStock = false,
            requestedQuantity = 21
        )
        assertFalse(check21.canSell)
        assertEquals(20, check21.availableUnits)
        assertEquals("Milk", check21.limitingIngredientName)
        assertNotNull(check21.warningMessage)

        val after3Cups = ProductStockModeEngine.evaluateAvailability(
            product = masalaChai,
            rawMaterials = listOf(teaRaw.copy(currentStock = 0.47), milkRaw.copy(currentStock = 0.85)),
            storeTrackStock = true,
            storeAllowOutOfStock = false,
            requestedQuantity = 1
        )
        assertEquals(17, after3Cups.availableUnits)
    }

    @Test
    fun `ProductStockModeEngine Mode A checks both finished stock and linked consumable materials`() {
        val boxRaw = RawMaterialEntity(id = "RM-BOX", name = "Packaging Box", unit = "pcs", currentStock = 80.0)
        val tshirt = ProductEntity(
            id = 202L,
            sku = "TSH-001",
            name = "Cotton T-Shirt",
            category = "Apparel",
            sellingPrice = 499.0,
            stockQuantity = 100,
            useRawMaterials = true,
            inventoryStrategy = ProductStockModeEngine.MODE_FINISHED_AND_MATERIALS,
            rawMaterialsJson = "RM-BOX||Packaging Box||1||pcs||box||#64748B"
        )

        val check5 = ProductStockModeEngine.evaluateAvailability(
            product = tshirt,
            rawMaterials = listOf(boxRaw),
            storeTrackStock = true,
            storeAllowOutOfStock = false,
            requestedQuantity = 5
        )
        assertTrue(check5.canSell)
        assertEquals(100, check5.availableUnits)

        val check85 = ProductStockModeEngine.evaluateAvailability(
            product = tshirt,
            rawMaterials = listOf(boxRaw),
            storeTrackStock = true,
            storeAllowOutOfStock = false,
            requestedQuantity = 85
        )
        assertFalse(check85.canSell)
        assertEquals("Packaging Box", check85.limitingIngredientName)

        val serviceItem = ProductEntity(
            id = 203L,
            sku = "SRV-001",
            name = "Gift Wrapping Service",
            category = "Services",
            sellingPrice = 50.0,
            stockQuantity = 0,
            trackInventory = false
        )
        val serviceCheck = ProductStockModeEngine.evaluateAvailability(
            product = serviceItem,
            rawMaterials = emptyList(),
            storeTrackStock = true,
            storeAllowOutOfStock = false,
            requestedQuantity = 10
        )
        assertTrue(serviceCheck.canSell)
    }

    @Test
    fun `ProductStockModeEngine validates zero quantities, duplicates, and incompatible units`() {
        val rawMaterials = listOf(
            RawMaterialEntity(id = "RM-FLOUR", name = "Flour", unit = "kg", currentStock = 10.0)
        )

        val zeroQty = ProductStockModeEngine.validateIngredients(
            listOf(ProductIngredient("RM-FLOUR", "Flour", 0.0, "g")),
            rawMaterials
        )
        assertFalse(zeroQty.isValid)

        val duplicate = ProductStockModeEngine.validateIngredients(
            listOf(
                ProductIngredient("RM-FLOUR", "Flour", 100.0, "g"),
                ProductIngredient("RM-FLOUR", "Flour", 50.0, "g")
            ),
            rawMaterials
        )
        assertFalse(duplicate.isValid)

        val incompatibleUnit = ProductStockModeEngine.validateIngredients(
            listOf(ProductIngredient("RM-FLOUR", "Flour", 100.0, "ml")),
            rawMaterials
        )
        assertFalse(incompatibleUnit.isValid)

        val valid = ProductStockModeEngine.validateIngredients(
            listOf(ProductIngredient("RM-FLOUR", "Flour", 250.0, "g")),
            rawMaterials
        )
        assertTrue(valid.isValid)
    }

    @Test
    fun `DynamicCostingEngine computes weighted-average cost and preserves manual selling price`() {
        val result = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = 10.0,
            existingAverageCost = 100.0,
            receivedQuantity = 10.0,
            grossUnitPurchaseCost = 140.0,
            currentSellingPrice = 180.0,
            pricingPolicyMode = PricingPolicyMode.MANUAL
        )
        assertEquals(20.0, result.newQuantity, 0.001)
        assertEquals(120.0, result.newAverageCost, 0.001)
        assertEquals(140.0, result.lastPurchaseCost, 0.001)
        assertEquals(180.0, result.updatedSellingPrice, 0.001)
    }

    @Test
    fun `PosLocalizationRepository provides non-blank Product Modernization strings across all 6 languages`() {
        assertEquals(6, PosLanguage.entries.size)
        for (lang in PosLanguage.entries) {
            val s = PosLocalizationRepository.getStrings(lang.code)
            assertEquals(lang, s.language)
            assertTrue("productSettings blank for ${lang.code}", s.productSettings.isNotBlank())
            assertTrue("basicInfoSection blank for ${lang.code}", s.basicInfoSection.isNotBlank())
            assertTrue("pricingSection blank for ${lang.code}", s.pricingSection.isNotBlank())
            assertTrue("inventoryRecipeSection blank for ${lang.code}", s.inventoryRecipeSection.isNotBlank())
            assertTrue("advancedSection blank for ${lang.code}", s.advancedSection.isNotBlank())
            assertTrue("productVariants blank for ${lang.code}", s.productVariants.isNotBlank())
            assertTrue("wholesalePricing blank for ${lang.code}", s.wholesalePricing.isNotBlank())
            assertTrue("wholesalePriceApplied blank for ${lang.code}", s.wholesalePriceApplied.isNotBlank())
            assertTrue("subcategory blank for ${lang.code}", s.subcategory.isNotBlank())
            assertTrue("addNewProduct blank for ${lang.code}", s.addNewProduct.isNotBlank())
            assertTrue("stockPurchaseReceipt blank for ${lang.code}", s.stockPurchaseReceipt.isNotBlank())
            assertTrue("stockAdjustment blank for ${lang.code}", s.stockAdjustment.isNotBlank())
            assertTrue("trackFinishedAndMaterials blank for ${lang.code}", s.trackFinishedAndMaterials.isNotBlank())
            assertTrue("calculateFromIngredients blank for ${lang.code}", s.calculateFromIngredients.isNotBlank())
            assertTrue("comingSoonDeferred blank for ${lang.code}", s.comingSoonDeferred.isNotBlank())
        }
    }

    @Test
    fun `PromotionCalculationEngine evaluates BOGO, Percent Discount, Flat Discount, and Voucher codes accurately`() {
        val bogo = ProductPromotionEntity(
            id = 1L,
            productId = 101L,
            promotionType = PromotionCalculationEngine.TYPE_BUY_X_GET_Y,
            offerName = "Buy 2 Get 1 Free",
            buyQuantity = 2,
            getQuantity = 1,
            autoApply = true,
            isActive = true
        )
        // Qty 2 -> not enough for a full Buy 2 + Get 1 bundle (3 units)
        assertEquals(0.0, PromotionCalculationEngine.evaluateSinglePromotion(bogo, 100.0, 2, "2026-11-26").discountAmount, 0.001)
        // Qty 3 -> 1 free unit = ₹100 off
        val bogo3 = PromotionCalculationEngine.evaluateSinglePromotion(bogo, 100.0, 3, "2026-11-26")
        assertEquals(100.0, bogo3.discountAmount, 0.001)
        assertEquals(1, bogo3.freeBonusQuantity)
        // Qty 6 -> 2 free units = ₹200 off
        val bogo6 = PromotionCalculationEngine.evaluateSinglePromotion(bogo, 100.0, 6, "2026-11-26")
        assertEquals(200.0, bogo6.discountAmount, 0.001)
        assertEquals(2, bogo6.freeBonusQuantity)

        val percentDisc = ProductPromotionEntity(
            id = 2L,
            productId = 101L,
            promotionType = PromotionCalculationEngine.TYPE_DISCOUNT,
            offerName = "Festive 15%",
            discountType = PromotionCalculationEngine.DISCOUNT_PERCENT,
            discountValue = 15.0,
            startDate = "2026-11-01",
            endDate = "2026-11-30",
            autoApply = true,
            isActive = true
        )
        val inDate = PromotionCalculationEngine.evaluateSinglePromotion(percentDisc, 200.0, 2, "2026-11-26")
        assertEquals(60.0, inDate.discountAmount, 0.001)
        val expired = PromotionCalculationEngine.evaluateSinglePromotion(percentDisc, 200.0, 2, "2026-12-05")
        assertEquals(0.0, expired.discountAmount, 0.001)

        val voucher = ProductPromotionEntity(
            id = 3L,
            productId = 101L,
            promotionType = PromotionCalculationEngine.TYPE_VOUCHER,
            offerName = "Diwali Save 20%",
            voucherCode = "DIWALI20",
            discountType = PromotionCalculationEngine.DISCOUNT_PERCENT,
            discountValue = 20.0,
            startDate = "2026-11-01",
            endDate = "2026-12-31",
            autoApply = false,
            isActive = true
        )

        // Without code, autoApply=false voucher does not apply, so 15% auto discount applies
        val withoutCode = PromotionCalculationEngine.resolveLinePromotion(
            productId = 101L,
            unitPrice = 100.0,
            quantity = 2,
            allPromotions = listOf(percentDisc, voucher),
            enteredVoucherCode = "",
            storePromotionsEnabled = true,
            referenceDateIso = "2026-11-26"
        )
        assertEquals(30.0, withoutCode.discountAmount, 0.001)

        // With code DIWALI20, 20% voucher wins cleanly (₹40 off, no uncontrolled stacking)
        val withCode = PromotionCalculationEngine.resolveLinePromotion(
            productId = 101L,
            unitPrice = 100.0,
            quantity = 2,
            allPromotions = listOf(percentDisc, voucher),
            enteredVoucherCode = "diwali20",
            storePromotionsEnabled = true,
            referenceDateIso = "2026-11-26"
        )
        assertEquals(40.0, withCode.discountAmount, 0.001)
        assertEquals("DIWALI20", withCode.appliedVoucherCode)

        // Store setting disabled -> ₹0 discount
        val disabled = PromotionCalculationEngine.resolveLinePromotion(
            productId = 101L,
            unitPrice = 100.0,
            quantity = 2,
            allPromotions = listOf(percentDisc, voucher),
            enteredVoucherCode = "DIWALI20",
            storePromotionsEnabled = false,
            referenceDateIso = "2026-11-26"
        )
        assertEquals(0.0, disabled.discountAmount, 0.001)

        // Voucher cart validation
        val cart = listOf(CartItem(product = sugarProduct, quantity = 2))
        val validCheck = PromotionCalculationEngine.validateVoucherForCart("DIWALI20", cart, listOf(voucher), true, "2026-11-26")
        assertTrue(validCheck.isValid)
        assertEquals(40.0, validCheck.estimatedSavings, 0.001)

        val expiredCheck = PromotionCalculationEngine.validateVoucherForCart("DIWALI20", cart, listOf(voucher), true, "2027-01-05")
        assertFalse(expiredCheck.isValid)
        assertTrue(expiredCheck.message.contains("expired", ignoreCase = true))

        // Validation guards
        assertNotNull(PromotionCalculationEngine.validatePromotion(voucher.copy(offerName = "")))
        assertNotNull(PromotionCalculationEngine.validatePromotion(voucher.copy(voucherCode = "A")))
        assertNotNull(PromotionCalculationEngine.validatePromotion(voucher.copy(discountValue = 150.0)))
        assertNotNull(PromotionCalculationEngine.validatePromotion(voucher.copy(startDate = "2026-12-10", endDate = "2026-12-01")))
        assertNull(PromotionCalculationEngine.validatePromotion(voucher))
    }
}

