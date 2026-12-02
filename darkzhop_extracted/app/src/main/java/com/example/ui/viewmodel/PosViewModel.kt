package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.hardware.HardwareManager
import com.example.data.hardware.HardwareState
import com.example.data.hardware.PaperWidth
import com.example.data.hardware.PosDevice
import com.example.data.model.CartItem
import com.example.data.model.CategoryEntity
import com.example.data.model.CustomerCreditOverview
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerLedgerItem
import com.example.data.model.CustomerLedgerSummary
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.InventoryMovementEntity
import com.example.data.model.MarkOsPermission
import com.example.data.model.MarkOsPermissionRegistry
import com.example.data.model.MovementType
import com.example.data.model.ProductEntity
import com.example.data.model.ProductIngredient
import com.example.data.model.RawMaterialEntity
import com.example.data.model.SaleEntity
import com.example.data.model.SaleItemEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.StoreSettingsEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StaffAttendanceEntity
import com.example.data.model.StaffPayrollEntity
import com.example.data.model.LoyaltySettingsEntity
import com.example.data.model.LoyaltyTransactionEntity
import com.example.data.repository.LoyaltyCalculationEngine
import com.example.data.repository.PosRepository
import com.example.data.util.UnitConversionEngine
import com.example.ui.screens.billing.BillCompletionResult
import com.example.ui.screens.billing.CanonicalBillCalculationResult
import com.example.ui.screens.billing.SplitAllocationItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

sealed class StartupReadinessState {
    data object Loading : StartupReadinessState()
    data class Ready(val onboardingCompleted: Boolean) : StartupReadinessState()
    data class Error(val message: String) : StartupReadinessState()
}

enum class CatalogScreenState {
    LIST,
    ADD,
    EDIT,
    DETAILS
}

enum class InvoiceOverlayMode {
    INVOICE,
    PROCESS_RETURN,
    STANDALONE_REFUND
}

data class OrderCourseRow(
    val id: String,
    val label: String,
    val subtitle: String = "",
    val note: String = "",
    val items: List<CartItem> = emptyList(),
    val isLocked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

sealed class BarcodeScanOutcome {
    data class Added(val product: ProductEntity, val newQuantity: Int) : BarcodeScanOutcome()
    data class OutOfStock(val product: ProductEntity, val message: String) : BarcodeScanOutcome()
    data class Inactive(val product: ProductEntity) : BarcodeScanOutcome()
    data class NotFound(val code: String) : BarcodeScanOutcome()
    data object Invalid : BarcodeScanOutcome()
}

data class CheckoutState(
    val selectedPaymentMethod: String = "CASH", // CASH, CARD, QR_UPI, GIFT_CARD, CREDIT, SPLIT
    val amountTenderedText: String = "",
    val discountPercent: Double = 0.0,
    val discountAmount: Double = 0.0,
    val customerName: String = "",
    val customerPhone: String = "",
    val customerId: String = "",
    val customerNote: String = "",
    val customerGstin: String = "",
    val placeOfSupplyState: String = "",
    val isCheckingOut: Boolean = false,
    val completedSale: SaleWithItems? = null,
    val showReceiptDialog: Boolean = false
)

enum class GstReportingPeriod(val label: String) {
    THIS_MONTH("This Month"),
    TODAY("Today"),
    YESTERDAY("Yesterday"),
    THIS_WEEK("This Week"),
    LAST_MONTH("Last Month"),
    THIS_QUARTER("This Quarter"),
    FINANCIAL_YEAR("FY 2026-27")
}

enum class GstTab(val label: String) {
    SUMMARY("Summary"),
    GSTR_1("GSTR-1"),
    GSTR_3B("GSTR-3B"),
    ANALYTICS("Analytics")
}

enum class ReportTimeframe {
    TODAY,
    THIS_WEEK,
    THIS_MONTH,
    ALL_TIME
}

data class TimeframeMetrics(
    val grossSales: Double = 0.0,
    val netProfit: Double = 0.0,
    val totalOrders: Int = 0,
    val itemsSold: Int = 0,
    val avgOrderValue: Double = 0.0,
    val dailyRevenueData: List<Pair<String, Double>> = emptyList(),
    val categoryBreakdown: List<Pair<String, Double>> = emptyList(),
    val paymentMethodBreakdown: List<Pair<String, Int>> = emptyList(),
    val topProducts: List<Triple<String, Int, Double>> = emptyList() // (name, qty, revenue)
)

class PosViewModel(
    private val repository: PosRepository,
    private val hardwareManager: HardwareManager? = null
) : ViewModel() {

    // Hardware State Flow
    val hardwareState: StateFlow<HardwareState> = hardwareManager?.state
        ?: MutableStateFlow(HardwareState()).asStateFlow()

    private val _isCheckoutInFlight = MutableStateFlow(false)
    val isCheckoutInFlight: StateFlow<Boolean> = _isCheckoutInFlight.asStateFlow()

    private val _startupReadinessState = MutableStateFlow<StartupReadinessState>(StartupReadinessState.Loading)
    val startupReadinessState: StateFlow<StartupReadinessState> = _startupReadinessState.asStateFlow()

    private var hasRestoredSavedPrinter = false

    init {
        viewModelScope.launch {
            repository.storeSettings.collect { persisted ->
                if (persisted != null && !hasRestoredSavedPrinter) {
                    hasRestoredSavedPrinter = true
                    hardwareManager?.restoreSavedPrinterProfile(
                        savedName = persisted.savedPrinterName,
                        savedAddress = persisted.savedPrinterAddress,
                        savedType = persisted.savedPrinterType,
                        paperWidthMm = persisted.paperWidthMm,
                        autoPrint = persisted.autoPrintOnCheckout,
                        autoKickDrawer = persisted.autoKickCashDrawer
                    )
                }
            }
        }
    }

    // Repository Flows
    val products: StateFlow<List<ProductEntity>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val categoryEntities: StateFlow<List<CategoryEntity>> = repository.allCategoryEntities
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val parentCategoryEntities: StateFlow<List<CategoryEntity>> = repository.parentCategoryEntities
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val categories: StateFlow<List<String>> = repository.allCategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productVariants: StateFlow<List<com.example.data.model.ProductVariantEntity>> = repository.allProductVariants
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val wholesaleTiers: StateFlow<List<com.example.data.model.WholesalePriceTierEntity>> = repository.allWholesaleTiers
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val inventoryLots: StateFlow<List<com.example.data.model.ProductInventoryLotEntity>> = repository.allInventoryLots
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val productPromotions: StateFlow<List<com.example.data.model.ProductPromotionEntity>> = repository.allPromotions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _appliedVoucherCode = MutableStateFlow("")
    val appliedVoucherCode: StateFlow<String> = _appliedVoucherCode.asStateFlow()

    val sales: StateFlow<List<SaleWithItems>> = repository.allSales
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val salesReturns: StateFlow<List<com.example.data.model.SalesReturnWithItems>> = repository.allSalesReturns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val refundRecords: StateFlow<List<com.example.data.model.RefundRecordEntity>> = repository.allRefundRecords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val rawMaterials: StateFlow<List<RawMaterialEntity>> = repository.allRawMaterials
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val inventoryMovements: StateFlow<List<InventoryMovementEntity>> = repository.allInventoryMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val purchases: StateFlow<List<com.example.data.model.PurchaseEntity>> = repository.allPurchases
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expensePayments: StateFlow<List<com.example.data.model.ExpensePaymentEntity>> = repository.allExpensePayments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenseVendors: StateFlow<List<com.example.data.model.ExpenseVendorEntity>> = repository.allExpenseVendors
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenseSubcategories: StateFlow<List<com.example.data.model.ExpenseSubcategoryEntity>> = repository.allExpenseSubcategories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vendorCreditTransactions: StateFlow<List<com.example.data.model.VendorCreditTransactionEntity>> = repository.allVendorCreditTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _expenseFilterState = MutableStateFlow(com.example.data.model.ExpenseFilterState())
    val expenseFilterState: StateFlow<com.example.data.model.ExpenseFilterState> = _expenseFilterState.asStateFlow()

    val expensesOverviewData: StateFlow<com.example.data.model.ExpensesOverviewData> = combine(
        purchases,
        expensePayments,
        _expenseFilterState
    ) { allPurchases, allPayments, filter ->
        com.example.data.repository.ExpensesCalculationEngine.compileOverviewData(
            allPurchases = allPurchases,
            allExpensePayments = allPayments,
            filterState = filter
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.repository.ExpensesCalculationEngine.compileOverviewData(
            allPurchases = emptyList(),
            allExpensePayments = emptyList(),
            filterState = com.example.data.model.ExpenseFilterState()
        )
    )

    val creditDebitNotes: StateFlow<List<com.example.data.model.CreditDebitNoteEntity>> = repository.allCreditDebitNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedGstPeriod = MutableStateFlow(GstReportingPeriod.THIS_MONTH)
    val selectedGstTab = MutableStateFlow(GstTab.SUMMARY)

    val gstSummaryData: StateFlow<com.example.data.model.GstSummaryData> = combine(
        sales,
        purchases,
        creditDebitNotes,
        selectedGstPeriod
    ) { allSales, allPurchases, allNotes, period ->
        val (startTime, endTime) = calculatePeriodBounds(period)
        val periodSales = allSales.filter { it.sale.timestamp in startTime..endTime }
        val periodPurchases = allPurchases.filter { it.invoiceDate in startTime..endTime }
        val periodNotes = allNotes.filter { it.timestamp in startTime..endTime }

        com.example.data.repository.GstReportEngine.compileGstSummary(
            periodLabel = period.label,
            startTime = startTime,
            endTime = endTime,
            salesWithItems = periodSales,
            purchases = periodPurchases,
            creditDebitNotes = periodNotes
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.repository.GstReportEngine.compileGstSummary(
            periodLabel = "This Month",
            startTime = System.currentTimeMillis() - 30L * 86400000L,
            endTime = System.currentTimeMillis(),
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )
    )

    val gstr1Data: StateFlow<com.example.data.model.Gstr1Data> = combine(
        sales,
        creditDebitNotes,
        selectedGstPeriod
    ) { allSales, allNotes, period ->
        val (startTime, endTime) = calculatePeriodBounds(period)
        val periodSales = allSales.filter { it.sale.timestamp in startTime..endTime }
        val periodNotes = allNotes.filter { it.timestamp in startTime..endTime }

        com.example.data.repository.GstReportEngine.compileGstr1(
            periodLabel = period.label,
            startTime = startTime,
            endTime = endTime,
            salesWithItems = periodSales,
            creditDebitNotes = periodNotes
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.repository.GstReportEngine.compileGstr1(
            periodLabel = "This Month",
            startTime = System.currentTimeMillis() - 30L * 86400000L,
            endTime = System.currentTimeMillis(),
            salesWithItems = emptyList(),
            creditDebitNotes = emptyList()
        )
    )

    val gstr3bData: StateFlow<com.example.data.model.Gstr3bData> = combine(
        sales,
        purchases,
        creditDebitNotes,
        selectedGstPeriod
    ) { allSales, allPurchases, allNotes, period ->
        val (startTime, endTime) = calculatePeriodBounds(period)
        val periodSales = allSales.filter { it.sale.timestamp in startTime..endTime }
        val periodPurchases = allPurchases.filter { it.invoiceDate in startTime..endTime || it.postingDate in startTime..endTime }
        val periodNotes = allNotes.filter { it.timestamp in startTime..endTime }

        com.example.data.repository.GstReportEngine.compileGstr3b(
            periodLabel = period.label,
            startTime = startTime,
            endTime = endTime,
            salesWithItems = periodSales,
            purchases = periodPurchases,
            creditDebitNotes = periodNotes
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.repository.GstReportEngine.compileGstr3b(
            periodLabel = "This Month",
            startTime = System.currentTimeMillis() - 30L * 86400000L,
            endTime = System.currentTimeMillis(),
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList()
        )
    )

    val gstAnalyticsData: StateFlow<com.example.data.model.GstAnalyticsData> = combine(
        sales,
        purchases,
        creditDebitNotes,
        products,
        selectedGstPeriod
    ) { allSales, allPurchases, allNotes, allProducts, period ->
        val (startTime, endTime) = calculatePeriodBounds(period)
        val periodSales = allSales.filter { it.sale.timestamp in startTime..endTime }
        val periodPurchases = allPurchases.filter { it.invoiceDate in startTime..endTime || it.postingDate in startTime..endTime }
        val periodNotes = allNotes.filter { it.timestamp in startTime..endTime }

        com.example.data.repository.GstReportEngine.compileGstAnalytics(
            periodLabel = period.label,
            startTime = startTime,
            endTime = endTime,
            salesWithItems = periodSales,
            purchases = periodPurchases,
            creditDebitNotes = periodNotes,
            catalogueProducts = allProducts
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        com.example.data.repository.GstReportEngine.compileGstAnalytics(
            periodLabel = "This Month",
            startTime = System.currentTimeMillis() - 30L * 86400000L,
            endTime = System.currentTimeMillis(),
            salesWithItems = emptyList(),
            purchases = emptyList(),
            creditDebitNotes = emptyList(),
            catalogueProducts = emptyList()
        )
    )

    val settings: StateFlow<StoreSettingsEntity> = repository.storeSettings
        .map { it ?: StoreSettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, StoreSettingsEntity())

    val storeSettings: StateFlow<StoreSettingsEntity>
        get() = settings

    // --- Master Update: Cash Drawer, Tutorials, Support & Feedback Flows ---
    val activeCashSession: StateFlow<com.example.data.model.CashSessionEntity?> = repository.activeCashSession
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val allCashMovements: StateFlow<List<com.example.data.model.CashDrawerMovementEntity>> = repository.allCashMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allTutorialProgress: StateFlow<List<com.example.data.model.TutorialProgressEntity>> = repository.allTutorialProgress
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allFeedback: StateFlow<List<com.example.data.model.FeedbackEntity>> = repository.allFeedback
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProblemReports: StateFlow<List<com.example.data.model.ProblemReportEntity>> = repository.allProblemReports
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _activeTutorialStep = MutableStateFlow<Int?>(null)
    val activeTutorialStep: StateFlow<Int?> = _activeTutorialStep.asStateFlow()

    // Customer Credit & Payment Ledger State
    val customerPayments: StateFlow<List<CustomerPaymentEntity>> = repository.allCustomerPayments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Staff Management, Attendance & Payroll (Workstream A) ---
    val staffList: StateFlow<List<StaffEntity>> = repository.allStaff
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val staffAttendance: StateFlow<List<StaffAttendanceEntity>> = repository.allAttendance
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val staffPayroll: StateFlow<List<StaffPayrollEntity>> = repository.allPayroll
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Owner-Controlled Granular Access Permissions (Unified Cloud + Local Attendant) ---
    private val _cloudWorkspaceRestricted = MutableStateFlow(false)
    private val _cloudEffectivePermissions = MutableStateFlow<Set<String>>(MarkOsPermission.ALL_KEYS)

    fun syncCloudAccessPermissions(
        isCloudWorkspace: Boolean,
        isOwner: Boolean,
        effectivePermissions: Set<String>
    ) {
        if (!isCloudWorkspace || isOwner) {
            _cloudWorkspaceRestricted.value = false
            _cloudEffectivePermissions.value = MarkOsPermission.ALL_KEYS
        } else {
            _cloudWorkspaceRestricted.value = true
            _cloudEffectivePermissions.value = MarkOsPermissionRegistry.resolveWithDependencies(effectivePermissions)
        }
    }

    /**
     * Unified effective permissions for the active operator:
     * - Cloud Owner (or local offline Owner): full access (`MarkOsPermission.ALL_KEYS`).
     * - Cloud Non-Owner Member: their exact owner-configured per-member cloud permissions
     *   (intersected with any active local POS attendant restriction if switched to a non-Owner cashier).
     * - Local Offline Non-Owner Staff (active cashier matched in `staffList`): their saved
     *   `StaffEntity.permissionsJson` parsed through `MarkOsPermissionRegistry`.
     */
    val effectivePermissions: StateFlow<Set<String>> = combine(
        _cloudWorkspaceRestricted,
        _cloudEffectivePermissions,
        settings,
        staffList
    ) { cloudRestricted, cloudPerms, storeCfg, localStaff ->
        val baseCloudPerms = if (cloudRestricted) cloudPerms else MarkOsPermission.ALL_KEYS
        val activeCashierName = storeCfg.cashierName.trim()
        val matchedLocal = if (activeCashierName.isBlank()) {
            null
        } else {
            localStaff.firstOrNull { it.name.equals(activeCashierName, ignoreCase = true) }
        }
        val localPerms = when {
            matchedLocal == null -> MarkOsPermission.ALL_KEYS
            matchedLocal.role.equals("Owner", ignoreCase = true) -> MarkOsPermission.ALL_KEYS
            else -> MarkOsPermissionRegistry.parseLocalStaffPermissionsJson(
                permissionsJson = matchedLocal.permissionsJson,
                roleName = matchedLocal.role
            )
        }
        if (cloudRestricted && matchedLocal != null && !matchedLocal.role.equals("Owner", ignoreCase = true)) {
            MarkOsPermissionRegistry.resolveWithDependencies(baseCloudPerms.intersect(localPerms))
        } else if (cloudRestricted) {
            baseCloudPerms
        } else {
            localPerms
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MarkOsPermission.ALL_KEYS)

    fun hasPermission(permission: MarkOsPermission): Boolean {
        return permission.key in effectivePermissions.value
    }

    val configuredStaff: StateFlow<List<com.example.data.model.StaffMember>> = combine(
        staffList,
        sales,
        customerPayments,
        settings
    ) { dbStaff, allSales, allPayments, storeSettings ->
        val staffMap = linkedMapOf<String, com.example.data.model.StaffMember>()

        dbStaff.forEach { entity ->
            staffMap[entity.id] = com.example.data.model.StaffMember(
                staffId = entity.id,
                displayName = entity.name,
                role = entity.role
            )
        }

        if (storeSettings.cashierName.isNotBlank() && staffMap.isEmpty()) {
            val name = storeSettings.cashierName.trim()
            val id = "staff_${name.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }}"
            staffMap[id] = com.example.data.model.StaffMember(staffId = id, displayName = name, role = "Owner")
        }

        allSales.forEach { saleWithItems ->
            val name = saleWithItems.sale.cashierName.trim()
            if (name.isNotBlank()) {
                val id = "staff_${name.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }}"
                if (!staffMap.containsKey(id) && staffMap.values.none { it.displayName.equals(name, ignoreCase = true) }) {
                    staffMap[id] = com.example.data.model.StaffMember(staffId = id, displayName = name, role = "Cashier")
                }
            }
        }

        allPayments.forEach { payment ->
            val name = payment.receivedBy.trim()
            if (name.isNotBlank()) {
                val id = "staff_${name.lowercase().replace(" ", "_").filter { it.isLetterOrDigit() || it == '_' }}"
                if (!staffMap.containsKey(id) && staffMap.values.none { it.displayName.equals(name, ignoreCase = true) }) {
                    staffMap[id] = com.example.data.model.StaffMember(staffId = id, displayName = name, role = "Cashier")
                }
            }
        }

        staffMap.values.toList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allCustomers: StateFlow<List<CustomerEntity>> = repository.allCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Customer Loyalty Program (Workstream B) ---
    val loyaltySettings: StateFlow<LoyaltySettingsEntity> = repository.loyaltySettings
        .map { it ?: LoyaltySettingsEntity() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LoyaltySettingsEntity())
    val allLoyaltyTransactions: StateFlow<List<LoyaltyTransactionEntity>> = repository.allLoyaltyTransactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val selectedLoyaltyCustomer = MutableStateFlow<CustomerEntity?>(null)
    val lastAwardedLoyaltyPoints = MutableStateFlow<Int?>(null)

    val selectedLedgerCustomerId = MutableStateFlow("")
    val selectedLedgerCustomer = MutableStateFlow("")

    val customerLedgerState: StateFlow<CustomerLedgerSummary> = combine(
        selectedLedgerCustomerId,
        selectedLedgerCustomer,
        allCustomers,
        sales,
        customerPayments
    ) { targetId, targetName, custList, allSales, allPayments ->
        val matchedCustomer = custList.firstOrNull { it.id == targetId && targetId.isNotBlank() }
            ?: custList.firstOrNull { it.name.equals(targetName, ignoreCase = true) && targetName.isNotBlank() }
            ?: custList.firstOrNull()
        val effectiveId = matchedCustomer?.id ?: targetId
        val effectiveName = matchedCustomer?.name ?: targetName
        val effectivePhone = matchedCustomer?.phone ?: ""
        CustomerLedgerEngine.calculateCustomerLedger(
            customerId = effectiveId,
            customerName = effectiveName,
            customerMobile = effectivePhone,
            sales = allSales,
            payments = allPayments
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        CustomerLedgerSummary(
            customerId = "",
            customerName = "",
            totalBillsCount = 0,
            outstandingBalance = 0.0,
            totalBilledAmount = 0.0,
            totalPaidAmount = 0.0,
            ledgerItems = emptyList()
        )
    )

    val allCreditOverviews: StateFlow<List<CustomerCreditOverview>> = combine(
        allCustomers,
        sales,
        customerPayments
    ) { custList, allSales, allPayments ->
        CustomerLedgerEngine.calculateAllCustomerOverviews(custList, allSales, allPayments)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    fun selectLedgerCustomer(customerName: String) {
        selectedLedgerCustomer.value = customerName
        val matched = allCustomers.value.firstOrNull { it.name.equals(customerName, ignoreCase = true) }
        if (matched != null) {
            selectedLedgerCustomerId.value = matched.id
        }
    }

    fun selectLedgerCustomer(customerId: String, customerName: String) {
        selectedLedgerCustomerId.value = customerId
        if (customerName.isNotBlank()) {
            selectedLedgerCustomer.value = customerName
        }
    }

    fun insertCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.insertCustomer(customer)
        }
    }

    fun receiveCustomerPayment(
        customerName: String,
        amount: Double,
        paymentMethod: String,
        receivedBy: String,
        notes: String = "",
        referenceBill: String = "",
        customerId: String = "",
        allocationType: String = "AUTO",
        allocatedBillsJson: String = "",
        onResult: (Boolean, CustomerPaymentEntity?, String?) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            val matched = allCustomers.value.firstOrNull { it.id == customerId && customerId.isNotBlank() }
                ?: allCustomers.value.firstOrNull { it.name.equals(customerName, ignoreCase = true) }
            val effId = matched?.id ?: customerId
            val result = repository.recordCustomerPayment(
                customerId = effId,
                customerName = customerName,
                amount = amount,
                paymentMethod = paymentMethod,
                receivedBy = receivedBy,
                notes = notes,
                referenceBillNumber = referenceBill,
                allocationType = allocationType,
                allocatedBillsJson = allocatedBillsJson
            )
            result.onSuccess { entity ->
                val curr = settings.value.currencySymbol
                showCustomSnackbar("Payment of $curr$amount received from $customerName")
                onResult(true, entity, null)
            }.onFailure { err ->
                val errorMsg = err.message ?: "Failed to record payment"
                showCustomSnackbar(errorMsg)
                onResult(false, null, errorMsg)
            }
        }
    }

    fun reverseCustomerPayment(
        paymentId: Long,
        reversedBy: String,
        reason: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val result = repository.reverseCustomerPayment(
                paymentId = paymentId,
                reversedBy = reversedBy,
                reversalReason = reason
            )
            result.onSuccess {
                showCustomSnackbar("Payment reversed. Outstanding balance updated.")
                onResult(true, null)
            }.onFailure { err ->
                val errorMsg = err.message ?: "Failed to reverse payment"
                showCustomSnackbar(errorMsg)
                onResult(false, errorMsg)
            }
        }
    }

    fun recordDirectCreditBill(
        customerName: String,
        amount: Double,
        billNumber: String,
        notes: String = "",
        cashierName: String = "Owner",
        customerId: String = "",
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            try {
                val matched = allCustomers.value.firstOrNull { it.id == customerId && customerId.isNotBlank() }
                    ?: allCustomers.value.firstOrNull { it.name.equals(customerName, ignoreCase = true) }
                val effId = matched?.id ?: customerId
                repository.recordDirectCreditBill(
                    customerId = effId,
                    customerName = customerName,
                    amount = amount,
                    billNumber = billNumber,
                    notes = notes,
                    cashierName = cashierName
                )
                showCustomSnackbar("Credit bill #$billNumber recorded for $customerName")
                onResult(true, null)
            } catch (e: Exception) {
                showCustomSnackbar("Error recording credit bill: ${e.message}")
                onResult(false, e.message)
            }
        }
    }

    // Order Course Rows / Tabs State (T1, T2, T3)
    private val _orderRows = MutableStateFlow<List<OrderCourseRow>>(
        listOf(
            OrderCourseRow(id = "T1", label = "Table 1", subtitle = "0 items | ₹0", note = ""),
            OrderCourseRow(id = "T2", label = "Table 2", subtitle = "0 items | ₹0", note = ""),
            OrderCourseRow(id = "T3", label = "Table 3", subtitle = "0 items | ₹0", note = "")
        )
    )
    val orderRows: StateFlow<List<OrderCourseRow>> = _orderRows.asStateFlow()

    private val _activeRowId = MutableStateFlow("T1")
    val activeRowId: StateFlow<String> = _activeRowId.asStateFlow()

    private val _orderType = MutableStateFlow("Dine In")
    val orderType: StateFlow<String> = _orderType.asStateFlow()

    private val _selectedTable = MutableStateFlow("T1")
    val selectedTable: StateFlow<String> = _selectedTable.asStateFlow()

    private val _showOnlyFavorites = MutableStateFlow(false)
    val showOnlyFavorites: StateFlow<Boolean> = _showOnlyFavorites.asStateFlow()

    // POS Screen State
    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _posSearchQuery = MutableStateFlow("")
    val posSearchQuery: StateFlow<String> = _posSearchQuery.asStateFlow()

    private val _selectedPosCategory = MutableStateFlow("All")
    val selectedPosCategory: StateFlow<String> = _selectedPosCategory.asStateFlow()

    private val _selectedPosSubcategoryId = MutableStateFlow<String?>(null)
    val selectedPosSubcategoryId: StateFlow<String?> = _selectedPosSubcategoryId.asStateFlow()

    private val _checkoutState = MutableStateFlow(CheckoutState())
    val checkoutState: StateFlow<CheckoutState> = _checkoutState.asStateFlow()

    // Barcode scanner modal visibility
    private val _showBarcodeScanner = MutableStateFlow(false)
    val showBarcodeScanner: StateFlow<Boolean> = _showBarcodeScanner.asStateFlow()

    // Products Screen State & Navigation
    private val _catalogScreenState = MutableStateFlow(CatalogScreenState.LIST)
    val catalogScreenState: StateFlow<CatalogScreenState> = _catalogScreenState.asStateFlow()

    private val _selectedProduct = MutableStateFlow<ProductEntity?>(null)
    val selectedProduct: StateFlow<ProductEntity?> = _selectedProduct.asStateFlow()

    private val _productSearchQuery = MutableStateFlow("")
    val productSearchQuery: StateFlow<String> = _productSearchQuery.asStateFlow()

    private val _productCategoryFilter = MutableStateFlow("All")
    val productCategoryFilter: StateFlow<String> = _productCategoryFilter.asStateFlow()

    private val _productStockFilter = MutableStateFlow("All") // All, In Stock, Low Stock, Out of Stock, Active, Inactive
    val productStockFilter: StateFlow<String> = _productStockFilter.asStateFlow()

    // Sales Screen State
    private val _salesSearchQuery = MutableStateFlow("")
    val salesSearchQuery: StateFlow<String> = _salesSearchQuery.asStateFlow()

    private val _selectedSaleDetail = MutableStateFlow<SaleWithItems?>(null)
    val selectedSaleDetail: StateFlow<SaleWithItems?> = _selectedSaleDetail.asStateFlow()

    private val _selectedSaleOverlayMode = MutableStateFlow(InvoiceOverlayMode.INVOICE)
    val selectedSaleOverlayMode: StateFlow<InvoiceOverlayMode> = _selectedSaleOverlayMode.asStateFlow()

    // Reports Screen State
    private val _reportTimeframe = MutableStateFlow(ReportTimeframe.THIS_WEEK)
    val reportTimeframe: StateFlow<ReportTimeframe> = _reportTimeframe.asStateFlow()

    private val _reportsOverviewResetTrigger = MutableStateFlow(0)
    val reportsOverviewResetTrigger: StateFlow<Int> = _reportsOverviewResetTrigger.asStateFlow()

    fun resetReportsToOverview() {
        _reportsOverviewResetTrigger.value += 1
    }

    // User message banner / toast
    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        runStartupInitialization()
    }

    fun retryStartupInitialization() {
        _startupReadinessState.value = StartupReadinessState.Loading
        runStartupInitialization()
    }

    fun continuePastStartupError() {
        _startupReadinessState.value = StartupReadinessState.Ready(
            onboardingCompleted = settings.value.onboardingCompleted
        )
    }

    private fun runStartupInitialization() {
        viewModelScope.launch {
            try {
                val existingSettings = repository.getStoreSettingsDirect()
                if (existingSettings != null) {
                    _startupReadinessState.value = StartupReadinessState.Ready(
                        onboardingCompleted = existingSettings.onboardingCompleted
                    )
                    repository.initializeDefaultDataIfEmpty()
                } else {
                    repository.initializeDefaultDataIfEmpty()
                    val persistedSettings = repository.getStoreSettingsDirect() ?: settings.value
                    _startupReadinessState.value = StartupReadinessState.Ready(
                        onboardingCompleted = persistedSettings.onboardingCompleted
                    )
                }
            } catch (e: Exception) {
                android.util.Log.e("PosViewModel", "Error in initializeDefaultDataIfEmpty", e)
                _startupReadinessState.value = StartupReadinessState.Error(
                    message = e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Could not load local store settings. Tap Retry or Continue offline."
                )
            }
        }
    }

    // --- Inventory & Recipe Stock Calculations ---

    fun parseRecipeIngredients(json: String): List<com.example.data.model.ProductIngredient> {
        if (json.isBlank()) return emptyList()
        return try {
            json.split(";;").mapNotNull { entry ->
                val parts = entry.split("||")
                if (parts.size >= 4) {
                    com.example.data.model.ProductIngredient(
                        rawMaterialId = parts[0],
                        name = parts[1],
                        quantity = parts[2].toDoubleOrNull() ?: 1.0,
                        unit = parts[3],
                        iconType = if (parts.size > 4) parts[4] else "powder",
                        colorHex = if (parts.size > 5) parts[5] else "#92400E"
                    )
                } else null
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun getCalculatedAvailability(product: ProductEntity, rawMaterialList: List<RawMaterialEntity> = rawMaterials.value): Int {
        if (!product.useRawMaterials || product.rawMaterialsJson.isBlank()) return 0
        val ingredients = parseRecipeIngredients(product.rawMaterialsJson)
        if (ingredients.isEmpty()) return 0
        var minPortions = Int.MAX_VALUE
        for (ing in ingredients) {
            val raw = rawMaterialList.find { it.id == ing.rawMaterialId || it.name.equals(ing.name, ignoreCase = true) }
            if (raw == null) {
                return 0
            }
            val convertedRequired = com.example.data.util.UnitConversionEngine.convert(
                quantity = ing.quantity,
                fromUnit = ing.unit,
                toUnit = raw.unit
            ) ?: ing.quantity
            if (convertedRequired <= 0) continue
            val portions = (raw.currentStock / convertedRequired).toInt()
            if (portions < minPortions) {
                minPortions = portions
            }
        }
        return if (minPortions == Int.MAX_VALUE) 0 else minPortions.coerceAtLeast(0)
    }

    fun getEffectiveStock(product: ProductEntity, rawMaterialList: List<RawMaterialEntity> = rawMaterials.value): Int {
        if (!product.trackInventory) return Int.MAX_VALUE
        if (product.hasVariants) {
            val activeVars = productVariants.value.filter { it.productId == product.id && it.isActive }
            if (activeVars.isNotEmpty()) {
                return activeVars.sumOf { it.stockQuantity.coerceAtLeast(0) }
            }
        }
        val eval = com.example.data.repository.ProductStockModeEngine.evaluateAvailability(
            product = product,
            rawMaterials = rawMaterialList,
            storeTrackStock = settings.value.trackProductStock,
            storeAllowOutOfStock = settings.value.allowOutOfStockBilling
        )
        return eval.availableUnits
    }

    fun getVariantEffectiveStock(
        product: ProductEntity,
        variant: com.example.data.model.ProductVariantEntity
    ): Int {
        if (!product.trackInventory || !variant.trackInventory) return Int.MAX_VALUE
        return variant.stockQuantity.coerceAtLeast(0)
    }

    fun getActiveVariantsForProduct(productId: Long): List<com.example.data.model.ProductVariantEntity> {
        return productVariants.value.filter { it.productId == productId && it.isActive }
    }

    fun getSubcategoriesForParent(parentCategoryId: String): List<CategoryEntity> {
        if (parentCategoryId.isBlank()) return emptyList()
        return categoryEntities.value
            .filter { it.parentCategoryId == parentCategoryId }
            .sortedBy { it.sortOrder }
    }

    private data class CartLinePricingSnapshot(
        val resolvedPrice: Double,
        val resolvedCost: Double,
        val wholesaleRuleLabel: String,
        val promoDiscountAmount: Double = 0.0,
        val promoRuleLabel: String = "",
        val appliedVoucherCode: String = "",
        val freeBonusQuantity: Int = 0
    )

    private fun resolveCartPricing(
        product: ProductEntity,
        variant: com.example.data.model.ProductVariantEntity?,
        quantity: Int,
        customerId: String = _checkoutState.value.customerId,
        voucherCode: String = _appliedVoucherCode.value
    ): CartLinePricingSnapshot {
        val regularPrice = if (variant != null && variant.sellingPrice > 0.0) variant.sellingPrice else product.sellingPrice
        val effectiveCost = if (variant != null) {
            if (variant.averageCostPrice > 0.0) variant.averageCostPrice else variant.costPrice
        } else {
            product.effectiveCostPrice
        }
        val storeSettings = settings.value
        val productTiers = if (storeSettings.enableWholesalePricing || product.wholesaleEnabled) {
            wholesaleTiers.value.filter { it.productId == product.id && it.isActive }
        } else {
            emptyList()
        }
        val (unitPrice, wholesaleLabel) = if (productTiers.isEmpty()) {
            regularPrice to ""
        } else {
            val resolution = com.example.data.repository.WholesalePricingEngine.resolvePrice(
                product = product,
                variant = variant,
                quantity = quantity,
                customerId = customerId,
                customerName = _checkoutState.value.customerName,
                allTiers = productTiers,
                storeWholesaleEnabled = storeSettings.enableWholesalePricing
            )
            resolution.unitPrice to resolution.ruleLabel
        }

        val promo = com.example.data.repository.PromotionCalculationEngine.resolveLinePromotion(
            productId = product.id,
            unitPrice = unitPrice,
            quantity = quantity,
            allPromotions = productPromotions.value,
            enteredVoucherCode = voucherCode,
            storePromotionsEnabled = storeSettings.enablePromotionsOffers
        )

        return CartLinePricingSnapshot(
            resolvedPrice = unitPrice,
            resolvedCost = effectiveCost,
            wholesaleRuleLabel = wholesaleLabel,
            promoDiscountAmount = promo.discountAmount,
            promoRuleLabel = promo.ruleLabel,
            appliedVoucherCode = promo.appliedVoucherCode,
            freeBonusQuantity = promo.freeBonusQuantity
        )
    }

    fun applyVoucherCode(rawCode: String): com.example.data.repository.VoucherValidationResult {
        val validation = com.example.data.repository.PromotionCalculationEngine.validateVoucherForCart(
            rawCode = rawCode,
            cartItems = _cart.value,
            allPromotions = productPromotions.value,
            storePromotionsEnabled = settings.value.enablePromotionsOffers
        )
        if (validation.isValid) {
            _appliedVoucherCode.value = validation.normalizedCode
            repriceCartLines(
                customerId = _checkoutState.value.customerId,
                voucherCode = validation.normalizedCode
            )
            _snackbarMessage.value = validation.message
        }
        return validation
    }

    fun clearAppliedVoucher() {
        _appliedVoucherCode.value = ""
        repriceCartLines(
            customerId = _checkoutState.value.customerId,
            voucherCode = ""
        )
    }

    private fun repriceCartLines(customerId: String, voucherCode: String) {
        _cart.update { currentCart ->
            currentCart.map { item ->
                val variant = if (item.variantId > 0L) {
                    productVariants.value.firstOrNull { it.id == item.variantId }
                } else null
                val snap = resolveCartPricing(
                    product = item.product,
                    variant = variant,
                    quantity = item.quantity,
                    customerId = customerId,
                    voucherCode = voucherCode
                )
                item.copy(
                    resolvedUnitPrice = snap.resolvedPrice,
                    resolvedUnitCost = snap.resolvedCost,
                    pricingRuleLabel = snap.wholesaleRuleLabel,
                    promoDiscountAmount = snap.promoDiscountAmount,
                    promoRuleLabel = snap.promoRuleLabel,
                    appliedVoucherCode = snap.appliedVoucherCode,
                    freeBonusQuantity = snap.freeBonusQuantity
                )
            }
        }
    }

    fun repriceCartForCustomer(customerId: String, customerName: String = "") {
        _checkoutState.update {
            it.copy(
                customerId = customerId,
                customerName = if (customerName.isNotBlank()) customerName else it.customerName
            )
        }
        repriceCartLines(customerId = customerId, voucherCode = _appliedVoucherCode.value)
    }

    fun getLimitingIngredient(product: ProductEntity, rawMaterialList: List<RawMaterialEntity> = rawMaterials.value): Pair<String, Int>? {
        if (!product.useRawMaterials || product.rawMaterialsJson.isBlank()) return null
        val ingredients = parseRecipeIngredients(product.rawMaterialsJson)
        if (ingredients.isEmpty()) return null
        var minPortions = Int.MAX_VALUE
        var limitingName: String? = null
        for (ing in ingredients) {
            val raw = rawMaterialList.find { it.id == ing.rawMaterialId || it.name.equals(ing.name, ignoreCase = true) }
            val available = raw?.currentStock ?: 0.0
            val convertedRequired = if (raw != null) {
                com.example.data.util.UnitConversionEngine.convert(ing.quantity, ing.unit, raw.unit) ?: ing.quantity
            } else ing.quantity
            if (convertedRequired <= 0) continue
            val portions = (available / convertedRequired).toInt()
            if (portions < minPortions) {
                minPortions = portions
                limitingName = raw?.name ?: ing.name
            }
        }
        return if (limitingName != null && minPortions != Int.MAX_VALUE) Pair(limitingName, minPortions) else null
    }

    fun getEstimatedIngredientCost(product: ProductEntity, rawMaterialList: List<RawMaterialEntity> = rawMaterials.value): Double {
        if (!product.useRawMaterials || product.rawMaterialsJson.isBlank()) return 0.0
        val ingredients = parseRecipeIngredients(product.rawMaterialsJson)
        var totalCost = 0.0
        for (ing in ingredients) {
            val raw = rawMaterialList.find { it.id == ing.rawMaterialId || it.name.equals(ing.name, ignoreCase = true) }
            if (raw != null) {
                val convertedQty = com.example.data.util.UnitConversionEngine.convert(ing.quantity, ing.unit, raw.unit) ?: ing.quantity
                totalCost += convertedQty * raw.unitCost
            }
        }
        return totalCost
    }

    // --- Staff Management Operations (Workstream A) ---
    fun clockInStaff(staffId: String, staffName: String, role: String, date: String = "Today") {
        viewModelScope.launch {
            repository.clockInStaff(staffId, staffName, role, date)
            _snackbarMessage.value = "$staffName clocked in successfully"
        }
    }

    fun clockOutStaff(staffId: String) {
        viewModelScope.launch {
            repository.clockOutStaff(staffId)
            _snackbarMessage.value = "Staff clocked out"
        }
    }

    fun toggleStaffBreak(staffId: String, onBreak: Boolean) {
        viewModelScope.launch {
            repository.toggleStaffBreak(staffId, onBreak)
            _snackbarMessage.value = if (onBreak) "Staff marked On Break" else "Staff active"
        }
    }

    fun addStaff(
        name: String,
        phone: String,
        role: String,
        permissions: List<String>,
        pin: String,
        salary: Double = 24000.0,
        photoUri: String = ""
    ) {
        viewModelScope.launch {
            val id = "STAFF-%03d".format(System.currentTimeMillis() % 1000)
            val resolvedPerms = MarkOsPermissionRegistry.resolveWithDependencies(permissions.toSet())
            val permissionsJson = MarkOsPermissionRegistry.encodeLocalStaffPermissionsJson(resolvedPerms)
            val staff = StaffEntity(
                id = id,
                name = name,
                phone = phone,
                role = role,
                status = "Active",
                permissionsJson = permissionsJson,
                pinHash = pin,
                monthlySalary = salary,
                photoUri = photoUri
            )
            repository.insertStaffMember(staff)
            _snackbarMessage.value = "Staff $name registered successfully"
        }
    }

    fun updateStaff(staff: StaffEntity) {
        viewModelScope.launch {
            repository.updateStaffMember(staff)
        }
    }

    fun updateStaffPermissions(
        staffId: String,
        newRole: String,
        permissions: Set<String>
    ) {
        val existing = staffList.value.firstOrNull { it.id == staffId } ?: return
        viewModelScope.launch {
            val resolved = if (newRole.equals("Owner", ignoreCase = true)) {
                MarkOsPermission.ALL_KEYS
            } else {
                MarkOsPermissionRegistry.resolveWithDependencies(permissions)
            }
            val updated = existing.copy(
                role = newRole,
                permissionsJson = MarkOsPermissionRegistry.encodeLocalStaffPermissionsJson(resolved)
            )
            repository.updateStaffMember(updated)
            _snackbarMessage.value = "Permissions updated for ${existing.name}"
        }
    }

    fun deleteStaff(id: String) {
        viewModelScope.launch {
            repository.deleteStaffMember(id)
            _snackbarMessage.value = "Staff member removed"
        }
    }

    fun recordStaffSalary(staffId: String, staffName: String, month: String, amount: Double, paymentMethod: String, notes: String = "") {
        viewModelScope.launch {
            repository.recordStaffSalaryDisbursement(staffId, staffName, month, amount, paymentMethod, notes)
            _snackbarMessage.value = "Salary payment recorded for $staffName"
        }
    }

    fun recordStaffSalary(staffId: String, amount: Double) {
        val staff = staffList.value.find { it.id == staffId }
        val name = staff?.name ?: "Staff"
        recordStaffSalary(staffId, name, "November 2026", amount, "Cash", "Disbursed via Reports")
    }

    // --- Customer Loyalty Operations (Workstream B) ---
    fun selectLoyaltyCustomer(customer: CustomerEntity?) {
        selectedLoyaltyCustomer.value = customer
        if (customer != null) {
            _checkoutState.update {
                it.copy(
                    customerId = customer.id,
                    customerName = customer.name,
                    customerPhone = customer.phone
                )
            }
        }
    }

    fun saveLoyaltySettings(settings: LoyaltySettingsEntity) {
        viewModelScope.launch {
            repository.saveLoyaltySettings(settings)
        }
    }

    fun enrollCustomerInLoyalty(name: String, phone: String, notes: String = "") {
        viewModelScope.launch {
            val customer = repository.enrollCustomerInLoyalty(name, phone, notes)
            selectLoyaltyCustomer(customer)
            _snackbarMessage.value = "${customer.name} enrolled in Loyalty Program!"
        }
    }

    fun awardLoyaltyPoints(
        saleId: Long?,
        customerId: String,
        customerPhone: String,
        billNumber: String,
        eligibleAmount: Double,
        pointsOverride: Int? = null
    ) {
        viewModelScope.launch {
            val pts = repository.awardLoyaltyPoints(saleId, customerId, customerPhone, billNumber, eligibleAmount, pointsOverride)
            lastAwardedLoyaltyPoints.value = pts
            if (pts > 0) {
                _snackbarMessage.value = "+$pts loyalty points added to account!"
            }
        }
    }

    // --- POS & Cart Actions ---

    fun setShowBarcodeScanner(show: Boolean) {
        _showBarcodeScanner.value = show
    }

    fun handleBarcodeScan(barcode: String) {
        handleBarcodeScanWithResult(barcode)
    }

    /**
     * Resolves a scanned barcode/SKU against active catalog products, checks stock atomically,
     * increments cart quantity by 1, and returns a structured [BarcodeScanOutcome] so the scanner
     * can trigger accurate audio/haptic feedback (POS-001, POS-008).
     */
    fun handleBarcodeScanWithResult(barcode: String): BarcodeScanOutcome {
        val cleanCode = com.example.data.hardware.BarcodeScanStateMachine.normalizeBarcode(barcode)
        if (cleanCode.isEmpty()) return BarcodeScanOutcome.Invalid

        // 1. Check exact variant barcode/SKU first so variant scans resolve immediately without extra clicks
        val matchedVariant = productVariants.value.firstOrNull {
            it.isActive && (
                (it.barcode.isNotBlank() && it.barcode.equals(cleanCode, ignoreCase = true)) ||
                    (it.sku.isNotBlank() && it.sku.equals(cleanCode, ignoreCase = true))
                )
        }
        if (matchedVariant != null) {
            val parentProd = products.value.firstOrNull { it.id == matchedVariant.productId }
            if (parentProd != null) {
                if (!parentProd.isActive) {
                    _snackbarMessage.value = "${parentProd.name} is archived/inactive"
                    return BarcodeScanOutcome.Inactive(parentProd)
                }
                val allowOutOfStock = settings.value.allowOutOfStockBilling || parentProd.allowOutOfStockSale || !settings.value.trackProductStock || !parentProd.trackInventory
                val varStock = getVariantEffectiveStock(parentProd, matchedVariant)
                if (!allowOutOfStock && varStock <= 0) {
                    val msg = "${parentProd.name} (${matchedVariant.variantName}) is currently out of stock!"
                    _snackbarMessage.value = msg
                    return BarcodeScanOutcome.OutOfStock(parentProd, msg)
                }
                val existingQty = _cart.value.firstOrNull {
                    it.product.id == parentProd.id && it.variantId == matchedVariant.id
                }?.quantity ?: 0
                if (!allowOutOfStock && existingQty >= varStock) {
                    val msg = "Cannot exceed available stock ($varStock)!"
                    _snackbarMessage.value = msg
                    return BarcodeScanOutcome.OutOfStock(parentProd, msg)
                }
                addToCart(parentProd, matchedVariant)
                val newQty = existingQty + 1
                _snackbarMessage.value = "Scanned & added: ${parentProd.name} (${matchedVariant.variantName}) (Qty: $newQty)"
                return BarcodeScanOutcome.Added(parentProd, newQty)
            }
        }

        // 2. Fallback to simple product barcode / SKU / productCode lookup
        val matchedProduct = products.value.firstOrNull {
            it.barcode.equals(cleanCode, ignoreCase = true) ||
                it.sku.equals(cleanCode, ignoreCase = true) ||
                (it.productCode.isNotBlank() && it.productCode.equals(cleanCode, ignoreCase = true))
        } ?: run {
            _snackbarMessage.value = "No product found with barcode / SKU '$cleanCode'"
            return BarcodeScanOutcome.NotFound(cleanCode)
        }

        if (!matchedProduct.isActive) {
            _snackbarMessage.value = "${matchedProduct.name} is archived/inactive"
            return BarcodeScanOutcome.Inactive(matchedProduct)
        }

        val allowOutOfStock = settings.value.allowOutOfStockBilling || matchedProduct.allowOutOfStockSale || !settings.value.trackProductStock || !matchedProduct.trackInventory
        val effectiveStock = getEffectiveStock(matchedProduct)
        if (!allowOutOfStock && effectiveStock <= 0) {
            val limiting = getLimitingIngredient(matchedProduct)
            val msg = if (limiting != null && matchedProduct.useRawMaterials) {
                "Out of stock! Low on ${limiting.first}."
            } else {
                "${matchedProduct.name} is currently out of stock!"
            }
            _snackbarMessage.value = msg
            return BarcodeScanOutcome.OutOfStock(matchedProduct, msg)
        }

        val existingQty = _cart.value.firstOrNull {
            it.product.id == matchedProduct.id && it.variantId == 0L
        }?.quantity ?: 0
        if (!allowOutOfStock && existingQty >= effectiveStock) {
            val msg = "Cannot exceed available stock ($effectiveStock)!"
            _snackbarMessage.value = msg
            return BarcodeScanOutcome.OutOfStock(matchedProduct, msg)
        }

        addToCart(matchedProduct, null)
        val outcomeQty = existingQty + 1
        _snackbarMessage.value = "Scanned & added: ${matchedProduct.name} (Qty: $outcomeQty)"
        return BarcodeScanOutcome.Added(matchedProduct, outcomeQty)
    }

    fun setPosSearchQuery(query: String) {
        _posSearchQuery.value = query
    }

    fun setPosCategory(category: String) {
        if (_selectedPosCategory.value != category) {
            _selectedPosSubcategoryId.value = null
        }
        _selectedPosCategory.value = category
    }

    fun setPosSubcategory(subcategoryId: String?) {
        _selectedPosSubcategoryId.value = subcategoryId
    }

    fun renameCategory(
        categoryId: String,
        oldName: String,
        newName: String,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) {
            _snackbarMessage.value = "Category name cannot be empty"
            onResult(false, "Category name cannot be empty")
            return
        }
        if (trimmed.equals("All", ignoreCase = true) || trimmed.equals("Favorites", ignoreCase = true)) {
            _snackbarMessage.value = "Cannot use reserved name '$trimmed'"
            onResult(false, "Cannot use reserved name '$trimmed'")
            return
        }

        viewModelScope.launch {
            val result = repository.renameCategory(categoryId, oldName, trimmed)
            if (result.isSuccess) {
                if (_selectedPosCategory.value.equals(oldName, ignoreCase = true)) {
                    _selectedPosCategory.value = trimmed
                }
                if (_productCategoryFilter.value.equals(oldName, ignoreCase = true)) {
                    _productCategoryFilter.value = trimmed
                }
                _snackbarMessage.value = "Category renamed to '$trimmed'"
                onResult(true, null)
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: "Failed to rename category"
                _snackbarMessage.value = errorMsg
                onResult(false, errorMsg)
            }
        }
    }

    fun saveCategoryOrder(
        orderedCategoryIds: List<String>,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val result = repository.saveCategoryOrder(orderedCategoryIds)
            if (result.isSuccess) {
                _snackbarMessage.value = "Category order updated successfully"
                onResult(true, null)
            } else {
                val errorMsg = result.exceptionOrNull()?.message ?: "Failed to save category order"
                _snackbarMessage.value = errorMsg
                onResult(false, errorMsg)
            }
        }
    }

    fun addToCart(
        product: ProductEntity,
        variant: com.example.data.model.ProductVariantEntity? = null
    ) {
        val storeSettings = settings.value
        val allowOutOfStock = storeSettings.allowOutOfStockBilling ||
            product.allowOutOfStockSale ||
            !storeSettings.trackProductStock ||
            !product.trackInventory ||
            (variant != null && !variant.trackInventory)

        val effectiveStock = if (variant != null) {
            getVariantEffectiveStock(product, variant)
        } else {
            getEffectiveStock(product)
        }

        if (!allowOutOfStock && effectiveStock <= 0) {
            val limiting = getLimitingIngredient(product)
            if (limiting != null && product.useRawMaterials && variant == null) {
                _snackbarMessage.value = "Out of stock! Low on ${limiting.first}."
            } else {
                val label = if (variant != null) "${product.name} (${variant.variantName})" else product.name
                _snackbarMessage.value = "$label is currently out of stock!"
            }
            return
        }

        val targetVarId = variant?.id ?: 0L
        val variantWarrantyText = when {
            variant == null -> ""
            variant.warrantyTerms.isNotBlank() -> variant.warrantyTerms
            variant.hasWarranty && variant.warrantyPeriod > 0 -> "${variant.warrantyPeriod} ${variant.warrantyUnit.lowercase()}"
            else -> ""
        }
        val warrantyText = when {
            variantWarrantyText.isNotBlank() -> variantWarrantyText
            product.hasWarranty -> product.warrantyDisplaySummary
            else -> ""
        }

        _cart.update { currentCart ->
            val existingItem = currentCart.find { it.product.id == product.id && it.variantId == targetVarId }
            if (existingItem != null) {
                val nextQty = existingItem.quantity + 1
                if (!allowOutOfStock && nextQty > effectiveStock) {
                    _snackbarMessage.value = "Cannot exceed available stock ($effectiveStock)!"
                    return@update currentCart
                }
                val snap = resolveCartPricing(product, variant, nextQty)
                currentCart.map {
                    if (it.product.id == product.id && it.variantId == targetVarId) {
                        it.copy(
                            quantity = nextQty,
                            resolvedUnitPrice = snap.resolvedPrice,
                            resolvedUnitCost = snap.resolvedCost,
                            pricingRuleLabel = snap.wholesaleRuleLabel,
                            warrantySnapshot = warrantyText,
                            promoDiscountAmount = snap.promoDiscountAmount,
                            promoRuleLabel = snap.promoRuleLabel,
                            appliedVoucherCode = snap.appliedVoucherCode,
                            freeBonusQuantity = snap.freeBonusQuantity
                        )
                    } else it
                }
            } else {
                val snap = resolveCartPricing(product, variant, 1)
                currentCart + CartItem(
                    product = product,
                    quantity = 1,
                    variantId = targetVarId,
                    variantName = variant?.variantName ?: "",
                    variantSku = variant?.sku ?: "",
                    resolvedUnitPrice = snap.resolvedPrice,
                    resolvedUnitCost = snap.resolvedCost,
                    pricingRuleLabel = snap.wholesaleRuleLabel,
                    warrantySnapshot = warrantyText,
                    promoDiscountAmount = snap.promoDiscountAmount,
                    promoRuleLabel = snap.promoRuleLabel,
                    appliedVoucherCode = snap.appliedVoucherCode,
                    freeBonusQuantity = snap.freeBonusQuantity
                )
            }
        }
    }

    fun updateCartItemQuantity(productId: Long, delta: Int, variantId: Long = 0L) {
        val prod = products.value.find { it.id == productId }
        val variant = if (variantId > 0L) productVariants.value.find { it.id == variantId } else null
        val storeSettings = settings.value
        val allowOutOfStock = prod == null ||
            storeSettings.allowOutOfStockBilling ||
            prod.allowOutOfStockSale ||
            !storeSettings.trackProductStock ||
            !prod.trackInventory ||
            (variant != null && !variant.trackInventory)

        val effectiveStock = when {
            prod != null && variant != null -> getVariantEffectiveStock(prod, variant)
            prod != null -> getEffectiveStock(prod)
            else -> Int.MAX_VALUE
        }

        _cart.update { currentCart ->
            currentCart.mapNotNull { item ->
                if (item.product.id == productId && item.variantId == variantId) {
                    val newQty = item.quantity + delta
                    if (newQty <= 0) null
                    else if (!allowOutOfStock && newQty > effectiveStock) {
                        _snackbarMessage.value = "Max stock available is $effectiveStock"
                        item
                    } else {
                        val snap = resolveCartPricing(item.product, variant, newQty)
                        item.copy(
                            quantity = newQty,
                            resolvedUnitPrice = snap.resolvedPrice,
                            resolvedUnitCost = snap.resolvedCost,
                            pricingRuleLabel = snap.wholesaleRuleLabel,
                            promoDiscountAmount = snap.promoDiscountAmount,
                            promoRuleLabel = snap.promoRuleLabel,
                            appliedVoucherCode = snap.appliedVoucherCode,
                            freeBonusQuantity = snap.freeBonusQuantity
                        )
                    }
                } else item
            }
        }
    }

    /**
     * Direct quantity setter used by manual numeric cart quantity entry (POS-007).
     * Sets an exact quantity (or removes the item when targetQuantity == 0) while enforcing stock bounds.
     */
    fun setCartItemQuantity(productId: Long, targetQuantity: Int, variantId: Long = 0L): Boolean {
        if (targetQuantity < 0) {
            _snackbarMessage.value = "Quantity cannot be negative"
            return false
        }
        val prod = products.value.find { it.id == productId }
        val variant = if (variantId > 0L) productVariants.value.find { it.id == variantId } else null
        val storeSettings = settings.value
        val allowOutOfStock = prod == null ||
            storeSettings.allowOutOfStockBilling ||
            prod.allowOutOfStockSale ||
            !storeSettings.trackProductStock ||
            !prod.trackInventory ||
            (variant != null && !variant.trackInventory)

        val effectiveStock = when {
            prod != null && variant != null -> getVariantEffectiveStock(prod, variant)
            prod != null -> getEffectiveStock(prod)
            else -> Int.MAX_VALUE
        }
        if (!allowOutOfStock && targetQuantity > effectiveStock) {
            _snackbarMessage.value = "Only $effectiveStock available in stock"
            return false
        }
        _cart.update { currentCart ->
            if (targetQuantity == 0) {
                currentCart.filterNot { it.product.id == productId && it.variantId == variantId }
            } else {
                val exists = currentCart.any { it.product.id == productId && it.variantId == variantId }
                if (exists) {
                    currentCart.map { item ->
                        if (item.product.id == productId && item.variantId == variantId) {
                            val snap = resolveCartPricing(item.product, variant, targetQuantity)
                            item.copy(
                                quantity = targetQuantity,
                                resolvedUnitPrice = snap.resolvedPrice,
                                resolvedUnitCost = snap.resolvedCost,
                                pricingRuleLabel = snap.wholesaleRuleLabel,
                                promoDiscountAmount = snap.promoDiscountAmount,
                                promoRuleLabel = snap.promoRuleLabel,
                                appliedVoucherCode = snap.appliedVoucherCode,
                                freeBonusQuantity = snap.freeBonusQuantity
                            )
                        } else item
                    }
                } else if (prod != null) {
                    val snap = resolveCartPricing(prod, variant, targetQuantity)
                    currentCart + CartItem(
                        product = prod,
                        quantity = targetQuantity,
                        variantId = variantId,
                        variantName = variant?.variantName ?: "",
                        variantSku = variant?.sku ?: "",
                        resolvedUnitPrice = snap.resolvedPrice,
                        resolvedUnitCost = snap.resolvedCost,
                        pricingRuleLabel = snap.wholesaleRuleLabel,
                        promoDiscountAmount = snap.promoDiscountAmount,
                        promoRuleLabel = snap.promoRuleLabel,
                        appliedVoucherCode = snap.appliedVoucherCode,
                        freeBonusQuantity = snap.freeBonusQuantity
                    )
                } else {
                    currentCart
                }
            }
        }
        return true
    }

    fun updateCartItemDetails(
        productId: Long,
        quantity: Int,
        discountPercent: Double,
        itemNote: String,
        variantId: Long = 0L
    ) {
        val variant = if (variantId > 0L) productVariants.value.find { it.id == variantId } else null
        _cart.update { currentCart ->
            currentCart.mapNotNull { item ->
                if (item.product.id == productId && item.variantId == variantId) {
                    if (quantity <= 0) null
                    else {
                        val storeSettings = settings.value
                        val allowOut = storeSettings.allowOutOfStockBilling || item.product.allowOutOfStockSale || !item.product.trackInventory
                        val maxQty = if (allowOut) quantity else {
                            if (variant != null) variant.stockQuantity.coerceAtLeast(1)
                            else getEffectiveStock(item.product).coerceAtLeast(1)
                        }
                        val finalQty = quantity.coerceAtMost(maxQty)
                        val snap = resolveCartPricing(item.product, variant, finalQty)
                        item.copy(
                            quantity = finalQty,
                            customDiscountPercent = discountPercent.coerceIn(0.0, 100.0),
                            itemNote = itemNote,
                            resolvedUnitPrice = snap.resolvedPrice,
                            resolvedUnitCost = snap.resolvedCost,
                            pricingRuleLabel = snap.wholesaleRuleLabel,
                            promoDiscountAmount = snap.promoDiscountAmount,
                            promoRuleLabel = snap.promoRuleLabel,
                            appliedVoucherCode = snap.appliedVoucherCode,
                            freeBonusQuantity = snap.freeBonusQuantity
                        )
                    }
                } else item
            }
        }
    }

    fun removeCartItem(productId: Long, variantId: Long = 0L) {
        _cart.update { currentList ->
            currentList.filterNot { it.product.id == productId && it.variantId == variantId }
        }
    }

    fun toggleShowOnlyFavorites() {
        _showOnlyFavorites.update { !it }
    }

    fun toggleProductFavorite(product: ProductEntity) {
        viewModelScope.launch {
            repository.toggleProductFavorite(product.id, !product.isFavorite)
        }
    }

    fun setOrderType(type: String) {
        _orderType.value = type
    }

    fun setSelectedTable(table: String) {
        _selectedTable.value = table
    }

    fun selectOrderRow(rowId: String) {
        // Save current cart into current active row
        val currentActive = _activeRowId.value
        val currentCart = _cart.value
        _orderRows.update { rows ->
            rows.map { row ->
                if (row.id == currentActive) {
                    val itemCount = currentCart.sumOf { it.quantity }
                    val itemTotal = currentCart.sumOf { it.totalPrice }
                    row.copy(
                        items = currentCart,
                        subtitle = if (itemCount > 0) "$itemCount items | ₹${itemTotal.toInt()}" else "0 items | ₹0"
                    )
                } else row
            }
        }
        _activeRowId.value = rowId
        val targetRow = _orderRows.value.find { it.id == rowId }
        _cart.value = targetRow?.items ?: emptyList()
    }

    fun addOrderRow(customLabel: String = "") {
        val currentRows = _orderRows.value
        val nextIndex = currentRows.size + 1
        val newId = "T$nextIndex"
        val label = if (customLabel.isNotBlank()) customLabel else "Course $nextIndex"
        val newRow = OrderCourseRow(id = newId, label = label, subtitle = "0 items | ₹0", note = "")
        _orderRows.value = currentRows + newRow
        selectOrderRow(newId)
        _snackbarMessage.value = "Added new row $newId ($label)"
    }

    fun setRowNote(rowId: String, note: String) {
        _orderRows.update { rows ->
            rows.map { if (it.id == rowId) it.copy(note = note) else it }
        }
    }

    fun clearActiveRow() {
        _cart.value = emptyList()
        val currentActive = _activeRowId.value
        _orderRows.update { rows ->
            rows.map { if (it.id == currentActive) it.copy(items = emptyList(), subtitle = "0 items | ₹0") else it }
        }
        _snackbarMessage.value = "Cleared items from $currentActive"
    }

    fun moveActiveRowTo(targetRowId: String) {
        val currentCart = _cart.value
        if (currentCart.isEmpty()) {
            _snackbarMessage.value = "No items to move!"
            return
        }
        val currentActive = _activeRowId.value
        _orderRows.update { rows ->
            rows.map { row ->
                when (row.id) {
                    currentActive -> row.copy(items = emptyList(), subtitle = "0 items | ₹0")
                    targetRowId -> {
                        val combined = row.items + currentCart
                        val itemCount = combined.sumOf { it.quantity }
                        val itemTotal = combined.sumOf { it.totalPrice }
                        row.copy(items = combined, subtitle = "$itemCount items | ₹${itemTotal.toInt()}")
                    }
                    else -> row
                }
            }
        }
        selectOrderRow(targetRowId)
        _snackbarMessage.value = "Moved items from $currentActive to $targetRowId"
    }

    fun renameOrderSlot(slotId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) return
        _orderRows.update { rows ->
            rows.map { if (it.id == slotId) it.copy(label = trimmed) else it }
        }
        _snackbarMessage.value = "Slot renamed to '$trimmed'"
    }

    fun deleteOrderSlot(slotId: String) {
        val currentRows = _orderRows.value
        if (currentRows.size <= 1) {
            _snackbarMessage.value = "Cannot delete the only remaining slot"
            return
        }
        val targetSlot = currentRows.find { it.id == slotId }
        val updatedRows = currentRows.filter { it.id != slotId }
        _orderRows.value = updatedRows
        if (_activeRowId.value == slotId) {
            val nextSlot = updatedRows.first()
            _activeRowId.value = nextSlot.id
            _cart.value = nextSlot.items
        }
        _snackbarMessage.value = "Slot '${targetSlot?.label ?: slotId}' deleted"
    }

    fun toggleSlotLock(slotId: String) {
        _orderRows.update { rows ->
            rows.map { if (it.id == slotId) it.copy(isLocked = !it.isLocked) else it }
        }
        val isNowLocked = _orderRows.value.find { it.id == slotId }?.isLocked == true
        _snackbarMessage.value = if (isNowLocked) "Slot locked" else "Slot unlocked"
    }

    fun lockAllSlots(lock: Boolean = true) {
        _orderRows.update { rows ->
            rows.map { it.copy(isLocked = lock) }
        }
        _snackbarMessage.value = if (lock) "All slots locked as permanent tables" else "All slots unlocked"
    }

    fun clearSlotItems(slotId: String) {
        _orderRows.update { rows ->
            rows.map { if (it.id == slotId) it.copy(items = emptyList(), subtitle = "0 items | ₹0") else it }
        }
        if (_activeRowId.value == slotId) {
            _cart.value = emptyList()
        }
        _snackbarMessage.value = "Cleared items from slot"
    }

    fun moveSlotItems(fromSlotId: String, toSlotId: String) {
        if (fromSlotId == toSlotId) return
        val currentRows = _orderRows.value
        val sourceRow = currentRows.find { it.id == fromSlotId } ?: return
        val targetRow = currentRows.find { it.id == toSlotId } ?: return
        val sourceItems = if (_activeRowId.value == fromSlotId) _cart.value else sourceRow.items
        if (sourceItems.isEmpty()) {
            _snackbarMessage.value = "No items to move!"
            return
        }

        _orderRows.update { rows ->
            rows.map { row ->
                when (row.id) {
                    fromSlotId -> row.copy(items = emptyList(), subtitle = "0 items | ₹0")
                    toSlotId -> {
                        val combined = row.items + sourceItems
                        val count = combined.sumOf { it.quantity }
                        val total = combined.sumOf { it.totalPrice }
                        row.copy(items = combined, subtitle = "$count items | ₹${total.toInt()}")
                    }
                    else -> row
                }
            }
        }
        if (_activeRowId.value == fromSlotId) {
            _cart.value = emptyList()
        }
        selectOrderRow(toSlotId)
        _snackbarMessage.value = "Moved items from ${sourceRow.label} to ${targetRow.label}"
    }

    fun addOrderSlot(customLabel: String = "") {
        val currentRows = _orderRows.value
        val nextNum = currentRows.size + 1
        val newId = "T$nextNum"
        val label = if (customLabel.isNotBlank()) customLabel.trim() else "T$nextNum"
        val defaultLocked = settings.value.lockSlotsByDefault
        val newRow = OrderCourseRow(id = newId, label = label, subtitle = "0 items | ₹0", note = "", isLocked = defaultLocked)
        _orderRows.value = currentRows + newRow
        selectOrderRow(newId)
        _snackbarMessage.value = "Added slot $label"
    }

    fun resetOrderSlotsToDefault() {
        val defaultName = settings.value.defaultFirstSlotName.ifBlank { "T1" }
        val defaultLocked = settings.value.lockSlotsByDefault
        _orderRows.value = listOf(
            OrderCourseRow(id = defaultName, label = defaultName, subtitle = "0 items | ₹0", note = "", isLocked = defaultLocked)
        )
        _activeRowId.value = defaultName
        _cart.value = emptyList()
        _snackbarMessage.value = "Order slots reset to default ($defaultName)"
    }

    fun updateOrderManagementSettings(
        enabled: Boolean,
        defaultFirstSlotName: String,
        slotBehaviour: String,
        allowRenaming: Boolean,
        allowDelete: Boolean,
        lockSlotsByDefault: Boolean = false
    ) {
        viewModelScope.launch {
            val current = settings.value
            val firstSlotName = defaultFirstSlotName.trim().ifBlank { "T1" }
            val updated = current.copy(
                orderManagementEnabled = enabled,
                defaultFirstSlotName = firstSlotName,
                slotBehaviourAfterBilling = slotBehaviour,
                allowRenamingSlots = allowRenaming,
                allowDeleteSlot = allowDelete,
                lockSlotsByDefault = lockSlotsByDefault
            )
            repository.updateSettings(updated)

            // If slots are empty, update the first slot label to match defaultFirstSlotName
            val currentSlots = _orderRows.value
            if (currentSlots.size == 1 && currentSlots.first().items.isEmpty()) {
                _orderRows.value = listOf(
                    currentSlots.first().copy(id = firstSlotName, label = firstSlotName, isLocked = lockSlotsByDefault)
                )
                _activeRowId.value = firstSlotName
            }
            _snackbarMessage.value = "Order Management settings saved"
        }
    }

    fun addCustomProduct(name: String, price: Double, category: String = "Custom") {
        if (name.isBlank() || price <= 0.0) return
        val customProduct = ProductEntity(
            sku = "CUST-%04d".format((System.currentTimeMillis() % 10000)),
            name = name.trim(),
            category = category,
            sellingPrice = price,
            stockQuantity = 999,
            isActive = true
        )
        addToCart(customProduct)
        _snackbarMessage.value = "Added $name to cart"
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    /**
     * Clears transient in-memory POS workspace state upon explicit Logout so no active cart,
     * receipt overlay, checkout form, tutorial step, or report sub-view lingers across sessions.
     * Local Room records remain safely stored and isolated.
     */
    fun resetActiveSessionForLogout() {
        _cart.value = emptyList()
        _checkoutState.value = CheckoutState()
        _selectedSaleDetail.value = null
        _activeTutorialStep.value = null
        _snackbarMessage.value = null
        resetReportsToOverview()
        resetOrderSlotsToDefault()
        resetExpenseFilters()
    }

    fun setCheckoutPaymentMethod(method: String) {
        _checkoutState.update { it.copy(selectedPaymentMethod = method) }
    }

    fun setAmountTenderedText(text: String) {
        _checkoutState.update { it.copy(amountTenderedText = text) }
    }

    fun setOrderDiscountPercent(percent: Double) {
        _checkoutState.update { it.copy(discountPercent = percent) }
    }

    fun setCustomerInfo(name: String, note: String, gstin: String = "", placeOfSupply: String = "") {
        _checkoutState.update {
            it.copy(
                customerName = name,
                customerNote = note,
                customerGstin = gstin,
                placeOfSupplyState = placeOfSupply
            )
        }
    }

    fun setCheckoutCustomer(id: String, name: String, phone: String = "") {
        _checkoutState.update {
            it.copy(
                customerId = id,
                customerName = name,
                customerPhone = phone
            )
        }
    }

    fun setCustomerGstin(gstin: String) {
        _checkoutState.update { it.copy(customerGstin = gstin) }
    }

    fun setPlaceOfSupply(placeOfSupply: String) {
        _checkoutState.update { it.copy(placeOfSupplyState = placeOfSupply) }
    }

    fun setGstPeriod(period: GstReportingPeriod) {
        selectedGstPeriod.value = period
    }

    fun setGstTab(tab: GstTab) {
        selectedGstTab.value = tab
    }

    fun recordPurchase(purchase: com.example.data.model.PurchaseEntity) {
        viewModelScope.launch {
            repository.recordPurchase(purchase)
            _snackbarMessage.value = "Recorded Purchase #${purchase.purchaseNumber}"
        }
    }

    fun recordCreditDebitNote(note: com.example.data.model.CreditDebitNoteEntity) {
        viewModelScope.launch {
            repository.recordCreditDebitNote(note)
            _snackbarMessage.value = "Recorded ${note.noteType} #${note.noteNumber}"
        }
    }

    fun updatePurchaseItcEligibility(purchaseId: Long, itcEligibility: String) {
        viewModelScope.launch {
            repository.updatePurchaseItcEligibility(purchaseId, itcEligibility)
            _snackbarMessage.value = "Updated ITC eligibility to $itcEligibility"
        }
    }

    private fun calculatePeriodBounds(period: GstReportingPeriod): Pair<Long, Long> {
        val cal = Calendar.getInstance()
        val now = System.currentTimeMillis()
        return when (period) {
            GstReportingPeriod.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                Pair(cal.timeInMillis, now)
            }
            GstReportingPeriod.YESTERDAY -> {
                cal.add(Calendar.DAY_OF_YEAR, -1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                Pair(start, cal.timeInMillis)
            }
            GstReportingPeriod.THIS_WEEK -> {
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                Pair(cal.timeInMillis, now)
            }
            GstReportingPeriod.THIS_MONTH -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                Pair(cal.timeInMillis, now)
            }
            GstReportingPeriod.LAST_MONTH -> {
                cal.add(Calendar.MONTH, -1)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.DAY_OF_MONTH, cal.getActualMaximum(Calendar.DAY_OF_MONTH))
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                Pair(start, cal.timeInMillis)
            }
            GstReportingPeriod.THIS_QUARTER -> {
                val currentMonth = cal.get(Calendar.MONTH)
                val quarterFirstMonth = (currentMonth / 3) * 3
                cal.set(Calendar.MONTH, quarterFirstMonth)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                Pair(cal.timeInMillis, now)
            }
            GstReportingPeriod.FINANCIAL_YEAR -> {
                val currentMonth = cal.get(Calendar.MONTH)
                val currentYear = cal.get(Calendar.YEAR)
                val startYear = if (currentMonth >= Calendar.APRIL) currentYear else currentYear - 1
                cal.set(Calendar.YEAR, startYear)
                cal.set(Calendar.MONTH, Calendar.APRIL)
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                Pair(cal.timeInMillis, now)
            }
        }
    }

    fun openReceiptDialog(sale: SaleWithItems) {
        _checkoutState.update { it.copy(completedSale = sale, showReceiptDialog = true) }
    }

    fun dismissReceiptDialog() {
        _checkoutState.update { it.copy(showReceiptDialog = false) }
    }

    fun dismissSnackbar() {
        _snackbarMessage.value = null
    }

    fun completeCheckout() {
        if (_isCheckoutInFlight.value) {
            _snackbarMessage.value = "Sale is already being processed..."
            return
        }
        val currentCart = _cart.value
        if (currentCart.isEmpty()) {
            _snackbarMessage.value = "Cart is empty"
            return
        }

        val currentSettings = settings.value
        val subtotal = currentCart.sumOf { it.totalPrice }
        val discountRatio = _checkoutState.value.discountPercent / 100.0
        val discountAmount = subtotal * discountRatio

        val supplierState = com.example.data.util.GstCalculationEngine.extractStateCodeFromGstin(currentSettings.taxId) ?: "27"
        val rawCustName = _checkoutState.value.customerName.trim()
        val custName = rawCustName.ifBlank {
            if (_checkoutState.value.selectedPaymentMethod == "CREDIT") "Credit Customer" else "Walk-in Customer"
        }
        val matchedCustomer = allCustomers.value.firstOrNull { it.id == _checkoutState.value.customerId && _checkoutState.value.customerId.isNotBlank() }
            ?: allCustomers.value.firstOrNull { it.name.equals(custName, ignoreCase = true) }
        val custId = matchedCustomer?.id ?: _checkoutState.value.customerId
        val custPhone = _checkoutState.value.customerPhone.ifBlank { matchedCustomer?.phone ?: "" }
        val effectiveCustId = if (_checkoutState.value.selectedPaymentMethod == "CREDIT" && custId.isBlank() && custName.isNotBlank() && !custName.equals("Walk-in Customer", ignoreCase = true)) {
            "CUST-${1000 + allCustomers.value.size + 1}"
        } else custId
        val custGstin = _checkoutState.value.customerGstin.trim().uppercase()
        val recipientState = com.example.data.util.GstCalculationEngine.extractStateCodeFromGstin(custGstin) ?: ""
        val posState = _checkoutState.value.placeOfSupplyState.ifBlank { recipientState }.ifBlank { supplierState }
        val (supplyType, _) = com.example.data.util.GstCalculationEngine.determineSupplyType(supplierState, recipientState, posState)
        val isUnionTerritory = com.example.data.util.GstCalculationEngine.UNION_TERRITORIES_STATE_CODES.contains(posState)

        val lineCalculations = currentCart.map { item ->
            val pricingMode = if (item.product.isPriceInclusiveTax) {
                com.example.data.model.TaxPricingMode.INCLUSIVE
            } else {
                com.example.data.model.TaxPricingMode.EXCLUSIVE
            }
            val itemDisc = java.math.BigDecimal.valueOf(item.totalPrice * discountRatio).setScale(2, java.math.RoundingMode.HALF_UP)
            val input = com.example.data.model.TaxCalculationInput(
                quantity = item.quantity,
                unitPrice = java.math.BigDecimal.valueOf(item.unitPrice),
                discount = itemDisc,
                pricingMode = pricingMode,
                gstClassification = com.example.data.model.GstClassification.TAXABLE,
                gstRatePercentage = java.math.BigDecimal.valueOf(item.product.taxPercentage),
                cessPercentage = java.math.BigDecimal.ZERO,
                supplyType = supplyType,
                isUnionTerritory = isUnionTerritory
            )
            val res = com.example.data.util.GstCalculationEngine.calculateLineGst(input)
            Pair(item, res)
        }

        val totalGross = lineCalculations.sumOf { it.second.grossValue.toDouble() }
        val totalTaxable = lineCalculations.sumOf { it.second.taxableValue.toDouble() }
        val totalCgst = lineCalculations.sumOf { it.second.cgstAmount.toDouble() }
        val totalSgst = lineCalculations.sumOf { it.second.sgstAmount.toDouble() }
        val totalUtgst = lineCalculations.sumOf { it.second.utgstAmount.toDouble() }
        val totalIgst = lineCalculations.sumOf { it.second.igstAmount.toDouble() }
        val totalCess = lineCalculations.sumOf { it.second.cessAmount.toDouble() }
        val totalTax = lineCalculations.sumOf { it.second.totalTax.toDouble() }
        val totalAmount = lineCalculations.sumOf { it.second.lineTotal.toDouble() }
        val totalCost = currentCart.sumOf { it.totalCost }

        val isB2B = custGstin.isNotBlank()
        val invoiceClass = if (isB2B) "B2B" else "B2C"
        val regStatus = if (isB2B) "REGISTERED" else "UNREGISTERED"

        val tendered = if (_checkoutState.value.selectedPaymentMethod == "CASH") {
            _checkoutState.value.amountTenderedText.toDoubleOrNull() ?: totalAmount
        } else if (_checkoutState.value.selectedPaymentMethod == "CREDIT") {
            0.0
        } else {
            totalAmount
        }

        if (_checkoutState.value.selectedPaymentMethod == "CASH" && tendered < totalAmount - 0.001) {
            _snackbarMessage.value = "Tendered amount is less than total balance!"
            return
        }

        val change = if (_checkoutState.value.selectedPaymentMethod == "CASH") {
            maxOf(0.0, tendered - totalAmount)
        } else {
            0.0
        }

        val receiptNum = "REC-%08d".format((System.currentTimeMillis() % 100000000))
        val saleEntity = SaleEntity(
            receiptNumber = receiptNum,
            timestamp = System.currentTimeMillis(),
            subtotal = totalGross,
            taxRate = if (totalTaxable > 0) (totalTax / totalTaxable) * 100 else 0.0,
            taxAmount = totalTax,
            discountAmount = discountAmount,
            totalAmount = totalAmount,
            totalCost = totalCost,
            paymentMethod = _checkoutState.value.selectedPaymentMethod,
            amountTendered = tendered,
            changeGiven = change,
            status = "COMPLETED",
            customerId = custId,
            customerName = custName,
            customerPhone = custPhone,
            customerNote = _checkoutState.value.customerNote,
            cashierName = currentSettings.cashierName,
            invoiceNumber = receiptNum,
            invoiceDate = System.currentTimeMillis(),
            postingDate = System.currentTimeMillis(),
            financialYear = "2026-2027",
            customerGstin = custGstin,
            customerRegistrationStatus = regStatus,
            supplierStateCode = supplierState,
            recipientStateCode = recipientState,
            placeOfSupplyStateCode = posState,
            supplyType = supplyType.name,
            taxableAmount = totalTaxable,
            cgstAmount = totalCgst,
            sgstAmount = totalSgst,
            utgstAmount = totalUtgst,
            igstAmount = totalIgst,
            cessAmount = totalCess,
            totalTax = totalTax,
            invoiceClassification = invoiceClass,
            taxSnapshotVersion = "V1_CENTRAL",
            taxDataCompleteness = "COMPLETE",
            orderType = _orderType.value,
            tableName = _selectedTable.value
        )

        val saleItems = lineCalculations.map { (item, res) ->
            SaleItemEntity(
                id = 0,
                saleId = 0,
                productId = item.product.id,
                productName = item.displayName,
                category = item.product.category,
                quantity = item.quantity,
                unitPrice = item.unitPrice,
                unitCost = item.effectiveUnitCost,
                totalPrice = res.lineTotal.toDouble(),
                recipeSnapshot = "",
                hsnSac = item.product.hsnCode,
                uqc = item.product.unit,
                gstClassification = "TAXABLE",
                taxRate = item.product.taxPercentage,
                pricingMode = if (item.product.isPriceInclusiveTax) "INCLUSIVE" else "EXCLUSIVE",
                grossValue = res.grossValue.toDouble(),
                itemDiscount = res.discount.toDouble(),
                taxableAmount = res.taxableValue.toDouble(),
                cgstAmount = res.cgstAmount.toDouble(),
                sgstAmount = res.sgstAmount.toDouble(),
                utgstAmount = res.utgstAmount.toDouble(),
                igstAmount = res.igstAmount.toDouble(),
                cessAmount = res.cessAmount.toDouble(),
                totalTax = res.totalTax.toDouble(),
                lineTotal = res.lineTotal.toDouble(),
                variantId = item.variantId,
                variantName = item.variantName,
                pricingRuleApplied = listOf(item.pricingRuleLabel, item.promoRuleLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" | "),
                warrantySummarySnapshot = item.warrantySnapshot
            )
        }

        _isCheckoutInFlight.value = true
        viewModelScope.launch {
            try {
                if (_checkoutState.value.selectedPaymentMethod == "CREDIT" && matchedCustomer == null && custName.isNotBlank() && !custName.equals("Walk-in Customer", ignoreCase = true)) {
                    repository.insertCustomer(CustomerEntity(id = effectiveCustId, name = custName, phone = custPhone))
                }
                val finalSaleEntity = saleEntity.copy(customerId = effectiveCustId, customerName = custName, customerPhone = custPhone)
                val saleId = repository.processSale(finalSaleEntity, saleItems)
                if (finalSaleEntity.paymentMethod.contains("CASH", ignoreCase = true)) {
                    repository.recordCashSaleInActiveSession(finalSaleEntity.totalAmount)
                }
                val completeSaleWithItems = SaleWithItems(
                    sale = finalSaleEntity.copy(id = saleId),
                    items = saleItems.map { it.copy(saleId = saleId) }
                )

                // Post-billing slot handling
                val currentSlotId = _activeRowId.value
                val isOrderMgmt = currentSettings.orderManagementEnabled
                val behaviour = currentSettings.slotBehaviourAfterBilling

                if (isOrderMgmt) {
                    val currentSlot = _orderRows.value.find { it.id == currentSlotId }
                    val isSlotLocked = currentSlot?.isLocked == true || behaviour == "LOCKED"
                    if (!isSlotLocked && behaviour == "AUTO_REMOVE") {
                        val currentSlots = _orderRows.value
                        if (currentSlots.size > 1) {
                            val remainingSlots = currentSlots.filter { it.id != currentSlotId }
                            _orderRows.value = remainingSlots
                            val nextSlot = remainingSlots.first()
                            _activeRowId.value = nextSlot.id
                            _cart.value = nextSlot.items
                        } else {
                            val defaultName = currentSettings.defaultFirstSlotName.ifBlank { "T1" }
                            _orderRows.value = listOf(
                                OrderCourseRow(id = defaultName, label = defaultName, subtitle = "0 items | ₹0", note = "")
                            )
                            _activeRowId.value = defaultName
                            _cart.value = emptyList()
                        }
                    } else {
                        _orderRows.update { rows ->
                            rows.map { row ->
                                if (row.id == currentSlotId) {
                                    row.copy(items = emptyList(), subtitle = "0 items | ₹0")
                                } else row
                            }
                        }
                        _cart.value = emptyList()
                    }
                } else {
                    _cart.value = emptyList()
                }

                _checkoutState.value = CheckoutState(
                    completedSale = completeSaleWithItems,
                    showReceiptDialog = true
                )
                _snackbarMessage.value = "Sale completed successfully! Receipt #$receiptNum"

                // Trigger async ESC/POS thermal printing & optional cash drawer kick (POS-015)
                hardwareManager?.let { hw ->
                    if (saleEntity.paymentMethod.equals("CASH", ignoreCase = true) && hw.state.value.autoKickDrawerOnCash) {
                        hw.kickCashDrawerAsync()
                    }
                    if (hw.state.value.autoPrintReceiptOnCheckout) {
                        hw.printSalesReceiptAsync(
                            storeName = currentSettings.storeName,
                            address = currentSettings.storeAddress,
                            phone = currentSettings.storePhone,
                            receiptNumber = saleEntity.receiptNumber,
                            cashier = currentSettings.cashierName,
                            items = saleItems.map { Triple(it.productName, it.quantity, it.totalPrice) },
                            subtotal = saleEntity.subtotal,
                            tax = saleEntity.taxAmount,
                            discount = saleEntity.discountAmount,
                            total = saleEntity.totalAmount,
                            paymentMethod = saleEntity.paymentMethod,
                            amountTendered = saleEntity.amountTendered,
                            changeGiven = saleEntity.changeGiven,
                            footerMessage = currentSettings.receiptFooter,
                            currencySymbol = currentSettings.currencySymbol,
                            isManualReprint = false
                        )
                    }
                }
            } finally {
                _isCheckoutInFlight.value = false
            }
        }
    }

    fun processUnifiedCheckout(
        orderType: String,
        attendee: String,
        customerName: String,
        customerPhone: String,
        customerId: String,
        paymentMethod: String,
        amountTendered: Double,
        changeGiven: Double,
        calculation: CanonicalBillCalculationResult,
        billNote: String,
        splitAllocations: List<SplitAllocationItem>,
        onResult: (BillCompletionResult) -> Unit
    ) {
        if (_isCheckoutInFlight.value) {
            _snackbarMessage.value = "Bill settlement already in progress..."
            return
        }
        val currentCart = _cart.value
        if (currentCart.isEmpty()) {
            _snackbarMessage.value = "Cart is empty!"
            onResult(
                BillCompletionResult(
                    billNumber = "",
                    isSuccess = false,
                    totalAmount = 0.0,
                    orderType = orderType,
                    attendee = attendee,
                    table = _activeRowId.value,
                    customerName = customerName,
                    customerPhone = customerPhone,
                    paymentSummary = paymentMethod,
                    printSuccess = false,
                    errorMessage = "Cart is empty"
                )
            )
            return
        }

        // POS-009: Enforce strict cash tender validation at ViewModel level too
        if (paymentMethod.equals("CASH", ignoreCase = true)) {
            val cashCalc = com.example.ui.components.CashTenderCalculator.calculate(
                amountDue = calculation.grandTotal,
                amountTendered = amountTendered
            )
            if (cashCalc.isUnderpaid) {
                val msg = "Cash tendered is short by ${com.example.data.util.CurrencyFormatter.formatInr(cashCalc.shortfall, settings.value.currencySymbol)}"
                _snackbarMessage.value = msg
                onResult(
                    BillCompletionResult(
                        billNumber = "",
                        isSuccess = false,
                        totalAmount = calculation.grandTotal,
                        orderType = orderType,
                        attendee = attendee,
                        table = _activeRowId.value,
                        customerName = customerName,
                        customerPhone = customerPhone,
                        paymentSummary = paymentMethod,
                        printSuccess = false,
                        errorMessage = msg
                    )
                )
                return
            }
        }

        val currentSettings = settings.value
        val supplierState = com.example.data.util.GstCalculationEngine.extractStateCodeFromGstin(currentSettings.taxId) ?: "27"
        val rawCustName = customerName.trim()
        val custName = rawCustName.ifBlank {
            if (paymentMethod.contains("CREDIT", ignoreCase = true)) "Credit Customer" else "Walk-in Customer"
        }
        val matchedCustomer = allCustomers.value.firstOrNull { it.id == customerId && customerId.isNotBlank() }
            ?: allCustomers.value.firstOrNull { it.name.equals(custName, ignoreCase = true) }
        val custId = matchedCustomer?.id ?: customerId
        val custPhone = customerPhone.ifBlank { matchedCustomer?.phone ?: "" }
        val effectiveCustId = if (paymentMethod.contains("CREDIT", ignoreCase = true) && custId.isBlank() && custName.isNotBlank() && !custName.equals("Walk-in Customer", ignoreCase = true)) {
            "CUST-${1000 + allCustomers.value.size + 1}"
        } else custId

        val currentSlotId = _activeRowId.value
        val receiptNum = "REC-%08d".format(System.currentTimeMillis() % 100000000)
        val totalCost = currentCart.sumOf { it.totalCost }

        val saleEntity = SaleEntity(
            receiptNumber = receiptNum,
            timestamp = System.currentTimeMillis(),
            subtotal = calculation.subtotal,
            taxRate = calculation.gstRatePercent,
            taxAmount = calculation.totalTax,
            discountAmount = calculation.itemDiscountsTotal + calculation.overallDiscountTotal,
            totalAmount = calculation.grandTotal,
            totalCost = totalCost,
            paymentMethod = paymentMethod,
            amountTendered = amountTendered,
            changeGiven = changeGiven,
            status = "COMPLETED",
            customerId = effectiveCustId,
            customerName = custName,
            customerPhone = custPhone,
            customerNote = billNote,
            cashierName = attendee.ifBlank { currentSettings.cashierName },
            invoiceNumber = receiptNum,
            invoiceDate = System.currentTimeMillis(),
            postingDate = System.currentTimeMillis(),
            financialYear = "2026-2027",
            customerGstin = "",
            customerRegistrationStatus = "UNREGISTERED",
            supplierStateCode = supplierState,
            recipientStateCode = supplierState,
            placeOfSupplyStateCode = supplierState,
            supplyType = "INTRA_STATE",
            taxableAmount = calculation.taxableAmount,
            cgstAmount = calculation.cgstAmount,
            sgstAmount = calculation.sgstAmount,
            utgstAmount = 0.0,
            igstAmount = 0.0,
            cessAmount = 0.0,
            totalTax = calculation.totalTax,
            invoiceClassification = "B2C",
            taxSnapshotVersion = "V1_CENTRAL",
            taxDataCompleteness = "COMPLETE",
            orderType = orderType,
            attendeeName = attendee,
            tableName = currentSlotId
        )

        val saleItems = calculation.lineItems.map { line ->
            SaleItemEntity(
                id = 0,
                saleId = 0,
                productId = line.item.product.id,
                productName = line.item.displayName,
                category = line.item.product.category,
                quantity = line.item.quantity,
                unitPrice = line.effectiveUnitPrice,
                unitCost = line.item.effectiveUnitCost,
                totalPrice = line.lineTotal,
                recipeSnapshot = "",
                hsnSac = line.item.product.hsnCode,
                uqc = line.item.product.unit,
                gstClassification = "TAXABLE",
                taxRate = line.taxRatePercent,
                pricingMode = if (line.item.product.isPriceInclusiveTax) "INCLUSIVE" else "EXCLUSIVE",
                grossValue = line.lineGross,
                itemDiscount = line.itemDiscountAmount,
                taxableAmount = line.taxableAmount,
                cgstAmount = line.cgstAmount,
                sgstAmount = line.sgstAmount,
                utgstAmount = 0.0,
                igstAmount = 0.0,
                cessAmount = 0.0,
                totalTax = line.totalTax,
                lineTotal = line.lineTotal,
                variantId = line.item.variantId,
                variantName = line.item.variantName,
                pricingRuleApplied = listOf(line.item.pricingRuleLabel, line.item.promoRuleLabel)
                    .filter { it.isNotBlank() }
                    .joinToString(" | "),
                warrantySummarySnapshot = line.item.warrantySnapshot
            )
        }

        _isCheckoutInFlight.value = true
        viewModelScope.launch {
            try {
                if (paymentMethod.contains("CREDIT", ignoreCase = true) && matchedCustomer == null && custName.isNotBlank() && !custName.equals("Walk-in Customer", ignoreCase = true)) {
                    repository.insertCustomer(CustomerEntity(id = effectiveCustId, name = custName, phone = custPhone))
                }
                val finalSaleEntity = saleEntity.copy(customerId = effectiveCustId, customerName = custName, customerPhone = custPhone)
                val saleId = repository.processSale(finalSaleEntity, saleItems)

                // POS-009: Record exact net cash amount collected (never over-tendered cash) in cash drawer session
                val netCashCollected = when {
                    splitAllocations.isNotEmpty() -> splitAllocations
                        .filter { it.method == com.example.ui.screens.billing.PaymentMethodType.CASH }
                        .sumOf { it.amount }
                    paymentMethod.equals("CASH", ignoreCase = true) -> calculation.grandTotal
                    else -> 0.0
                }
                if (netCashCollected > 0.001) {
                    repository.recordCashSaleInActiveSession(netCashCollected)
                }

                val completeSaleWithItems = SaleWithItems(
                    sale = finalSaleEntity.copy(id = saleId),
                    items = saleItems.map { it.copy(saleId = saleId) }
                )

                // Post-billing slot handling
                val currentSlotId = _activeRowId.value
                val isOrderMgmt = currentSettings.orderManagementEnabled
                val behaviour = currentSettings.slotBehaviourAfterBilling

                if (isOrderMgmt) {
                    val currentSlot = _orderRows.value.find { it.id == currentSlotId }
                    val isSlotLocked = currentSlot?.isLocked == true || behaviour == "LOCKED"
                    if (!isSlotLocked && behaviour == "AUTO_REMOVE") {
                        val currentSlots = _orderRows.value
                        if (currentSlots.size > 1) {
                            val remainingSlots = currentSlots.filter { it.id != currentSlotId }
                            _orderRows.value = remainingSlots
                            val nextSlot = remainingSlots.first()
                            _activeRowId.value = nextSlot.id
                            _cart.value = nextSlot.items
                        } else {
                            val defaultName = currentSettings.defaultFirstSlotName.ifBlank { "T1" }
                            _orderRows.value = listOf(
                                OrderCourseRow(id = defaultName, label = defaultName, subtitle = "0 items | ₹0", note = "")
                            )
                            _activeRowId.value = defaultName
                            _cart.value = emptyList()
                        }
                    } else {
                        _orderRows.update { rows ->
                            rows.map { row ->
                                if (row.id == currentSlotId) {
                                    row.copy(items = emptyList(), subtitle = "0 items | ₹0")
                                } else row
                            }
                        }
                        _cart.value = emptyList()
                    }
                } else {
                    _cart.value = emptyList()
                }
                _appliedVoucherCode.value = ""

                _checkoutState.value = CheckoutState(
                    completedSale = completeSaleWithItems,
                    showReceiptDialog = false
                )
                _snackbarMessage.value = "Sale completed successfully! Receipt #$receiptNum"

                // POS-002 / POS-015: Honest print result — never report printed=true if printer is disconnected
                var printSuccess = false
                val hw = hardwareManager
                if (hw != null) {
                    if (netCashCollected > 0.001 && hw.state.value.autoKickDrawerOnCash) {
                        hw.kickCashDrawerAsync()
                    }
                    if (hw.state.value.autoPrintReceiptOnCheckout) {
                        val isConnectedThermal = hw.state.value.printerState == com.example.data.hardware.PrinterConnectionState.CONNECTED
                        if (isConnectedThermal) {
                            hw.printSalesReceiptAsync(
                                storeName = currentSettings.storeName,
                                address = currentSettings.storeAddress,
                                phone = currentSettings.storePhone,
                                receiptNumber = saleEntity.receiptNumber,
                                cashier = currentSettings.cashierName,
                                items = saleItems.map { Triple(it.productName, it.quantity, it.totalPrice) },
                                subtotal = saleEntity.subtotal,
                                tax = saleEntity.taxAmount,
                                discount = saleEntity.discountAmount,
                                total = saleEntity.totalAmount,
                                paymentMethod = saleEntity.paymentMethod,
                                amountTendered = saleEntity.amountTendered,
                                changeGiven = saleEntity.changeGiven,
                                footerMessage = currentSettings.receiptFooter,
                                currencySymbol = currentSettings.currencySymbol,
                                isManualReprint = false
                            ) { res ->
                                viewModelScope.launch {
                                    repository.recordPrintJob(
                                        saleId = saleId,
                                        invoiceNumber = receiptNum,
                                        printerName = hw.state.value.selectedPrinter.name,
                                        paperWidthMm = hw.state.value.paperWidth.mm,
                                        status = if (res.success) "PRINTED" else "FAILED",
                                        errorMessage = if (res.success) "" else res.message
                                    )
                                }
                            }
                            printSuccess = true
                        } else {
                            repository.recordPrintJob(
                                saleId = saleId,
                                invoiceNumber = receiptNum,
                                printerName = hw.state.value.selectedPrinter.name,
                                paperWidthMm = hw.state.value.paperWidth.mm,
                                status = "NOT_PRINTED",
                                errorMessage = "Printer not connected at checkout"
                            )
                            printSuccess = false
                        }
                    }
                }

                val paymentSummaryDisplay = if (splitAllocations.isNotEmpty()) {
                    splitAllocations.joinToString(", ") { "${it.method.displayName}: ${com.example.data.util.CurrencyFormatter.formatInr(it.amount, currentSettings.currencySymbol)}" }
                } else {
                    paymentMethod
                }

                // Award loyalty points only on eligible settled sales (never on unpaid Credit bills)
                var awardedPoints = 0
                var newLoyaltyBalance = 0
                val loyaltySet = loyaltySettings.value
                val isFullySettled = !paymentMethod.contains("CREDIT", ignoreCase = true)
                if (loyaltySet.isEnabled && effectiveCustId.isNotBlank() && isFullySettled) {
                    val cust = repository.getCustomerById(effectiveCustId)
                    if (cust != null && cust.loyaltyEnrolled) {
                        val eligible = com.example.data.repository.LoyaltyCalculationEngine.calculateEarnedPoints(
                            billTotal = calculation.grandTotal,
                            settings = loyaltySet
                        )
                        if (eligible > 0) {
                            repository.awardLoyaltyPoints(
                                saleId = saleId,
                                customerId = effectiveCustId,
                                customerPhone = custPhone,
                                billNumber = receiptNum,
                                eligibleAmount = calculation.grandTotal
                            )
                            awardedPoints = eligible
                            newLoyaltyBalance = cust.availablePoints + eligible
                        }
                    }
                }

                onResult(
                    BillCompletionResult(
                        billNumber = receiptNum,
                        isSuccess = true,
                        totalAmount = calculation.grandTotal,
                        orderType = orderType,
                        attendee = attendee,
                        table = currentSlotId,
                        customerName = custName,
                        customerPhone = custPhone,
                        paymentSummary = paymentSummaryDisplay,
                        printSuccess = printSuccess,
                        completedSale = completeSaleWithItems,
                        loyaltyPointsAwarded = awardedPoints,
                        loyaltyNewBalance = newLoyaltyBalance,
                        customerId = effectiveCustId
                    )
                )
            } finally {
                _isCheckoutInFlight.value = false
            }
        }
    }

    // --- Product Management ---

    fun setProductSearchQuery(query: String) {
        _productSearchQuery.value = query
    }

    fun setProductCategoryFilter(category: String) {
        _productCategoryFilter.value = category
    }

    fun setProductStockFilter(filter: String) {
        _productStockFilter.value = filter
    }

    // --- Product Catalog Navigation & Actions ---

    fun navigateToCatalogList() {
        _catalogScreenState.value = CatalogScreenState.LIST
        _selectedProduct.value = null
    }

    fun navigateToAddProduct() {
        _selectedProduct.value = null
        _catalogScreenState.value = CatalogScreenState.ADD
    }

    fun navigateToEditProduct(product: ProductEntity) {
        _selectedProduct.value = product
        _catalogScreenState.value = CatalogScreenState.EDIT
    }

    fun navigateToProductDetails(product: ProductEntity) {
        _selectedProduct.value = product
        _catalogScreenState.value = CatalogScreenState.DETAILS
    }

    fun saveProductEntity(product: ProductEntity) {
        viewModelScope.launch {
            if (product.id == 0L) {
                repository.insertProduct(product)
                _snackbarMessage.value = "Product '${product.name}' added to inventory."
            } else {
                repository.updateProduct(product)
                if (_selectedProduct.value?.id == product.id) {
                    _selectedProduct.value = product
                }
                _snackbarMessage.value = "Product '${product.name}' updated."
            }
            _catalogScreenState.value = CatalogScreenState.LIST
        }
    }

    // --- Product Modernization Operations (Room v19) ---

    fun updateProductSettings(transform: (StoreSettingsEntity) -> StoreSettingsEntity) {
        viewModelScope.launch {
            val updated = transform(settings.value)
            repository.updateSettings(updated)
        }
    }

    fun loadFeatureDependencySummary(onResult: (PosRepository.FeatureDependencySummary) -> Unit) {
        viewModelScope.launch {
            onResult(repository.getFeatureDependencySummary())
        }
    }

    fun createCategory(name: String, onResult: (Result<CategoryEntity>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.createCategory(name)
            res.onSuccess { cat ->
                _snackbarMessage.value = "Category '${cat.name}' created"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to create category"
            }
            onResult(res)
        }
    }

    fun createSubcategory(
        parentCategoryId: String,
        name: String,
        onResult: (Result<CategoryEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.createSubcategory(parentCategoryId, name)
            res.onSuccess { sub ->
                _snackbarMessage.value = "Subcategory '${sub.name}' created"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to create subcategory"
            }
            onResult(res)
        }
    }

    fun deleteCategorySafely(categoryId: String, onResult: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val res = repository.deleteCategorySafely(categoryId)
            res.onSuccess {
                _snackbarMessage.value = "Category deleted"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Cannot delete category"
            }
            onResult(res)
        }
    }

    fun saveProductWithExtensions(
        product: ProductEntity,
        variants: List<com.example.data.model.ProductVariantEntity> = emptyList(),
        wholesaleTiers: List<com.example.data.model.WholesalePriceTierEntity> = emptyList(),
        promotions: List<com.example.data.model.ProductPromotionEntity>? = null,
        stayInCurrentScreen: Boolean = false,
        onResult: (Result<ProductEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveProductWithExtensions(
                product = product,
                variants = variants,
                wholesaleTiers = wholesaleTiers,
                promotions = promotions,
                operatorName = settings.value.cashierName.ifBlank { "Admin" }
            )
            res.onSuccess { saved ->
                if (_selectedProduct.value?.id == saved.id) {
                    _selectedProduct.value = saved
                }
                _snackbarMessage.value = if (product.id == 0L) {
                    "Product '${saved.name}' added to catalogue."
                } else {
                    "Product '${saved.name}' updated."
                }
                if (!stayInCurrentScreen) {
                    _catalogScreenState.value = CatalogScreenState.LIST
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Could not save product"
            }
            onResult(res)
        }
    }

    fun recordCatalogueStockUpdate(
        productId: Long,
        variantId: Long = 0L,
        quantityChange: Int,
        isPurchaseReceipt: Boolean,
        purchaseUnitCost: Double = 0.0,
        adjustmentType: MovementType = MovementType.MANUAL_ADJUSTMENT,
        reason: String = "",
        supplierName: String = "Direct Stock Receipt",
        batchNo: String = "",
        expiryDate: String = "",
        onResult: (Result<PosRepository.CatalogueStockUpdateResult>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.recordCatalogueStockUpdate(
                productId = productId,
                variantId = variantId,
                quantityChange = quantityChange,
                isPurchaseReceipt = isPurchaseReceipt,
                purchaseUnitCost = purchaseUnitCost,
                adjustmentType = adjustmentType,
                reason = reason,
                supplierName = supplierName,
                operatorName = settings.value.cashierName.ifBlank { "Admin" },
                batchNo = batchNo,
                expiryDate = expiryDate
            )
            res.onSuccess { outcome ->
                val updatedProduct = repository.getProductById(productId)
                if (_selectedProduct.value?.id == productId && updatedProduct != null) {
                    _selectedProduct.value = updatedProduct
                }
                val actionLabel = if (outcome.isPurchaseReceipt) "Purchase stock received" else "Stock adjusted"
                val sign = if (quantityChange >= 0) "+$quantityChange" else "$quantityChange"
                _snackbarMessage.value = "$actionLabel ($sign). New stock: ${outcome.newQuantity}"
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to update stock"
            }
            onResult(res)
        }
    }

    fun saveProduct(
        id: Long = 0,
        sku: String,
        barcode: String = "",
        name: String,
        category: String,
        sellingPrice: Double,
        purchasePrice: Double = 0.0,
        taxPercentage: Double = 0.0,
        stockQuantity: Int = 0,
        minimumStock: Int = 5,
        unit: String = "pcs",
        isActive: Boolean = true,
        colorHex: String = "#2563EB",
        description: String = ""
    ) {
        viewModelScope.launch {
            val product = ProductEntity(
                id = id,
                sku = sku.trim(),
                barcode = barcode.trim(),
                name = name.trim(),
                category = category.trim().ifBlank { "General" },
                sellingPrice = sellingPrice,
                purchasePrice = purchasePrice,
                taxPercentage = taxPercentage,
                stockQuantity = stockQuantity,
                minimumStock = minimumStock,
                unit = unit.trim().ifBlank { "pcs" },
                isActive = isActive,
                colorHex = colorHex,
                description = description.trim()
            )
            if (id == 0L) {
                repository.insertProduct(product)
                _snackbarMessage.value = "Product '${product.name}' added to inventory."
            } else {
                repository.updateProduct(product)
                if (_selectedProduct.value?.id == id) {
                    _selectedProduct.value = product
                }
                _snackbarMessage.value = "Product '${product.name}' updated."
            }
            _catalogScreenState.value = CatalogScreenState.LIST
        }
    }

    fun toggleProductActive(product: ProductEntity) {
        viewModelScope.launch {
            val newStatus = !product.isActive
            repository.updateProductActiveStatus(product.id, newStatus)
            val updated = product.copy(isActive = newStatus)
            if (_selectedProduct.value?.id == product.id) {
                _selectedProduct.value = updated
            }
            _snackbarMessage.value = "'${product.name}' is now ${if (newStatus) "Active" else "Inactive"}."
        }
    }

    fun adjustProductStock(productId: Long, delta: Int, productName: String) {
        viewModelScope.launch {
            repository.adjustProductStock(productId, delta)
            val updatedProduct = repository.getProductById(productId)
            if (_selectedProduct.value?.id == productId && updatedProduct != null) {
                _selectedProduct.value = updatedProduct
            }
            _snackbarMessage.value = "Stock updated for '$productName' (${if (delta >= 0) "+$delta" else "$delta"})."
        }
    }

    fun adjustProductStockWithReason(
        productId: Long,
        delta: Int,
        movementType: com.example.data.model.MovementType,
        reason: String,
        staffName: String = "Admin"
    ) {
        viewModelScope.launch {
            repository.adjustProductStock(productId, delta, movementType, reason, staffName)
            val updatedProduct = repository.getProductById(productId)
            if (_selectedProduct.value?.id == productId && updatedProduct != null) {
                _selectedProduct.value = updatedProduct
            }
            _snackbarMessage.value = "Stock ledger updated: ${if (delta >= 0) "+$delta" else "$delta"}"
        }
    }

    // --- Raw Materials Management ---

    fun saveRawMaterial(material: com.example.data.model.RawMaterialEntity) {
        viewModelScope.launch {
            val exists = rawMaterials.value.any { it.id == material.id }
            if (exists) {
                repository.updateRawMaterial(material)
                _snackbarMessage.value = "Raw material '${material.name}' updated."
            } else {
                repository.insertRawMaterial(material)
                _snackbarMessage.value = "Raw material '${material.name}' added."
            }
        }
    }

    fun adjustRawMaterialStock(
        rawMaterialId: String,
        delta: Double,
        movementType: com.example.data.model.MovementType = com.example.data.model.MovementType.MANUAL_ADJUSTMENT,
        reason: String = "Manual adjustment",
        staffName: String = "Admin"
    ) {
        viewModelScope.launch {
            repository.adjustRawMaterialStock(rawMaterialId, delta, movementType, reason, staffName)
            _snackbarMessage.value = "Raw material stock adjusted (${if (delta >= 0) "+$delta" else "$delta"})."
        }
    }

    fun deleteRawMaterial(id: String, name: String) {
        viewModelScope.launch {
            repository.deleteRawMaterial(id)
            _snackbarMessage.value = "Raw material '$name' removed."
        }
    }

    fun deleteProduct(productId: Long, productName: String) {
        viewModelScope.launch {
            repository.deleteProduct(productId)
            if (_selectedProduct.value?.id == productId) {
                _selectedProduct.value = null
                _catalogScreenState.value = CatalogScreenState.LIST
            }
            _snackbarMessage.value = "Product '$productName' removed from catalog."
        }
    }

    // --- Sales Management ---

    fun setSalesSearchQuery(query: String) {
        _salesSearchQuery.value = query
    }

    fun selectSaleDetail(sale: SaleWithItems?, mode: InvoiceOverlayMode = InvoiceOverlayMode.INVOICE) {
        _selectedSaleOverlayMode.value = if (sale == null) InvoiceOverlayMode.INVOICE else mode
        _selectedSaleDetail.value = sale
    }

    fun openSaleForReturn(sale: SaleWithItems) {
        selectSaleDetail(sale, InvoiceOverlayMode.PROCESS_RETURN)
    }

    fun openSaleForRefund(sale: SaleWithItems) {
        selectSaleDetail(sale, InvoiceOverlayMode.STANDALONE_REFUND)
    }

    fun refundSale(saleId: Long, restock: Boolean = true, isDamaged: Boolean = false, reason: String = "Sales Return & Refund") {
        viewModelScope.launch {
            val refunded = repository.refundSale(saleId, restock, isDamaged, reason)
            if (!refunded) {
                _snackbarMessage.value = "Transaction is already refunded or voided."
                return@launch
            }
            _snackbarMessage.value = when {
                isDamaged -> "Transaction refunded. Damaged items logged without inflating sellable stock."
                restock -> "Transaction refunded, items restocked, and cost valuation updated."
                else -> "Transaction marked as refunded."
            }
            if (_selectedSaleDetail.value?.sale?.id == saleId) {
                _selectedSaleDetail.value = _selectedSaleDetail.value?.let { current ->
                    current.copy(sale = current.sale.copy(status = "REFUNDED"))
                }
            }
        }
    }

    fun voidSale(saleId: Long, reason: String = "Cancelled / Voided Bill") {
        viewModelScope.launch {
            val staff = settings.value.cashierName.ifBlank { "Owner" }
            val voided = repository.voidSale(saleId, reason, staff)
            if (!voided) {
                _snackbarMessage.value = "Bill is already voided or refunded."
                return@launch
            }
            _snackbarMessage.value = "Bill voided and stock reversed."
            if (_selectedSaleDetail.value?.sale?.id == saleId) {
                _selectedSaleDetail.value = _selectedSaleDetail.value?.let { current ->
                    current.copy(sale = current.sale.copy(status = "VOIDED"))
                }
            }
        }
    }

    fun recordPurchaseReturn(
        productId: Long,
        supplierName: String,
        returnedQuantity: Int,
        supplierCreditUnitCost: Double,
        referenceNumber: String = "",
        reason: String = "Returned to supplier"
    ) {
        viewModelScope.launch {
            val staff = settings.value.cashierName.ifBlank { "Owner" }
            val result = repository.recordPurchaseReturn(
                productId = productId,
                supplierName = supplierName,
                returnedQuantity = returnedQuantity,
                supplierCreditUnitCost = supplierCreditUnitCost,
                referenceNumber = referenceNumber,
                reason = reason,
                staffName = staff
            )
            result.onSuccess {
                _snackbarMessage.value = "Purchase return recorded. Remaining stock: ${it.remainingQuantity.toInt()}, Avg Cost: ${settings.value.currencySymbol}%.2f".format(it.newAverageCost)
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Unable to record purchase return."
            }
        }
    }

    fun deactivateProduct(productId: Long, productName: String) {
        viewModelScope.launch {
            val ok = repository.deactivateProduct(productId)
            if (ok) {
                _snackbarMessage.value = "'$productName' deactivated. Historical bills remain intact."
            }
        }
    }

    // --- Reports ---

    fun setReportTimeframe(timeframe: ReportTimeframe) {
        _reportTimeframe.value = timeframe
    }

    fun calculateReportMetrics(
        salesList: List<SaleWithItems>,
        timeframe: ReportTimeframe
    ): TimeframeMetrics {
        val now = System.currentTimeMillis()
        val calendar = Calendar.getInstance()

        val filteredSales = salesList.filter { item ->
            if (item.sale.status == "REFUNDED") return@filter false
            when (timeframe) {
                ReportTimeframe.TODAY -> {
                    calendar.timeInMillis = now
                    val todayYear = calendar.get(Calendar.YEAR)
                    val todayDay = calendar.get(Calendar.DAY_OF_YEAR)
                    calendar.timeInMillis = item.sale.timestamp
                    calendar.get(Calendar.YEAR) == todayYear && calendar.get(Calendar.DAY_OF_YEAR) == todayDay
                }
                ReportTimeframe.THIS_WEEK -> {
                    calendar.timeInMillis = now
                    val todayWeek = calendar.get(Calendar.WEEK_OF_YEAR)
                    val todayYear = calendar.get(Calendar.YEAR)
                    calendar.timeInMillis = item.sale.timestamp
                    calendar.get(Calendar.YEAR) == todayYear && calendar.get(Calendar.WEEK_OF_YEAR) == todayWeek
                }
                ReportTimeframe.THIS_MONTH -> {
                    calendar.timeInMillis = now
                    val todayMonth = calendar.get(Calendar.MONTH)
                    val todayYear = calendar.get(Calendar.YEAR)
                    calendar.timeInMillis = item.sale.timestamp
                    calendar.get(Calendar.YEAR) == todayYear && calendar.get(Calendar.MONTH) == todayMonth
                }
                ReportTimeframe.ALL_TIME -> true
            }
        }

        val grossSales = filteredSales.sumOf { it.sale.totalAmount }
        val netProfit = filteredSales.sumOf { it.profit }
        val totalOrders = filteredSales.size
        val allItems = filteredSales.flatMap { it.items }
        val itemsSold = allItems.sumOf { it.quantity }
        val avgOrderValue = if (totalOrders > 0) grossSales / totalOrders else 0.0

        // Daily trend data (last 7 points)
        val dayLabels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val dailyMap = mutableMapOf<String, Double>()
        for (day in dayLabels) dailyMap[day] = 0.0

        for (sale in filteredSales) {
            calendar.timeInMillis = sale.sale.timestamp
            val dayOfWeek = when (calendar.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> "Mon"
                Calendar.TUESDAY -> "Tue"
                Calendar.WEDNESDAY -> "Wed"
                Calendar.THURSDAY -> "Thu"
                Calendar.FRIDAY -> "Fri"
                Calendar.SATURDAY -> "Sat"
                Calendar.SUNDAY -> "Sun"
                else -> "Mon"
            }
            dailyMap[dayOfWeek] = (dailyMap[dayOfWeek] ?: 0.0) + sale.sale.totalAmount
        }

        val dailyRevenueData = dayLabels.map { Pair(it, dailyMap[it] ?: 0.0) }

        // Category breakdown
        val categoryTotals = allItems.groupBy { it.category }
            .mapValues { entry -> entry.value.sumOf { it.totalPrice } }
            .toList()
            .sortedByDescending { it.second }

        // Payment method breakdown
        val paymentTotals = filteredSales.groupBy { it.sale.paymentMethod }
            .mapValues { it.value.size }
            .toList()
            .sortedByDescending { it.second }

        // Top products by quantity sold
        val productTotals = allItems.groupBy { it.productName }
            .map { (name, list) ->
                Triple(name, list.sumOf { it.quantity }, list.sumOf { it.totalPrice })
            }
            .sortedByDescending { it.second }
            .take(5)

        return TimeframeMetrics(
            grossSales = grossSales,
            netProfit = netProfit,
            totalOrders = totalOrders,
            itemsSold = itemsSold,
            avgOrderValue = avgOrderValue,
            dailyRevenueData = dailyRevenueData,
            categoryBreakdown = categoryTotals,
            paymentMethodBreakdown = paymentTotals,
            topProducts = productTotals
        )
    }

    // --- Settings & Database Operations ---

    fun saveSettings(updatedSettings: StoreSettingsEntity) {
        viewModelScope.launch {
            repository.updateSettings(updatedSettings)
            _snackbarMessage.value = "Store settings saved successfully."
        }
    }

    fun setTrackProductStock(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            val updated = current.copy(trackProductStock = enabled)
            repository.updateSettings(updated)
            _snackbarMessage.value = if (enabled) "Product stock tracking enabled" else "Product stock tracking disabled"
        }
    }

    fun setEnableRawMaterial(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            val updated = current.copy(enableRawMaterial = enabled)
            repository.updateSettings(updated)
            _snackbarMessage.value = if (enabled) "Raw material stock auto-deduction enabled" else "Raw material deduction disabled"
        }
    }

    fun setLowStockThreshold(threshold: Int) {
        viewModelScope.launch {
            val validThreshold = threshold.coerceIn(0, 9999)
            val current = settings.value
            val updated = current.copy(lowStockThreshold = validThreshold)
            repository.updateSettings(updated)
            _snackbarMessage.value = "Low stock alert threshold set to $validThreshold units"
            repository.triggerLowStockCheck()
        }
    }

    fun setLowStockAlertEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            val updated = current.copy(lowStockAlertEnabled = enabled)
            repository.updateSettings(updated)
            _snackbarMessage.value = if (enabled) "Low stock push notifications enabled" else "Low stock push notifications disabled"
            if (enabled) {
                repository.triggerLowStockCheck()
            }
        }
    }

    fun sendTestLowStockNotification() {
        viewModelScope.launch {
            repository.sendTestLowStockNotification()
            _snackbarMessage.value = "Push notification dispatched to device notification tray!"
        }
    }

    fun resetDemoData() {
        viewModelScope.launch {
            repository.resetDemoData()
            _cart.value = emptyList()
            _snackbarMessage.value = "Demo store & sales data restored!"
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAllData()
            _cart.value = emptyList()
            _snackbarMessage.value = "All database records cleared."
        }
    }

    // --- Hardware & Peripheral Operations (POS-002 & POS-015) ---

    fun selectPrinter(printer: PosDevice) {
        hardwareManager?.selectPrinter(printer)
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(
                current.copy(
                    savedPrinterName = printer.name,
                    savedPrinterAddress = printer.addressOrPath,
                    savedPrinterType = printer.type.name
                )
            )
        }
        _snackbarMessage.value = "Selected ${printer.name}. Tap Connect to open printer link."
    }

    fun connectSelectedPrinter() {
        val hw = hardwareManager ?: return
        hw.connectSelectedPrinter { result ->
            _snackbarMessage.value = result.message
        }
    }

    fun disconnectPrinter() {
        hardwareManager?.disconnectPrinter()
        _snackbarMessage.value = "Printer disconnected."
    }

    fun startBluetoothDiscovery() {
        hardwareManager?.startBluetoothDiscovery()
    }

    fun stopBluetoothDiscovery() {
        hardwareManager?.stopBluetoothDiscovery()
    }

    fun setPaperWidth(width: PaperWidth) {
        hardwareManager?.setPaperWidth(width)
        viewModelScope.launch {
            repository.updateSettings(settings.value.copy(paperWidthMm = width.mm))
        }
    }

    fun setAutoKickDrawer(enabled: Boolean) {
        hardwareManager?.setAutoKickDrawer(enabled)
        viewModelScope.launch {
            repository.updateSettings(settings.value.copy(autoKickCashDrawer = enabled))
        }
    }

    fun setAutoPrintReceipt(enabled: Boolean) {
        hardwareManager?.setAutoPrintReceipt(enabled)
        viewModelScope.launch {
            repository.updateSettings(settings.value.copy(autoPrintOnCheckout = enabled))
        }
    }

    fun kickCashDrawer() {
        val hw = hardwareManager
        if (hw == null) {
            _snackbarMessage.value = "Hardware manager unavailable."
            return
        }
        hw.kickCashDrawerAsync { result ->
            _snackbarMessage.value = result.message
        }
    }

    fun printTestReceipt() {
        val hw = hardwareManager
        if (hw == null) {
            _snackbarMessage.value = "Hardware manager unavailable."
            return
        }
        hw.printTestReceiptAsync { result ->
            _snackbarMessage.value = result.message
            viewModelScope.launch {
                repository.recordPrintJob(
                    saleId = null,
                    invoiceNumber = "TEST-PRINT",
                    printerName = hw.state.value.selectedPrinter.name,
                    paperWidthMm = hw.state.value.paperWidth.mm,
                    status = if (result.success) "PRINTED" else "FAILED",
                    errorMessage = if (result.success) "" else result.message
                )
            }
        }
    }

    fun printSaleReceipt(saleWithItems: SaleWithItems) {
        val currentSettings = settings.value
        val sale = saleWithItems.sale
        val hw = hardwareManager
        if (hw == null) {
            _snackbarMessage.value = "No printer manager configured."
            return
        }
        hw.printSalesReceiptAsync(
            storeName = currentSettings.storeName,
            address = currentSettings.storeAddress,
            phone = currentSettings.storePhone,
            receiptNumber = sale.receiptNumber,
            cashier = sale.cashierName,
            items = saleWithItems.items.map { Triple(it.productName, it.quantity, it.totalPrice) },
            subtotal = sale.subtotal,
            tax = sale.taxAmount,
            discount = sale.discountAmount,
            total = sale.totalAmount,
            paymentMethod = sale.paymentMethod,
            amountTendered = sale.amountTendered,
            changeGiven = sale.changeGiven,
            footerMessage = currentSettings.receiptFooter,
            currencySymbol = currentSettings.currencySymbol,
            isManualReprint = true
        ) { result ->
            _snackbarMessage.value = result.message
            viewModelScope.launch {
                repository.recordPrintJob(
                    saleId = sale.id,
                    invoiceNumber = sale.receiptNumber,
                    printerName = hw.state.value.selectedPrinter.name,
                    paperWidthMm = hw.state.value.paperWidth.mm,
                    status = if (result.success) "PRINTED" else "FAILED",
                    errorMessage = if (result.success) "" else result.message
                )
            }
        }
    }

    fun showCustomSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    // --- POS Expenses Management Operations ---

    fun updateExpenseFilterState(transform: (com.example.data.model.ExpenseFilterState) -> com.example.data.model.ExpenseFilterState) {
        _expenseFilterState.value = transform(_expenseFilterState.value)
    }

    fun resetExpenseFilters() {
        _expenseFilterState.value = com.example.data.model.ExpenseFilterState()
    }

    fun addExpenseVendor(
        name: String,
        defaultCategory: String = "",
        phone: String = "",
        gstin: String = "",
        onResult: (Boolean, com.example.data.model.ExpenseVendorEntity?, String?) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            val result = repository.addExpenseVendor(name, defaultCategory, phone, gstin)
            result.onSuccess { vendor ->
                _snackbarMessage.value = "Vendor '${vendor.name}' added."
                onResult(true, vendor, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to add vendor."
                _snackbarMessage.value = msg
                onResult(false, null, msg)
            }
        }
    }

    fun addExpenseSubcategory(
        primaryCategory: String,
        subcategoryName: String,
        onResult: (Boolean, com.example.data.model.ExpenseSubcategoryEntity?, String?) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            val result = repository.addExpenseSubcategory(primaryCategory, subcategoryName)
            result.onSuccess { sub ->
                _snackbarMessage.value = "Subcategory '${sub.name}' added."
                onResult(true, sub, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to add subcategory."
                _snackbarMessage.value = msg
                onResult(false, null, msg)
            }
        }
    }

    fun createExpenseWithInitialPayment(
        dateMillis: Long,
        primaryCategory: com.example.data.model.ExpensePrimaryCategory,
        subcategory: String,
        vendorName: String,
        description: String,
        paymentMethod: String,
        totalAmount: Double,
        paidNow: Double,
        notes: String = "",
        attachmentUri: String = "",
        attachmentName: String = "",
        attachmentSize: Long = 0L,
        productId: Long = 0L,
        productName: String = "",
        purchasedQuantity: Double = 0.0,
        itemUnitCost: Double = 0.0,
        isRawMaterialPurchase: Boolean = false,
        rawMaterialId: String = "",
        vendorCreditApplied: Double = 0.0,
        onResult: (Boolean, Long?, String?) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            val operator = settings.value.cashierName.ifBlank { "Admin" }
            val result = repository.createExpenseWithInitialPayment(
                dateMillis = dateMillis,
                primaryCategory = primaryCategory,
                subcategory = subcategory,
                vendorName = vendorName,
                description = description,
                paymentMethod = paymentMethod,
                totalAmount = totalAmount,
                paidNow = paidNow,
                notes = notes,
                attachmentUri = attachmentUri,
                attachmentName = attachmentName,
                attachmentSize = attachmentSize,
                operatorName = operator,
                productId = productId,
                productName = productName,
                purchasedQuantity = purchasedQuantity,
                itemUnitCost = itemUnitCost,
                isRawMaterialPurchase = isRawMaterialPurchase,
                rawMaterialId = rawMaterialId,
                vendorCreditApplied = vendorCreditApplied
            )
            result.onSuccess { id ->
                _snackbarMessage.value = "Expense recorded successfully."
                onResult(true, id, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to save expense."
                _snackbarMessage.value = msg
                onResult(false, null, msg)
            }
        }
    }

    fun updateExpense(
        expenseId: Long,
        dateMillis: Long,
        primaryCategory: com.example.data.model.ExpensePrimaryCategory,
        subcategory: String,
        vendorName: String,
        description: String,
        totalAmount: Double,
        paymentMethod: String,
        notes: String = "",
        attachmentUri: String = "",
        attachmentName: String = "",
        attachmentSize: Long = 0L,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val result = repository.updateExpense(
                expenseId = expenseId,
                dateMillis = dateMillis,
                primaryCategory = primaryCategory,
                subcategory = subcategory,
                vendorName = vendorName,
                description = description,
                totalAmount = totalAmount,
                paymentMethod = paymentMethod,
                notes = notes,
                attachmentUri = attachmentUri,
                attachmentName = attachmentName,
                attachmentSize = attachmentSize
            )
            result.onSuccess {
                _snackbarMessage.value = "Expense updated successfully."
                onResult(true, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to update expense."
                _snackbarMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun recordExpensePayment(
        expenseId: Long,
        amountPaidNow: Double,
        paymentMethod: String,
        paymentDateMillis: Long = System.currentTimeMillis(),
        notes: String = "",
        onResult: (Boolean, com.example.data.model.ExpensePaymentEntity?, String?) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            val operator = settings.value.cashierName.ifBlank { "Admin" }
            val result = repository.recordExpensePayment(
                expenseId = expenseId,
                amountPaidNow = amountPaidNow,
                paymentMethod = paymentMethod,
                paymentDateMillis = paymentDateMillis,
                notes = notes,
                recordedBy = operator
            )
            result.onSuccess { pay ->
                val curr = settings.value.currencySymbol
                _snackbarMessage.value = "Payment of $curr${String.format(java.util.Locale.US, "%.2f", pay.amount)} recorded."
                onResult(true, pay, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to record payment."
                _snackbarMessage.value = msg
                onResult(false, null, msg)
            }
        }
    }

    fun reverseExpensePayment(
        paymentId: Long,
        reason: String = "Reversed by user",
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val operator = settings.value.cashierName.ifBlank { "Admin" }
            val result = repository.reverseExpensePayment(
                paymentId = paymentId,
                reversalReason = reason,
                reversedBy = operator
            )
            result.onSuccess {
                _snackbarMessage.value = "Payment reversed and balance updated."
                onResult(true, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to reverse payment."
                _snackbarMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun deleteOrVoidExpense(
        expenseId: Long,
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val result = repository.deleteOrVoidExpense(expenseId)
            result.onSuccess {
                _snackbarMessage.value = "Expense removed."
                onResult(true, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to remove expense."
                _snackbarMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun recordVendorSettlement(
        vendorId: String,
        vendorName: String,
        selectedInvoiceIds: List<Long>,
        paymentAmount: Double,
        paymentMethod: String,
        settlementDateMillis: Long = System.currentTimeMillis(),
        vendorCreditUsed: Double = 0.0,
        notes: String = "",
        onResult: (Boolean, com.example.data.model.VendorSettlementPreview?, String?) -> Unit = { _, _, _ -> }
    ) {
        viewModelScope.launch {
            val operator = settings.value.cashierName.ifBlank { "Admin" }
            val result = repository.recordVendorSettlement(
                vendorId = vendorId,
                vendorName = vendorName,
                selectedInvoiceIds = selectedInvoiceIds,
                paymentAmount = paymentAmount,
                paymentMethod = paymentMethod,
                settlementDateMillis = settlementDateMillis,
                vendorCreditUsed = vendorCreditUsed,
                notes = notes,
                recordedBy = operator
            )
            result.onSuccess { preview ->
                val curr = settings.value.currencySymbol
                _snackbarMessage.value = "Payment of $curr${String.format(java.util.Locale.US, "%.2f", paymentAmount)} recorded successfully."
                onResult(true, preview, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to record settlement."
                _snackbarMessage.value = msg
                onResult(false, null, msg)
            }
        }
    }

    fun recordVendorCreditAction(
        vendorId: String,
        vendorName: String,
        amount: Double,
        transactionType: String,
        notes: String = "",
        onResult: (Boolean, String?) -> Unit = { _, _ -> }
    ) {
        viewModelScope.launch {
            val operator = settings.value.cashierName.ifBlank { "Admin" }
            val result = repository.recordVendorCreditAction(
                vendorId = vendorId,
                vendorName = vendorName,
                amount = amount,
                transactionType = transactionType,
                notes = notes,
                recordedBy = operator
            )
            result.onSuccess {
                _snackbarMessage.value = "Vendor credit updated."
                onResult(true, null)
            }.onFailure { err ->
                val msg = err.message ?: "Failed to update vendor credit."
                _snackbarMessage.value = msg
                onResult(false, msg)
            }
        }
    }

    fun setAutoApplyVendorCredit(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAutoApplyVendorCredit(enabled)
            _snackbarMessage.value = if (enabled) "Vendor credit will be automatically applied." else "Vendor credit auto-apply turned off."
        }
    }

    // --- Master Update: Onboarding, Guided Tutorial, Language, Cash Drawer & Support ---

    fun updateStoreLanguage(languageCode: String) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(
                current.copy(
                    languageCode = languageCode,
                    receiptLanguageCode = languageCode
                )
            )
            _snackbarMessage.value = "Language updated to ${com.example.ui.theme.PosLocalizationRepository.getStrings(languageCode).nativeName}"
        }
    }

    fun completeWelcomeOnboarding(startTutorial: Boolean, selectedLanguageCode: String = settings.value.languageCode) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(
                current.copy(
                    languageCode = selectedLanguageCode,
                    receiptLanguageCode = selectedLanguageCode,
                    onboardingCompleted = true,
                    tutorialSeen = !startTutorial
                )
            )
            if (startTutorial) {
                _activeTutorialStep.value = 1
            } else {
                _activeTutorialStep.value = null
            }
        }
    }

    fun startGuidedTutorial(step: Int = 1) {
        _activeTutorialStep.value = step.coerceIn(1, 5)
    }

    fun nextTutorialStep() {
        val current = _activeTutorialStep.value ?: return
        viewModelScope.launch {
            repository.markTutorialCompleted("STEP_$current")
            if (current >= 5) {
                _activeTutorialStep.value = null
                repository.updateSettings(settings.value.copy(tutorialSeen = true, onboardingCompleted = true))
                _snackbarMessage.value = "Guided product tour completed!"
            } else {
                _activeTutorialStep.value = current + 1
            }
        }
    }

    fun skipGuidedTutorial() {
        val current = _activeTutorialStep.value
        _activeTutorialStep.value = null
        viewModelScope.launch {
            if (current != null) {
                repository.markTutorialSkipped("STEP_$current")
            }
            repository.updateSettings(settings.value.copy(tutorialSeen = true, onboardingCompleted = true))
        }
    }

    fun resetAllTutorials() {
        viewModelScope.launch {
            repository.resetAllTutorials()
            _activeTutorialStep.value = 1
            _snackbarMessage.value = "Guided tutorials reset. Starting tour from Step 1."
        }
    }

    fun openCashSession(openingCash: Double, operatorName: String = "Owner", notes: String = "") {
        viewModelScope.launch {
            repository.openCashSession(openingCash, operatorName, notes)
            _snackbarMessage.value = "Cash drawer session opened."
        }
    }

    fun recordCashDeposit(amount: Double, reason: String, operatorName: String = "Owner", notes: String = "") {
        viewModelScope.launch {
            repository.recordCashDeposit(amount, reason, operatorName, notes)
            _snackbarMessage.value = "Cash deposit recorded."
        }
    }

    fun recordCashWithdrawal(
        amount: Double,
        reason: String,
        operatorName: String = "Owner",
        approvalRef: String = "",
        notes: String = ""
    ) {
        viewModelScope.launch {
            repository.recordCashWithdrawal(amount, reason, operatorName, approvalRef, notes)
            _snackbarMessage.value = "Cash withdrawal recorded."
        }
    }

    fun closeAndReconcileCashSession(countedClosingCash: Double, operatorName: String = "Owner", notes: String = "") {
        viewModelScope.launch {
            repository.closeAndReconcileCashSession(countedClosingCash, operatorName, notes)
            _snackbarMessage.value = "Cash session closed and reconciled."
        }
    }

    fun submitFeedback(rating: Int?, category: String, comment: String) {
        viewModelScope.launch {
            repository.submitFeedback(rating, category, comment, settings.value.languageCode)
            _snackbarMessage.value = "Feedback saved locally."
        }
    }

    fun submitProblemReport(
        affectedSection: String,
        description: String,
        errorCode: String = "",
        diagnosticJson: String = ""
    ) {
        viewModelScope.launch {
            repository.submitProblemReport(
                affectedSection = affectedSection,
                description = description,
                errorCode = errorCode,
                diagnosticJson = diagnosticJson,
                languageCode = settings.value.languageCode
            )
            _snackbarMessage.value = "Problem report saved locally."
        }
    }

    fun createEncryptedBackup(
        passphrase: String,
        context: android.content.Context? = null,
        onResult: (Result<com.example.data.util.PosBackupRestoreEngine.BackupSummary>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createEncryptedFullBackup(passphrase, context)
            result.onSuccess { summary ->
                _snackbarMessage.value = "Encrypted backup created (${summary.totalRecords} records)."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Backup failed."
            }
            onResult(result)
        }
    }

    fun restoreEncryptedBackup(
        encryptedEnvelope: String,
        passphrase: String,
        onResult: (Result<com.example.data.util.PosBackupRestoreEngine.RestoreSummary>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.restoreEncryptedFullBackup(encryptedEnvelope, passphrase)
            result.onSuccess { summary ->
                _snackbarMessage.value = "Backup restored (${summary.restoredRecords} records across ${summary.restoredTables} tables)."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Restore failed. Existing store data was not modified."
            }
            onResult(result)
        }
    }

    // =========================================================================
    // CANONICAL RETURNS & REFUNDS ACTIONS
    // =========================================================================

    fun processItemReturn(
        saleId: Long,
        lineRequests: List<com.example.data.repository.ReturnsRefundsEngine.ReturnLineRequest>,
        resolutionType: com.example.data.model.ReturnResolutionType,
        refundMethod: String = "CASH",
        paymentReference: String = "",
        notes: String = "",
        operationKey: String,
        onResult: (Result<PosRepository.ProcessReturnOutcome>) -> Unit
    ) {
        viewModelScope.launch {
            val operatorName = settings.value.cashierName.ifBlank { "Owner" }
            val result = repository.processItemReturn(
                saleId = saleId,
                lineRequests = lineRequests,
                resolutionType = resolutionType,
                refundMethod = refundMethod,
                paymentReference = paymentReference,
                notes = notes,
                operatorName = operatorName,
                operationKey = operationKey
            )
            result.onSuccess { outcome ->
                val ref = outcome.salesReturn.salesReturn.returnNumber
                _snackbarMessage.value = if (outcome.isDuplicateReplay) {
                    "Return $ref already recorded."
                } else {
                    "Return $ref recorded successfully."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to process return."
            }
            onResult(result)
        }
    }

    fun settlePendingRefund(
        refundId: Long,
        amountToPay: Double,
        method: String,
        paymentReference: String = "",
        notes: String = "",
        onResult: (Result<com.example.data.model.RefundRecordEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val operatorName = settings.value.cashierName.ifBlank { "Owner" }
            val result = repository.settlePendingRefund(
                refundId = refundId,
                amountToPay = amountToPay,
                method = method,
                paymentReference = paymentReference,
                operatorName = operatorName,
                notes = notes
            )
            result.onSuccess { updated ->
                _snackbarMessage.value = "Refund ${updated.refundNumber} updated (${updated.status})."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to record refund payout."
            }
            onResult(result)
        }
    }

    fun recordStandaloneRefund(
        saleId: Long,
        amount: Double,
        method: String,
        reason: String,
        payImmediately: Boolean,
        paymentReference: String = "",
        isPaymentReversal: Boolean = false,
        notes: String = "",
        operationKey: String,
        onResult: (Result<com.example.data.model.RefundRecordEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val operatorName = settings.value.cashierName.ifBlank { "Owner" }
            val result = repository.recordStandaloneRefund(
                saleId = saleId,
                amount = amount,
                method = method,
                reason = reason,
                payImmediately = payImmediately,
                paymentReference = paymentReference,
                operatorName = operatorName,
                isPaymentReversal = isPaymentReversal,
                notes = notes,
                operationKey = operationKey
            )
            result.onSuccess { saved ->
                _snackbarMessage.value = "Refund ${saved.refundNumber} recorded."
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to record refund."
            }
            onResult(result)
        }
    }

    fun approveInspectionDisposition(
        returnItemId: Long,
        restockToSaleable: Boolean,
        onResult: (Result<com.example.data.model.SalesReturnItemEntity>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val operatorName = settings.value.cashierName.ifBlank { "Owner" }
            val result = repository.approveInspectionDisposition(
                returnItemId = returnItemId,
                restockToSaleable = restockToSaleable,
                operatorName = operatorName
            )
            result.onSuccess {
                _snackbarMessage.value = if (restockToSaleable) {
                    "Inspection completed — restocked to saleable inventory."
                } else {
                    "Inspection completed — marked defective (not restocked)."
                }
            }.onFailure { err ->
                _snackbarMessage.value = err.message ?: "Failed to update inspection status."
            }
            onResult(result)
        }
    }

    companion object {
        fun provideFactory(
            repository: PosRepository,
            hardwareManager: HardwareManager? = null
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PosViewModel(repository, hardwareManager) as T
                }
            }
    }
}
