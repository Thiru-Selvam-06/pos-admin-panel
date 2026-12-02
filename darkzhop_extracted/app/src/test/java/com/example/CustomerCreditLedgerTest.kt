package com.example

import com.example.data.model.CustomerCreditBill
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleWithItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CustomerCreditLedgerTest {

    @Test
    fun testPaymentAmountValidation() {
        val outstanding = 3850.0

        // Valid payments <= outstanding
        val valid500 = CustomerLedgerEngine.validatePaymentAmount(500.0, outstanding)
        assertTrue(valid500.first)

        val validFull = CustomerLedgerEngine.validatePaymentAmount(3850.0, outstanding)
        assertTrue(validFull.first)

        // Invalid: zero or negative
        val invalidZero = CustomerLedgerEngine.validatePaymentAmount(0.0, outstanding)
        assertFalse(invalidZero.first)

        val invalidNegative = CustomerLedgerEngine.validatePaymentAmount(-100.0, outstanding)
        assertFalse(invalidNegative.first)

        // Invalid: exceeds outstanding balance (Requirements 4 & 5)
        val invalidExceed = CustomerLedgerEngine.validatePaymentAmount(4000.0, outstanding)
        assertFalse(invalidExceed.first)
        assertTrue(invalidExceed.second?.contains("cannot exceed outstanding balance") == true)

        val invalidJustAbove = CustomerLedgerEngine.validatePaymentAmount(3851.0, outstanding)
        assertFalse(invalidJustAbove.first)
    }

    @Test
    fun testCustomerLedgerCalculationAndReversals() {
        val customerId = "CUST-1001"
        val customerName = "Adam"
        val mobile = "9876 54 3210"

        // Bill 1: 1000.0
        val sale1 = SaleWithItems(
            sale = SaleEntity(
                id = 101,
                receiptNumber = "198",
                timestamp = 1000L,
                subtotal = 1000.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 1000.0,
                totalCost = 700.0,
                paymentMethod = "CREDIT",
                amountTendered = 0.0,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerId = customerId,
                customerName = customerName,
                cashierName = "Alex Rivera"
            ),
            items = emptyList()
        )

        // Bill 2: 500.0
        val sale2 = SaleWithItems(
            sale = SaleEntity(
                id = 102,
                receiptNumber = "199",
                timestamp = 2000L,
                subtotal = 500.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 500.0,
                totalCost = 350.0,
                paymentMethod = "CREDIT",
                amountTendered = 0.0,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerId = customerId,
                customerName = customerName,
                cashierName = "Alex Rivera"
            ),
            items = emptyList()
        )

        // Payment 1: 300.0
        val payment1 = CustomerPaymentEntity(
            id = 1,
            paymentNumber = "PAY-000001",
            customerId = customerId,
            customerName = customerName,
            amount = 300.0,
            paymentMethod = "CASH",
            timestamp = 3000L,
            receivedBy = "Ravi"
        )

        // Payment 2: 200.0 (Reversed!)
        val payment2Reversed = CustomerPaymentEntity(
            id = 2,
            paymentNumber = "PAY-000002",
            customerId = customerId,
            customerName = customerName,
            amount = 200.0,
            paymentMethod = "UPI",
            timestamp = 4000L,
            receivedBy = "Priya",
            isReversed = true,
            reversalTimestamp = 4500L,
            reversedBy = "Admin",
            reversalReason = "Duplicate entry"
        )

        val summary = CustomerLedgerEngine.calculateCustomerLedger(
            customerId = customerId,
            customerName = customerName,
            customerMobile = mobile,
            sales = listOf(sale1, sale2),
            payments = listOf(payment1, payment2Reversed)
        )

        // Total Billed = 1500.0
        assertEquals(1500.0, summary.totalBilledAmount, 0.001)

        // Total Paid (excluding reversed) = 300.0
        assertEquals(300.0, summary.totalPaidAmount, 0.001)

        // Current Outstanding = 1500.0 - 300.0 = 1200.0
        assertEquals(1200.0, summary.outstandingBalance, 0.001)

        // Valid payments count = 1 (payment2 is reversed)
        assertEquals(1, summary.transactionsCount)
        assertEquals(1, summary.totalPaidCount)

        // Total bills = 2
        assertEquals(2, summary.totalBillsCount)
    }

    @Test
    fun testCustomerIdentityIsolationWithSameName() {
        // Customer A: Adam (CUST-1001)
        val customerA = CustomerEntity(id = "CUST-1001", name = "Adam", phone = "9876 54 3210")
        // Customer B: Adam (CUST-1005) - Same name, different person!
        val customerB = CustomerEntity(id = "CUST-1005", name = "Adam", phone = "9840 01 1122")

        val saleA = SaleWithItems(
            sale = SaleEntity(
                id = 101,
                receiptNumber = "198",
                timestamp = 1000L,
                subtotal = 800.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 800.0,
                totalCost = 500.0,
                paymentMethod = "CREDIT",
                amountTendered = 0.0,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerId = "CUST-1001",
                customerName = "Adam",
                cashierName = "Alex Rivera"
            ),
            items = emptyList()
        )

        val saleB = SaleWithItems(
            sale = SaleEntity(
                id = 102,
                receiptNumber = "205",
                timestamp = 2000L,
                subtotal = 350.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 350.0,
                totalCost = 200.0,
                paymentMethod = "CREDIT",
                amountTendered = 0.0,
                changeGiven = 0.0,
                status = "COMPLETED",
                customerId = "CUST-1005",
                customerName = "Adam",
                cashierName = "Alex Rivera"
            ),
            items = emptyList()
        )

        val overviews = CustomerLedgerEngine.calculateAllCustomerOverviews(
            customers = listOf(customerA, customerB),
            sales = listOf(saleA, saleB),
            payments = emptyList()
        )

        assertEquals(2, overviews.size)

        val overviewA = overviews.first { it.customerId == "CUST-1001" }
        val overviewB = overviews.first { it.customerId == "CUST-1005" }

        // Must be separate balances, NOT merged together!
        assertEquals(800.0, overviewA.outstandingBalance, 0.001)
        assertEquals(350.0, overviewB.outstandingBalance, 0.001)
        assertEquals("9876 54 3210", overviewA.mobileNumber)
        assertEquals("9840 01 1122", overviewB.mobileNumber)
    }

    @Test
    fun testAutoAllocationsOldestFirst() {
        val bill1 = CustomerCreditBill(
            billId = 1L,
            billNumber = "101",
            fullReceiptNumber = "REC-101",
            dateText = "01/09/2026",
            timestamp = 1000L,
            totalAmount = 500.0,
            paidAmount = 0.0,
            remainingAmount = 500.0,
            isFullyPaid = false,
            staffName = "Alex Rivera"
        )

        val bill2 = CustomerCreditBill(
            billId = 2L,
            billNumber = "102",
            fullReceiptNumber = "REC-102",
            dateText = "05/09/2026",
            timestamp = 2000L,
            totalAmount = 800.0,
            paidAmount = 0.0,
            remainingAmount = 800.0,
            isFullyPaid = false,
            staffName = "Alex Rivera"
        )

        // Allocate 700.0
        val allocations = CustomerLedgerEngine.computeAutoAllocations(700.0, listOf(bill1, bill2))

        assertEquals(2, allocations.size)
        // bill1 gets 500.0
        assertEquals(500.0, allocations[0].allocatedAmount, 0.001)
        // bill2 gets remaining 200.0
        assertEquals(200.0, allocations[1].allocatedAmount, 0.001)
    }
}
