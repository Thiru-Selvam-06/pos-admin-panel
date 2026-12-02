package com.example

import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleWithItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CustomerCreditLedgerUnitTest {

    private fun createCreditSale(
        id: Long,
        receiptNumber: String,
        customerName: String,
        amount: Double,
        timestamp: Long,
        cashier: String = "Alex Rivera"
    ): SaleWithItems {
        val sale = SaleEntity(
            id = id,
            receiptNumber = receiptNumber,
            timestamp = timestamp,
            subtotal = amount,
            taxRate = 0.0,
            taxAmount = 0.0,
            discountAmount = 0.0,
            totalAmount = amount,
            totalCost = amount * 0.7,
            paymentMethod = "CREDIT",
            amountTendered = 0.0,
            changeGiven = 0.0,
            status = "COMPLETED",
            customerName = customerName,
            cashierName = cashier
        )
        return SaleWithItems(sale = sale, items = emptyList())
    }

    private fun createPayment(
        id: Long,
        paymentNumber: String,
        customerName: String,
        amount: Double,
        method: String,
        timestamp: Long,
        receivedBy: String = "Alex Rivera",
        isReversed: Boolean = false,
        reversalReason: String = ""
    ): CustomerPaymentEntity {
        return CustomerPaymentEntity(
            id = id,
            paymentNumber = paymentNumber,
            customerName = customerName,
            amount = amount,
            paymentMethod = method,
            timestamp = timestamp,
            receivedBy = receivedBy,
            referenceBillNumber = "-",
            isReversed = isReversed,
            reversalReason = reversalReason
        )
    }

    @Test
    fun `single source of truth - chronological ledger and running balance`() {
        val customer = "Priya Patel"
        val sales = listOf(
            createCreditSale(1, "194", customer, 348.0, 1000L),
            createCreditSale(2, "198", customer, 152.0, 2000L)
        )
        val payments = listOf(
            createPayment(1, "PAY-1", customer, 100.0, "CASH", 3000L, receivedBy = "Alex Rivera"),
            createPayment(2, "PAY-2", customer, 1.0, "CASH", 4000L, receivedBy = "Priya Sharma"),
            createPayment(3, "PAY-3", customer, 5.0, "UPI", 5000L, receivedBy = "Alex Rivera")
        )

        val summary = CustomerLedgerEngine.calculateCustomerLedger(customer, sales, payments)

        assertEquals("Priya Patel", summary.customerName)
        assertEquals(2, summary.totalBillsCount)
        assertEquals(3, summary.totalPaidCount)
        assertEquals(500.0, summary.totalBilledAmount, 0.001)
        assertEquals(106.0, summary.totalPaidAmount, 0.001)
        assertEquals(394.0, summary.outstandingBalance, 0.001)

        // Chronological items in summary.ledgerItems are reversed for newest-first UI display
        val newestFirst = summary.ledgerItems
        assertEquals(5, newestFirst.size)

        // Most recent is UPI settlement:
        val item1 = newestFirst[0]
        assertEquals("UPI Settlement", item1.title)
        assertEquals(5.0, item1.amountChange, 0.001)
        assertEquals(394.0, item1.runningBalance, 0.001)
        assertEquals("Alex Rivera", item1.cashierOrReceivedBy)

        // Second is Cash settlement (+1.0, balance was 399.0):
        val item2 = newestFirst[1]
        assertEquals("Cash Settlement", item2.title)
        assertEquals(1.0, item2.amountChange, 0.001)
        assertEquals(399.0, item2.runningBalance, 0.001)
        assertEquals("Priya Sharma", item2.cashierOrReceivedBy)

        // Third is Cash settlement (+100.0, balance was 400.0):
        val item3 = newestFirst[2]
        assertEquals(100.0, item3.amountChange, 0.001)
        assertEquals(400.0, item3.runningBalance, 0.001)

        // Fourth is Bill #198 (-152.0, balance was 500.0):
        val item4 = newestFirst[3]
        assertEquals("Bill", item4.title)
        assertEquals("Bill #198", item4.billNumberText)
        assertEquals(-152.0, item4.amountChange, 0.001)
        assertEquals(500.0, item4.runningBalance, 0.001)

        // Fifth is Bill #194 (-348.0, balance was 348.0):
        val item5 = newestFirst[4]
        assertEquals("Bill", item5.title)
        assertEquals("Bill #194", item5.billNumberText)
        assertEquals(-348.0, item5.amountChange, 0.001)
        assertEquals(348.0, item5.runningBalance, 0.001)
    }

    @Test
    fun `exact prompt sequence - Bill 198, Cash 1, UPI 5 settlements match running balances`() {
        val customer = "Test Client"
        val sales = listOf(
            createCreditSale(10, "197", customer, 44.0, 100L),
            createCreditSale(11, "198", customer, 152.0, 200L) // running = 196.000
        )
        val payments = listOf(
            createPayment(20, "PAY-A", customer, 1.0, "CASH", 300L), // 196.0 - 1.0 = 195.000
            createPayment(21, "PAY-B", customer, 6.0, "UPI", 400L)   // 195.0 - 6.0 = 189.000
        )

        val summary = CustomerLedgerEngine.calculateCustomerLedger(customer, sales, payments)

        assertEquals(189.0, summary.outstandingBalance, 0.001)

        val items = summary.ledgerItems.reversed() // oldest to newest
        assertEquals(196.0, items[1].runningBalance, 0.001) // After Bill #198
        assertEquals(195.0, items[2].runningBalance, 0.001) // After Cash settlement
        assertEquals(189.0, items[3].runningBalance, 0.001) // After UPI settlement
    }

    @Test
    fun `reversing payment recalculates outstanding balance without removing audit trail`() {
        val customer = "Amit Verma"
        val sales = listOf(
            createCreditSale(1, "182", customer, 3850.0, 1000L)
        )
        // Original payment of 1000 received
        val activePayment = createPayment(1, "PAY-1", customer, 1000.0, "CASH", 2000L, isReversed = false)
        val initialSummary = CustomerLedgerEngine.calculateCustomerLedger(customer, sales, listOf(activePayment))

        assertEquals(2850.0, initialSummary.outstandingBalance, 0.001)
        assertEquals(1, initialSummary.totalPaidCount)

        // Now reverse the payment
        val reversedPayment = activePayment.copy(
            isReversed = true,
            reversalTimestamp = 3000L,
            reversedBy = "Admin / Owner",
            reversalReason = "Cheque bounced"
        )
        val updatedSummary = CustomerLedgerEngine.calculateCustomerLedger(customer, sales, listOf(reversedPayment))

        // Balance restored back to 3850.0!
        assertEquals(3850.0, updatedSummary.outstandingBalance, 0.001)
        assertEquals(0, updatedSummary.totalPaidCount) // Valid paid count is 0
        assertEquals(2, updatedSummary.ledgerItems.size) // Item still appears for audit!

        val auditItem = updatedSummary.ledgerItems.first { it.id == "pay_1" }
        assertTrue(auditItem.isReversed)
        assertEquals("Cheque bounced", auditItem.reversalReason)
    }

    @Test
    fun `payment validation - cannot exceed current outstanding balance`() {
        val outstanding = 3850.0

        // Valid amounts (<= 3850.0)
        assertTrue(CustomerLedgerEngine.validatePaymentAmount(500.0, outstanding).first)
        assertTrue(CustomerLedgerEngine.validatePaymentAmount(1000.0, outstanding).first)
        assertTrue(CustomerLedgerEngine.validatePaymentAmount(2500.0, outstanding).first)
        assertTrue(CustomerLedgerEngine.validatePaymentAmount(3850.0, outstanding).first)

        // Invalid amounts (> 3850.0)
        val invalid1 = CustomerLedgerEngine.validatePaymentAmount(3851.0, outstanding)
        assertFalse(invalid1.first)
        assertTrue(invalid1.second!!.contains("Amount cannot exceed outstanding balance of"))

        val invalid2 = CustomerLedgerEngine.validatePaymentAmount(4000.0, outstanding)
        assertFalse(invalid2.first)
        assertTrue(invalid2.second!!.contains("Amount cannot exceed outstanding balance of"))

        val invalid3 = CustomerLedgerEngine.validatePaymentAmount(10000.0, outstanding)
        assertFalse(invalid3.first)
        assertTrue(invalid3.second!!.contains("Amount cannot exceed outstanding balance of"))

        // Zero or negative
        assertFalse(CustomerLedgerEngine.validatePaymentAmount(0.0, outstanding).first)
        assertFalse(CustomerLedgerEngine.validatePaymentAmount(-50.0, outstanding).first)

        // Zero outstanding
        assertFalse(CustomerLedgerEngine.validatePaymentAmount(100.0, 0.0).first)
    }

    @Test
    fun `multi-customer overview aggregation`() {
        val sales = listOf(
            createCreditSale(1, "101", "Priya Patel", 500.0, 1000L),
            createCreditSale(2, "102", "Amit Verma", 3850.0, 2000L),
            createCreditSale(3, "103", "Rahul Sharma", 1200.0, 3000L)
        )
        val payments = listOf(
            createPayment(1, "P1", "Priya Patel", 200.0, "CASH", 4000L),
            createPayment(2, "P2", "Rahul Sharma", 1200.0, "UPI", 5000L) // Fully paid
        )

        val overviews = CustomerLedgerEngine.calculateAllCustomerOverviews(sales, payments)

        assertEquals(3, overviews.size)

        val amit = overviews.first { it.customerName == "Amit Verma" }
        assertEquals(3850.0, amit.outstandingBalance, 0.001)

        val priya = overviews.first { it.customerName == "Priya Patel" }
        assertEquals(300.0, priya.outstandingBalance, 0.001)

        val rahul = overviews.first { it.customerName == "Rahul Sharma" }
        assertEquals(0.0, rahul.outstandingBalance, 0.001)
    }

    @Test
    fun `generate share statement text contains statutory details and balances`() {
        val summary = com.example.data.model.CustomerLedgerSummary(
            customerName = "Amit Verma",
            totalBillsCount = 1,
            totalPaidCount = 0,
            outstandingBalance = 3850.0,
            totalBilledAmount = 3850.0,
            totalPaidAmount = 0.0,
            ledgerItems = emptyList()
        )

        val text = CustomerLedgerEngine.generateShareStatementText(
            summary = summary,
            storeName = "Apex Retail POS",
            storePhone = "+1 555-0199",
            currencySymbol = "₹"
        )

        assertTrue(text.contains("Apex Retail POS"))
        assertTrue(text.contains("Amit Verma"))
        assertTrue(text.contains("CURRENT OUTSTANDING BALANCE: ₹3,850.000"))
    }
}
