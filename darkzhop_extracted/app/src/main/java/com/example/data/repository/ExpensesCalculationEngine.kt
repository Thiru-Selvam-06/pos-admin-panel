package com.example.data.repository

import com.example.data.model.ExpenseCategoryBreakdownItem
import com.example.data.model.ExpenseDatePreset
import com.example.data.model.ExpenseFilterState
import com.example.data.model.ExpensePaymentEntity
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.ExpenseRecordUiModel
import com.example.data.model.ExpenseSortOption
import com.example.data.model.ExpenseStatusTab
import com.example.data.model.ExpensesOverviewData
import com.example.data.model.PurchaseEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure domain calculation and reconciliation engine for the POS Expenses Module.
 * Ensures zero double-counting, strict payment-status derivation, and reconciled KPIs.
 */
object ExpensesCalculationEngine {

    private const val EPSILON = 0.005

    fun resolvePrimaryCategory(purchase: PurchaseEntity): ExpensePrimaryCategory {
        if (purchase.expenseCategory.isNotBlank()) {
            return ExpensePrimaryCategory.fromLabel(purchase.expenseCategory)
        }
        val combined = "${purchase.supplierName} ${purchase.subcategory} ${purchase.notes} ${purchase.description}".lowercase(Locale.US)
        return when {
            combined.contains("wholesale") || combined.contains("dairy") || combined.contains("packaging") ||
                combined.contains("inventory") || combined.contains("raw material") || combined.contains("procurement") ||
                combined.contains("distributor") || combined.contains("supplies pvt") || combined.contains("hardware") ->
                ExpensePrimaryCategory.PURCHASE_INVOICE
            combined.contains("salary") || combined.contains("salaries") || combined.contains("staff") ||
                combined.contains("wage") || combined.contains("bonus") || combined.contains("payroll") ->
                ExpensePrimaryCategory.STAFF_PAYMENT
            combined.contains("rent") || combined.contains("power") || combined.contains("electric") ||
                combined.contains("water") || combined.contains("utility") || combined.contains("utilities") ||
                combined.contains("internet") || combined.contains("cleaning") || combined.contains("maintenance") ||
                combined.contains("repair") || combined.contains("properties") ->
                ExpensePrimaryCategory.SHOP_EXPENSE
            combined.contains("marketing") || combined.contains("transport") || combined.contains("office") ||
                combined.contains("misc") ->
                ExpensePrimaryCategory.OTHER_EXPENSE
            else -> ExpensePrimaryCategory.SHOP_EXPENSE
        }
    }

    fun buildExpenseRecordUiModel(
        purchase: PurchaseEntity,
        paymentsForExpense: List<ExpensePaymentEntity>
    ): ExpenseRecordUiModel {
        val primaryCategory = resolvePrimaryCategory(purchase)
        val sortedPayments = paymentsForExpense.sortedWith(compareBy<ExpensePaymentEntity> { it.paymentDate }.thenBy { it.id })
        val validPayments = sortedPayments.filter { !it.isReversed }

        val totalAmount = purchase.totalAmount.coerceAtLeast(0.0)
        val rawPaid = when {
            paymentsForExpense.isNotEmpty() -> validPayments.sumOf { it.amount }
            purchase.expenseCategory.isBlank() && purchase.paidAmount == 0.0 && purchase.status == "FINALIZED" -> totalAmount
            else -> purchase.paidAmount
        }
        val paidAmount = rawPaid.coerceIn(0.0, totalAmount)
        val remainingAmount = (totalAmount - paidAmount).coerceAtLeast(0.0)

        val paymentStatus = derivePaymentStatus(
            recordStatus = purchase.status,
            totalAmount = totalAmount,
            paidAmount = paidAmount,
            remainingAmount = remainingAmount
        )

        val progressFloat = if (totalAmount > EPSILON) {
            (paidAmount / totalAmount).toFloat().coerceIn(0f, 1f)
        } else {
            1f
        }
        val progressPercent = when (paymentStatus) {
            ExpensePaymentStatus.PAID -> 100
            ExpensePaymentStatus.DUE -> 0
            else -> (progressFloat * 100f).roundToInt().coerceIn(1, 99)
        }

        val subcategoryLabel = purchase.subcategory.ifBlank {
            purchase.notes.ifBlank { primaryCategory.defaultSubcategories.firstOrNull() ?: primaryCategory.displayName }
        }
        val vendorName = purchase.supplierName.ifBlank { "General Vendor" }
        val descriptionText = purchase.description.ifBlank {
            purchase.notes.ifBlank { "${primaryCategory.displayName} - $subcategoryLabel" }
        }
        val primaryMethod = validPayments.lastOrNull()?.paymentMethod?.ifBlank { null }
            ?: purchase.paymentMethod.ifBlank { "Cash" }

        val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US)

        return ExpenseRecordUiModel(
            purchase = purchase,
            primaryCategory = primaryCategory,
            subcategoryLabel = subcategoryLabel,
            vendorName = vendorName,
            descriptionText = descriptionText,
            totalAmount = totalAmount,
            paidAmount = paidAmount,
            remainingAmount = remainingAmount,
            paymentStatus = paymentStatus,
            paymentProgress = progressFloat,
            paymentProgressPercent = progressPercent,
            primaryPaymentMethod = primaryMethod,
            formattedDate = dateFormat.format(Date(purchase.invoiceDate)),
            formattedDateTime = dateTimeFormat.format(Date(purchase.invoiceDate)),
            payments = sortedPayments,
            validPayments = validPayments
        )
    }

    fun derivePaymentStatus(
        recordStatus: String,
        totalAmount: Double,
        paidAmount: Double,
        remainingAmount: Double
    ): ExpensePaymentStatus {
        if (recordStatus.equals("CANCELLED", ignoreCase = true) || recordStatus.equals("VOIDED", ignoreCase = true)) {
            return ExpensePaymentStatus.VOIDED
        }
        return when {
            totalAmount <= EPSILON || remainingAmount <= EPSILON -> ExpensePaymentStatus.PAID
            paidAmount > EPSILON && remainingAmount > EPSILON -> ExpensePaymentStatus.PARTIALLY_PAID
            else -> ExpensePaymentStatus.DUE
        }
    }

    fun calculateDateBounds(
        filterState: ExpenseFilterState,
        referenceNowMillis: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        cal.timeInMillis = referenceNowMillis

        return when (filterState.datePreset) {
            ExpenseDatePreset.TODAY -> {
                val start = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                Pair(start, end)
            }
            ExpenseDatePreset.SEVEN_DAYS -> {
                val end = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                val start = (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -6)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                Pair(start, end)
            }
            ExpenseDatePreset.THIRTY_DAYS -> {
                val end = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                val start = (cal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -29)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                Pair(start, end)
            }
            ExpenseDatePreset.THIS_MONTH -> {
                val start = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                Pair(start, end)
            }
            ExpenseDatePreset.CUSTOM -> {
                val rawStart = filterState.customStartDateMillis ?: (referenceNowMillis - 29L * 86400_000L)
                val rawEnd = filterState.customEndDateMillis ?: referenceNowMillis
                val fromMins = filterState.fromTimeMinutes.coerceIn(0, 23 * 60 + 59)
                val toMins = filterState.toTimeMinutes.coerceIn(0, 23 * 60 + 59)

                val startCal = Calendar.getInstance().apply {
                    timeInMillis = rawStart
                    set(Calendar.HOUR_OF_DAY, fromMins / 60)
                    set(Calendar.MINUTE, fromMins % 60)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val endCal = Calendar.getInstance().apply {
                    timeInMillis = rawEnd
                    set(Calendar.HOUR_OF_DAY, toMins / 60)
                    set(Calendar.MINUTE, toMins % 60)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                val s = startCal.timeInMillis
                val e = endCal.timeInMillis
                if (s <= e) Pair(s, e) else Pair(e, s)
            }
        }
    }

    fun formatDateRangeSubtitle(startMillis: Long, endMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        return "${fmt.format(Date(startMillis))} - ${fmt.format(Date(endMillis))}"
    }

    fun formatMinutesAsTimeLabel(minutesFromMidnight: Int): String {
        val clamped = minutesFromMidnight.coerceIn(0, 23 * 60 + 59)
        val hour24 = clamped / 60
        val min = clamped % 60
        val amPm = if (hour24 < 12) "AM" else "PM"
        val hour12 = when {
            hour24 == 0 -> 12
            hour24 > 12 -> hour24 - 12
            else -> hour24
        }
        return String.format(Locale.US, "%02d:%02d %s", hour12, min, amPm)
    }

    fun validateDateRange(
        startDateMillis: Long,
        endDateMillis: Long,
        fromTimeMinutes: Int = 0,
        toTimeMinutes: Int = 23 * 60 + 59
    ): Pair<Boolean, String?> {
        val startCal = Calendar.getInstance().apply {
            timeInMillis = startDateMillis
            set(Calendar.HOUR_OF_DAY, fromTimeMinutes / 60)
            set(Calendar.MINUTE, fromTimeMinutes % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = Calendar.getInstance().apply {
            timeInMillis = endDateMillis
            set(Calendar.HOUR_OF_DAY, toTimeMinutes / 60)
            set(Calendar.MINUTE, toTimeMinutes % 60)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return if (startCal.timeInMillis > endCal.timeInMillis) {
            Pair(false, "From date/time cannot be after To date/time.")
        } else {
            Pair(true, null)
        }
    }

    fun compileOverviewData(
        allPurchases: List<PurchaseEntity>,
        allExpensePayments: List<ExpensePaymentEntity>,
        filterState: ExpenseFilterState,
        referenceNowMillis: Long = System.currentTimeMillis()
    ): ExpensesOverviewData {
        val paymentsByExpense = allExpensePayments.groupBy { it.expenseId }
        val activePurchases = allPurchases.filter {
            !it.status.equals("CANCELLED", ignoreCase = true) &&
                !it.status.equals("VOIDED", ignoreCase = true)
        }

        val allUiModels = activePurchases.map { purchase ->
            buildExpenseRecordUiModel(
                purchase = purchase,
                paymentsForExpense = paymentsByExpense[purchase.id] ?: emptyList()
            )
        }

        val (startMillis, endMillis) = calculateDateBounds(filterState, referenceNowMillis)

        // Apply report-wide filters (Date range, Category, Advanced Status, Payment Method, Vendor, Search)
        val periodMatched = allUiModels.filter { record ->
            val inDateRange = record.purchase.invoiceDate in startMillis..endMillis
            val matchesCategory = filterState.selectedCategory == null ||
                record.primaryCategory == filterState.selectedCategory
            val matchesStatus = filterState.selectedStatus == null ||
                record.paymentStatus == filterState.selectedStatus
            val matchesMethod = filterState.selectedPaymentMethod == null ||
                record.primaryPaymentMethod.equals(filterState.selectedPaymentMethod.displayName, ignoreCase = true) ||
                record.validPayments.any { it.paymentMethod.equals(filterState.selectedPaymentMethod.displayName, ignoreCase = true) }
            val matchesVendor = filterState.selectedVendor.isNullOrBlank() ||
                record.vendorName.equals(filterState.selectedVendor.trim(), ignoreCase = true)
            val matchesSearch = if (filterState.searchQuery.isBlank()) {
                true
            } else {
                val q = filterState.searchQuery.trim().lowercase(Locale.US)
                val amountStr = String.format(Locale.US, "%.2f", record.totalAmount)
                val amountIntStr = record.totalAmount.roundToInt().toString()
                record.vendorName.lowercase(Locale.US).contains(q) ||
                    record.descriptionText.lowercase(Locale.US).contains(q) ||
                    record.subcategoryLabel.lowercase(Locale.US).contains(q) ||
                    record.primaryCategory.displayName.lowercase(Locale.US).contains(q) ||
                    record.purchase.purchaseNumber.lowercase(Locale.US).contains(q) ||
                    amountStr.contains(q) ||
                    amountIntStr.contains(q)
            }
            inDateRange && matchesCategory && matchesStatus && matchesMethod && matchesVendor && matchesSearch
        }

        val totalExpenses = periodMatched.sumOf { it.totalAmount }
        val totalPaid = periodMatched.sumOf { it.paidAmount }
        val totalDue = periodMatched.sumOf { it.remainingAmount }
        val outstandingCount = periodMatched.count { it.remainingAmount > EPSILON }
        val activeCategoriesCount = periodMatched.map { it.primaryCategory }.distinct().size

        // Compute 4-category breakdown in canonical order
        val categoryBreakdown = ExpensePrimaryCategory.entries.map { category ->
            val catRecords = periodMatched.filter { it.primaryCategory == category }
            val catAmount = catRecords.sumOf { it.totalAmount }
            val pct = if (totalExpenses > EPSILON) {
                (catAmount / totalExpenses) * 100.0
            } else {
                0.0
            }
            ExpenseCategoryBreakdownItem(
                category = category,
                amount = catAmount,
                percentage = pct,
                recordCount = catRecords.size
            )
        }

        // Apply list-level tab filter (All | Paid | Due)
        val tabFilteredUnsorted = when (filterState.statusTab) {
            ExpenseStatusTab.ALL -> periodMatched
            ExpenseStatusTab.PAID -> periodMatched.filter { it.paymentStatus == ExpensePaymentStatus.PAID }
            ExpenseStatusTab.DUE -> periodMatched.filter {
                it.paymentStatus == ExpensePaymentStatus.PARTIALLY_PAID ||
                    it.paymentStatus == ExpensePaymentStatus.DUE
            }
        }

        // Apply sorting
        val tabFilteredSorted = when (filterState.sortOption) {
            ExpenseSortOption.LATEST_FIRST -> tabFilteredUnsorted.sortedWith(
                compareByDescending<ExpenseRecordUiModel> { it.purchase.invoiceDate }.thenByDescending { it.purchase.id }
            )
            ExpenseSortOption.OLDEST_FIRST -> tabFilteredUnsorted.sortedWith(
                compareBy<ExpenseRecordUiModel> { it.purchase.invoiceDate }.thenBy { it.purchase.id }
            )
            ExpenseSortOption.AMOUNT_HIGH_TO_LOW -> tabFilteredUnsorted.sortedWith(
                compareByDescending<ExpenseRecordUiModel> { it.totalAmount }.thenByDescending { it.purchase.invoiceDate }
            )
            ExpenseSortOption.AMOUNT_LOW_TO_HIGH -> tabFilteredUnsorted.sortedWith(
                compareBy<ExpenseRecordUiModel> { it.totalAmount }.thenByDescending { it.purchase.invoiceDate }
            )
            ExpenseSortOption.OUTSTANDING_HIGH_TO_LOW -> tabFilteredUnsorted.sortedWith(
                compareByDescending<ExpenseRecordUiModel> { it.remainingAmount }.thenByDescending { it.totalAmount }
            )
        }

        return ExpensesOverviewData(
            filterState = filterState,
            startTimeMillis = startMillis,
            endTimeMillis = endMillis,
            formattedDateRange = formatDateRangeSubtitle(startMillis, endMillis),
            totalExpenses = totalExpenses,
            totalPaid = totalPaid,
            totalDue = totalDue,
            outstandingCount = outstandingCount,
            activeCategoriesCount = activeCategoriesCount,
            categoryBreakdown = categoryBreakdown,
            periodMatchedRecords = periodMatched,
            tabFilteredRecords = tabFilteredSorted,
            totalDatabaseRecordsCount = allUiModels.size
        )
    }

    fun validateNewExpense(
        totalAmount: Double,
        paidNow: Double,
        vendorName: String,
        subcategory: String,
        allowExcessAsCredit: Boolean = true
    ): Pair<Boolean, String?> {
        if (totalAmount <= EPSILON) {
            return Pair(false, "Please enter a valid Total Amount greater than 0.")
        }
        if (paidNow < -EPSILON) {
            return Pair(false, "Paid Now amount cannot be negative.")
        }
        if (!allowExcessAsCredit && paidNow > totalAmount + EPSILON) {
            return Pair(false, "Paid Now amount cannot exceed Total Amount.")
        }
        if (vendorName.isBlank() && subcategory.isBlank()) {
            return Pair(false, "Please provide a vendor name or subcategory.")
        }
        return Pair(true, null)
    }

    fun validateEditExpense(
        newTotalAmount: Double,
        alreadyPaidAmount: Double
    ): Pair<Boolean, String?> {
        if (newTotalAmount <= EPSILON) {
            return Pair(false, "Total Amount must be greater than 0.")
        }
        if (newTotalAmount + EPSILON < alreadyPaidAmount) {
            return Pair(
                false,
                String.format(
                    Locale.US,
                    "Total Amount (₹%.2f) cannot be less than already paid amount (₹%.2f). Reverse or adjust payments first.",
                    newTotalAmount,
                    alreadyPaidAmount
                )
            )
        }
        return Pair(true, null)
    }

    fun validateSettlementPayment(
        paymentAmount: Double,
        currentRemainingBalance: Double
    ): Pair<Boolean, String?> {
        if (currentRemainingBalance <= EPSILON) {
            return Pair(false, "This expense is already fully paid.")
        }
        if (paymentAmount <= EPSILON) {
            return Pair(false, "Payment amount must be greater than 0.")
        }
        if (paymentAmount > currentRemainingBalance + EPSILON) {
            return Pair(
                false,
                String.format(
                    Locale.US,
                    "Payment amount (₹%.2f) cannot exceed remaining balance (₹%.2f).",
                    paymentAmount,
                    currentRemainingBalance
                )
            )
        }
        return Pair(true, null)
    }

    fun isSameAmount(a: Double, b: Double): Boolean = abs(a - b) <= EPSILON
}
