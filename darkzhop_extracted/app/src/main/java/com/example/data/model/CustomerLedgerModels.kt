package com.example.data.model

import com.example.data.util.CurrencyFormatter
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Single row in the customer's chronological ledger.
 */
data class CustomerLedgerItem(
    val id: String, // "bill_182" or "pay_1"
    val timestamp: Long,
    val formattedDate: String, // "26/09/2026"
    val formattedTime: String, // "2:15 PM"
    val title: String, // "Bill" or "Cash Settlement", "UPI Settlement"
    val billNumberText: String, // "Bill #182" or "Bill #-"
    val amountChange: Double, // negative for bills (-3850.0), positive for payments (+1000.0)
    val runningBalance: Double, // customer's outstanding balance after this transaction
    val cashierOrReceivedBy: String, // "Alex Rivera" or "Ravi"
    val isPayment: Boolean,
    val paymentMethod: String? = null,
    val isReversed: Boolean = false,
    val reversalTimestamp: Long? = null,
    val reversedBy: String? = null,
    val reversalReason: String? = null,
    val rawBillId: Long? = null,
    val rawPaymentId: Long? = null,
    val notes: String = "",
    val allocationsSummary: String = ""
)

/**
 * An individual credit bill and its payment status for a customer.
 */
data class CustomerCreditBill(
    val billId: Long,
    val billNumber: String, // e.g. "182"
    val fullReceiptNumber: String,
    val dateText: String, // "15/09/2026"
    val timestamp: Long,
    val totalAmount: Double,
    val paidAmount: Double,
    val remainingAmount: Double,
    val isFullyPaid: Boolean,
    val staffName: String
)

/**
 * Item used during Auto / Manual payment allocation across bills.
 */
data class BillAllocationItem(
    val billId: Long,
    val billNumber: String,
    val billDate: String,
    val totalAmount: Double,
    val remainingAmount: Double,
    val allocatedAmount: Double,
    val isSelected: Boolean = false
)

/**
 * High-level summary of a customer's credit account.
 */
data class CustomerLedgerSummary(
    val customerId: String = "",
    val customerName: String = "",
    val customerMobile: String = "",
    val fullyPaidBillsCount: Int = 0, // green part of "2 / 10"
    val totalBillsCount: Int = 0, // red part of "2 / 10"
    val transactionsCount: Int = 0, // number of valid settlement transactions (e.g. 5)
    val outstandingBalance: Double = 0.0,
    val totalBilledAmount: Double = 0.0,
    val totalPaidAmount: Double = 0.0,
    val creditBills: List<CustomerCreditBill> = emptyList(),
    val ledgerItems: List<CustomerLedgerItem> = emptyList(),
    val totalPaidCount: Int = transactionsCount
)

/**
 * Summary for customer list row on Screen 1.
 */
data class CustomerCreditOverview(
    val customerId: String,
    val customerName: String,
    val mobileNumber: String,
    val outstandingBalance: Double,
    val fullyPaidBillsCount: Int,
    val totalBillsCount: Int,
    val transactionsCount: Int,
    val lastActivityTimestamp: Long
)

object CustomerLedgerEngine {

    private val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    private val timeFormatter = SimpleDateFormat("h:mm a", Locale.getDefault())
    private val dateTimeFormatter = SimpleDateFormat("dd/MM/yyyy · h:mm a", Locale.getDefault())

    fun isCreditSale(sale: SaleEntity): Boolean {
        return sale.paymentMethod.contains("CREDIT", ignoreCase = true) ||
                sale.paymentMethod.contains("DUE", ignoreCase = true)
    }

    /**
     * Validates payment amount against customer's current outstanding balance.
     */
    fun validatePaymentAmount(amount: Double, outstandingBalance: Double): Pair<Boolean, String?> {
        if (amount <= 0.0) {
            return Pair(false, "Please enter an amount greater than zero.")
        }
        if (outstandingBalance <= 0.001) {
            return Pair(false, "Customer has zero outstanding balance.")
        }
        if (amount > outstandingBalance + 0.50) {
            val formattedOutstanding = CurrencyFormatter.formatInr(outstandingBalance)
            return Pair(false, "Amount cannot exceed outstanding balance of $formattedOutstanding.")
        }
        return Pair(true, null)
    }

    /**
     * Computes automatic allocation of a payment amount to oldest outstanding bills first.
     */
    fun computeAutoAllocations(
        paymentAmount: Double,
        unpaidBills: List<CustomerCreditBill>
    ): List<BillAllocationItem> {
        val sortedBills = unpaidBills
            .filter { it.remainingAmount > 0.001 }
            .sortedBy { it.timestamp }

        var remainingToAllocate = paymentAmount
        val result = mutableListOf<BillAllocationItem>()

        for (bill in sortedBills) {
            val toApply = minOf(bill.remainingAmount, remainingToAllocate)
            val isChecked = toApply > 0.001
            result.add(
                BillAllocationItem(
                    billId = bill.billId,
                    billNumber = "Bill #${bill.billNumber}",
                    billDate = bill.dateText,
                    totalAmount = bill.totalAmount,
                    remainingAmount = bill.remainingAmount,
                    allocatedAmount = if (isChecked) toApply else 0.0,
                    isSelected = isChecked
                )
            )
            remainingToAllocate = maxOf(0.0, remainingToAllocate - toApply)
        }

        return result
    }

    /**
     * Parses allocated bills from JSON string.
     */
    fun parseAllocatedBillsJson(json: String): Map<Long, Double> {
        if (json.isBlank()) return emptyMap()
        val map = mutableMapOf<Long, Double>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val billId = obj.optLong("billId", -1L)
                val amount = obj.optDouble("amount", 0.0)
                if (billId > 0 && amount > 0.0) {
                    map[billId] = (map[billId] ?: 0.0) + amount
                }
            }
        } catch (_: Exception) {}
        return map
    }

    /**
     * Serializes bill allocations into JSON string.
     */
    fun serializeAllocatedBillsJson(allocations: List<BillAllocationItem>): String {
        val array = JSONArray()
        for (item in allocations) {
            if (item.allocatedAmount > 0.001) {
                val obj = JSONObject()
                obj.put("billId", item.billId)
                obj.put("billNumber", item.billNumber)
                obj.put("amount", item.allocatedAmount)
                array.put(obj)
            }
        }
        return array.toString()
    }

    /**
     * Authoritative ledger calculation using customerId as the primary key.
     * Prevents same-name customer collisions.
     */
    fun calculateCustomerLedger(
        customerName: String,
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): CustomerLedgerSummary {
        return calculateCustomerLedger(
            customerId = "",
            customerName = customerName,
            customerMobile = "",
            sales = sales,
            payments = payments
        )
    }

    fun calculateCustomerLedger(
        customerId: String,
        customerName: String,
        customerMobile: String,
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): CustomerLedgerSummary {
        val targetId = customerId.trim()
        val targetName = customerName.trim()
        val targetMobile = customerMobile.trim()

        // Filter credit sales belonging strictly to this customerId or mobile identity
        val customerCreditSales = sales.filter { item ->
            val s = item.sale
            val matches = if (targetId.isNotBlank()) {
                if (s.customerId.isNotBlank()) {
                    s.customerId == targetId
                } else if (targetMobile.isNotBlank() && s.customerPhone.isNotBlank()) {
                    s.customerPhone.trim() == targetMobile
                } else {
                    targetName.isNotBlank() && s.customerName.equals(targetName, ignoreCase = true)
                }
            } else {
                (targetMobile.isNotBlank() && s.customerPhone.trim() == targetMobile) ||
                (targetName.isNotBlank() && s.customerName.equals(targetName, ignoreCase = true))
            }
            matches && isCreditSale(s)
        }

        // Filter payments belonging strictly to this customerId or mobile identity
        val customerPayments = payments.filter { p ->
            if (targetId.isNotBlank()) {
                if (p.customerId.isNotBlank()) {
                    p.customerId == targetId
                } else {
                    targetName.isNotBlank() && p.customerName.equals(targetName, ignoreCase = true)
                }
            } else {
                targetName.isNotBlank() && p.customerName.equals(targetName, ignoreCase = true)
            }
        }

        // Calculate bill allocations
        val billPaymentsMap = mutableMapOf<Long, Double>()
        var generalPaymentsTotal = 0.0

        for (p in customerPayments) {
            if (p.isReversed) continue

            val allocations = parseAllocatedBillsJson(p.allocatedBillsJson)
            if (allocations.isNotEmpty()) {
                for ((billId, amt) in allocations) {
                    billPaymentsMap[billId] = (billPaymentsMap[billId] ?: 0.0) + amt
                }
            } else if (p.referenceBillId != null && p.referenceBillId > 0) {
                billPaymentsMap[p.referenceBillId] = (billPaymentsMap[p.referenceBillId] ?: 0.0) + p.amount
            } else {
                generalPaymentsTotal += p.amount
            }
        }

        // Also distribute unallocated general payments oldest-first among bills
        val sortedSalesAsc = customerCreditSales.sortedBy { it.sale.timestamp }
        var unallocatedRemaining = generalPaymentsTotal
        val creditBills = mutableListOf<CustomerCreditBill>()

        for (saleItem in sortedSalesAsc) {
            val s = saleItem.sale
            val directPaid = billPaymentsMap[s.id] ?: 0.0
            val needed = maxOf(0.0, s.totalAmount - directPaid)
            val generalApplied = minOf(needed, unallocatedRemaining)
            unallocatedRemaining = maxOf(0.0, unallocatedRemaining - generalApplied)

            val totalPaidOnBill = directPaid + generalApplied
            val remainingOnBill = maxOf(0.0, s.totalAmount - totalPaidOnBill)
            val isFullyPaid = remainingOnBill <= 0.001

            val billRef = if (s.receiptNumber.startsWith("REC-") || s.receiptNumber.startsWith("INV-")) {
                s.receiptNumber.substringAfterLast("-")
            } else {
                s.receiptNumber
            }

            creditBills.add(
                CustomerCreditBill(
                    billId = s.id,
                    billNumber = billRef,
                    fullReceiptNumber = s.receiptNumber,
                    dateText = dateFormatter.format(Date(s.timestamp)),
                    timestamp = s.timestamp,
                    totalAmount = s.totalAmount,
                    paidAmount = totalPaidOnBill,
                    remainingAmount = remainingOnBill,
                    isFullyPaid = isFullyPaid,
                    staffName = s.cashierName.ifBlank { "Owner" }
                )
            )
        }

        // Combine chronological events
        data class RawEvent(
            val timestamp: Long,
            val isBill: Boolean,
            val saleWithItems: SaleWithItems? = null,
            val payment: CustomerPaymentEntity? = null
        )

        val events = mutableListOf<RawEvent>()
        customerCreditSales.forEach {
            events.add(RawEvent(timestamp = it.sale.timestamp, isBill = true, saleWithItems = it))
        }
        customerPayments.forEach {
            events.add(RawEvent(timestamp = it.timestamp, isBill = false, payment = it))
        }
        events.sortBy { it.timestamp }

        var runningBalance = 0.0
        var totalBilled = 0.0
        var totalPaid = 0.0
        var validPaymentsCount = 0
        val items = mutableListOf<CustomerLedgerItem>()

        for (event in events) {
            if (event.isBill && event.saleWithItems != null) {
                val s = event.saleWithItems.sale
                val billAmount = s.totalAmount
                totalBilled += billAmount
                runningBalance += billAmount

                val billRef = if (s.receiptNumber.startsWith("REC-") || s.receiptNumber.startsWith("INV-")) {
                    s.receiptNumber.substringAfterLast("-")
                } else {
                    s.receiptNumber
                }

                items.add(
                    CustomerLedgerItem(
                        id = "bill_${s.id}",
                        timestamp = s.timestamp,
                        formattedDate = dateFormatter.format(Date(s.timestamp)),
                        formattedTime = timeFormatter.format(Date(s.timestamp)),
                        title = "Bill",
                        billNumberText = "Bill #$billRef",
                        amountChange = -billAmount,
                        runningBalance = sanitizeZero(runningBalance),
                        cashierOrReceivedBy = s.cashierName.ifBlank { "Owner" },
                        isPayment = false,
                        paymentMethod = "CREDIT",
                        rawBillId = s.id,
                        notes = s.customerNote
                    )
                )
            } else if (!event.isBill && event.payment != null) {
                val p = event.payment
                val methodTitle = when (p.paymentMethod.uppercase()) {
                    "CASH" -> "Cash Settlement"
                    "UPI", "QR_UPI" -> "UPI Settlement"
                    "CARD" -> "Card Settlement"
                    "BANK_TRANSFER" -> "Bank Transfer Settlement"
                    else -> "${p.paymentMethod} Settlement"
                }

                val billRefText = if (p.referenceBillNumber.isNotBlank() && p.referenceBillNumber != "-") {
                    "Bill #${p.referenceBillNumber}"
                } else {
                    "Bill #-"
                }

                if (!p.isReversed) {
                    totalPaid += p.amount
                    runningBalance -= p.amount
                    validPaymentsCount++
                }

                items.add(
                    CustomerLedgerItem(
                        id = "pay_${p.id}",
                        timestamp = p.timestamp,
                        formattedDate = dateFormatter.format(Date(p.timestamp)),
                        formattedTime = timeFormatter.format(Date(p.timestamp)),
                        title = methodTitle,
                        billNumberText = billRefText,
                        amountChange = +p.amount,
                        runningBalance = sanitizeZero(runningBalance),
                        cashierOrReceivedBy = p.receivedBy.ifBlank { "Ravi" },
                        isPayment = true,
                        paymentMethod = p.paymentMethod,
                        isReversed = p.isReversed,
                        reversalTimestamp = p.reversalTimestamp,
                        reversedBy = p.reversedBy,
                        reversalReason = p.reversalReason,
                        rawPaymentId = p.id,
                        notes = p.notes
                    )
                )
            }
        }

        val fullyPaidCount = creditBills.count { it.isFullyPaid }
        val totalBillsCount = creditBills.size

        return CustomerLedgerSummary(
            customerId = targetId,
            customerName = targetName.ifBlank { "Customer" },
            customerMobile = customerMobile,
            fullyPaidBillsCount = fullyPaidCount,
            totalBillsCount = totalBillsCount,
            transactionsCount = validPaymentsCount,
            outstandingBalance = sanitizeZero(runningBalance),
            totalBilledAmount = sanitizeZero(totalBilled),
            totalPaidAmount = sanitizeZero(totalPaid),
            creditBills = creditBills.reversed(),
            ledgerItems = items.reversed()
        )
    }

    /**
     * Compiles overview rows for all distinct customers.
     */
    fun calculateAllCustomerOverviews(
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): List<CustomerCreditOverview> {
        return calculateAllCustomerOverviews(emptyList(), sales, payments)
    }

    fun calculateAllCustomerOverviews(
        customers: List<CustomerEntity>,
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>
    ): List<CustomerCreditOverview> {
        val knownCustomers = customers.associateBy { it.id }.toMutableMap()
        val phoneToId = mutableMapOf<String, String>()
        customers.forEach { c ->
            if (c.phone.isNotBlank()) {
                phoneToId[c.phone.trim()] = c.id
            }
        }

        // Also identify customers from sales and payments who might not be in customers table yet
        for (sale in sales) {
            val s = sale.sale
            if (!isCreditSale(s) && !knownCustomers.containsKey(s.customerId)) continue
            if (s.customerName.isBlank()) continue

            val matchId = if (s.customerId.isNotBlank() && knownCustomers.containsKey(s.customerId)) {
                s.customerId
            } else if (s.customerPhone.isNotBlank() && phoneToId.containsKey(s.customerPhone.trim())) {
                phoneToId[s.customerPhone.trim()]
            } else {
                knownCustomers.values.firstOrNull {
                    it.name.equals(s.customerName.trim(), ignoreCase = true) &&
                    (s.customerPhone.isBlank() || it.phone.isBlank() || it.phone.trim() == s.customerPhone.trim())
                }?.id
            }

            val cId = matchId ?: (if (s.customerId.isNotBlank()) s.customerId else {
                val phoneSuffix = if (s.customerPhone.isNotBlank()) "_${s.customerPhone.trim()}" else ""
                "CUST_LEGACY_${s.customerName.trim().replace(" ", "_")}$phoneSuffix"
            })
            if (!knownCustomers.containsKey(cId)) {
                val cust = CustomerEntity(
                    id = cId,
                    name = s.customerName.trim(),
                    phone = s.customerPhone
                )
                knownCustomers[cId] = cust
                if (cust.phone.isNotBlank()) {
                    phoneToId[cust.phone.trim()] = cId
                }
            }
        }

        for (pay in payments) {
            if (pay.customerName.isBlank()) continue
            val matchId = if (pay.customerId.isNotBlank() && knownCustomers.containsKey(pay.customerId)) {
                pay.customerId
            } else {
                knownCustomers.values.firstOrNull {
                    it.name.equals(pay.customerName.trim(), ignoreCase = true)
                }?.id
            }

            val cId = matchId ?: (if (pay.customerId.isNotBlank()) pay.customerId else "CUST_LEGACY_${pay.customerName.trim().replace(" ", "_")}")
            if (!knownCustomers.containsKey(cId)) {
                val cust = CustomerEntity(
                    id = cId,
                    name = pay.customerName.trim(),
                    phone = ""
                )
                knownCustomers[cId] = cust
            }
        }

        return knownCustomers.values.map { cust ->
            val summary = calculateCustomerLedger(
                customerId = cust.id,
                customerName = cust.name,
                customerMobile = cust.phone,
                sales = sales,
                payments = payments
            )
            val latestActivity = summary.ledgerItems.firstOrNull()?.timestamp ?: cust.createdAt

            CustomerCreditOverview(
                customerId = cust.id,
                customerName = cust.name,
                mobileNumber = cust.phone,
                outstandingBalance = summary.outstandingBalance,
                fullyPaidBillsCount = summary.fullyPaidBillsCount,
                totalBillsCount = summary.totalBillsCount,
                transactionsCount = summary.transactionsCount,
                lastActivityTimestamp = latestActivity
            )
        }.sortedWith(
            compareByDescending<CustomerCreditOverview> { it.outstandingBalance > 0.001 }
                .thenByDescending { it.outstandingBalance }
                .thenBy { it.customerName }
        )
    }

    fun generateShareStatementText(
        summary: CustomerLedgerSummary,
        storeName: String,
        storePhone: String,
        currencySymbol: String
    ): String {
        fun fmt(amt: Double): String = String.format(Locale.US, "%,.3f", amt)
        val sym = currencySymbol.ifBlank { "₹" }

        val sb = StringBuilder()
        sb.append("════════════════════════════════════\n")
        sb.append("   CUSTOMER CREDIT LEDGER STATEMENT   \n")
        sb.append("════════════════════════════════════\n")
        sb.append("Store: $storeName\n")
        if (storePhone.isNotBlank()) sb.append("Contact: $storePhone\n")
        sb.append("Date: ${dateTimeFormatter.format(Date())}\n")
        sb.append("────────────────────────────────────\n")
        sb.append("Customer: ${summary.customerName}\n")
        if (summary.customerMobile.isNotBlank()) sb.append("Mobile: ${summary.customerMobile}\n")
        sb.append("Paid Bills: ${summary.fullyPaidBillsCount} / ${summary.totalBillsCount}\n")
        sb.append("Transactions: ${summary.transactionsCount}\n")
        sb.append("Total Billed: $sym${fmt(summary.totalBilledAmount)}\n")
        sb.append("Total Paid: $sym${fmt(summary.totalPaidAmount)}\n")
        sb.append("CURRENT OUTSTANDING BALANCE: $sym${fmt(summary.outstandingBalance)}\n")
        sb.append("════════════════════════════════════\n\n")
        sb.append("TRANSACTION HISTORY:\n")
        sb.append("────────────────────────────────────\n")

        val chronological = summary.ledgerItems.reversed()
        if (chronological.isEmpty()) {
            sb.append("No credit or payment records on file.\n")
        } else {
            chronological.forEach { item ->
                val sign = if (item.amountChange >= 0) "+" else "-"
                val absAmount = Math.abs(item.amountChange)
                sb.append("${item.formattedDate} ${item.formattedTime} | ${item.title} (${item.billNumberText})\n")
                if (item.isReversed) {
                    sb.append("  [REVERSED] $sign$sym${fmt(absAmount)} | Reason: ${item.reversalReason}\n")
                } else {
                    sb.append("  $sign$sym${fmt(absAmount)} | Balance: $sym${fmt(item.runningBalance)}\n")
                }
                sb.append("  Staff: ${item.cashierOrReceivedBy}\n\n")
            }
        }

        sb.append("════════════════════════════════════\n")
        sb.append("Thank you for your business!\n")
        sb.append("════════════════════════════════════\n")
        return sb.toString()
    }

    private fun sanitizeZero(value: Double): Double {
        return if (Math.abs(value) < 0.0001) 0.0 else value
    }

    /**
     * Computes chronological activity events for Screen 7 Activity tab.
     */
    fun computeCustomerActivities(
        customerId: String,
        customerName: String,
        sales: List<SaleWithItems>,
        payments: List<CustomerPaymentEntity>,
        customerMobile: String = ""
    ): List<CustomerActivityEvent> {
        val targetId = customerId.trim()
        val targetName = customerName.trim()
        val targetMobile = customerMobile.trim()
        val dateFmt = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)

        val customerCreditSales = sales.filter { item ->
            val s = item.sale
            val matches = if (targetId.isNotBlank()) {
                if (s.customerId.isNotBlank()) {
                    s.customerId == targetId
                } else if (targetMobile.isNotBlank() && s.customerPhone.isNotBlank()) {
                    s.customerPhone.trim() == targetMobile
                } else {
                    targetName.isNotBlank() && s.customerName.equals(targetName, ignoreCase = true)
                }
            } else {
                (targetMobile.isNotBlank() && s.customerPhone.trim() == targetMobile) ||
                (targetName.isNotBlank() && s.customerName.equals(targetName, ignoreCase = true))
            }
            matches && isCreditSale(s)
        }

        val customerPayments = payments.filter { p ->
            if (targetId.isNotBlank()) {
                if (p.customerId.isNotBlank()) {
                    p.customerId == targetId
                } else {
                    targetName.isNotBlank() && p.customerName.equals(targetName, ignoreCase = true)
                }
            } else {
                targetName.isNotBlank() && p.customerName.equals(targetName, ignoreCase = true)
            }
        }

        val activities = mutableListOf<CustomerActivityEvent>()

        for (saleItem in customerCreditSales) {
            val s = saleItem.sale
            val billRef = if (s.receiptNumber.startsWith("REC-") || s.receiptNumber.startsWith("INV-")) {
                s.receiptNumber.substringAfterLast("-")
            } else {
                s.receiptNumber
            }

            if (s.status == "REFUNDED" || s.status == "CANCELLED") {
                activities.add(
                    CustomerActivityEvent(
                        id = "act_sale_del_${s.id}",
                        title = "Bill Deleted",
                        amountText = "-${CurrencyFormatter.formatInr(s.totalAmount)}",
                        amountIsPositive = false,
                        subtitle = "Bill #$billRef • ${CurrencyFormatter.formatInr(s.totalAmount)}",
                        timestamp = s.timestamp + 500,
                        formattedDateTime = dateFmt.format(Date(s.timestamp + 500)),
                        staffName = s.cashierName.ifBlank { "Manager" },
                        iconType = ActivityIconType.BILL_DELETED,
                        rawBillId = s.id
                    )
                )
            } else {
                activities.add(
                    CustomerActivityEvent(
                        id = "act_sale_${s.id}",
                        title = "Bill Created",
                        amountText = CurrencyFormatter.formatInr(s.totalAmount),
                        amountIsPositive = null,
                        subtitle = "Bill #$billRef • ${CurrencyFormatter.formatInr(s.totalAmount)}",
                        timestamp = s.timestamp,
                        formattedDateTime = dateFmt.format(Date(s.timestamp)),
                        staffName = s.cashierName.ifBlank { "Owner" },
                        iconType = ActivityIconType.BILL_CREATED,
                        rawBillId = s.id
                    )
                )
            }

            if (s.customerNote.isNotBlank()) {
                activities.add(
                    CustomerActivityEvent(
                        id = "act_note_sale_${s.id}",
                        title = "Note Added",
                        subtitle = s.customerNote,
                        timestamp = s.timestamp + 100,
                        formattedDateTime = dateFmt.format(Date(s.timestamp + 100)),
                        staffName = s.cashierName.ifBlank { "Owner" },
                        iconType = ActivityIconType.NOTE_ADDED,
                        rawBillId = s.id
                    )
                )
            }
        }

        for (pay in customerPayments) {
            val billRefText = if (pay.referenceBillNumber.isNotBlank() && pay.referenceBillNumber != "-") {
                "Applied to: Bill #${pay.referenceBillNumber}"
            } else {
                "Applied to credit balance"
            }

            if (pay.isReversed) {
                // Event 1: Original Payment
                activities.add(
                    CustomerActivityEvent(
                        id = "act_pay_orig_${pay.id}",
                        title = "Payment Received",
                        amountText = "+${CurrencyFormatter.formatInr(pay.amount)}",
                        amountIsPositive = true,
                        subtitle = billRefText,
                        timestamp = pay.timestamp,
                        formattedDateTime = dateFmt.format(Date(pay.timestamp)),
                        staffName = pay.receivedBy.ifBlank { "Owner" },
                        iconType = ActivityIconType.PAYMENT_RECEIVED,
                        rawPaymentId = pay.id
                    )
                )

                // Event 2: Payment Reversal
                val revTime = pay.reversalTimestamp ?: (pay.timestamp + 1000)
                val reasonText = if (pay.reversalReason.isNotBlank()) pay.reversalReason else "Payment reversed by manager"
                activities.add(
                    CustomerActivityEvent(
                        id = "act_pay_rev_${pay.id}",
                        title = "Payment Reversed",
                        amountText = CurrencyFormatter.formatInr(pay.amount),
                        amountIsPositive = false,
                        subtitle = "Reason: $reasonText",
                        timestamp = revTime,
                        formattedDateTime = dateFmt.format(Date(revTime)),
                        staffName = pay.reversedBy.ifBlank { "Manager" },
                        iconType = ActivityIconType.PAYMENT_REVERSED,
                        rawPaymentId = pay.id
                    )
                )
            } else {
                activities.add(
                    CustomerActivityEvent(
                        id = "act_pay_${pay.id}",
                        title = "Payment Received",
                        amountText = "+${CurrencyFormatter.formatInr(pay.amount)}",
                        amountIsPositive = true,
                        subtitle = billRefText,
                        timestamp = pay.timestamp,
                        formattedDateTime = dateFmt.format(Date(pay.timestamp)),
                        staffName = pay.receivedBy.ifBlank { "Owner" },
                        iconType = ActivityIconType.PAYMENT_RECEIVED,
                        rawPaymentId = pay.id
                    )
                )
            }

            if (pay.notes.isNotBlank()) {
                activities.add(
                    CustomerActivityEvent(
                        id = "act_note_pay_${pay.id}",
                        title = "Note Added",
                        subtitle = pay.notes,
                        timestamp = pay.timestamp + 150,
                        formattedDateTime = dateFmt.format(Date(pay.timestamp + 150)),
                        staffName = pay.receivedBy.ifBlank { "Ravi" },
                        iconType = ActivityIconType.NOTE_ADDED,
                        rawPaymentId = pay.id
                    )
                )
            }
        }

        return activities.sortedByDescending { it.timestamp }
    }
}

enum class ActivityIconType {
    PAYMENT_RECEIVED,
    BILL_CREATED,
    PAYMENT_REVERSED,
    BILL_EDITED,
    NOTE_ADDED,
    BILL_DELETED
}

data class CustomerActivityEvent(
    val id: String,
    val title: String,
    val amountText: String? = null,
    val amountIsPositive: Boolean? = null,
    val subtitle: String,
    val timestamp: Long,
    val formattedDateTime: String,
    val staffName: String,
    val iconType: ActivityIconType,
    val rawBillId: Long? = null,
    val rawPaymentId: Long? = null
)

data class PaymentBillAllocationResult(
    val billId: Long,
    val billNumber: String,
    val previousPending: Double,
    val appliedAmount: Double,
    val remainingAmount: Double
)

data class PaymentSuccessData(
    val paymentNumber: String,
    val customerName: String,
    val customerMobile: String,
    val amount: Double,
    val paymentMethod: String,
    val timestamp: Long,
    val receivedBy: String,
    val notes: String,
    val appliedBills: List<PaymentBillAllocationResult>
)
