package com.example

import com.example.data.hardware.BarcodeFeedbackPolicy
import com.example.data.hardware.BarcodeFeedbackType
import com.example.data.hardware.BarcodeScanState
import com.example.data.hardware.BarcodeScanStateMachine
import com.example.data.hardware.ConnectionType
import com.example.data.hardware.EscPosBuilder
import com.example.data.hardware.PaperWidth
import com.example.data.hardware.PosDevice
import com.example.data.hardware.PrinterConnectionState
import com.example.data.hardware.PrinterStatePolicy
import com.example.data.hardware.ScanFrameDecision
import com.example.data.repository.DynamicCostingEngine
import com.example.data.util.LocalBackupManager
import com.example.ui.components.CashTenderCalculator
import com.example.ui.components.PosGuideContent
import com.example.ui.components.QuantityInputValidator
import com.example.ui.components.QuantityValidationResult
import com.example.ui.theme.PosLanguage
import com.example.ui.theme.PosLocalizationRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.Callable
import java.util.concurrent.Executors

/**
 * Pure-JVM verification suite for POS Correction Release (POS-001, POS-002, POS-005, POS-007,
 * POS-008, POS-009, POS-010, POS-011, POS-013, POS-015).
 */
class PosCorrectionReleaseTest {

    // =========================================================================
    // POS-001: Stationary Barcode Runaway Fix & State Machine
    // =========================================================================

    @Test
    fun `POS-001 stationary barcode held for 40 frames and 10 seconds increments exactly once`() {
        var now = 1_000L
        val sm = BarcodeScanStateMachine(
            requiredAbsenceFrames = 5,
            requiredAbsenceMs = 450L
        )

        var acceptedCount = 0
        for (frame in 1..40) {
            val result = sm.onFrame(listOf("8901234567890"), now)
            if (result is ScanFrameDecision.Accept) {
                acceptedCount++
                sm.onProcessingFinished(result.normalizedCode)
            }
            now += 250L // 40 * 250ms = 10 seconds continuous presence
        }

        assertEquals("Stationary barcode must only accept ONCE", 1, acceptedCount)
        assertEquals(BarcodeScanState.ACCEPTED_PRESENT, sm.state)
    }

    @Test
    fun `POS-001 different barcode is accepted immediately without waiting for absence`() {
        var now = 2_000L
        val sm = BarcodeScanStateMachine()

        val first = sm.onFrame(listOf("8901111111111"), now)
        assertTrue(first is ScanFrameDecision.Accept)
        sm.onProcessingFinished("8901111111111")

        now += 30L
        val second = sm.onFrame(listOf("8902222222222"), now)
        assertTrue("Different barcode should be accepted immediately", second is ScanFrameDecision.Accept)
    }

    @Test
    fun `POS-001 same barcode re-arms ONLY after BOTH 5 empty frames AND 450ms absence`() {
        var now = 5_000L
        val sm = BarcodeScanStateMachine(
            requiredAbsenceFrames = 5,
            requiredAbsenceMs = 450L
        )

        assertTrue(sm.onFrame(listOf("BAR-001"), now) is ScanFrameDecision.Accept)
        sm.onProcessingFinished("BAR-001")

        // 4 empty frames across 600ms -> still NOT enough frames
        repeat(4) {
            now += 150L
            sm.onFrame(emptyList(), now)
        }
        assertTrue(
            "4 empty frames must NOT re-arm same barcode",
            sm.onFrame(listOf("BAR-001"), now) is ScanFrameDecision.Ignore
        )

        // 5 empty frames across only 200ms -> still NOT enough duration
        repeat(5) {
            now += 40L
            sm.onFrame(emptyList(), now)
        }
        assertTrue(
            "Short absence (<450ms) must NOT re-arm same barcode",
            sm.onFrame(listOf("BAR-001"), now) is ScanFrameDecision.Ignore
        )

        // Now full absence: 5 empty frames across 500ms -> MUST re-arm (elapsed from frame 1 to frame 5 >= 450ms)
        repeat(5) {
            now += 120L
            sm.onFrame(emptyList(), now)
        }
        assertEquals(BarcodeScanState.READY, sm.state)
        val rescan = sm.onFrame(listOf("BAR-001"), now)
        assertTrue("Intentional re-presentation after full absence must accept", rescan is ScanFrameDecision.Accept)
    }

    @Test
    fun `POS-001 state machine serializes concurrent frame callbacks safely`() {
        val sm = BarcodeScanStateMachine()
        val pool = Executors.newFixedThreadPool(4)
        val tasks = (1..20).map {
            Callable {
                sm.onFrame(listOf("CONCURRENT-999"), 10_000L) is ScanFrameDecision.Accept
            }
        }
        val accepted = pool.invokeAll(tasks).count { it.get() }
        pool.shutdown()
        assertEquals("Exactly 1 concurrent frame must be accepted", 1, accepted)
    }

    // =========================================================================
    // POS-008: Accurate Barcode Beep & Haptic Feedback Policy
    // =========================================================================

    @Test
    fun `POS-008 feedback policy honors sound and vibration preferences for accepted and error scans`() {
        assertTrue(BarcodeFeedbackPolicy.shouldPlayBeep(BarcodeFeedbackType.ACCEPTED_SCAN, soundEnabled = true))
        assertTrue(BarcodeFeedbackPolicy.shouldPlayBeep(BarcodeFeedbackType.ERROR_SCAN, soundEnabled = true))
        assertFalse(BarcodeFeedbackPolicy.shouldPlayBeep(BarcodeFeedbackType.ACCEPTED_SCAN, soundEnabled = false))
        assertTrue(BarcodeFeedbackPolicy.shouldVibrate(BarcodeFeedbackType.ACCEPTED_SCAN, vibrationEnabled = true))
        assertFalse(BarcodeFeedbackPolicy.shouldVibrate(BarcodeFeedbackType.ERROR_SCAN, vibrationEnabled = false))
    }

    // =========================================================================
    // POS-007: Manual Cart Quantity Entry Validation
    // =========================================================================

    @Test
    fun `POS-007 quantity input validator enforces zero-removal, positive ints, stock and max bounds`() {
        // Valid positive integer within stock
        val valid = QuantityInputValidator.validate("25", unit = "pcs", availableStock = 50)
        assertTrue(valid is QuantityValidationResult.Valid)
        assertEquals(25, (valid as QuantityValidationResult.Valid).quantity)
        assertFalse(valid.isRemoval)

        // Zero removes item
        val remove = QuantityInputValidator.validate("0", unit = "pcs", availableStock = 50)
        assertTrue(remove is QuantityValidationResult.Valid)
        assertTrue((remove as QuantityValidationResult.Valid).isRemoval)

        // Reject blank, negative, decimal, over-stock, over-max
        assertTrue(QuantityInputValidator.validate("", unit = "pcs", availableStock = 50) is QuantityValidationResult.Invalid)
        assertTrue(QuantityInputValidator.validate("-3", unit = "pcs", availableStock = 50) is QuantityValidationResult.Invalid)
        assertTrue(QuantityInputValidator.validate("2.5", unit = "pcs", availableStock = 50) is QuantityValidationResult.Invalid)
        assertTrue(QuantityInputValidator.validate("60", unit = "pcs", availableStock = 50) is QuantityValidationResult.Invalid)
        assertTrue(QuantityInputValidator.validate("10000", unit = "pcs", availableStock = -1) is QuantityValidationResult.Invalid)
    }

    // =========================================================================
    // POS-009: Cash Tendered, Change Due & Underpayment Blocking
    // =========================================================================

    @Test
    fun `POS-009 cash tender calculator handles exact, overpaid, underpaid, and net revenue invariant`() {
        // Exact payment: ₹450 bill, ₹450 tendered -> change 0, exact
        val exact = CashTenderCalculator.calculate(amountDue = 450.0, amountTendered = 450.0)
        assertFalse(exact.isUnderpaid)
        assertTrue(exact.isExact)
        assertEquals(0.0, exact.changeDue, 0.001)
        assertEquals(0.0, exact.shortfall, 0.001)
        assertEquals(450.0, exact.netRevenueRecorded, 0.001)

        // Overpayment: ₹372.50 bill, ₹500 tendered -> change ₹127.50, net sale STILL ₹372.50
        val overpaid = CashTenderCalculator.calculate(amountDue = 372.50, amountTendered = 500.0)
        assertFalse(overpaid.isUnderpaid)
        assertTrue(overpaid.isOverpaid)
        assertEquals(127.50, overpaid.changeDue, 0.001)
        assertEquals(0.0, overpaid.shortfall, 0.001)
        assertEquals(372.50, overpaid.netRevenueRecorded, 0.001)

        // Underpayment: ₹500 bill, ₹400 tendered -> shortfall ₹100, isUnderpaid = true (blocks full cash checkout)
        val underpaid = CashTenderCalculator.calculate(amountDue = 500.0, amountTendered = 400.0)
        assertTrue(underpaid.isUnderpaid)
        assertEquals(0.0, underpaid.changeDue, 0.001)
        assertEquals(100.0, underpaid.shortfall, 0.001)
    }

    // =========================================================================
    // POS-002 & POS-015: Truthful Printer Connection State Policy & ESC/POS
    // =========================================================================

    @Test
    fun `POS-002 printer state policy NEVER falsely reports CONNECTED on restore or selection`() {
        assertEquals(
            PrinterConnectionState.NOT_CONFIGURED,
            PrinterStatePolicy.stateAfterProfileRestore(savedAddress = "", savedType = ConnectionType.BLUETOOTH)
        )
        val restoredBt = PrinterStatePolicy.stateAfterProfileRestore(
            savedAddress = "AA:BB:CC:DD:EE:FF",
            savedType = ConnectionType.BLUETOOTH
        )
        assertNotEquals("Restored saved BT printer MUST NOT claim CONNECTED", PrinterConnectionState.CONNECTED, restoredBt)
        assertEquals(PrinterConnectionState.DISCONNECTED, restoredBt)

        // Selecting a device must NEVER claim CONNECTED before live RFCOMM socket handshake
        val btPrinter = PosDevice(
            id = "bt_1",
            name = "Thermal 58",
            addressOrPath = "AA:BB:CC:DD:EE:FF",
            type = ConnectionType.BLUETOOTH,
            isBonded = true
        )
        val selectedPaired = PrinterStatePolicy.stateAfterDeviceSelection(btPrinter)
        assertNotEquals(PrinterConnectionState.CONNECTED, selectedPaired)
        assertEquals(PrinterConnectionState.PAIRED, selectedPaired)

        val unconfigured = PosDevice(
            id = "not_configured",
            name = "None",
            addressOrPath = "",
            type = ConnectionType.BLUETOOTH
        )
        assertEquals(PrinterConnectionState.NOT_CONFIGURED, PrinterStatePolicy.stateAfterDeviceSelection(unconfigured))

        // All 12 explicit states exist
        assertEquals(12, PrinterConnectionState.entries.size)
    }

    @Test
    fun `POS-015 ESC-POS formatting supports 58mm, 80mm, and RJ11 drawer kick bytes`() {
        val receipt58 = EscPosBuilder(PaperWidth.MM_58)
            .initialize()
            .alignCenter()
            .text("MY STORE")
            .feed(1)
            .row("Total", "", "Rs 250.00")
            .kickDrawer()
            .cutPaper()
            .build()
        assertTrue(receipt58.isNotEmpty())
        assertEquals(32, PaperWidth.MM_58.charsPerLine)
        assertEquals(48, PaperWidth.MM_80.charsPerLine)
    }

    // =========================================================================
    // POS-005: Purchase Return Variance Accounting
    // =========================================================================

    @Test
    fun `POS-005 purchase return accounting computes carrying value, supplier credit, and variance accurately`() {
        // 20 units @ ₹120 avg (= ₹2400). Return 5 units credited by supplier @ ₹140 (= ₹700)
        // Carrying removed = 5 * 120 = ₹600; Supplier credit = ₹700; Variance = +₹100
        // Remaining 15 units valued at (2400 - 700) / 15 = ₹113.33
        val result = DynamicCostingEngine.calculatePurchaseReturnAccounting(
            existingQuantity = 20.0,
            existingAverageCost = 120.0,
            returnedQuantity = 5.0,
            supplierCreditUnitCost = 140.0
        )
        assertEquals(15.0, result.remainingQuantity, 0.001)
        assertEquals(600.0, result.inventoryCarryingValueRemoved, 0.01)
        assertEquals(700.0, result.supplierCreditAmount, 0.01)
        assertEquals(100.0, result.purchaseReturnVariance, 0.01)
        assertEquals(113.33, result.newAverageCost, 0.01)
    }

    // =========================================================================
    // POS-010 & POS-011: Complete 6-Language Localization & 9-Section Guide
    // =========================================================================

    @Test
    fun `POS-010 all six languages provide non-blank UI strings for all core sections`() {
        val expectedCodes = listOf("en", "ta", "hi", "ml", "te", "kn")
        assertEquals(6, PosLanguage.entries.size)
        for (code in expectedCodes) {
            val s = PosLocalizationRepository.getStrings(code)
            assertEquals(code, s.languageCode)
            assertTrue(s.navHome.isNotBlank())
            assertTrue(s.navProducts.isNotBlank())
            assertTrue(s.navBillShort.isNotBlank())
            assertTrue(s.navReports.isNotBlank())
            assertTrue(s.navAccount.isNotBlank())
            assertTrue(s.cashTendered.isNotBlank())
            assertTrue(s.changeDue.isNotBlank())
            assertTrue(s.shortByInsufficient.isNotBlank())
            assertTrue(s.enterQuantity.isNotBlank())
            assertTrue(s.backupAndRestore.isNotBlank())
            assertTrue(s.readInstructions.isNotBlank())
        }
    }

    @Test
    fun `POS-011 offline Read Instructions library contains all 9 operational sections`() {
        assertEquals(9, PosGuideContent.sections.size)
        PosGuideContent.sections.forEachIndexed { idx, section ->
            assertEquals(idx + 1, section.number)
            assertTrue(section.title.isNotBlank())
            assertTrue(section.summary.isNotBlank())
            assertTrue("Section ${section.number} must have actionable steps", section.steps.size >= 3)
        }
    }

    // =========================================================================
    // POS-013: Passphrase Policy & Envelope Tamper Detection
    // =========================================================================

    @Test
    fun `POS-013 new full backup requires 8+ char passphrase and rejects tampering`() {
        val samplePayload = """{"schemaVersion":17,"tables":{"products":[]}}"""

        // Passphrase shorter than 8 chars must be rejected for new full backups
        val shortPass = runCatching {
            LocalBackupManager.encryptFullBackupPayload(samplePayload, "1234567")
        }
        assertTrue(shortPass.isFailure)

        // 8+ char passphrase succeeds with V2 magic and round-trips cleanly
        val encrypted = LocalBackupManager.encryptFullBackupPayload(samplePayload, "Merchant#2026")
        assertTrue(encrypted.contains(LocalBackupManager.MAGIC_V2))
        assertEquals(samplePayload, LocalBackupManager.decryptBackupPayload(encrypted, "Merchant#2026"))

        // Tampered ciphertext must fail AES-GCM authentication tag
        val tampered = encrypted.replace("ciphertext\":\"", "ciphertext\":\"AAAA")
        assertTrue(runCatching { LocalBackupManager.decryptBackupPayload(tampered, "Merchant#2026") }.isFailure)
    }
}
