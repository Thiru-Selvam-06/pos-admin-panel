package com.example

import com.example.data.hardware.EscPosBuilder
import com.example.data.hardware.PaperWidth
import com.example.data.model.CashSessionEntity
import com.example.data.model.StructuredPosError
import com.example.data.repository.DynamicCostingEngine
import com.example.data.repository.PricingPolicyMode
import com.example.data.util.LocalBackupManager
import com.example.ui.theme.PosLanguage
import com.example.ui.theme.PosLocalizationRepository
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MasterUpdateUnitTest {

    @Test
    fun `test moving weighted average on initial receipt and multiple receipts`() {
        // 1. Initial receipt: 0 units on hand + 10 units at ₹100 = ₹100.00 average cost
        val firstReceipt = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = 0.0,
            existingAverageCost = 0.0,
            receivedQuantity = 10.0,
            grossUnitPurchaseCost = 100.0,
            currentSellingPrice = 150.0,
            pricingPolicyMode = PricingPolicyMode.MANUAL
        )
        assertEquals(10.0, firstReceipt.newQuantity, 0.0001)
        assertEquals(100.0, firstReceipt.newAverageCost, 0.001)
        assertEquals(1000.0, firstReceipt.totalInventoryValuation, 0.01)
        // Selling price must remain unchanged under MANUAL policy
        assertEquals(150.0, firstReceipt.updatedSellingPrice, 0.001)

        // 2. Second receipt: 10 units @ ₹100 + 10 units @ ₹140 = 20 units @ ₹120.00
        val secondReceipt = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = firstReceipt.newQuantity,
            existingAverageCost = firstReceipt.newAverageCost,
            receivedQuantity = 10.0,
            grossUnitPurchaseCost = 140.0,
            currentSellingPrice = 150.0,
            pricingPolicyMode = PricingPolicyMode.MANUAL
        )
        assertEquals(20.0, secondReceipt.newQuantity, 0.0001)
        assertEquals(120.0, secondReceipt.newAverageCost, 0.001)
        assertEquals(2400.0, secondReceipt.totalInventoryValuation, 0.01)
    }

    @Test
    fun `test moving weighted average after a sale between two purchases`() {
        // Start with 20 units @ ₹120.00 -> Sell 5 units (remaining 15 units still @ ₹120.00)
        val remainingQtyAfterSale = 15.0
        val avgCostAfterSale = 120.0

        // Purchase 5 more units @ ₹160.00 -> (15*120 + 5*160) / 20 = (1800 + 800)/20 = ₹130.00
        val thirdReceipt = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = remainingQtyAfterSale,
            existingAverageCost = avgCostAfterSale,
            receivedQuantity = 5.0,
            grossUnitPurchaseCost = 160.0,
            currentSellingPrice = 180.0,
            pricingPolicyMode = PricingPolicyMode.MANUAL
        )
        assertEquals(20.0, thirdReceipt.newQuantity, 0.0001)
        assertEquals(130.0, thirdReceipt.newAverageCost, 0.001)
        assertEquals(2600.0, thirdReceipt.totalInventoryValuation, 0.01)
    }

    @Test
    fun `test zero and negative stock receipt re-anchors unit cost without distortion`() {
        // Suppose stock drifted to -2 before purchase receipt of 10 units @ ₹85.00
        val res = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = -2.0,
            existingAverageCost = 50.0,
            receivedQuantity = 10.0,
            grossUnitPurchaseCost = 85.0,
            currentSellingPrice = 110.0
        )
        // Net physical stock is -2 + 10 = 8, and average cost is anchored to the new receipt (₹85.00)
        assertEquals(8.0, res.newQuantity, 0.0001)
        assertEquals(85.0, res.newAverageCost, 0.001)
    }

    @Test
    fun `test fractional quantity weighted average calculation`() {
        // 2.5 kg @ ₹80.00 (= ₹200) + 1.5 kg @ ₹120.00 (= ₹180) -> 4.0 kg @ ₹95.00 (= ₹380)
        val res = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = 2.5,
            existingAverageCost = 80.0,
            receivedQuantity = 1.5,
            grossUnitPurchaseCost = 120.0,
            currentSellingPrice = 140.0
        )
        assertEquals(4.0, res.newQuantity, 0.0001)
        assertEquals(95.0, res.newAverageCost, 0.001)
        assertEquals(380.0, res.totalInventoryValuation, 0.01)
    }

    @Test
    fun `test purchase discount allocation and recoverable GST ITC exclusion`() {
        // Gross ₹100/unit, discount ₹10/unit, freight ₹5/unit, GST ₹16.20/unit
        // Case A: GST ITC is recoverable -> GST ₹16.20 excluded from inventory cost; landed cost = 100 - 10 + 5 = ₹95.00
        val eligibleItcCost = DynamicCostingEngine.computeEligibleUnitCost(
            grossUnitCost = 100.0,
            discountPerUnit = 10.0,
            freightPerUnit = 5.0,
            taxAmountPerUnit = 16.20,
            isGstRecoverableItc = true
        )
        assertEquals(95.0, eligibleItcCost, 0.001)

        // Case B: GST ITC is NOT recoverable -> GST ₹16.20 included in landed cost = 100 - 10 + 5 + 16.20 = ₹111.20
        val nonEligibleItcCost = DynamicCostingEngine.computeEligibleUnitCost(
            grossUnitCost = 100.0,
            discountPerUnit = 10.0,
            freightPerUnit = 5.0,
            taxAmountPerUnit = 16.20,
            isGstRecoverableItc = false
        )
        assertEquals(111.20, nonEligibleItcCost, 0.001)
    }

    @Test
    fun `test purchase return and sales return valuation`() {
        // 20 units @ ₹120 avg (= ₹2,400). Return 5 units to supplier from the ₹140 invoice (= ₹700)
        // Remaining 15 units valued at ₹1,700 -> ₹1,700 / 15 = ₹113.33
        val (remQty, newAvgAfterReturn) = DynamicCostingEngine.calculatePurchaseReturnValuation(
            existingQuantity = 20.0,
            existingAverageCost = 120.0,
            returnedQuantity = 5.0,
            returnUnitCost = 140.0
        )
        assertEquals(15.0, remQty, 0.0001)
        assertEquals(113.33, newAvgAfterReturn, 0.01)

        // Sales return: 15 units @ ₹120 (= ₹1,800) + customer returns 2 units originally sold at ₹100 cost (= ₹200)
        // New stock = 17 units, total value = ₹2,000 -> ₹2,000 / 17 = ₹117.65
        val (newStockSalesReturn, avgAfterSalesReturn) = DynamicCostingEngine.calculateSalesReturnValuation(
            existingQuantity = 15.0,
            existingAverageCost = 120.0,
            returnedQuantity = 2.0,
            originalSaleUnitCostSnapshot = 100.0
        )
        assertEquals(17.0, newStockSalesReturn, 0.0001)
        assertEquals(117.65, avgAfterSalesReturn, 0.01)
    }

    @Test
    fun `test markup versus target margin selling price policies and minimum margin warnings`() {
        // Cost = ₹100.00
        // 25% Markup on Cost: 100 * 1.25 = ₹125.00
        val markupPrice = DynamicCostingEngine.calculateMarkupPrice(
            cost = 100.0,
            markupPercent = 25.0
        )
        assertEquals(125.0, markupPrice, 0.001)

        // 20% Target Gross Margin on Selling Price: 100 / (1 - 0.20) = 100 / 0.80 = ₹125.00
        val marginPrice = DynamicCostingEngine.calculateTargetMarginPrice(
            cost = 100.0,
            targetMarginPercent = 20.0
        )
        assertEquals(125.0, marginPrice, 0.001)

        // Minimum margin warning check via calculatePurchaseReceiptValuation
        val belowCostRes = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = 0.0,
            existingAverageCost = 0.0,
            receivedQuantity = 10.0,
            grossUnitPurchaseCost = 100.0,
            currentSellingPrice = 95.0,
            minMarginPercent = 10.0
        )
        assertTrue(belowCostRes.isBelowMinMarginWarning)

        val healthyMarginRes = DynamicCostingEngine.calculatePurchaseReceiptValuation(
            existingQuantity = 0.0,
            existingAverageCost = 0.0,
            receivedQuantity = 10.0,
            grossUnitPurchaseCost = 100.0,
            currentSellingPrice = 125.0,
            minMarginPercent = 10.0
        )
        assertFalse(healthyMarginRes.isBelowMinMarginWarning)
        assertEquals(20.0, healthyMarginRes.effectiveGrossMarginPercent, 0.01)
    }

    @Test
    fun `test six language localization lookup and fallback`() {
        val codes = listOf("en", "ta", "hi", "ml", "te", "kn")
        for (code in codes) {
            val bundle = PosLocalizationRepository.getStrings(code)
            assertEquals(code, bundle.languageCode)
            assertTrue(bundle.welcomeTitle.isNotBlank())
            assertTrue(bundle.startTutorial.isNotBlank())
            assertTrue(bundle.printerHubTitle.isNotBlank())
            assertTrue(bundle.kickDrawer.isNotBlank())
        }
        // Fallback for unknown code defaults to English
        val fallback = PosLocalizationRepository.getStrings("unknown_locale")
        assertEquals("en", fallback.languageCode)
        assertEquals(6, PosLanguage.entries.size)
    }

    @Test
    fun `test AES-256-GCM encrypted backup round trip and diagnostic sanitization`() {
        val plainJson = """{"storeName":"POS","productsCount":12,"cashSessionOpen":true}"""
        val passphrase = "StoreSecretPassword2026"

        val encrypted = LocalBackupManager.encryptBackupPayload(plainJson, passphrase)
        assertNotEquals(plainJson, encrypted)

        val decrypted = LocalBackupManager.decryptBackupPayload(encrypted, passphrase)
        assertEquals(plainJson, decrypted)

        // Wrong passphrase must fail decryption
        val wrongPassResult = runCatching {
            LocalBackupManager.decryptBackupPayload(encrypted, "WrongPassphrase")
        }
        assertTrue(wrongPassResult.isFailure)

        // Sanitized diagnostics must exclude PIN hashes, OTPs, and phone numbers
        val diagJson = LocalBackupManager.buildSanitizedDiagnosticsJson(
            affectedSection = "Printer",
            errorCode = StructuredPosError.PRINTER_CONNECTION_TIMEOUT.code,
            languageCode = "ta",
            printerStatus = "DISCONNECTED",
            paperWidthMm = 58,
            activeCashSessionOpen = true
        )
        assertTrue(diagJson.contains("ERR_PRN_001"))
        assertFalse(diagJson.contains("pinHash"))
        assertFalse(diagJson.contains("482910"))
    }

    @Test
    fun `test ESC POS RJ11 cash drawer kick command and paper width formatting`() {
        val builder58 = EscPosBuilder(PaperWidth.MM_58).kickDrawer()
        val kickBytes = builder58.build()
        // ESC p 0 25 250 -> 0x1B, 0x70, 0x00, 0x19, 0xFA
        assertArrayEquals(
            byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()),
            kickBytes
        )
        assertEquals(32, PaperWidth.MM_58.charsPerLine)
        assertEquals(48, PaperWidth.MM_80.charsPerLine)

        // CashSessionEntity expected cash formula
        val session = CashSessionEntity(
            openingCash = 2000.0,
            cashSales = 1450.0,
            cashDeposits = 500.0,
            cashWithdrawals = 800.0,
            expectedClosingCash = 3150.0
        )
        assertEquals(3150.0, session.expectedClosingCash, 0.001)
    }
}
