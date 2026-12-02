package com.example.data.repository

import android.content.Context
import android.util.Log
import androidx.room.withTransaction
import com.example.data.local.CategoryDao
import com.example.data.local.InventoryMovementDao
import com.example.data.local.PosDatabase
import com.example.data.local.ProductDao
import com.example.data.local.RawMaterialDao
import com.example.data.local.SaleDao
import com.example.data.local.SettingsDao
import com.example.data.model.CategoryEntity
import com.example.data.model.CustomerEntity
import com.example.data.model.CustomerLedgerEngine
import com.example.data.model.CustomerLedgerSummary
import com.example.data.model.CustomerPaymentEntity
import com.example.data.model.InventoryMovementEntity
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
import com.example.data.util.CurrencyFormatter
import com.example.data.util.UnitConversionEngine
import com.example.service.LowStockBackgroundService
import com.example.service.LowStockNotificationHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class PosRepository(
    private val productDao: ProductDao,
    private val saleDao: SaleDao,
    private val settingsDao: SettingsDao,
    private val rawMaterialDao: RawMaterialDao,
    private val inventoryMovementDao: InventoryMovementDao,
    private val posDatabase: PosDatabase,
    private val context: Context? = null,
    private val categoryDao: CategoryDao = posDatabase.categoryDao()
) {
    val allProducts: Flow<List<ProductEntity>> = productDao.getAllProducts()
    val allCategoryEntities: Flow<List<CategoryEntity>> = categoryDao.getAllCategoriesFlow()
    val parentCategoryEntities: Flow<List<CategoryEntity>> = categoryDao.getParentCategoriesFlow()
    val allCategories: Flow<List<String>> = parentCategoryEntities.map { entities ->
        if (entities.isEmpty()) emptyList() else entities.map { it.name }
    }
    val allProductVariants: Flow<List<com.example.data.model.ProductVariantEntity>> =
        posDatabase.productModernizationDao().getAllVariantsFlow()
    val allWholesaleTiers: Flow<List<com.example.data.model.WholesalePriceTierEntity>> =
        posDatabase.productModernizationDao().getAllWholesaleTiersFlow()
    val allInventoryLots: Flow<List<com.example.data.model.ProductInventoryLotEntity>> =
        posDatabase.productModernizationDao().getAllInventoryLotsFlow()
    val allPromotions: Flow<List<com.example.data.model.ProductPromotionEntity>> =
        posDatabase.productModernizationDao().getAllPromotionsFlow()
    val allSales: Flow<List<SaleWithItems>> = saleDao.getAllSalesWithItems()
    val storeSettings: Flow<StoreSettingsEntity?> = settingsDao.getSettingsFlow()
    val allRawMaterials: Flow<List<RawMaterialEntity>> = rawMaterialDao.getAllRawMaterialsFlow()
    val allInventoryMovements: Flow<List<InventoryMovementEntity>> = inventoryMovementDao.getAllMovementsFlow()
    val allPurchases: Flow<List<com.example.data.model.PurchaseEntity>> = posDatabase.purchaseDao().getAllPurchases()
    val allExpensePayments: Flow<List<com.example.data.model.ExpensePaymentEntity>> = posDatabase.purchaseDao().getAllExpensePaymentsFlow()
    val allExpenseVendors: Flow<List<com.example.data.model.ExpenseVendorEntity>> = posDatabase.purchaseDao().getAllExpenseVendorsFlow()
    val allExpenseSubcategories: Flow<List<com.example.data.model.ExpenseSubcategoryEntity>> = posDatabase.purchaseDao().getAllExpenseSubcategoriesFlow()
    val allVendorCreditTransactions: Flow<List<com.example.data.model.VendorCreditTransactionEntity>> = posDatabase.purchaseDao().getAllVendorCreditTransactionsFlow()
    val allCreditDebitNotes: Flow<List<com.example.data.model.CreditDebitNoteEntity>> = posDatabase.purchaseDao().getAllCreditDebitNotes()
    val allCustomerPayments: Flow<List<CustomerPaymentEntity>> = posDatabase.customerPaymentDao().getAllPaymentsFlow()
    val allCustomers: Flow<List<CustomerEntity>> = posDatabase.customerDao().getAllCustomersFlow()
    val allStaff: Flow<List<StaffEntity>> = posDatabase.staffDao().getAllStaffFlow()
    val allAttendance: Flow<List<StaffAttendanceEntity>> = posDatabase.staffDao().getAllAttendanceFlow()
    val allPayroll: Flow<List<StaffPayrollEntity>> = posDatabase.staffDao().getAllPayrollFlow()
    val loyaltySettings: Flow<LoyaltySettingsEntity?> = posDatabase.loyaltyDao().getSettingsFlow()
    val allLoyaltyTransactions: Flow<List<LoyaltyTransactionEntity>> = posDatabase.loyaltyDao().getAllTransactionsFlow()
    val allCashSessions: Flow<List<com.example.data.model.CashSessionEntity>> = posDatabase.masterUpdateDao().getAllCashSessions()
    val activeCashSession: Flow<com.example.data.model.CashSessionEntity?> = posDatabase.masterUpdateDao().getActiveCashSessionFlow()
    val allCashMovements: Flow<List<com.example.data.model.CashDrawerMovementEntity>> = posDatabase.masterUpdateDao().getAllCashMovements()
    val allTutorialProgress: Flow<List<com.example.data.model.TutorialProgressEntity>> = posDatabase.masterUpdateDao().getAllTutorialProgress()
    val allFeedback: Flow<List<com.example.data.model.FeedbackEntity>> = posDatabase.masterUpdateDao().getAllFeedback()
    val allProblemReports: Flow<List<com.example.data.model.ProblemReportEntity>> = posDatabase.masterUpdateDao().getAllProblemReports()
    val recentPrintJobs: Flow<List<com.example.data.model.PrintJobEntity>> = posDatabase.masterUpdateDao().getRecentPrintJobs()
    val allSalesReturns: Flow<List<com.example.data.model.SalesReturnWithItems>> = posDatabase.returnsRefundsDao().getAllReturnsWithItemsFlow()
    val allRefundRecords: Flow<List<com.example.data.model.RefundRecordEntity>> = posDatabase.returnsRefundsDao().getAllRefundsFlow()

    fun getCustomerPaymentsFlow(customerName: String): Flow<List<CustomerPaymentEntity>> =
        posDatabase.customerPaymentDao().getPaymentsForCustomerFlow(customerName)

    fun getCustomerPaymentsByIdOrNameFlow(customerId: String, customerName: String): Flow<List<CustomerPaymentEntity>> =
        posDatabase.customerPaymentDao().getPaymentsForCustomerIdOrNameFlow(customerId, customerName)

    suspend fun getAllCustomers(): List<CustomerEntity> = withContext(Dispatchers.IO) {
        posDatabase.customerDao().getAllCustomers()
    }

    suspend fun getCustomerById(customerId: String): CustomerEntity? = withContext(Dispatchers.IO) {
        posDatabase.customerDao().getCustomerById(customerId)
    }

    suspend fun insertCustomer(customer: CustomerEntity) = withContext(Dispatchers.IO) {
        posDatabase.customerDao().insertCustomer(customer)
        enqueueSyncCustomer(customer)
    }

    suspend fun getCustomerLedgerSummarySync(customerId: String, customerName: String = ""): CustomerLedgerSummary = withContext(Dispatchers.IO) {
        val sales = saleDao.getAllSalesWithItemsSync()
        val allCusts = posDatabase.customerDao().getAllCustomers()
        val customer = allCusts.firstOrNull { it.id == customerId && customerId.isNotBlank() }
            ?: allCusts.firstOrNull { it.name.equals(customerName, ignoreCase = true) && customerName.isNotBlank() }
            ?: allCusts.firstOrNull { it.name.equals(customerId, ignoreCase = true) }
        val effectiveId = customer?.id ?: customerId.ifBlank { "CUST_LEGACY_${customerName.replace(" ", "_")}" }
        val effectiveName = customer?.name ?: customerName.ifBlank { customerId }
        val effectivePhone = customer?.phone ?: ""
        val payments = posDatabase.customerPaymentDao().getPaymentsForCustomerIdOrName(effectiveId, effectiveName)
        CustomerLedgerEngine.calculateCustomerLedger(effectiveId, effectiveName, effectivePhone, sales, payments)
    }

    suspend fun recordCustomerPayment(
        customerId: String = "",
        customerName: String,
        amount: Double,
        paymentMethod: String,
        receivedBy: String,
        notes: String = "",
        referenceBillNumber: String = "",
        allocationType: String = "AUTO",
        allocatedBillsJson: String = ""
    ): Result<CustomerPaymentEntity> = withContext(Dispatchers.IO) {
        try {
            val allCusts = posDatabase.customerDao().getAllCustomers()
            val existingCust = allCusts.firstOrNull { it.id == customerId && customerId.isNotBlank() }
                ?: allCusts.firstOrNull { it.name.equals(customerName, ignoreCase = true) && customerName.isNotBlank() }
            val effectiveId = existingCust?.id ?: customerId.ifBlank {
                val newId = "CUST-${1000 + allCusts.size + 1}"
                val newCustomer = CustomerEntity(id = newId, name = customerName.trim(), phone = "")
                posDatabase.customerDao().insertCustomer(newCustomer)
                enqueueSyncCustomer(newCustomer)
                newId
            }
            val effectiveName = existingCust?.name ?: customerName.trim()

            val summary = getCustomerLedgerSummarySync(effectiveId, effectiveName)
            val validation = CustomerLedgerEngine.validatePaymentAmount(amount, summary.outstandingBalance)
            if (!validation.first) {
                return@withContext Result.failure(IllegalArgumentException(validation.second ?: "Invalid payment amount."))
            }

            val payCount = posDatabase.customerPaymentDao().getAllPayments().size + 1
            val payNumber = "PAY-%06d".format(payCount)
            val entity = CustomerPaymentEntity(
                paymentNumber = payNumber,
                customerId = effectiveId,
                customerName = effectiveName,
                amount = amount,
                paymentMethod = paymentMethod.trim().uppercase(),
                timestamp = System.currentTimeMillis(),
                receivedBy = receivedBy.ifBlank { "Ravi" },
                notes = notes.trim(),
                referenceBillNumber = referenceBillNumber.trim(),
                allocationType = allocationType,
                allocatedBillsJson = allocatedBillsJson
            )
            val id = posDatabase.customerPaymentDao().insertPayment(entity)
            val savedPayment = entity.copy(id = id)
            enqueueSyncCustomerPayment(savedPayment)
            Result.success(savedPayment)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reverseCustomerPayment(
        paymentId: Long,
        reversedBy: String,
        reversalReason: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val payment = posDatabase.customerPaymentDao().getPaymentById(paymentId)
                ?: return@withContext Result.failure(IllegalArgumentException("Payment transaction not found."))
            if (payment.isReversed) {
                return@withContext Result.failure(IllegalStateException("Payment transaction has already been reversed."))
            }
            posDatabase.customerPaymentDao().reversePayment(
                paymentId = paymentId,
                reversalTimestamp = System.currentTimeMillis(),
                reversedBy = reversedBy.ifBlank { "Admin" },
                reversalReason = reversalReason.ifBlank { "Payment reversed by cashier" }
            )
            posDatabase.customerPaymentDao().getPaymentById(paymentId)?.let { enqueueSyncCustomerPayment(it) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordDirectCreditBill(
        customerId: String = "",
        customerName: String,
        amount: Double,
        billNumber: String,
        notes: String = "",
        cashierName: String = "Owner"
    ): Long = withContext(Dispatchers.IO) {
        val allCusts = posDatabase.customerDao().getAllCustomers()
        val existingCust = allCusts.firstOrNull { it.id == customerId && customerId.isNotBlank() }
            ?: allCusts.firstOrNull { it.name.equals(customerName, ignoreCase = true) && customerName.isNotBlank() }
        val effectiveId = existingCust?.id ?: customerId.ifBlank {
            val newId = "CUST-${1000 + allCusts.size + 1}"
            val newCustomer = CustomerEntity(id = newId, name = customerName.trim(), phone = "")
            posDatabase.customerDao().insertCustomer(newCustomer)
            enqueueSyncCustomer(newCustomer)
            newId
        }
        val effectiveName = existingCust?.name ?: customerName.trim()

        val now = System.currentTimeMillis()
        val receipt = billNumber.ifBlank { "REC-${now % 10000}" }
        val sale = SaleEntity(
            receiptNumber = receipt,
            timestamp = now,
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
            customerId = effectiveId,
            customerName = effectiveName,
            customerPhone = existingCust?.phone ?: "",
            customerNote = notes.trim(),
            cashierName = cashierName
        )
        val saleId = saleDao.insertSale(sale)
        saleDao.insertSaleItems(
            listOf(
                com.example.data.model.SaleItemEntity(
                    id = 0,
                    saleId = saleId,
                    productId = 0,
                    productName = if (notes.isNotBlank()) "Credit: $notes" else "Direct Credit Bill #$receipt",
                    category = "Credit",
                    quantity = 1,
                    unitPrice = amount,
                    unitCost = amount * 0.7,
                    totalPrice = amount,
                    recipeSnapshot = "",
                    hsnSac = "9999",
                    uqc = "NOS",
                    gstClassification = "EXEMPT",
                    taxRate = 0.0,
                    pricingMode = "INCLUSIVE",
                    grossValue = amount,
                    itemDiscount = 0.0,
                    taxableAmount = amount,
                    cgstAmount = 0.0,
                    sgstAmount = 0.0,
                    utgstAmount = 0.0,
                    igstAmount = 0.0,
                    cessAmount = 0.0,
                    totalTax = 0.0,
                    lineTotal = amount
                )
            )
        )
        enqueueSyncSale(saleId)
        saleId
    }

    fun getSalesBetween(start: Long, end: Long) = saleDao.getSalesWithItemsBetween(start, end)
    fun getPurchasesBetween(start: Long, end: Long) = posDatabase.purchaseDao().getPurchasesBetween(start, end)
    fun getCreditDebitNotesBetween(start: Long, end: Long) = posDatabase.purchaseDao().getCreditDebitNotesBetween(start, end)

    suspend fun recordPurchase(purchase: com.example.data.model.PurchaseEntity): Long = withContext(Dispatchers.IO) {
        val id = posDatabase.purchaseDao().insertPurchase(purchase)
        posDatabase.purchaseDao().getPurchaseById(id)?.let { enqueueSyncPurchaseOrExpense(it) }
        id
    }

    suspend fun updatePurchaseItcEligibility(id: Long, itcEligibility: String) = withContext(Dispatchers.IO) {
        posDatabase.purchaseDao().updateItcEligibility(id, itcEligibility)
        posDatabase.purchaseDao().getPurchaseById(id)?.let { enqueueSyncPurchaseOrExpense(it) }
    }

    suspend fun recordCreditDebitNote(note: com.example.data.model.CreditDebitNoteEntity): Long = withContext(Dispatchers.IO) {
        val id = posDatabase.purchaseDao().insertCreditDebitNote(note)
        enqueueSyncCreditDebitNote(note.copy(id = id))
        id
    }

    init {
        RawMaterialRepository.init(rawMaterialDao)
    }

    suspend fun getStoreSettingsDirect(): StoreSettingsEntity? = withContext(Dispatchers.IO) {
        settingsDao.getSettings()
    }

    suspend fun initializeDefaultDataIfEmpty(seedDemoData: Boolean = false) = withContext(Dispatchers.IO) {
        try {
            val existingSettings = settingsDao.getSettings()
            if (existingSettings == null) {
                settingsDao.insertOrUpdate(
                    StoreSettingsEntity(
                        id = 1,
                        storeName = "My POS Store",
                        storeAddress = "",
                        storePhone = "",
                        storeEmail = "",
                        taxId = "",
                        currencySymbol = "₹",
                        defaultTaxRate = 0.0,
                        receiptHeader = "Thank you for shopping with us!",
                        receiptFooter = "Visit again soon.",
                        cashierName = "Owner",
                        languageCode = "en",
                        receiptLanguageCode = "en",
                        onboardingCompleted = false,
                        tutorialSeen = false,
                        pricingPolicyMode = "MANUAL",
                        paperWidthMm = 58,
                        autoPrintOnCheckout = true,
                        autoKickCashDrawer = true
                    )
                )
            }

            // Seed default expense subcategories (structural taxonomy only, not fake transactions)
            val existingSubcategories = posDatabase.purchaseDao().getAllExpenseSubcategoriesSync()
            if (existingSubcategories.isEmpty()) {
                val defaultSubs = com.example.data.model.ExpensePrimaryCategory.entries.flatMap { cat ->
                    cat.defaultSubcategories.map { subName ->
                        val id = "sub_${cat.name.lowercase()}_${subName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                        com.example.data.model.ExpenseSubcategoryEntity(
                            id = id,
                            primaryCategory = cat.displayName,
                            name = subName,
                            isDefault = true
                        )
                    }
                }
                posDatabase.purchaseDao().insertExpenseSubcategories(defaultSubs)
            }

            // Seed Loyalty Program default rules (configuration only, 0 fake customers)
            val existingLoyalty = posDatabase.loyaltyDao().getSettings()
            if (existingLoyalty == null) {
                posDatabase.loyaltyDao().insertSettings(
                    LoyaltySettingsEntity(
                        id = 1,
                        isEnabled = true,
                        spendAmountForPoint = 100.0,
                        pointsAwardedPerThreshold = 1,
                        minEligibleBillAmount = 100.0,
                        redemptionValuePerPoint = 10.0,
                        eligiblePaymentStatus = "Fully settled only"
                    )
                )
            }

            // Fresh installations MUST NOT auto-seed fake products, fake bills, fake customers, or fake staff
            if (!seedDemoData) {
                return@withContext
            }

            val existingProducts = productDao.getAllProducts().firstOrNull() ?: emptyList()
            if (existingProducts.isEmpty()) {
                productDao.insertProducts(SampleData.initialProducts)

                val sampleSales = SampleData.generateInitialSales()
                for ((sale, items) in sampleSales) {
                    val saleId = saleDao.insertSale(sale)
                    val itemsWithId = items.map { it.copy(saleId = saleId) }
                    saleDao.insertSaleItems(itemsWithId)
                }
            }

            val categoryCount = categoryDao.getCategoryCount()
            if (categoryCount == 0) {
                val dbCategories = (existingProducts.ifEmpty { SampleData.initialProducts })
                    .map { it.category }
                    .filter { it.isNotBlank() }
                    .distinct()
                val initialCatNames = if (dbCategories.isNotEmpty()) {
                    dbCategories
                } else {
                    listOf("Veg Starters", "Starters", "Main Course", "Beverages", "Desserts")
                }
                val entities = initialCatNames.mapIndexed { index, name ->
                    CategoryEntity(
                        id = "cat_${name.lowercase().replace(" ", "_")}",
                        name = name,
                        sortOrder = index
                    )
                }
                categoryDao.insertCategories(entities)
                Log.d("PosRepository", "Seeded ${entities.size} initial categories into database")
            }

            val existingRaw = rawMaterialDao.getAllRawMaterials()
            if (existingRaw.isEmpty()) {
                rawMaterialDao.insertRawMaterials(SampleData.initialRawMaterials)
                for (rm in SampleData.initialRawMaterials) {
                    inventoryMovementDao.insertMovement(
                        InventoryMovementEntity(
                            entityId = rm.id,
                            entityType = "RAW_MATERIAL",
                            entityName = rm.name,
                            movementType = MovementType.INITIAL_STOCK.name,
                            quantityBefore = 0.0,
                            quantityChange = rm.currentStock,
                            quantityAfter = rm.currentStock,
                            unit = rm.unit,
                            referenceId = "System Init",
                            reason = "Initial raw material inventory setup",
                            staffName = "Admin"
                        )
                    )
                }
            }

            // Seed sample customers and customer credit bills & payments matching reference infographic
            val sampleCreditCustomer = posDatabase.customerDao().getCustomerById("CUST-1001")
            if (sampleCreditCustomer == null) {
                val customersList = listOf(
                    CustomerEntity(id = "CUST-1001", name = "Adam", phone = "9876 54 3210"),
                    CustomerEntity(id = "CUST-1002", name = "Fwgsgwgheh", phone = "9876 11 9032"),
                    CustomerEntity(id = "CUST-1003", name = "Asqm", phone = "9987 44 6671"),
                    CustomerEntity(id = "CUST-1004", name = "Divya", phone = "9871 66 7712"),
                    CustomerEntity(id = "CUST-1005", name = "Adam", phone = "9840 01 1122"),
                    CustomerEntity(id = "CUST-1006", name = "Adam", phone = "9967 54 1234")
                )
                customersList.forEach { cust ->
                    if (posDatabase.customerDao().getCustomerById(cust.id) == null) {
                        posDatabase.customerDao().insertCustomer(cust)
                    }
                }

                val cal = java.util.Calendar.getInstance()

                // Customer 1: Adam (CUST-1001, phone: 9876 54 3210)
                // Outstanding: ₹3,850.00, Paid Bills: 2 / 10, Transactions: 5
                // Bills: #93 (760), #119 (3090), #182 (3850), #205 (500), + 6 older bills
                cal.set(2026, java.util.Calendar.AUGUST, 10, 10, 0, 0)
                val t93 = cal.timeInMillis
                saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "93",
                        timestamp = t93,
                        subtotal = 760.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 760.0,
                        totalCost = 500.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        customerPhone = "9876 54 3210",
                        cashierName = "Alex Rivera"
                    )
                )

                cal.set(2026, java.util.Calendar.AUGUST, 28, 11, 30, 0)
                val t119 = cal.timeInMillis
                saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "119",
                        timestamp = t119,
                        subtotal = 3090.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 3090.0,
                        totalCost = 2000.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        customerPhone = "9876 54 3210",
                        cashierName = "Alex Rivera"
                    )
                )

                cal.set(2026, java.util.Calendar.AUGUST, 31, 15, 0, 0)
                val t205 = cal.timeInMillis
                saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "205",
                        timestamp = t205,
                        subtotal = 500.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 500.0,
                        totalCost = 300.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        customerPhone = "9876 54 3210",
                        cashierName = "Alex Rivera"
                    )
                )

                cal.set(2026, java.util.Calendar.SEPTEMBER, 15, 14, 0, 0)
                val t182 = cal.timeInMillis
                val bill182Id = saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "182",
                        timestamp = t182,
                        subtotal = 3850.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 3850.0,
                        totalCost = 2500.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        customerPhone = "9876 54 3210",
                        cashierName = "Alex Rivera"
                    )
                )

                // 6 older bills (#51, #55, #62, #70, #78, #84)
                cal.set(2026, java.util.Calendar.JULY, 1, 9, 0, 0)
                val bill51Id = saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "51",
                        timestamp = cal.timeInMillis,
                        subtotal = 400.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 400.0,
                        totalCost = 250.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        customerPhone = "9876 54 3210"
                    )
                )

                cal.set(2026, java.util.Calendar.JULY, 10, 9, 0, 0)
                val bill55Id = saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "55",
                        timestamp = cal.timeInMillis,
                        subtotal = 600.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 600.0,
                        totalCost = 350.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        customerPhone = "9876 54 3210"
                    )
                )

                val olderBillNums = listOf("62" to 300.0, "70" to 400.0, "78" to 500.0, "84" to 800.0)
                olderBillNums.forEachIndexed { idx, (num, amt) ->
                    cal.set(2026, java.util.Calendar.JULY, 15 + idx * 3, 10, 0, 0)
                    saleDao.insertSale(
                        SaleEntity(
                            receiptNumber = num,
                            timestamp = cal.timeInMillis,
                            subtotal = amt,
                            taxRate = 0.0,
                            taxAmount = 0.0,
                            discountAmount = 0.0,
                            totalAmount = amt,
                            totalCost = amt * 0.6,
                            paymentMethod = "CREDIT",
                            amountTendered = 0.0,
                            changeGiven = 0.0,
                            status = "COMPLETED",
                            customerId = "CUST-1001",
                            customerName = "Adam",
                            customerPhone = "9876 54 3210"
                        )
                    )
                }

                // 5 payments for Adam (CUST-1001):
                // Payment 1: July 5 - fully paid Bill #51 (400)
                cal.set(2026, java.util.Calendar.JULY, 5, 12, 0, 0)
                posDatabase.customerPaymentDao().insertPayment(
                    CustomerPaymentEntity(
                        paymentNumber = "PAY-000101",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        amount = 400.0,
                        paymentMethod = "CASH",
                        timestamp = cal.timeInMillis,
                        receivedBy = "Ravi",
                        referenceBillId = bill51Id,
                        referenceBillNumber = "51",
                        notes = "Bill 51 settlement"
                    )
                )

                // Payment 2: July 12 - fully paid Bill #55 (600) -> 2 fully paid bills!
                cal.set(2026, java.util.Calendar.JULY, 12, 14, 0, 0)
                posDatabase.customerPaymentDao().insertPayment(
                    CustomerPaymentEntity(
                        paymentNumber = "PAY-000102",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        amount = 600.0,
                        paymentMethod = "UPI",
                        timestamp = cal.timeInMillis,
                        receivedBy = "Ravi",
                        referenceBillId = bill55Id,
                        referenceBillNumber = "55",
                        notes = "Bill 55 settlement"
                    )
                )

                // Payment 3: Aug 15 - Partial payment 2000
                cal.set(2026, java.util.Calendar.AUGUST, 15, 11, 0, 0)
                posDatabase.customerPaymentDao().insertPayment(
                    CustomerPaymentEntity(
                        paymentNumber = "PAY-000105",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        amount = 2000.0,
                        paymentMethod = "BANK_TRANSFER",
                        timestamp = cal.timeInMillis,
                        receivedBy = "Alex Rivera",
                        referenceBillNumber = "-"
                    )
                )

                // Payment 4: 24/09/2026 5:20 PM - UPI Settlement +₹500.00 (Bill #182)
                cal.set(2026, java.util.Calendar.SEPTEMBER, 24, 17, 20, 0)
                posDatabase.customerPaymentDao().insertPayment(
                    CustomerPaymentEntity(
                        paymentNumber = "PAY-000120",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        amount = 500.0,
                        paymentMethod = "UPI",
                        timestamp = cal.timeInMillis,
                        receivedBy = "Ravi",
                        referenceBillId = bill182Id,
                        referenceBillNumber = "182",
                        notes = "UPI settlement"
                    )
                )

                // Payment 5: 26/09/2026 2:15 PM - Cash Settlement +₹1,000.00 (Bill #182)
                cal.set(2026, java.util.Calendar.SEPTEMBER, 26, 14, 15, 0)
                posDatabase.customerPaymentDao().insertPayment(
                    CustomerPaymentEntity(
                        paymentNumber = "PAY-000128",
                        customerId = "CUST-1001",
                        customerName = "Adam",
                        amount = 1000.0,
                        paymentMethod = "CASH",
                        timestamp = cal.timeInMillis,
                        receivedBy = "Ravi",
                        referenceBillId = bill182Id,
                        referenceBillNumber = "182",
                        notes = "Cash settlement"
                    )
                )

                // Customer 2: Fwgsgwgheh (CUST-1002, phone: 9876 11 9032) -> Outstanding ₹758.00
                cal.set(2026, java.util.Calendar.SEPTEMBER, 12, 10, 0, 0)
                saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "144",
                        timestamp = cal.timeInMillis,
                        subtotal = 758.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 758.0,
                        totalCost = 500.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1002",
                        customerName = "Fwgsgwgheh",
                        customerPhone = "9876 11 9032",
                        cashierName = "Alex Rivera"
                    )
                )

                // Customer 3: Asqm (CUST-1003, phone: 9987 44 6671) -> Outstanding ₹100.00
                cal.set(2026, java.util.Calendar.SEPTEMBER, 18, 11, 0, 0)
                saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "160",
                        timestamp = cal.timeInMillis,
                        subtotal = 100.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 100.0,
                        totalCost = 60.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1003",
                        customerName = "Asqm",
                        customerPhone = "9987 44 6671",
                        cashierName = "Alex Rivera"
                    )
                )

                // Customer 4: Divya (CUST-1004, phone: 9871 66 7712) -> Outstanding ₹50.00
                cal.set(2026, java.util.Calendar.SEPTEMBER, 22, 16, 0, 0)
                saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "175",
                        timestamp = cal.timeInMillis,
                        subtotal = 50.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 50.0,
                        totalCost = 30.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1004",
                        customerName = "Divya",
                        customerPhone = "9871 66 7712",
                        cashierName = "Alex Rivera"
                    )
                )

                // Customer 5: Adam (CUST-1005, phone: 9840 01 1122) -> Same name, different customer!
                cal.set(2026, java.util.Calendar.SEPTEMBER, 19, 14, 0, 0)
                saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "180",
                        timestamp = cal.timeInMillis,
                        subtotal = 1200.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 1200.0,
                        totalCost = 800.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1005",
                        customerName = "Adam",
                        customerPhone = "9840 01 1122",
                        cashierName = "Ravi"
                    )
                )

                // Customer 6: Adam (CUST-1006, phone: 9967 54 1234) -> Same name, settled account!
                cal.set(2026, java.util.Calendar.SEPTEMBER, 5, 10, 0, 0)
                val billSetId = saleDao.insertSale(
                    SaleEntity(
                        receiptNumber = "110",
                        timestamp = cal.timeInMillis,
                        subtotal = 500.0,
                        taxRate = 0.0,
                        taxAmount = 0.0,
                        discountAmount = 0.0,
                        totalAmount = 500.0,
                        totalCost = 300.0,
                        paymentMethod = "CREDIT",
                        amountTendered = 0.0,
                        changeGiven = 0.0,
                        status = "COMPLETED",
                        customerId = "CUST-1006",
                        customerName = "Adam",
                        customerPhone = "9967 54 1234"
                    )
                )
                posDatabase.customerPaymentDao().insertPayment(
                    CustomerPaymentEntity(
                        paymentNumber = "PAY-000088",
                        customerId = "CUST-1006",
                        customerName = "Adam",
                        amount = 500.0,
                        paymentMethod = "CASH",
                        timestamp = cal.timeInMillis + 86400000L,
                        receivedBy = "Ravi",
                        referenceBillId = billSetId,
                        referenceBillNumber = "110"
                    )
                )
            }

            // Subcategories already seeded above

            // Seed default expense vendors
            val existingVendors = posDatabase.purchaseDao().getAllExpenseVendorsSync()
            if (existingVendors.isEmpty()) {
                val defaultVendors = listOf(
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1001",
                        name = "Adam Shop",
                        phone = "9876543210",
                        defaultCategory = "Shop Expense"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1002",
                        name = "Metro Distributors",
                        phone = "9820112233",
                        gstin = "27AABCU9603R1ZM",
                        defaultCategory = "Purchase Invoice"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1003",
                        name = "Tech Supplies Pvt. Ltd.",
                        phone = "9811223344",
                        gstin = "27AAACT1234F1Z5",
                        defaultCategory = "Purchase Invoice"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1004",
                        name = "City Properties",
                        phone = "9845098450",
                        defaultCategory = "Shop Expense"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1005",
                        name = "Metro Wholesale Supplies",
                        phone = "9820998877",
                        gstin = "27AABCU9603R1ZM",
                        defaultCategory = "Purchase Invoice"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1006",
                        name = "Fresh Dairy Direct",
                        phone = "9833445566",
                        gstin = "27AAACF8921B1ZN",
                        defaultCategory = "Purchase Invoice"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1007",
                        name = "City Power & Utilities",
                        phone = "1800221234",
                        defaultCategory = "Shop Expense"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1008",
                        name = "Office Mart",
                        phone = "9898123456",
                        defaultCategory = "Other Expense"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1009",
                        name = "AC Service Co.",
                        phone = "9870011223",
                        defaultCategory = "Shop Expense"
                    ),
                    com.example.data.model.ExpenseVendorEntity(
                        id = "VEND-1010",
                        name = "October Salaries",
                        phone = "",
                        defaultCategory = "Staff Payment"
                    )
                )
                posDatabase.purchaseDao().insertExpenseVendors(defaultVendors)
            }

            val existingPurchases = posDatabase.purchaseDao().getAllPurchases().firstOrNull() ?: emptyList()
            if (existingPurchases.isEmpty()) {
                val now = System.currentTimeMillis()
                val dayMs = 86_400_000L
                val samplePurchases = listOf(
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-021",
                        supplierName = "Adam Shop",
                        supplierGstin = "",
                        invoiceDate = now - (1L * dayMs),
                        taxableAmount = 10000.0,
                        totalAmount = 10000.0,
                        notes = "Monthly shop rent",
                        status = "FINALIZED",
                        expenseCategory = "Shop Expense",
                        subcategory = "Shop Rent",
                        vendorId = "VEND-1001",
                        description = "Monthly shop rent for store premises",
                        paidAmount = 10000.0,
                        paymentMethod = "Cash",
                        attachmentName = "rent_receipt.jpg",
                        attachmentSize = 245 * 1024L
                    ),
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-022",
                        supplierName = "Tech Supplies Pvt. Ltd.",
                        supplierGstin = "27AAACT1234F1Z5",
                        invoiceDate = now - (2L * dayMs),
                        taxableAmount = 11000.0,
                        cgstAmount = 500.0,
                        sgstAmount = 500.0,
                        totalTax = 1000.0,
                        totalAmount = 12000.0,
                        notes = "POS Hardware & Barcode Scanner",
                        status = "FINALIZED",
                        expenseCategory = "Purchase Invoice",
                        subcategory = "POS Hardware",
                        vendorId = "VEND-1003",
                        description = "POS hardware and barcode scanner",
                        paidAmount = 7000.0,
                        paymentMethod = "UPI",
                        attachmentName = "invoice_141026.pdf",
                        attachmentSize = 312 * 1024L
                    ),
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-023",
                        supplierName = "October Salaries",
                        supplierGstin = "",
                        invoiceDate = now - (3L * dayMs),
                        taxableAmount = 10000.0,
                        totalAmount = 10000.0,
                        notes = "Staff Salaries",
                        status = "FINALIZED",
                        expenseCategory = "Staff Payment",
                        subcategory = "Salary",
                        vendorId = "VEND-1010",
                        description = "Monthly staff salary payout",
                        paidAmount = 5500.0,
                        paymentMethod = "Bank"
                    ),
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-024",
                        supplierName = "City Properties",
                        supplierGstin = "",
                        invoiceDate = now - (4L * dayMs),
                        taxableAmount = 5000.0,
                        totalAmount = 5000.0,
                        notes = "Store Maintenance & Utilities",
                        status = "FINALIZED",
                        expenseCategory = "Shop Expense",
                        subcategory = "Maintenance",
                        vendorId = "VEND-1004",
                        description = "Quarterly facility maintenance deposit",
                        paidAmount = 0.0,
                        paymentMethod = "Cash"
                    ),
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-025",
                        supplierName = "Metro Distributors",
                        supplierGstin = "27AABCU9603R1ZM",
                        invoiceDate = now - (5L * dayMs),
                        taxableAmount = 9500.0,
                        cgstAmount = 250.0,
                        sgstAmount = 250.0,
                        totalTax = 500.0,
                        totalAmount = 10000.0,
                        notes = "Packaging & Raw Materials",
                        status = "FINALIZED",
                        expenseCategory = "Purchase Invoice",
                        subcategory = "Packaging & Supplies",
                        vendorId = "VEND-1002",
                        description = "Bulk food packaging and containers",
                        paidAmount = 6500.0,
                        paymentMethod = "UPI"
                    ),
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-026",
                        supplierName = "Office Mart",
                        supplierGstin = "",
                        invoiceDate = now - (6L * dayMs),
                        taxableAmount = 4500.0,
                        totalAmount = 4500.0,
                        notes = "Office Supplies & Marketing Flyers",
                        status = "FINALIZED",
                        expenseCategory = "Other Expense",
                        subcategory = "Office Supplies",
                        vendorId = "VEND-1008",
                        description = "Printer paper, stationery, and promotional flyers",
                        paidAmount = 4500.0,
                        paymentMethod = "Card"
                    )
                )
                samplePurchases.forEach { purchase ->
                    val insertedId = posDatabase.purchaseDao().insertPurchase(purchase)
                    if (purchase.paidAmount > 0.0) {
                        posDatabase.purchaseDao().insertExpensePayment(
                            com.example.data.model.ExpensePaymentEntity(
                                expenseId = insertedId,
                                paymentNumber = "EPAY-%04d".format(insertedId),
                                amount = purchase.paidAmount,
                                paymentMethod = purchase.paymentMethod,
                                paymentDate = purchase.invoiceDate + 3600_000L,
                                notes = if (purchase.paidAmount >= purchase.totalAmount) "Full payment on entry" else "Initial partial payment",
                                recordedBy = "Admin",
                                createdAt = purchase.invoiceDate + 3600_000L
                            )
                        )
                    }
                }
            }

            // Seed reference vendors Lulu, Vegetable, and Spices Mart matching Image A & B & C
            val luluVendor = posDatabase.purchaseDao().getAllExpenseVendorsSync().firstOrNull { it.name.equals("Lulu", ignoreCase = true) }
            if (luluVendor == null) {
                val luluVendors = listOf(
                    com.example.data.model.ExpenseVendorEntity(id = "VEND-LULU", name = "Lulu", phone = "9822001122", defaultCategory = "Purchase Invoice"),
                    com.example.data.model.ExpenseVendorEntity(id = "VEND-VEG", name = "Vegetable", phone = "9844112233", defaultCategory = "Purchase Invoice"),
                    com.example.data.model.ExpenseVendorEntity(id = "VEND-SPICES", name = "Spices Mart", phone = "9877665544", defaultCategory = "Purchase Invoice")
                )
                posDatabase.purchaseDao().insertExpenseVendors(luluVendors)

                val now = System.currentTimeMillis()
                val dayMs = 86_400_000L

                // 4 Purchases for Lulu matching Image A6 / B1: Total 1810, Paid 1000, Outstanding 810 (55%)
                val luluP1 = posDatabase.purchaseDao().insertPurchase(
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-101",
                        supplierName = "Lulu",
                        vendorId = "VEND-LULU",
                        invoiceDate = now - (1L * dayMs),
                        totalAmount = 10.0,
                        paidAmount = 10.0,
                        expenseCategory = "Purchase Invoice",
                        subcategory = "Ingredients",
                        description = "Quick ingredient top-up",
                        status = "FINALIZED"
                    )
                )
                posDatabase.purchaseDao().insertExpensePayment(
                    com.example.data.model.ExpensePaymentEntity(expenseId = luluP1, paymentNumber = "EPAY-101", amount = 10.0, paymentMethod = "Cash", paymentDate = now - (1L * dayMs))
                )

                val luluP2 = posDatabase.purchaseDao().insertPurchase(
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-102",
                        supplierName = "Lulu",
                        vendorId = "VEND-LULU",
                        invoiceDate = now - (2L * dayMs),
                        totalAmount = 100.0,
                        paidAmount = 100.0,
                        expenseCategory = "Purchase Invoice",
                        subcategory = "Packaging & Supplies",
                        description = "Packaging supplies bundle",
                        status = "FINALIZED"
                    )
                )
                posDatabase.purchaseDao().insertExpensePayment(
                    com.example.data.model.ExpensePaymentEntity(expenseId = luluP2, paymentNumber = "EPAY-102", amount = 100.0, paymentMethod = "UPI", paymentDate = now - (2L * dayMs))
                )

                val luluP3 = posDatabase.purchaseDao().insertPurchase(
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-103",
                        supplierName = "Lulu",
                        vendorId = "VEND-LULU",
                        invoiceDate = now - (3L * dayMs),
                        totalAmount = 1000.0,
                        paidAmount = 500.0,
                        expenseCategory = "Purchase Invoice",
                        subcategory = "Dairy & Ingredients",
                        description = "Fresh Dairy & Eggs Inflow",
                        status = "FINALIZED"
                    )
                )
                posDatabase.purchaseDao().insertExpensePayment(
                    com.example.data.model.ExpensePaymentEntity(expenseId = luluP3, paymentNumber = "EPAY-103", amount = 500.0, paymentMethod = "Bank", paymentDate = now - (3L * dayMs))
                )

                posDatabase.purchaseDao().insertPurchase(
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-104",
                        supplierName = "Lulu",
                        vendorId = "VEND-LULU",
                        invoiceDate = now - (4L * dayMs),
                        totalAmount = 310.0,
                        paidAmount = 0.0,
                        expenseCategory = "Purchase Invoice",
                        subcategory = "Vegetables",
                        description = "Daily vegetable procurement",
                        status = "FINALIZED"
                    )
                )

                // Purchases for Vegetable matching Image A2 / A5: Total 1200, Paid 1010, Due 190 (84%)
                val vegP = posDatabase.purchaseDao().insertPurchase(
                    com.example.data.model.PurchaseEntity(
                        purchaseNumber = "EXP-105",
                        supplierName = "Vegetable",
                        vendorId = "VEND-VEG",
                        invoiceDate = now - (2L * dayMs),
                        totalAmount = 1200.0,
                        paidAmount = 1010.0,
                        expenseCategory = "Purchase Invoice",
                        subcategory = "Vegetables",
                        description = "Weekly wholesale greens",
                        status = "FINALIZED"
                    )
                )
                posDatabase.purchaseDao().insertExpensePayment(
                    com.example.data.model.ExpensePaymentEntity(expenseId = vegP, paymentNumber = "EPAY-105", amount = 1010.0, paymentMethod = "Cash", paymentDate = now - (2L * dayMs))
                )

                // Spices Mart matching Image A2: Credit Available 250.00
                posDatabase.purchaseDao().insertVendorCreditTransaction(
                    com.example.data.model.VendorCreditTransactionEntity(
                        vendorId = "VEND-SPICES",
                        vendorName = "Spices Mart",
                        amount = 250.0,
                        transactionType = com.example.data.model.VendorCreditActionType.CREATED_EXCESS_PAYMENT,
                        notes = "Opening advance vendor credit",
                        timestamp = now - (5L * dayMs)
                    )
                )
            }

            // Seed Staff Members matching Board S Screen 5
            val existingStaff = posDatabase.staffDao().getAllStaff()
            if (existingStaff.isEmpty()) {
                val initialStaff = listOf(
                    StaffEntity(
                        id = "STAFF-001",
                        name = "Vikram Sharma",
                        phone = "+91 98450 12345",
                        role = "Owner",
                        status = "Active",
                        permissionsJson = "[\"CREATE_BILL\",\"MANAGE_LOYALTY\",\"VIEW_OWN_REPORTS\",\"MANAGE_STOCK\"]",
                        pinHash = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4", // 1234
                        monthlySalary = 50000.0
                    ),
                    StaffEntity(
                        id = "STAFF-002",
                        name = "Ananya Patel",
                        phone = "+91 97123 45678",
                        role = "Manager",
                        status = "Active",
                        permissionsJson = "[\"CREATE_BILL\",\"MANAGE_LOYALTY\",\"VIEW_OWN_REPORTS\",\"MANAGE_STOCK\"]",
                        pinHash = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4",
                        monthlySalary = 32000.0
                    ),
                    StaffEntity(
                        id = "STAFF-003",
                        name = "Rohan Gupta",
                        phone = "+91 99887 76655",
                        role = "Cashier",
                        status = "On Break",
                        permissionsJson = "[\"CREATE_BILL\",\"MANAGE_LOYALTY\",\"VIEW_OWN_REPORTS\"]",
                        pinHash = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4",
                        monthlySalary = 22000.0
                    ),
                    StaffEntity(
                        id = "STAFF-004",
                        name = "Sneha Iyer",
                        phone = "+91 98234 56789",
                        role = "Cashier",
                        status = "Active",
                        permissionsJson = "[\"CREATE_BILL\",\"MANAGE_LOYALTY\"]",
                        pinHash = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4",
                        monthlySalary = 24000.0
                    ),
                    StaffEntity(
                        id = "STAFF-005",
                        name = "Priya Sharma",
                        phone = "+91 98234 56780",
                        role = "Cashier",
                        status = "Active",
                        permissionsJson = "[\"CREATE_BILL\",\"MANAGE_LOYALTY\"]",
                        pinHash = "03ac674216f3e15c761ee1a5e255f067953623c8b388b4459e13f978d7c846f4",
                        monthlySalary = 24000.0
                    )
                )
                posDatabase.staffDao().insertStaffList(initialStaff)

                // Seed Attendance for Board S Screen 3
                val cal = java.util.Calendar.getInstance()
                val todayStr = java.text.SimpleDateFormat("dd MMM yyyy", java.util.Locale.US).format(cal.time)

                // Priya Sharma: In 09:12 AM, Out 06:05 PM
                cal.set(java.util.Calendar.HOUR_OF_DAY, 9); cal.set(java.util.Calendar.MINUTE, 12)
                val priyaIn = cal.timeInMillis
                cal.set(java.util.Calendar.HOUR_OF_DAY, 18); cal.set(java.util.Calendar.MINUTE, 5)
                val priyaOut = cal.timeInMillis
                posDatabase.staffDao().insertAttendance(
                    StaffAttendanceEntity(
                        staffId = "STAFF-005",
                        staffName = "Priya Sharma",
                        role = "Cashier",
                        date = todayStr,
                        checkInTime = priyaIn,
                        checkOutTime = priyaOut,
                        status = "PRESENT"
                    )
                )

                // Alex Rivera: In 09:08 AM, Out 06:10 PM
                cal.set(java.util.Calendar.HOUR_OF_DAY, 9); cal.set(java.util.Calendar.MINUTE, 8)
                val alexIn = cal.timeInMillis
                cal.set(java.util.Calendar.HOUR_OF_DAY, 18); cal.set(java.util.Calendar.MINUTE, 10)
                val alexOut = cal.timeInMillis
                posDatabase.staffDao().insertAttendance(
                    StaffAttendanceEntity(
                        staffId = "STAFF-002",
                        staffName = "Alex Rivera",
                        role = "Manager",
                        date = todayStr,
                        checkInTime = alexIn,
                        checkOutTime = alexOut,
                        status = "PRESENT"
                    )
                )

                // Rahul Kapoor: In 09:03 AM, Out 05:49 PM
                cal.set(java.util.Calendar.HOUR_OF_DAY, 9); cal.set(java.util.Calendar.MINUTE, 3)
                val rahulIn = cal.timeInMillis
                cal.set(java.util.Calendar.HOUR_OF_DAY, 17); cal.set(java.util.Calendar.MINUTE, 49)
                val rahulOut = cal.timeInMillis
                posDatabase.staffDao().insertAttendance(
                    StaffAttendanceEntity(
                        staffId = "STAFF-003",
                        staffName = "Rahul Kapoor",
                        role = "Cashier",
                        date = todayStr,
                        checkInTime = rahulIn,
                        checkOutTime = rahulOut,
                        status = "PRESENT"
                    )
                )

                // Sneha Iyer: In 09:25 AM, ongoing active shift
                cal.set(java.util.Calendar.HOUR_OF_DAY, 9); cal.set(java.util.Calendar.MINUTE, 25)
                posDatabase.staffDao().insertAttendance(
                    StaffAttendanceEntity(
                        staffId = "STAFF-004",
                        staffName = "Sneha Iyer",
                        role = "Cashier",
                        date = todayStr,
                        checkInTime = cal.timeInMillis,
                        checkOutTime = null,
                        status = "PRESENT"
                    )
                )

                // Seed Payroll matching Board S Screen 4
                posDatabase.staffDao().insertPayroll(
                    StaffPayrollEntity(
                        staffId = "ALL",
                        staffName = "All Staff",
                        month = "November 2026",
                        baseSalary = 28000.0,
                        paidSalary = 24000.0,
                        pendingSalary = 4000.0,
                        advanceAmount = 6000.0,
                        incentiveAmount = 2000.0,
                        deductionAmount = 500.0
                    )
                )
            }

            // Loyalty settings already seeded above

            // Seed Loyalty Customers matching Board L Screen 4 & Screen 8
            val priyaCust = posDatabase.customerDao().getCustomerById("CUST-LOYAL-PRIYA")
            if (priyaCust == null) {
                val loyaltyCustomers = listOf(
                    CustomerEntity(
                        id = "CUST-LOYAL-PRIYA",
                        name = "Priya Sharma",
                        phone = "+91 9823456789",
                        loyaltyEnrolled = true,
                        availablePoints = 160,
                        redeemedPoints = 60,
                        totalVisits = 18,
                        totalSpend = 14520.0,
                        notes = "Preferred items: Chocolate cake, cold coffee"
                    ),
                    CustomerEntity(
                        id = "CUST-LOYAL-VIKRAM",
                        name = "Vikram Sharma",
                        phone = "+91 9845012345",
                        loyaltyEnrolled = true,
                        availablePoints = 120,
                        redeemedPoints = 40,
                        totalVisits = 14,
                        totalSpend = 12500.0
                    ),
                    CustomerEntity(
                        id = "CUST-LOYAL-ANANYA",
                        name = "Ananya Patel",
                        phone = "+91 9712345678",
                        loyaltyEnrolled = true,
                        availablePoints = 85,
                        redeemedPoints = 15,
                        totalVisits = 12,
                        totalSpend = 9800.0
                    ),
                    CustomerEntity(
                        id = "CUST-LOYAL-ROHAN",
                        name = "Rohan Gupta",
                        phone = "+91 9845277889",
                        loyaltyEnrolled = true,
                        availablePoints = 42,
                        redeemedPoints = 0,
                        totalVisits = 9,
                        totalSpend = 7400.0
                    )
                )
                posDatabase.customerDao().insertCustomers(loyaltyCustomers)

                // Seed Transactions for Priya Sharma (Board L Screen 8)
                val now = System.currentTimeMillis()
                val dayMs = 86_400_000L
                posDatabase.loyaltyDao().insertTransaction(
                    LoyaltyTransactionEntity(
                        customerId = "CUST-LOYAL-PRIYA",
                        customerPhone = "+91 9823456789",
                        billNumber = "INV-2026-0142",
                        points = 40,
                        type = "EARNED",
                        billAmount = 494.0,
                        description = "Earned on Bill #INV-2026-0142",
                        timestamp = now - (1L * dayMs)
                    )
                )
                posDatabase.loyaltyDao().insertTransaction(
                    LoyaltyTransactionEntity(
                        customerId = "CUST-LOYAL-PRIYA",
                        customerPhone = "+91 9823456789",
                        billNumber = "INV-2026-0130",
                        points = 13,
                        type = "EARNED",
                        billAmount = 1280.0,
                        description = "Earned on Bill #INV-2026-0130",
                        timestamp = now - (7L * dayMs)
                    )
                )
                posDatabase.loyaltyDao().insertTransaction(
                    LoyaltyTransactionEntity(
                        customerId = "CUST-LOYAL-PRIYA",
                        customerPhone = "+91 9823456789",
                        billNumber = "INV-2026-0112",
                        points = 9,
                        type = "EARNED",
                        billAmount = 870.0,
                        description = "Earned on Bill #INV-2026-0112",
                        timestamp = now - (15L * dayMs)
                    )
                )
            }
        } catch (e: Exception) {
            android.util.Log.e("PosRepository", "Error initializing database data", e)
        }
    }

    suspend fun getProductById(productId: Long): ProductEntity? = withContext(Dispatchers.IO) {
        productDao.getProductById(productId)
    }

    suspend fun ensureCategoryExists(categoryName: String) = withContext(Dispatchers.IO) {
        val trimmed = categoryName.trim()
        if (trimmed.isNotBlank() && !trimmed.equals("All", ignoreCase = true) && !trimmed.equals("Favorites", ignoreCase = true)) {
            val existing = categoryDao.getCategoryByName(trimmed)
            if (existing == null) {
                val count = categoryDao.getCategoryCount()
                val newCategory = CategoryEntity(
                    id = "cat_${trimmed.lowercase().replace(" ", "_")}",
                    name = trimmed,
                    sortOrder = count
                )
                categoryDao.insertCategory(newCategory)
                enqueueSyncCategory(newCategory)
                Log.d("PosRepository", "Added new category to catalog: $trimmed")
            }
        }
    }

    suspend fun renameCategory(categoryId: String, oldName: String, newName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = newName.trim()
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Category name cannot be empty"))
        }
        if (trimmed.equals("All", ignoreCase = true) || trimmed.equals("Favorites", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Cannot use reserved category name: $trimmed"))
        }
        val existing = categoryDao.getCategoryByName(trimmed)
        if (existing != null && existing.id != categoryId) {
            return@withContext Result.failure(IllegalArgumentException("Category '$trimmed' already exists"))
        }

        try {
            posDatabase.withTransaction {
                categoryDao.updateCategoryName(categoryId, trimmed)
                categoryDao.updateProductsCategoryName(oldName, trimmed)
                categoryDao.updateSaleItemsCategoryName(oldName, trimmed)
            }
            enqueueSyncCategoryById(categoryId)
            val affectedProducts = productDao.getAllProducts().firstOrNull().orEmpty()
                .filter { it.categoryId == categoryId || it.category.equals(trimmed, ignoreCase = true) }
            affectedProducts.forEach { enqueueSyncProductAndChildren(it.id) }
            Log.d("PosRepository", "Category renamed successfully: id=$categoryId, oldName=$oldName, newName=$trimmed")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("PosRepository", "Failed to rename category id=$categoryId", e)
            Result.failure(e)
        }
    }

    suspend fun saveCategoryOrder(orderedCategoryIds: List<String>): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            Log.d("PosRepository", "Category reorder started with ${orderedCategoryIds.size} categories")
            posDatabase.withTransaction {
                orderedCategoryIds.forEachIndexed { index, id ->
                    categoryDao.updateCategorySortOrder(id, index)
                }
            }
            orderedCategoryIds.forEach { enqueueSyncCategoryById(it) }
            Log.d("PosRepository", "Category reorder saved successfully")
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e("PosRepository", "Failed to save category order", e)
            Result.failure(e)
        }
    }

    suspend fun insertProduct(product: ProductEntity): Long = withContext(Dispatchers.IO) {
        ensureCategoryExists(product.category)
        val id = productDao.insertProduct(product)
        var initialMovement: InventoryMovementEntity? = null
        if (product.stockQuantity > 0 && product.inventoryStrategy != "CALCULATED_FROM_RAW") {
            val movement = InventoryMovementEntity(
                entityId = id.toString(),
                entityType = "PRODUCT",
                entityName = product.name,
                movementType = MovementType.INITIAL_STOCK.name,
                quantityBefore = 0.0,
                quantityChange = product.stockQuantity.toDouble(),
                quantityAfter = product.stockQuantity.toDouble(),
                unit = product.unit,
                referenceId = "Product Created",
                reason = "Initial product stock upon creation",
                staffName = "Admin"
            )
            val movId = inventoryMovementDao.insertMovement(movement)
            initialMovement = movement.copy(id = movId)
        }
        enqueueSyncProductAndChildren(id)
        if (initialMovement != null) {
            enqueueSyncInventoryMovement(
                movement = initialMovement,
                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                targetLocalKey = id.toString()
            )
        }
        context?.let { LowStockBackgroundService.startService(it) }
        id
    }

    suspend fun updateProduct(product: ProductEntity) = withContext(Dispatchers.IO) {
        ensureCategoryExists(product.category)
        val old = productDao.getProductById(product.id)
        productDao.updateProduct(product)
        var editMovement: InventoryMovementEntity? = null
        if (old != null && old.stockQuantity != product.stockQuantity && product.inventoryStrategy != "CALCULATED_FROM_RAW") {
            val delta = product.stockQuantity - old.stockQuantity
            val movement = InventoryMovementEntity(
                entityId = product.id.toString(),
                entityType = "PRODUCT",
                entityName = product.name,
                movementType = MovementType.MANUAL_ADJUSTMENT.name,
                quantityBefore = old.stockQuantity.toDouble(),
                quantityChange = delta.toDouble(),
                quantityAfter = product.stockQuantity.toDouble(),
                unit = product.unit,
                referenceId = "Product Edit",
                reason = "Manual stock update via edit form",
                staffName = "Admin"
            )
            val movId = inventoryMovementDao.insertMovement(movement)
            editMovement = movement.copy(id = movId)
        }
        enqueueSyncProductAndChildren(product.id)
        if (editMovement != null) {
            enqueueSyncInventoryMovement(
                movement = editMovement,
                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                targetLocalKey = product.id.toString()
            )
        }
        context?.let { LowStockBackgroundService.startService(it) }
    }

    suspend fun adjustProductStock(
        productId: Long,
        delta: Int,
        movementType: MovementType = MovementType.MANUAL_ADJUSTMENT,
        reason: String = "Manual adjustment",
        staffName: String = "Admin"
    ) = withContext(Dispatchers.IO) {
        val product = productDao.getProductById(productId) ?: return@withContext
        val oldQty = product.stockQuantity
        val newQty = (oldQty + delta).coerceAtLeast(0)
        productDao.adjustStock(productId, delta)
        val movement = InventoryMovementEntity(
            entityId = productId.toString(),
            entityType = "PRODUCT",
            entityName = product.name,
            movementType = movementType.name,
            quantityBefore = oldQty.toDouble(),
            quantityChange = delta.toDouble(),
            quantityAfter = newQty.toDouble(),
            unit = product.unit,
            referenceId = "Manual Adjustment",
            reason = reason,
            staffName = staffName
        )
        val movId = inventoryMovementDao.insertMovement(movement)
        enqueueSyncStockDelta(
            targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
            targetLocalKey = productId.toString(),
            delta = delta.toDouble(),
            movementType = movementType.name,
            referenceId = "Manual Adjustment"
        )
        enqueueSyncInventoryMovement(
            movement = movement.copy(id = movId),
            targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
            targetLocalKey = productId.toString()
        )
        context?.let { LowStockBackgroundService.startService(it) }
    }

    suspend fun adjustRawMaterialStock(
        rawMaterialId: String,
        delta: Double,
        movementType: MovementType = MovementType.MANUAL_ADJUSTMENT,
        reason: String = "Stock adjustment",
        staffName: String = "Admin"
    ) = withContext(Dispatchers.IO) {
        val raw = rawMaterialDao.getRawMaterialById(rawMaterialId) ?: return@withContext
        val oldStock = raw.currentStock
        val newStock = (oldStock + delta).coerceAtLeast(0.0)
        val updated = raw.copy(currentStock = newStock, updatedAt = System.currentTimeMillis())
        rawMaterialDao.updateRawMaterial(updated)
        val refLabel = when (movementType) {
            MovementType.WASTAGE -> "Wastage Log"
            MovementType.PURCHASE -> "Purchase Inward"
            MovementType.CORRECTION -> "Stock Audit"
            else -> "Manual Adjustment"
        }
        val movement = InventoryMovementEntity(
            entityId = rawMaterialId,
            entityType = "RAW_MATERIAL",
            entityName = raw.name,
            movementType = movementType.name,
            quantityBefore = oldStock,
            quantityChange = delta,
            quantityAfter = newStock,
            unit = raw.unit,
            referenceId = refLabel,
            reason = reason,
            staffName = staffName
        )
        val movId = inventoryMovementDao.insertMovement(movement)
        enqueueSyncStockDelta(
            targetEntityType = com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
            targetLocalKey = rawMaterialId,
            delta = delta,
            movementType = movementType.name,
            referenceId = refLabel
        )
        enqueueSyncInventoryMovement(
            movement = movement.copy(id = movId),
            targetEntityType = com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
            targetLocalKey = rawMaterialId
        )
        context?.let { LowStockBackgroundService.startService(it) }
    }

    suspend fun insertRawMaterial(rawMaterial: RawMaterialEntity) = withContext(Dispatchers.IO) {
        rawMaterialDao.insertRawMaterial(rawMaterial)
        val movement = InventoryMovementEntity(
            entityId = rawMaterial.id,
            entityType = "RAW_MATERIAL",
            entityName = rawMaterial.name,
            movementType = MovementType.INITIAL_STOCK.name,
            quantityBefore = 0.0,
            quantityChange = rawMaterial.currentStock,
            quantityAfter = rawMaterial.currentStock,
            unit = rawMaterial.unit,
            referenceId = "Created New Material",
            reason = "Initial creation of raw material",
            staffName = "Admin"
        )
        val movId = inventoryMovementDao.insertMovement(movement)
        enqueueSyncRawMaterial(rawMaterial)
        enqueueSyncInventoryMovement(
            movement = movement.copy(id = movId),
            targetEntityType = com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
            targetLocalKey = rawMaterial.id
        )
    }

    suspend fun updateRawMaterial(rawMaterial: RawMaterialEntity) = withContext(Dispatchers.IO) {
        rawMaterialDao.updateRawMaterial(rawMaterial)
        enqueueSyncRawMaterial(rawMaterial)
    }

    suspend fun deleteRawMaterial(id: String) = withContext(Dispatchers.IO) {
        rawMaterialDao.deleteRawMaterial(id)
        enqueueSyncEntityDelete(
            com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
            id
        )
    }

    suspend fun updateProductActiveStatus(productId: Long, isActive: Boolean) = withContext(Dispatchers.IO) {
        productDao.updateActiveStatus(productId, isActive)
        enqueueSyncProductAndChildren(productId)
    }

    suspend fun toggleProductFavorite(productId: Long, isFavorite: Boolean) = withContext(Dispatchers.IO) {
        productDao.toggleFavorite(productId, isFavorite)
        enqueueSyncProductAndChildren(productId)
    }

    suspend fun deleteProduct(productId: Long) = withContext(Dispatchers.IO) {
        productDao.deleteProduct(productId)
        enqueueSyncEntityDelete(
            com.example.data.cloud.CloudRecordEntityType.PRODUCT,
            productId.toString()
        )
    }

    /**
     * Executes atomic sale processing:
     * 1. Validates authoritative stock levels
     * 2. Inserts Sale & SaleItems (storing recipe snapshot)
     * 3. Deducts stock per inventory strategy (MANUAL, MANUAL_AND_RAW, CALCULATED_FROM_RAW)
     * 4. Inserts comprehensive inventory movement ledger records
     */
    suspend fun processSale(
        sale: SaleEntity,
        items: List<SaleItemEntity>
    ): Long = withContext(Dispatchers.IO) {
        val queuedActions = mutableListOf<QueuedStockSyncAction>()
        val committedSaleId = posDatabase.withTransaction {
            val currentSettings = settingsDao.getSettings()
            val shouldTrackStock = currentSettings?.trackProductStock ?: true

            // Attach recipe snapshots to sale items
            val itemsWithSnapshots = items.map { item ->
                val prod = productDao.getProductById(item.productId)
                if (prod != null && prod.useRawMaterials && prod.rawMaterialsJson.isNotBlank()) {
                    item.copy(recipeSnapshot = prod.rawMaterialsJson)
                } else {
                    item
                }
            }

            // Insert Sale Header & Items
            val saleId = saleDao.insertSale(sale)
            val itemsWithSaleId = itemsWithSnapshots.map { it.copy(saleId = saleId) }
            saleDao.insertSaleItems(itemsWithSaleId)

            if (shouldTrackStock) {
                val modDao = posDatabase.productModernizationDao()
                for (item in itemsWithSaleId) {
                    val product = productDao.getProductById(item.productId) ?: continue
                    val strategy = product.inventoryStrategy

                    // 1. Variant-level stock deduction (never double-deduct parent stock!)
                    if (item.variantId > 0L) {
                        val variant = modDao.getVariantById(item.variantId)
                        if (variant != null && variant.trackInventory) {
                            val beforeVarStock = variant.stockQuantity
                            val change = -item.quantity
                            val afterVarStock = (beforeVarStock + change).coerceAtLeast(0)
                            modDao.updateVariant(variant.copy(stockQuantity = afterVarStock))

                            val mov = InventoryMovementEntity(
                                entityId = "${item.productId}:VAR:${variant.id}",
                                entityType = "PRODUCT_VARIANT",
                                entityName = "${product.name} (${variant.variantName})",
                                movementType = MovementType.SALE.name,
                                quantityBefore = beforeVarStock.toDouble(),
                                quantityChange = change.toDouble(),
                                quantityAfter = afterVarStock.toDouble(),
                                unit = variant.unit.ifBlank { product.unit },
                                referenceId = "Bill #${sale.receiptNumber}",
                                reason = "POS Variant Sale Bill #${sale.receiptNumber}",
                                staffName = sale.cashierName
                            )
                            val movId = inventoryMovementDao.insertMovement(mov)
                            queuedActions.add(
                                QueuedStockSyncAction(
                                    targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                                    targetLocalKey = variant.id.toString(),
                                    delta = change.toDouble(),
                                    movementType = MovementType.SALE.name,
                                    referenceId = "Bill #${sale.receiptNumber}",
                                    movement = mov.copy(id = movId)
                                )
                            )
                        }
                    } else if (product.trackInventory && (strategy == "MANUAL" || strategy == "MANUAL_AND_RAW" || (!product.useRawMaterials))) {
                        // Finished product stock deduction (non-stock items and Mode B CALCULATED_FROM_RAW skip this)
                        val beforeStock = product.stockQuantity
                        val change = -item.quantity
                        val afterStock = (beforeStock + change).coerceAtLeast(0)
                        productDao.adjustStock(item.productId, change)

                        val mov = InventoryMovementEntity(
                            entityId = item.productId.toString(),
                            entityType = "PRODUCT",
                            entityName = item.productName,
                            movementType = MovementType.SALE.name,
                            quantityBefore = beforeStock.toDouble(),
                            quantityChange = change.toDouble(),
                            quantityAfter = afterStock.toDouble(),
                            unit = product.unit,
                            referenceId = "Bill #${sale.receiptNumber}",
                            reason = "POS Sale Bill #${sale.receiptNumber}",
                            staffName = sale.cashierName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = item.productId.toString(),
                                delta = change.toDouble(),
                                movementType = MovementType.SALE.name,
                                referenceId = "Bill #${sale.receiptNumber}",
                                movement = mov.copy(id = movId)
                            )
                        )
                    }

                    // 2. If strategy is MANUAL_AND_RAW (Mode A) or CALCULATED_FROM_RAW (Mode B), deduct raw materials
                    if (product.useRawMaterials && product.rawMaterialsJson.isNotBlank()) {
                        val ingredients = parseRecipeIngredients(product.rawMaterialsJson)
                        for (ing in ingredients) {
                            val raw = rawMaterialDao.getRawMaterialById(ing.rawMaterialId)
                                ?: rawMaterialDao.getAllRawMaterials().find { it.name.equals(ing.name, ignoreCase = true) }
                            if (raw != null) {
                                val requiredQty = ing.quantity * item.quantity
                                val convertedDeduction = UnitConversionEngine.convert(
                                    quantity = requiredQty,
                                    fromUnit = ing.unit,
                                    toUnit = raw.unit
                                ) ?: requiredQty

                                val beforeRawStock = raw.currentStock
                                val rawChange = -convertedDeduction
                                val afterRawStock = (beforeRawStock + rawChange).coerceAtLeast(0.0)

                                rawMaterialDao.adjustStock(raw.id, rawChange)

                                val mov = InventoryMovementEntity(
                                    entityId = raw.id,
                                    entityType = "RAW_MATERIAL",
                                    entityName = raw.name,
                                    movementType = MovementType.SALE.name,
                                    quantityBefore = beforeRawStock,
                                    quantityChange = rawChange,
                                    quantityAfter = afterRawStock,
                                    unit = raw.unit,
                                    referenceId = "Bill #${sale.receiptNumber}",
                                    reason = "Deduction for ${item.quantity}x ${item.productName} (Bill #${sale.receiptNumber})",
                                    staffName = sale.cashierName
                                )
                                val movId = inventoryMovementDao.insertMovement(mov)
                                queuedActions.add(
                                    QueuedStockSyncAction(
                                        targetEntityType = com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
                                        targetLocalKey = raw.id,
                                        delta = rawChange,
                                        movementType = MovementType.SALE.name,
                                        referenceId = "Bill #${sale.receiptNumber}",
                                        movement = mov.copy(id = movId)
                                    )
                                )
                            }
                        }
                    }
                }
            }

            context?.let { LowStockBackgroundService.startService(it) }
            saleId
        }
        enqueueSyncSale(committedSaleId)
        enqueueQueuedStockActions(queuedActions)
        committedSaleId
    }

    /**
     * Reverses a sale safely using historical unitCost & recipe snapshots stored at sale time.
     * - Idempotent: ignores sales already marked REFUNDED or VOIDED.
     * - Restockable returns restore stock and recalculate moving weighted-average cost using item.unitCost.
     * - Damaged returns (isDamaged = true) do NOT inflate sellable stock; recorded as WASTAGE/DAMAGED audit entry.
     * - Cash refunds update the active CashSessionEntity and cash drawer movement log.
     * - Earned loyalty points linked to this sale are reversed accurately.
     */
    suspend fun refundSale(
        saleId: Long,
        restockItems: Boolean = true,
        isDamaged: Boolean = false,
        reason: String = "Sales Return & Refund"
    ): Boolean = withContext(Dispatchers.IO) {
        val queuedActions = mutableListOf<QueuedStockSyncAction>()
        val postCommitSync = mutableListOf<suspend () -> Unit>()
        val refunded = posDatabase.withTransaction {
            val saleWithItems = saleDao.getSaleWithItemsById(saleId) ?: return@withTransaction false
            val sale = saleWithItems.sale
            if (sale.status == "REFUNDED" || sale.status == "VOIDED") {
                // Prevent double reversal (POS-006 idempotency)
                return@withTransaction false
            }

            saleDao.markSaleRefunded(saleId)

            val noteReason = if (isDamaged) {
                "$reason (Damaged / Non-restockable)"
            } else if (!restockItems) {
                "$reason (No Restock)"
            } else {
                reason
            }

            // Record official Credit Note adjustment linked to original receipt
            val creditNote = com.example.data.model.CreditDebitNoteEntity(
                noteNumber = "CN-${sale.receiptNumber}",
                originalReceiptNumber = sale.receiptNumber,
                noteType = "CREDIT_NOTE",
                timestamp = System.currentTimeMillis(),
                reason = noteReason,
                taxableAdjustment = -sale.taxableAmount,
                cgstAdjustment = -sale.cgstAmount,
                sgstAdjustment = -sale.sgstAmount,
                utgstAdjustment = -sale.utgstAmount,
                igstAdjustment = -sale.igstAmount,
                cessAdjustment = -sale.cessAmount,
                totalTaxAdjustment = -sale.totalTax,
                totalAmountAdjustment = -sale.totalAmount,
                customerName = sale.customerName,
                customerGstin = sale.customerGstin,
                staffName = sale.cashierName
            )
            val cnId = posDatabase.purchaseDao().insertCreditDebitNote(creditNote)
            postCommitSync.add { enqueueSyncCreditDebitNote(creditNote.copy(id = cnId)) }

            val items = saleDao.getSaleItemsBySaleId(saleId)
            for (item in items) {
                val product = productDao.getProductById(item.productId)
                val strategy = product?.inventoryStrategy ?: "MANUAL"

                if (product != null && (strategy == "MANUAL" || strategy == "MANUAL_AND_RAW" || !product.useRawMaterials)) {
                    if (restockItems && !isDamaged) {
                        val beforeStock = product.stockQuantity
                        val change = item.quantity
                        val afterStock = beforeStock + change
                        val originalCostSnapshot = when {
                            item.unitCost > 0.0 -> item.unitCost
                            product.averageCostPrice > 0.0 -> product.averageCostPrice
                            else -> product.purchasePrice
                        }
                        val currentAvg = if (product.averageCostPrice > 0.0) product.averageCostPrice else product.purchasePrice
                        val (_, newAvgCost) = DynamicCostingEngine.calculateSalesReturnValuation(
                            existingQuantity = beforeStock.toDouble(),
                            existingAverageCost = currentAvg,
                            returnedQuantity = change.toDouble(),
                            originalSaleUnitCostSnapshot = originalCostSnapshot
                        )
                        productDao.updateProduct(
                            product.copy(
                                stockQuantity = afterStock,
                                averageCostPrice = newAvgCost
                            )
                        )
                        val mov = InventoryMovementEntity(
                            entityId = item.productId.toString(),
                            entityType = "PRODUCT",
                            entityName = item.productName,
                            movementType = MovementType.RETURN.name,
                            quantityBefore = beforeStock.toDouble(),
                            quantityChange = change.toDouble(),
                            quantityAfter = afterStock.toDouble(),
                            unit = product.unit,
                            referenceId = "Refund #${sale.receiptNumber}",
                            reason = "Restockable sales return @ ₹%.2f (Avg Cost: ₹%.2f)".format(
                                java.util.Locale.US, originalCostSnapshot, newAvgCost
                            ),
                            staffName = sale.cashierName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = item.productId.toString(),
                                delta = change.toDouble(),
                                movementType = MovementType.RETURN.name,
                                unitCost = originalCostSnapshot,
                                referenceId = "Refund #${sale.receiptNumber}",
                                movement = mov.copy(id = movId)
                            )
                        )
                    } else if (isDamaged) {
                        // Damaged sales return: do NOT add unsellable units back into sellable stock
                        val mov = InventoryMovementEntity(
                            entityId = item.productId.toString(),
                            entityType = "PRODUCT",
                            entityName = item.productName,
                            movementType = MovementType.WASTAGE.name,
                            quantityBefore = product.stockQuantity.toDouble(),
                            quantityChange = 0.0,
                            quantityAfter = product.stockQuantity.toDouble(),
                            unit = product.unit,
                            referenceId = "Damaged Return #${sale.receiptNumber}",
                            reason = "Damaged sales return (${item.quantity} ${product.unit} written off — not restocked)",
                            staffName = sale.cashierName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = item.productId.toString(),
                                delta = 0.0,
                                movementType = MovementType.WASTAGE.name,
                                referenceId = "Damaged Return #${sale.receiptNumber}",
                                movement = mov.copy(id = movId)
                            )
                        )
                    }
                }

                // Restock raw materials using exact sale-time recipe snapshot (only if restockable & undamaged)
                if (restockItems && !isDamaged && item.recipeSnapshot.isNotBlank()) {
                    val ingredients = parseRecipeIngredients(item.recipeSnapshot)
                    for (ing in ingredients) {
                        val raw = rawMaterialDao.getRawMaterialById(ing.rawMaterialId)
                            ?: rawMaterialDao.getAllRawMaterials().find { it.name.equals(ing.name, ignoreCase = true) }
                        if (raw != null) {
                            val requiredQty = ing.quantity * item.quantity
                            val convertedRestock = UnitConversionEngine.convert(
                                quantity = requiredQty,
                                fromUnit = ing.unit,
                                toUnit = raw.unit
                            ) ?: requiredQty

                            val beforeRawStock = raw.currentStock
                            val rawChange = convertedRestock
                            val afterRawStock = beforeRawStock + rawChange

                            rawMaterialDao.adjustStock(raw.id, rawChange)

                            val mov = InventoryMovementEntity(
                                entityId = raw.id,
                                entityType = "RAW_MATERIAL",
                                entityName = raw.name,
                                movementType = MovementType.RETURN.name,
                                quantityBefore = beforeRawStock,
                                quantityChange = rawChange,
                                quantityAfter = afterRawStock,
                                unit = raw.unit,
                                referenceId = "Refund #${sale.receiptNumber}",
                                reason = "Restock from refunded ${item.quantity}x ${item.productName}",
                                staffName = sale.cashierName
                            )
                            val movId = inventoryMovementDao.insertMovement(mov)
                            queuedActions.add(
                                QueuedStockSyncAction(
                                    targetEntityType = com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
                                    targetLocalKey = raw.id,
                                    delta = rawChange,
                                    movementType = MovementType.RETURN.name,
                                    referenceId = "Refund #${sale.receiptNumber}",
                                    movement = mov.copy(id = movId)
                                )
                            )
                        }
                    }
                }
            }

            // Record cash refund in active cash drawer session if refunded sale was cash
            if (sale.paymentMethod.equals("CASH", ignoreCase = true) && sale.totalAmount > 0.0) {
                val activeSession = posDatabase.masterUpdateDao().getActiveCashSessionSync()
                if (activeSession != null) {
                    val newCashRefunds = activeSession.cashRefunds + sale.totalAmount
                    val newExpected = activeSession.openingCash + activeSession.cashSales +
                        activeSession.cashCreditCollections + activeSession.cashDeposits -
                        activeSession.cashWithdrawals - newCashRefunds
                    val updatedSession = activeSession.copy(
                        cashRefunds = newCashRefunds,
                        expectedClosingCash = newExpected
                    )
                    posDatabase.masterUpdateDao().updateCashSession(updatedSession)
                    val cashMov = com.example.data.model.CashDrawerMovementEntity(
                        sessionId = activeSession.id,
                        movementType = "REFUND",
                        amount = sale.totalAmount,
                        reason = "Cash refund for Bill #${sale.receiptNumber}",
                        operatorName = sale.cashierName.ifBlank { "Owner" }
                    )
                    val cashMovId = posDatabase.masterUpdateDao().insertCashMovement(cashMov)
                    postCommitSync.add {
                        enqueueSyncCashSession(updatedSession)
                        enqueueSyncCashMovement(cashMov.copy(id = cashMovId))
                    }
                }
            }

            // Reverse any earned loyalty points for this refunded sale
            reverseLoyaltyForSaleInternal(sale, postCommitSync)

            context?.let { LowStockBackgroundService.startService(it) }
            true
        }
        if (refunded) {
            enqueueSyncSale(saleId)
            enqueueQueuedStockActions(queuedActions)
            postCommitSync.forEach { it() }
        }
        refunded
    }

    /**
     * Voids/cancels a completed sale (distinct from Sales Return/REFUNDED for POS-014 audit clarity).
     * Idempotent, restores stock & weighted average, reverses cash session and loyalty points.
     */
    suspend fun voidSale(
        saleId: Long,
        reason: String = "Cancelled / Voided Bill",
        staffName: String = "Owner"
    ): Boolean = withContext(Dispatchers.IO) {
        val queuedActions = mutableListOf<QueuedStockSyncAction>()
        val postCommitSync = mutableListOf<suspend () -> Unit>()
        val voided = posDatabase.withTransaction {
            val saleWithItems = saleDao.getSaleWithItemsById(saleId) ?: return@withTransaction false
            val sale = saleWithItems.sale
            if (sale.status == "VOIDED" || sale.status == "REFUNDED") {
                return@withTransaction false
            }

            saleDao.updateSaleStatus(saleId, "VOIDED")

            val items = saleDao.getSaleItemsBySaleId(saleId)
            for (item in items) {
                val product = productDao.getProductById(item.productId)
                if (product != null && (!product.useRawMaterials || product.inventoryStrategy != "RAW_ONLY")) {
                    val beforeStock = product.stockQuantity
                    val afterStock = beforeStock + item.quantity
                    productDao.adjustStock(item.productId, item.quantity)
                    val mov = InventoryMovementEntity(
                        entityId = item.productId.toString(),
                        entityType = "PRODUCT",
                        entityName = item.productName,
                        movementType = MovementType.CORRECTION.name,
                        quantityBefore = beforeStock.toDouble(),
                        quantityChange = item.quantity.toDouble(),
                        quantityAfter = afterStock.toDouble(),
                        unit = product.unit,
                        referenceId = "Void #${sale.receiptNumber}",
                        reason = reason,
                        staffName = staffName.ifBlank { sale.cashierName }
                    )
                    val movId = inventoryMovementDao.insertMovement(mov)
                    queuedActions.add(
                        QueuedStockSyncAction(
                            targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                            targetLocalKey = item.productId.toString(),
                            delta = item.quantity.toDouble(),
                            movementType = MovementType.CORRECTION.name,
                            referenceId = "Void #${sale.receiptNumber}",
                            movement = mov.copy(id = movId)
                        )
                    )
                }
            }

            if (sale.paymentMethod.equals("CASH", ignoreCase = true) && sale.totalAmount > 0.0) {
                val activeSession = posDatabase.masterUpdateDao().getActiveCashSessionSync()
                if (activeSession != null) {
                    val newCashRefunds = activeSession.cashRefunds + sale.totalAmount
                    val newExpected = activeSession.openingCash + activeSession.cashSales +
                        activeSession.cashCreditCollections + activeSession.cashDeposits -
                        activeSession.cashWithdrawals - newCashRefunds
                    val updatedSession = activeSession.copy(
                        cashRefunds = newCashRefunds,
                        expectedClosingCash = newExpected
                    )
                    posDatabase.masterUpdateDao().updateCashSession(updatedSession)
                    val cashMov = com.example.data.model.CashDrawerMovementEntity(
                        sessionId = activeSession.id,
                        movementType = "REFUND",
                        amount = sale.totalAmount,
                        reason = "Voided Cash Bill #${sale.receiptNumber}: $reason",
                        operatorName = staffName.ifBlank { "Owner" }
                    )
                    val cashMovId = posDatabase.masterUpdateDao().insertCashMovement(cashMov)
                    postCommitSync.add {
                        enqueueSyncCashSession(updatedSession)
                        enqueueSyncCashMovement(cashMov.copy(id = cashMovId))
                    }
                }
            }

            reverseLoyaltyForSaleInternal(sale, postCommitSync)
            true
        }
        if (voided) {
            enqueueSyncSale(saleId)
            enqueueQueuedStockActions(queuedActions)
            postCommitSync.forEach { it() }
        }
        voided
    }

    // =========================================================================
    // CANONICAL RETURNS & REFUNDS OPERATIONAL WORKFLOW (ROOM v18)
    // =========================================================================

    data class ProcessReturnOutcome(
        val salesReturn: com.example.data.model.SalesReturnWithItems,
        val refundRecord: com.example.data.model.RefundRecordEntity?,
        val isDuplicateReplay: Boolean
    )

    /**
     * Processes a partial or full customer sales return atomically inside a Room transaction.
     *
     * Guarantees:
     * - Strict idempotency via unique [operationKey] (replays return existing record with zero double mutation).
     * - Original [SaleEntity] and [SaleItemEntity] rows are NEVER overwritten.
     * - Defective items never inflate saleable stock and never decrement stock a second time.
     * - Recipe-produced food items never restore raw ingredients back to raw-material stock.
     * - Resaleable non-recipe items restock once using original unitCostSnapshot weighted average.
     * - Pending inspection items enter QUARANTINE without touching saleable stock until approved.
     * - Credit bills reduce unpaid receivable via RETURN_CREDIT before disbursing cash.
     * - Cash drawer sessions update ONLY when an immediate CASH payout actually occurs.
     * - Loyalty points reverse proportionally and idempotently per return reference.
     */
    suspend fun processItemReturn(
        saleId: Long,
        lineRequests: List<ReturnsRefundsEngine.ReturnLineRequest>,
        resolutionType: com.example.data.model.ReturnResolutionType,
        refundMethod: String = "CASH",
        paymentReference: String = "",
        notes: String = "",
        operatorName: String = "Owner",
        operationKey: String = "ret_${saleId}_${java.util.UUID.randomUUID()}"
    ): Result<ProcessReturnOutcome> = withContext(Dispatchers.IO) {
        try {
            val queuedActions = mutableListOf<QueuedStockSyncAction>()
            val postCommitSync = mutableListOf<suspend () -> Unit>()
            val outcome = posDatabase.withTransaction {
                val returnsDao = posDatabase.returnsRefundsDao()
                val cleanKey = operationKey.trim().ifBlank { "ret_${saleId}_${java.util.UUID.randomUUID()}" }

                // 1. Idempotency check
                val existingHeader = returnsDao.getReturnByOperationKey(cleanKey)
                if (existingHeader != null) {
                    val existingWithItems = returnsDao.getReturnWithItemsById(existingHeader.id)
                        ?: com.example.data.model.SalesReturnWithItems(existingHeader, emptyList())
                    val existingRefund = returnsDao.getRefundsForReturnSync(existingHeader.id).firstOrNull()
                    return@withTransaction ProcessReturnOutcome(
                        salesReturn = existingWithItems,
                        refundRecord = existingRefund,
                        isDuplicateReplay = true
                    )
                }

                // 2. Load original invoice & guard eligibility
                val saleWithItems = saleDao.getSaleWithItemsById(saleId)
                    ?: throw IllegalArgumentException("Original invoice not found.")
                val sale = saleWithItems.sale
                val statusUpper = sale.status.trim().uppercase()
                if (statusUpper == "VOIDED" || statusUpper == "CANCELLED") {
                    throw IllegalStateException("Cannot process a return on a ${statusUpper.lowercase()} bill.")
                }

                val activeRequests = lineRequests.filter { it.returnQuantity > 1e-6 }
                if (activeRequests.isEmpty()) {
                    throw IllegalArgumentException("Select at least one item with a valid return quantity.")
                }

                // 3. Validate remaining returnable quantities against prior committed returns
                val priorReturns = returnsDao.getReturnsForSaleSync(saleId)
                val remainingMap = ReturnsRefundsEngine.remainingQuantitiesBySaleItem(saleWithItems, priorReturns)
                for (req in activeRequests) {
                    val remaining = remainingMap[req.saleItem.id] ?: 0.0
                    if (req.returnQuantity > remaining + 1e-6) {
                        throw IllegalArgumentException(
                            "Return quantity for ${req.saleItem.productName} exceeds remaining returnable quantity (${ReturnsRefundsEngine.formatQty(remaining)})."
                        )
                    }
                    if (req.reason == com.example.data.model.ReturnReasonOption.OTHER && notes.isBlank()) {
                        throw IllegalArgumentException("Please enter a short note explaining the 'Other' return reason.")
                    }
                }

                // 4. Deterministic valuation from original invoice snapshots
                val computed = ReturnsRefundsEngine.calculateReturn(
                    saleWithItems = saleWithItems,
                    priorReturns = priorReturns,
                    requests = activeRequests
                )
                if (computed.totalReturnValue <= 0.005 && computed.totalReturnedUnits <= 1e-6) {
                    throw IllegalArgumentException("Computed return value must be greater than zero.")
                }

                val now = System.currentTimeMillis()
                val effectiveOperator = operatorName.trim().ifBlank { sale.cashierName.ifBlank { "Owner" } }

                // 5. Generate unique Return Reference (RET-<bill>-01, -02, ...)
                val existingReturnCount = returnsDao.countReturnsForSale(saleId)
                val returnNumber = ReturnsRefundsEngine.formatReturnReference(sale.receiptNumber, existingReturnCount + 1)

                val hasQuarantine = computed.lines.any {
                    it.stockDisposition == com.example.data.model.StockDisposition.QUARANTINE ||
                        it.condition == com.example.data.model.ReturnItemCondition.INSPECTION_PENDING
                }
                val docStatus = if (hasQuarantine) {
                    com.example.data.model.ReturnDocumentStatus.PENDING_REVIEW.code
                } else {
                    com.example.data.model.ReturnDocumentStatus.COMPLETED.code
                }

                // 6. Determine customer credit due reduction vs cash/UPI payable refund
                val allPayments = posDatabase.customerPaymentDao().getAllPayments()
                val (_, unpaidCreditDue) = com.example.ui.screens.reports.sales.SalesReportCalculationEngine
                    .computeSalePaymentStatus(saleWithItems, allPayments)
                val isCreditSale = sale.paymentMethod.contains("CREDIT", ignoreCase = true) ||
                    statusUpper == "CREDIT"

                val creditReduced = if (
                    (resolutionType == com.example.data.model.ReturnResolutionType.CREDIT_ADJUSTMENT || isCreditSale) &&
                    unpaidCreditDue > 0.005
                ) {
                    ReturnsRefundsEngine.round2(minOf(computed.totalReturnValue, unpaidCreditDue))
                } else {
                    0.0
                }
                val payableRefundAmount = ReturnsRefundsEngine.round2((computed.totalReturnValue - creditReduced).coerceAtLeast(0.0))

                // 7. Insert canonical SalesReturnEntity header & items
                val primaryReasonCode = computed.lines.first().reason.code
                val headerEntity = com.example.data.model.SalesReturnEntity(
                    returnNumber = returnNumber,
                    operationKey = cleanKey,
                    saleId = sale.id,
                    originalReceiptNumber = sale.receiptNumber,
                    customerId = sale.customerId,
                    customerName = sale.customerName,
                    customerPhone = sale.customerPhone,
                    timestamp = now,
                    status = docStatus,
                    primaryReason = primaryReasonCode,
                    notes = notes.trim(),
                    operatorName = effectiveOperator,
                    subtotalReturned = computed.subtotalReturned,
                    itemDiscountAdjustment = computed.itemDiscountAdjustment,
                    billDiscountAdjustment = computed.billDiscountAdjustment,
                    taxAdjustment = computed.taxAdjustment,
                    totalReturnValue = computed.totalReturnValue,
                    totalReturnedUnits = computed.totalReturnedUnits,
                    defectiveUnits = computed.defectiveUnits,
                    resolutionType = resolutionType.code,
                    creditBalanceReduced = creditReduced
                )
                val returnId = returnsDao.insertReturnHeader(headerEntity)

                // 8. Process each line: snapshot + strict stock disposition
                val itemEntities = mutableListOf<com.example.data.model.SalesReturnItemEntity>()
                for (line in computed.lines) {
                    val product = productDao.getProductById(line.saleItem.productId)
                    val isRecipeProd = (product?.useRawMaterials == true) || line.saleItem.recipeSnapshot.isNotBlank()
                    val effectiveDisposition = if (isRecipeProd && line.stockDisposition == com.example.data.model.StockDisposition.RESTOCKED) {
                        // Phase 13.4: Prepared / recipe food items must NOT restore raw ingredients
                        com.example.data.model.StockDisposition.NOT_RESTOCKED
                    } else {
                        line.stockDisposition
                    }

                    itemEntities.add(
                        com.example.data.model.SalesReturnItemEntity(
                            returnId = returnId,
                            saleId = sale.id,
                            saleItemId = line.saleItem.id,
                            productId = line.saleItem.productId,
                            productName = line.saleItem.productName,
                            category = line.saleItem.category,
                            unit = line.unit,
                            originalQuantity = line.saleItem.quantity.toDouble(),
                            returnedQuantity = line.returnQuantity,
                            unitPriceSnapshot = line.saleItem.unitPrice,
                            unitCostSnapshot = line.saleItem.unitCost,
                            itemDiscountAllocated = line.itemDiscountAllocated,
                            billDiscountAllocated = line.billDiscountAllocated,
                            taxRateSnapshot = line.saleItem.taxRate,
                            pricingModeSnapshot = line.saleItem.pricingMode,
                            taxAdjustment = line.taxAdjustment,
                            lineReturnValue = line.lineReturnValue,
                            reason = line.reason.code,
                            itemCondition = line.condition.code,
                            stockDisposition = effectiveDisposition.code,
                            wasRecipeProduct = isRecipeProd
                        )
                    )

                    if (product != null) {
                        when (effectiveDisposition) {
                            com.example.data.model.StockDisposition.RESTOCKED -> {
                                val stockDelta = kotlin.math.round(line.returnQuantity).toInt().coerceAtLeast(1)
                                if (line.saleItem.variantId > 0L) {
                                    // Restore exact variant stock without double-counting parent product stock
                                    val modDao = posDatabase.productModernizationDao()
                                    val variant = modDao.getVariantById(line.saleItem.variantId)
                                    if (variant != null) {
                                        val beforeVarStock = variant.stockQuantity
                                        val afterVarStock = beforeVarStock + stockDelta
                                        val origCost = when {
                                            line.saleItem.unitCost > 0.0 -> line.saleItem.unitCost
                                            variant.averageCostPrice > 0.0 -> variant.averageCostPrice
                                            else -> variant.costPrice
                                        }
                                        val currentVarAvg = if (variant.averageCostPrice > 0.0) variant.averageCostPrice else variant.costPrice
                                        val (_, newVarAvg) = DynamicCostingEngine.calculateSalesReturnValuation(
                                            existingQuantity = beforeVarStock.toDouble(),
                                            existingAverageCost = currentVarAvg,
                                            returnedQuantity = stockDelta.toDouble(),
                                            originalSaleUnitCostSnapshot = origCost
                                        )
                                        modDao.updateVariant(
                                            variant.copy(
                                                stockQuantity = afterVarStock,
                                                averageCostPrice = newVarAvg
                                            )
                                        )
                                        val mov = InventoryMovementEntity(
                                            entityId = "${product.id}:VAR:${variant.id}",
                                            entityType = "PRODUCT_VARIANT",
                                            entityName = "${product.name} (${variant.variantName})",
                                            movementType = MovementType.RETURN.name,
                                            quantityBefore = beforeVarStock.toDouble(),
                                            quantityChange = stockDelta.toDouble(),
                                            quantityAfter = afterVarStock.toDouble(),
                                            unit = variant.unit.ifBlank { product.unit },
                                            referenceId = "Return $returnNumber",
                                            reason = "Resaleable variant return (${line.reason.label}) @ ₹%.2f".format(
                                                java.util.Locale.US, origCost
                                            ),
                                            staffName = effectiveOperator
                                        )
                                        val movId = inventoryMovementDao.insertMovement(mov)
                                        queuedActions.add(
                                            QueuedStockSyncAction(
                                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                                                targetLocalKey = variant.id.toString(),
                                                delta = stockDelta.toDouble(),
                                                movementType = MovementType.RETURN.name,
                                                unitCost = origCost,
                                                referenceId = "Return $returnNumber",
                                                movement = mov.copy(id = movId)
                                            )
                                        )
                                    }
                                } else {
                                    // Only non-recipe resaleable goods increment saleable stock once
                                    val beforeStock = product.stockQuantity
                                    val afterStock = beforeStock + stockDelta
                                    val origCost = when {
                                        line.saleItem.unitCost > 0.0 -> line.saleItem.unitCost
                                        product.averageCostPrice > 0.0 -> product.averageCostPrice
                                        else -> product.purchasePrice
                                    }
                                    val currentAvg = if (product.averageCostPrice > 0.0) product.averageCostPrice else product.purchasePrice
                                    val (_, newAvgCost) = DynamicCostingEngine.calculateSalesReturnValuation(
                                        existingQuantity = beforeStock.toDouble(),
                                        existingAverageCost = currentAvg,
                                        returnedQuantity = stockDelta.toDouble(),
                                        originalSaleUnitCostSnapshot = origCost
                                    )
                                    productDao.updateProduct(
                                        product.copy(
                                            stockQuantity = afterStock,
                                            averageCostPrice = newAvgCost
                                        )
                                    )
                                    val mov = InventoryMovementEntity(
                                        entityId = product.id.toString(),
                                        entityType = "PRODUCT",
                                        entityName = line.saleItem.productName,
                                        movementType = MovementType.RETURN.name,
                                        quantityBefore = beforeStock.toDouble(),
                                        quantityChange = stockDelta.toDouble(),
                                        quantityAfter = afterStock.toDouble(),
                                        unit = product.unit,
                                        referenceId = "Return $returnNumber",
                                        reason = "Resaleable customer return (${line.reason.label}) @ ₹%.2f".format(
                                            java.util.Locale.US, origCost
                                        ),
                                        staffName = effectiveOperator
                                    )
                                    val movId = inventoryMovementDao.insertMovement(mov)
                                    queuedActions.add(
                                        QueuedStockSyncAction(
                                            targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                            targetLocalKey = product.id.toString(),
                                            delta = stockDelta.toDouble(),
                                            movementType = MovementType.RETURN.name,
                                            unitCost = origCost,
                                            referenceId = "Return $returnNumber",
                                            movement = mov.copy(id = movId)
                                        )
                                    )
                                }
                            }
                            com.example.data.model.StockDisposition.NOT_RESTOCKED -> {
                                // Defective / Recipe non-restockable: NEVER modify saleable stock!
                                val reasonDesc = if (isRecipeProd) {
                                    "Prepared/recipe item return (${ReturnsRefundsEngine.formatQty(line.returnQuantity)} ${line.unit}) — raw ingredients not restocked"
                                } else {
                                    "Defective/non-restockable return (${ReturnsRefundsEngine.formatQty(line.returnQuantity)} ${line.unit}) — ${line.reason.label}"
                                }
                                val mov = InventoryMovementEntity(
                                    entityId = product.id.toString(),
                                    entityType = "PRODUCT",
                                    entityName = line.saleItem.productName,
                                    movementType = MovementType.WASTAGE.name,
                                    quantityBefore = product.stockQuantity.toDouble(),
                                    quantityChange = 0.0,
                                    quantityAfter = product.stockQuantity.toDouble(),
                                    unit = product.unit,
                                    referenceId = "Return $returnNumber",
                                    reason = reasonDesc,
                                    staffName = effectiveOperator
                                )
                                val movId = inventoryMovementDao.insertMovement(mov)
                                queuedActions.add(
                                    QueuedStockSyncAction(
                                        targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                        targetLocalKey = product.id.toString(),
                                        delta = 0.0,
                                        movementType = MovementType.WASTAGE.name,
                                        referenceId = "Return $returnNumber",
                                        movement = mov.copy(id = movId)
                                    )
                                )
                            }
                            com.example.data.model.StockDisposition.QUARANTINE -> {
                                // Inspection Pending: hold out of saleable stock until inspected
                                val mov = InventoryMovementEntity(
                                    entityId = product.id.toString(),
                                    entityType = "PRODUCT",
                                    entityName = line.saleItem.productName,
                                    movementType = MovementType.CORRECTION.name,
                                    quantityBefore = product.stockQuantity.toDouble(),
                                    quantityChange = 0.0,
                                    quantityAfter = product.stockQuantity.toDouble(),
                                    unit = product.unit,
                                    referenceId = "Quarantine $returnNumber",
                                    reason = "Returned item held for inspection (${ReturnsRefundsEngine.formatQty(line.returnQuantity)} ${line.unit})",
                                    staffName = effectiveOperator
                                )
                                val movId = inventoryMovementDao.insertMovement(mov)
                                queuedActions.add(
                                    QueuedStockSyncAction(
                                        targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                        targetLocalKey = product.id.toString(),
                                        delta = 0.0,
                                        movementType = MovementType.CORRECTION.name,
                                        referenceId = "Quarantine $returnNumber",
                                        movement = mov.copy(id = movId)
                                    )
                                )
                            }
                        }
                    }
                }
                returnsDao.insertReturnItems(itemEntities)

                // 9. Record GST Credit Note for tax & P&L reconciliation
                val taxAdj = computed.taxAdjustment
                val taxableAdj = computed.taxableAdjustment
                val isInterState = sale.igstAmount > 0.0 && sale.cgstAmount == 0.0 && sale.sgstAmount == 0.0
                val creditNote = com.example.data.model.CreditDebitNoteEntity(
                    noteNumber = "CN-$returnNumber",
                    originalReceiptNumber = sale.receiptNumber,
                    noteType = "CREDIT_NOTE",
                    timestamp = now,
                    reason = "${computed.lines.first().reason.label}${if (notes.isNotBlank()) " — ${notes.trim()}" else ""}",
                    taxableAdjustment = -taxableAdj,
                    cgstAdjustment = if (!isInterState) -ReturnsRefundsEngine.round2(taxAdj / 2.0) else 0.0,
                    sgstAdjustment = if (!isInterState) -ReturnsRefundsEngine.round2(taxAdj / 2.0) else 0.0,
                    utgstAdjustment = 0.0,
                    igstAdjustment = if (isInterState) -taxAdj else 0.0,
                    cessAdjustment = 0.0,
                    totalTaxAdjustment = -taxAdj,
                    totalAmountAdjustment = -computed.totalReturnValue,
                    customerName = sale.customerName,
                    customerGstin = sale.customerGstin,
                    staffName = effectiveOperator
                )
                val cnId = posDatabase.purchaseDao().insertCreditDebitNote(creditNote)
                postCommitSync.add { enqueueSyncCreditDebitNote(creditNote.copy(id = cnId)) }

                // 10. Customer credit receivable reduction (if applicable)
                if (creditReduced > 0.005) {
                    val payCount = posDatabase.customerPaymentDao().getAllPayments().size + 1
                    val retCreditPay = CustomerPaymentEntity(
                        paymentNumber = "RETCR-%06d".format(java.util.Locale.US, payCount),
                        customerId = sale.customerId,
                        customerName = sale.customerName.ifBlank { "Credit Customer" },
                        amount = creditReduced,
                        paymentMethod = "RETURN_CREDIT",
                        timestamp = now,
                        receivedBy = effectiveOperator,
                        notes = "Credit balance reduced by Return $returnNumber",
                        referenceBillId = sale.id,
                        referenceBillNumber = sale.receiptNumber,
                        allocationType = "MANUAL"
                    )
                    val retCrId = posDatabase.customerPaymentDao().insertPayment(retCreditPay)
                    postCommitSync.add { enqueueSyncCustomerPayment(retCreditPay.copy(id = retCrId)) }
                }

                // 11. Create separate financial RefundRecordEntity when monetary refund is owed
                var createdRefund: com.example.data.model.RefundRecordEntity? = null
                if (payableRefundAmount > 0.005) {
                    val existingRefundCount = returnsDao.countRefundsForSale(saleId)
                    val refundNumber = ReturnsRefundsEngine.formatRefundReference(sale.receiptNumber, existingRefundCount + 1)

                    val normalizedMethod = when (resolutionType) {
                        com.example.data.model.ReturnResolutionType.REFUND_CASH_NOW -> "CASH"
                        com.example.data.model.ReturnResolutionType.REFUND_UPI_MANUAL ->
                            refundMethod.trim().uppercase().ifBlank { "UPI" }
                        com.example.data.model.ReturnResolutionType.REFUND_PENDING ->
                            refundMethod.trim().uppercase().ifBlank { "CASH" }
                        com.example.data.model.ReturnResolutionType.CREDIT_ADJUSTMENT -> "CASH"
                        else -> refundMethod.trim().uppercase().ifBlank { "CASH" }
                    }

                    val isPaidNow = when (resolutionType) {
                        com.example.data.model.ReturnResolutionType.REFUND_CASH_NOW -> true
                        com.example.data.model.ReturnResolutionType.REFUND_UPI_MANUAL -> paymentReference.isNotBlank()
                        else -> false
                    }

                    val refundStatus = if (isPaidNow) {
                        com.example.data.model.RefundSettlementStatus.PAID.code
                    } else {
                        com.example.data.model.RefundSettlementStatus.PENDING.code
                    }

                    val manualUpiNote = if (resolutionType == com.example.data.model.ReturnResolutionType.REFUND_UPI_MANUAL) {
                        val base = if (isPaidNow) "Manually confirmed external transfer (not bank-verified)" else "Pending manual external UPI/Bank transfer"
                        if (notes.isNotBlank()) "$base • ${notes.trim()}" else base
                    } else {
                        notes.trim()
                    }

                    val refundEntity = com.example.data.model.RefundRecordEntity(
                        refundNumber = refundNumber,
                        operationKey = "${cleanKey}_refund",
                        saleId = sale.id,
                        originalReceiptNumber = sale.receiptNumber,
                        returnId = returnId,
                        returnNumber = returnNumber,
                        customerId = sale.customerId,
                        customerName = sale.customerName,
                        approvedAmount = payableRefundAmount,
                        paidAmount = if (isPaidNow) payableRefundAmount else 0.0,
                        method = normalizedMethod,
                        status = refundStatus,
                        reason = computed.lines.first().reason.label,
                        paymentReference = paymentReference.trim(),
                        operatorName = effectiveOperator,
                        approvedBy = effectiveOperator,
                        settledBy = if (isPaidNow) effectiveOperator else "",
                        createdAt = now,
                        settledAt = if (isPaidNow) now else null,
                        isPaymentReversal = false,
                        notes = manualUpiNote
                    )
                    val refundId = returnsDao.insertRefundRecord(refundEntity)
                    createdRefund = refundEntity.copy(id = refundId)

                    // Update Cash Drawer Session ONLY when physical CASH is disbursed right now
                    if (isPaidNow && normalizedMethod == "CASH") {
                        recordCashDrawerRefundInternal(
                            amount = payableRefundAmount,
                            reason = "Cash refund $refundNumber for Return $returnNumber (Bill #${sale.receiptNumber})",
                            operatorName = effectiveOperator,
                            postCommitSync = postCommitSync
                        )
                    }
                }

                // 12. Proportional, idempotent loyalty point reversal
                reverseLoyaltyForPartialReturnInternal(
                    sale = sale,
                    returnNumber = returnNumber,
                    returnValue = computed.totalReturnValue,
                    postCommitSync = postCommitSync
                )

                val savedWithItems = returnsDao.getReturnWithItemsById(returnId)
                    ?: com.example.data.model.SalesReturnWithItems(headerEntity.copy(id = returnId), itemEntities)

                ProcessReturnOutcome(
                    salesReturn = savedWithItems,
                    refundRecord = createdRefund,
                    isDuplicateReplay = false
                )
            }
            if (!outcome.isDuplicateReplay) {
                enqueueSyncSalesReturn(outcome.salesReturn.salesReturn.id)
                outcome.refundRecord?.let { enqueueSyncRefundRecord(it) }
                enqueueQueuedStockActions(queuedActions)
                postCommitSync.forEach { it() }
            }
            context?.let { LowStockBackgroundService.startService(it) }
            Result.success(outcome)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Settles a PENDING or PARTIALLY_PAID refund record (Journey 4).
     * Idempotent against retries and updates active CashSessionEntity only for CASH payouts.
     */
    suspend fun settlePendingRefund(
        refundId: Long,
        amountToPay: Double,
        method: String = "CASH",
        paymentReference: String = "",
        operatorName: String = "Owner",
        notes: String = ""
    ): Result<com.example.data.model.RefundRecordEntity> = withContext(Dispatchers.IO) {
        try {
            val postCommitSync = mutableListOf<suspend () -> Unit>()
            val updated = posDatabase.withTransaction {
                val returnsDao = posDatabase.returnsRefundsDao()
                val existing = returnsDao.getRefundById(refundId)
                    ?: throw IllegalArgumentException("Refund record not found.")

                if (existing.status == com.example.data.model.RefundSettlementStatus.PAID.code) {
                    throw IllegalStateException("Refund ${existing.refundNumber} is already paid.")
                }
                if (existing.status == com.example.data.model.RefundSettlementStatus.REVERSED.code) {
                    throw IllegalStateException("Cannot pay a reversed refund.")
                }

                val roundedPay = ReturnsRefundsEngine.round2(amountToPay)
                val remaining = existing.remainingPayable
                if (roundedPay <= 0.005) {
                    throw IllegalArgumentException("Payment amount must be greater than zero.")
                }
                if (roundedPay > remaining + 0.005) {
                    throw IllegalArgumentException(
                        "Amount exceeds remaining payable (${ReturnsRefundsEngine.formatMoney(remaining)})."
                    )
                }

                val newPaid = ReturnsRefundsEngine.round2((existing.paidAmount + roundedPay).coerceAtMost(existing.approvedAmount))
                val isFullyPaid = newPaid >= existing.approvedAmount - 0.005
                val normalizedMethod = method.trim().uppercase().ifBlank { existing.method }
                val effectiveOperator = operatorName.trim().ifBlank { "Owner" }
                val now = System.currentTimeMillis()

                val combinedNotes = listOfNotNull(
                    existing.notes.takeIf { it.isNotBlank() },
                    notes.trim().takeIf { it.isNotBlank() },
                    if (normalizedMethod != "CASH") "Manually confirmed external transfer (not bank-verified)" else null
                ).distinct().joinToString(" • ")

                val updatedRecord = existing.copy(
                    paidAmount = newPaid,
                    method = normalizedMethod,
                    status = if (isFullyPaid) {
                        com.example.data.model.RefundSettlementStatus.PAID.code
                    } else {
                        com.example.data.model.RefundSettlementStatus.PARTIALLY_PAID.code
                    },
                    paymentReference = paymentReference.trim().ifBlank { existing.paymentReference },
                    settledBy = effectiveOperator,
                    settledAt = now,
                    notes = combinedNotes
                )
                returnsDao.updateRefundRecord(updatedRecord)

                if (normalizedMethod == "CASH") {
                    recordCashDrawerRefundInternal(
                        amount = roundedPay,
                        reason = "Refund payout ${existing.refundNumber} (Bill #${existing.originalReceiptNumber})",
                        operatorName = effectiveOperator,
                        postCommitSync = postCommitSync
                    )
                }
                updatedRecord
            }
            enqueueSyncRefundRecord(updated)
            postCommitSync.forEach { it() }
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Records a standalone financial refund / payment reversal WITHOUT creating a fake product return (Journey 5).
     */
    suspend fun recordStandaloneRefund(
        saleId: Long,
        amount: Double,
        method: String = "CASH",
        reason: String,
        payImmediately: Boolean = true,
        paymentReference: String = "",
        operatorName: String = "Owner",
        isPaymentReversal: Boolean = false,
        notes: String = "",
        operationKey: String = "sref_${saleId}_${java.util.UUID.randomUUID()}"
    ): Result<com.example.data.model.RefundRecordEntity> = withContext(Dispatchers.IO) {
        try {
            val postCommitSync = mutableListOf<suspend () -> Unit>()
            var insertedNew = false
            val saved = posDatabase.withTransaction {
                val returnsDao = posDatabase.returnsRefundsDao()
                val cleanKey = operationKey.trim().ifBlank { "sref_${saleId}_${java.util.UUID.randomUUID()}" }

                val existing = returnsDao.getRefundByOperationKey(cleanKey)
                if (existing != null) return@withTransaction existing

                val saleWithItems = saleDao.getSaleWithItemsById(saleId)
                    ?: throw IllegalArgumentException("Original invoice not found.")
                val sale = saleWithItems.sale
                if (sale.status.equals("VOIDED", ignoreCase = true) || sale.status.equals("CANCELLED", ignoreCase = true)) {
                    throw IllegalStateException("Cannot record a refund on a voided/cancelled bill.")
                }

                val roundedAmount = ReturnsRefundsEngine.round2(amount)
                if (roundedAmount <= 0.005) {
                    throw IllegalArgumentException("Refund amount must be greater than zero.")
                }

                val priorRefunds = returnsDao.getRefundsForSaleSync(saleId)
                val alreadyApproved = priorRefunds
                    .filter {
                        it.status != com.example.data.model.RefundSettlementStatus.REVERSED.code &&
                            it.status != com.example.data.model.RefundSettlementStatus.FAILED.code
                    }
                    .sumOf { it.approvedAmount }
                val remainingCap = ReturnsRefundsEngine.round2((sale.totalAmount - alreadyApproved).coerceAtLeast(0.0))
                if (roundedAmount > remainingCap + 0.005) {
                    throw IllegalArgumentException(
                        "Refund exceeds remaining refundable bill total (${ReturnsRefundsEngine.formatMoney(remainingCap)})."
                    )
                }

                val now = System.currentTimeMillis()
                val effectiveOperator = operatorName.trim().ifBlank { sale.cashierName.ifBlank { "Owner" } }
                val normalizedMethod = method.trim().uppercase().ifBlank { "CASH" }
                val count = returnsDao.countRefundsForSale(saleId)
                val refundNumber = ReturnsRefundsEngine.formatRefundReference(sale.receiptNumber, count + 1)

                val record = com.example.data.model.RefundRecordEntity(
                    refundNumber = refundNumber,
                    operationKey = cleanKey,
                    saleId = sale.id,
                    originalReceiptNumber = sale.receiptNumber,
                    returnId = null,
                    returnNumber = "",
                    customerId = sale.customerId,
                    customerName = sale.customerName,
                    approvedAmount = roundedAmount,
                    paidAmount = if (payImmediately) roundedAmount else 0.0,
                    method = normalizedMethod,
                    status = if (payImmediately) {
                        com.example.data.model.RefundSettlementStatus.PAID.code
                    } else {
                        com.example.data.model.RefundSettlementStatus.PENDING.code
                    },
                    reason = reason.trim().ifBlank { if (isPaymentReversal) "Payment Reversal" else "Goodwill / Price Adjustment Refund" },
                    paymentReference = paymentReference.trim(),
                    operatorName = effectiveOperator,
                    approvedBy = effectiveOperator,
                    settledBy = if (payImmediately) effectiveOperator else "",
                    createdAt = now,
                    settledAt = if (payImmediately) now else null,
                    isPaymentReversal = isPaymentReversal,
                    notes = notes.trim()
                )
                val id = returnsDao.insertRefundRecord(record)
                insertedNew = true

                if (payImmediately && normalizedMethod == "CASH") {
                    recordCashDrawerRefundInternal(
                        amount = roundedAmount,
                        reason = "Standalone cash refund $refundNumber (Bill #${sale.receiptNumber})",
                        operatorName = effectiveOperator,
                        postCommitSync = postCommitSync
                    )
                }
                record.copy(id = id)
            }
            if (insertedNew) {
                enqueueSyncRefundRecord(saved)
                postCommitSync.forEach { it() }
            }
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Completes inspection on a QUARANTINE (INSPECTION_PENDING) returned line item.
     * Restocks once if approved resaleable (non-recipe only), or marks permanently defective without altering stock.
     */
    suspend fun approveInspectionDisposition(
        returnItemId: Long,
        restockToSaleable: Boolean,
        operatorName: String = "Owner"
    ): Result<com.example.data.model.SalesReturnItemEntity> = withContext(Dispatchers.IO) {
        try {
            val queuedActions = mutableListOf<QueuedStockSyncAction>()
            val updatedItem = posDatabase.withTransaction {
                val returnsDao = posDatabase.returnsRefundsDao()
                val item = returnsDao.getReturnItemById(returnItemId)
                    ?: throw IllegalArgumentException("Returned item not found.")
                if (item.stockDisposition != com.example.data.model.StockDisposition.QUARANTINE.code) {
                    throw IllegalStateException("This item has already been inspected.")
                }

                val parent = returnsDao.getReturnWithItemsById(item.returnId)
                    ?: throw IllegalArgumentException("Parent return not found.")
                val effectiveOperator = operatorName.trim().ifBlank { "Owner" }
                val canRestock = restockToSaleable && !item.wasRecipeProduct

                val newCondition = if (canRestock) {
                    com.example.data.model.ReturnItemCondition.RESALEABLE.code
                } else {
                    com.example.data.model.ReturnItemCondition.DEFECTIVE.code
                }
                val newDisposition = if (canRestock) {
                    com.example.data.model.StockDisposition.RESTOCKED.code
                } else {
                    com.example.data.model.StockDisposition.NOT_RESTOCKED.code
                }

                val product = productDao.getProductById(item.productId)
                if (product != null) {
                    if (canRestock) {
                        val stockDelta = kotlin.math.round(item.returnedQuantity).toInt().coerceAtLeast(1)
                        val beforeStock = product.stockQuantity
                        val afterStock = beforeStock + stockDelta
                        val origCost = when {
                            item.unitCostSnapshot > 0.0 -> item.unitCostSnapshot
                            product.averageCostPrice > 0.0 -> product.averageCostPrice
                            else -> product.purchasePrice
                        }
                        val currentAvg = if (product.averageCostPrice > 0.0) product.averageCostPrice else product.purchasePrice
                        val (_, newAvgCost) = DynamicCostingEngine.calculateSalesReturnValuation(
                            existingQuantity = beforeStock.toDouble(),
                            existingAverageCost = currentAvg,
                            returnedQuantity = stockDelta.toDouble(),
                            originalSaleUnitCostSnapshot = origCost
                        )
                        productDao.updateProduct(
                            product.copy(
                                stockQuantity = afterStock,
                                averageCostPrice = newAvgCost
                            )
                        )
                        val mov = InventoryMovementEntity(
                            entityId = product.id.toString(),
                            entityType = "PRODUCT",
                            entityName = item.productName,
                            movementType = MovementType.RETURN.name,
                            quantityBefore = beforeStock.toDouble(),
                            quantityChange = stockDelta.toDouble(),
                            quantityAfter = afterStock.toDouble(),
                            unit = product.unit,
                            referenceId = "Inspect ${parent.salesReturn.returnNumber}",
                            reason = "Inspection approved — restocked to saleable inventory",
                            staffName = effectiveOperator
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = product.id.toString(),
                                delta = stockDelta.toDouble(),
                                movementType = MovementType.RETURN.name,
                                unitCost = origCost,
                                referenceId = "Inspect ${parent.salesReturn.returnNumber}",
                                movement = mov.copy(id = movId)
                            )
                        )
                    } else {
                        val mov = InventoryMovementEntity(
                            entityId = product.id.toString(),
                            entityType = "PRODUCT",
                            entityName = item.productName,
                            movementType = MovementType.WASTAGE.name,
                            quantityBefore = product.stockQuantity.toDouble(),
                            quantityChange = 0.0,
                            quantityAfter = product.stockQuantity.toDouble(),
                            unit = product.unit,
                            referenceId = "Inspect ${parent.salesReturn.returnNumber}",
                            reason = "Inspection rejected — marked defective (not restocked)",
                            staffName = effectiveOperator
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = product.id.toString(),
                                delta = 0.0,
                                movementType = MovementType.WASTAGE.name,
                                referenceId = "Inspect ${parent.salesReturn.returnNumber}",
                                movement = mov.copy(id = movId)
                            )
                        )
                    }
                }

                val savedItem = item.copy(
                    itemCondition = newCondition,
                    stockDisposition = newDisposition
                )
                returnsDao.updateReturnItem(savedItem)

                // Re-evaluate parent return status and defective unit totals
                val refreshed = returnsDao.getReturnWithItemsById(item.returnId)
                if (refreshed != null) {
                    val stillQuarantined = refreshed.items.any {
                        it.stockDisposition == com.example.data.model.StockDisposition.QUARANTINE.code
                    }
                    val totalDefective = refreshed.items
                        .filter {
                            it.itemCondition == com.example.data.model.ReturnItemCondition.DEFECTIVE.code ||
                                it.stockDisposition == com.example.data.model.StockDisposition.NOT_RESTOCKED.code
                        }
                        .sumOf { it.returnedQuantity }
                    returnsDao.updateReturnHeader(
                        refreshed.salesReturn.copy(
                            status = if (stillQuarantined) {
                                com.example.data.model.ReturnDocumentStatus.PENDING_REVIEW.code
                            } else {
                                com.example.data.model.ReturnDocumentStatus.COMPLETED.code
                            },
                            defectiveUnits = ReturnsRefundsEngine.round3(totalDefective)
                        )
                    )
                }

                savedItem
            }
            enqueueSyncSalesReturn(updatedItem.returnId)
            enqueueQueuedStockActions(queuedActions)
            Result.success(updatedItem)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun recordCashDrawerRefundInternal(
        amount: Double,
        reason: String,
        operatorName: String,
        postCommitSync: MutableList<suspend () -> Unit>? = null
    ) {
        if (amount <= 0.005) return
        val activeSession = posDatabase.masterUpdateDao().getActiveCashSessionSync() ?: return
        val newCashRefunds = ReturnsRefundsEngine.round2(activeSession.cashRefunds + amount)
        val newExpected = ReturnsRefundsEngine.round2(
            activeSession.openingCash + activeSession.cashSales +
                activeSession.cashCreditCollections + activeSession.cashDeposits -
                activeSession.cashWithdrawals - newCashRefunds
        )
        val updatedSession = activeSession.copy(
            cashRefunds = newCashRefunds,
            expectedClosingCash = newExpected
        )
        posDatabase.masterUpdateDao().updateCashSession(updatedSession)
        val cashMov = com.example.data.model.CashDrawerMovementEntity(
            sessionId = activeSession.id,
            movementType = "REFUND",
            amount = amount,
            reason = reason,
            operatorName = operatorName.ifBlank { "Owner" }
        )
        val cashMovId = posDatabase.masterUpdateDao().insertCashMovement(cashMov)
        postCommitSync?.add {
            enqueueSyncCashSession(updatedSession)
            enqueueSyncCashMovement(cashMov.copy(id = cashMovId))
        }
    }

    private suspend fun reverseLoyaltyForPartialReturnInternal(
        sale: SaleEntity,
        returnNumber: String,
        returnValue: Double,
        postCommitSync: MutableList<suspend () -> Unit>? = null
    ) {
        if (sale.totalAmount <= 0.005 || returnValue <= 0.005) return
        val txns = posDatabase.loyaltyDao().getTransactionsForSale(sale.id)
        val earnedTxns = txns.filter { it.type == "EARNED" && it.points > 0 }
        if (earnedTxns.isEmpty()) return

        // Guard idempotency per returnNumber
        val marker = "Return $returnNumber"
        if (txns.any { it.type == "REVERSED" && it.description.contains(marker) }) return

        val totalEarned = earnedTxns.sumOf { it.points }
        val alreadyReversedPts = txns.filter { it.type == "REVERSED" }.sumOf { kotlin.math.abs(it.points) }
        val remainingReversible = (totalEarned - alreadyReversedPts).coerceAtLeast(0)
        if (remainingReversible <= 0) return

        val ratio = (returnValue / sale.totalAmount).coerceIn(0.0, 1.0)
        val proportionalPoints = kotlin.math.floor(totalEarned * ratio).toInt().coerceAtMost(remainingReversible)
        if (proportionalPoints <= 0) return

        val customerId = earnedTxns.first().customerId
        val customer = posDatabase.customerDao().getCustomerById(customerId) ?: return
        val updatedAvailable = (customer.availablePoints - proportionalPoints).coerceAtLeast(0)
        val updatedSpend = (customer.totalSpend - returnValue).coerceAtLeast(0.0)

        posDatabase.customerDao().updateCustomerStats(
            id = customer.id,
            available = updatedAvailable,
            redeemed = customer.redeemedPoints,
            visits = customer.totalVisits,
            spend = updatedSpend
        )
        val loyaltyTx = LoyaltyTransactionEntity(
            customerId = customer.id,
            customerPhone = customer.phone,
            saleId = sale.id,
            billNumber = sale.receiptNumber,
            points = -proportionalPoints,
            type = "REVERSED",
            billAmount = -returnValue,
            description = "Loyalty reversed for $marker (Bill #${sale.receiptNumber})"
        )
        val txId = posDatabase.loyaltyDao().insertTransaction(loyaltyTx)
        postCommitSync?.add {
            enqueueSyncCustomerById(customer.id)
            enqueueSyncLoyaltyTransaction(loyaltyTx.copy(id = txId))
        }
    }

    private suspend fun reverseLoyaltyForSaleInternal(
        sale: SaleEntity,
        postCommitSync: MutableList<suspend () -> Unit>? = null
    ) {
        val earnedTxns = posDatabase.loyaltyDao().getTransactionsForSale(sale.id)
            .filter { it.type == "EARNED" && it.points > 0 }
        val alreadyReversed = posDatabase.loyaltyDao().getTransactionsForSale(sale.id)
            .any { it.type == "REVERSED" }
        if (earnedTxns.isEmpty() || alreadyReversed) return

        val totalEarned = earnedTxns.sumOf { it.points }
        val customerId = earnedTxns.first().customerId
        val customer = posDatabase.customerDao().getCustomerById(customerId) ?: return
        val updatedAvailable = (customer.availablePoints - totalEarned).coerceAtLeast(0)
        val updatedSpend = (customer.totalSpend - sale.totalAmount).coerceAtLeast(0.0)
        val updatedVisits = (customer.totalVisits - 1).coerceAtLeast(0)

        posDatabase.customerDao().updateCustomerStats(
            id = customer.id,
            available = updatedAvailable,
            redeemed = customer.redeemedPoints,
            visits = updatedVisits,
            spend = updatedSpend
        )
        val loyaltyTx = LoyaltyTransactionEntity(
            customerId = customer.id,
            customerPhone = customer.phone,
            saleId = sale.id,
            billNumber = sale.receiptNumber,
            points = -totalEarned,
            type = "REVERSED",
            billAmount = -sale.totalAmount,
            description = "Loyalty points reversed for refunded/voided Bill #${sale.receiptNumber}",
            timestamp = System.currentTimeMillis()
        )
        val txId = posDatabase.loyaltyDao().insertTransaction(loyaltyTx)
        postCommitSync?.add {
            enqueueSyncCustomerById(customer.id)
            enqueueSyncLoyaltyTransaction(loyaltyTx.copy(id = txId))
        }
    }

    /**
     * Records a supplier purchase return (Debit Note + stock deduction + weighted-average cost recalculation).
     */
    suspend fun recordPurchaseReturn(
        productId: Long,
        supplierName: String,
        returnedQuantity: Int,
        supplierCreditUnitCost: Double,
        referenceNumber: String = "",
        reason: String = "Returned to supplier",
        staffName: String = "Owner"
    ): Result<DynamicCostingEngine.PurchaseReturnAccountingResult> = withContext(Dispatchers.IO) {
        if (returnedQuantity <= 0) {
            return@withContext Result.failure(IllegalArgumentException("Return quantity must be positive."))
        }
        if (supplierCreditUnitCost < 0.0) {
            return@withContext Result.failure(IllegalArgumentException("Return unit cost cannot be negative."))
        }
        try {
            val postCommitSync = mutableListOf<suspend () -> Unit>()
            val result = posDatabase.withTransaction {
                val product = productDao.getProductById(productId)
                    ?: throw IllegalArgumentException("Product not found.")
                val priorAvg = if (product.averageCostPrice > 0.0) product.averageCostPrice else product.purchasePrice
                val accounting = DynamicCostingEngine.calculatePurchaseReturnAccounting(
                    existingQuantity = product.stockQuantity.toDouble(),
                    existingAverageCost = priorAvg,
                    returnedQuantity = returnedQuantity.toDouble(),
                    supplierCreditUnitCost = supplierCreditUnitCost
                )
                val newQtyInt = kotlin.math.round(accounting.remainingQuantity).toInt().coerceAtLeast(0)
                productDao.updateProduct(
                    product.copy(
                        stockQuantity = newQtyInt,
                        averageCostPrice = accounting.newAverageCost
                    )
                )
                val noteNum = referenceNumber.ifBlank { "DN-${System.currentTimeMillis() % 100000}" }
                val debitNote = com.example.data.model.CreditDebitNoteEntity(
                    noteNumber = noteNum,
                    originalReceiptNumber = referenceNumber.ifBlank { "PUR-$productId" },
                    noteType = "DEBIT_NOTE",
                    timestamp = System.currentTimeMillis(),
                    reason = "$reason (${returnedQuantity} ${product.unit} of ${product.name}; Variance: ₹%.2f)".format(
                        java.util.Locale.US, accounting.purchaseReturnVariance
                    ),
                    taxableAdjustment = accounting.supplierCreditAmount,
                    totalAmountAdjustment = accounting.supplierCreditAmount,
                    customerName = supplierName.ifBlank { "Supplier" },
                    staffName = staffName.ifBlank { "Owner" }
                )
                val dnId = posDatabase.purchaseDao().insertCreditDebitNote(debitNote)
                val mov = InventoryMovementEntity(
                    entityId = productId.toString(),
                    entityType = "PRODUCT",
                    entityName = product.name,
                    movementType = MovementType.RETURN.name,
                    quantityBefore = product.stockQuantity.toDouble(),
                    quantityChange = -(product.stockQuantity - newQtyInt).toDouble(),
                    quantityAfter = newQtyInt.toDouble(),
                    unit = product.unit,
                    referenceId = noteNum,
                    reason = "Purchase Return to ${supplierName.ifBlank { "Supplier" }} @ ₹%.2f (New Avg: ₹%.2f)".format(
                        java.util.Locale.US, supplierCreditUnitCost, accounting.newAverageCost
                    ),
                    staffName = staffName.ifBlank { "Owner" }
                )
                val movId = inventoryMovementDao.insertMovement(mov)
                postCommitSync.add {
                    enqueueSyncCreditDebitNote(debitNote.copy(id = dnId))
                    enqueueSyncProductAndChildren(productId)
                    enqueueSyncInventoryMovement(
                        movement = mov.copy(id = movId),
                        targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                        targetLocalKey = productId.toString()
                    )
                }
                accounting
            }
            postCommitSync.forEach { it() }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Soft-deactivates a product so it leaves active selling catalog while keeping all historic SaleItem snapshots intact.
     */
    suspend fun deactivateProduct(productId: Long): Boolean = withContext(Dispatchers.IO) {
        val product = productDao.getProductById(productId) ?: return@withContext false
        productDao.updateProduct(product.copy(isActive = false))
        enqueueSyncProductAndChildren(productId)
        true
    }

    private fun parseRecipeIngredients(json: String): List<ProductIngredient> {
        if (json.isBlank()) return emptyList()
        return try {
            json.split(";;").mapNotNull { entry ->
                val parts = entry.split("||")
                if (parts.size >= 4) {
                    ProductIngredient(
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

    suspend fun triggerLowStockCheck() = withContext(Dispatchers.IO) {
        context?.let { LowStockBackgroundService.startService(it) }
    }

    suspend fun sendTestLowStockNotification() = withContext(Dispatchers.IO) {
        context?.let { ctx ->
            val settings = settingsDao.getSettings() ?: StoreSettingsEntity()
            LowStockNotificationHelper.sendTestNotification(ctx, settings.lowStockThreshold)
        }
    }

    suspend fun updateSettings(settings: StoreSettingsEntity) = withContext(Dispatchers.IO) {
        settingsDao.insertOrUpdate(settings)
        enqueueSyncSettings(settings)
    }

    suspend fun resetDemoData() = withContext(Dispatchers.IO) {
        posDatabase.withTransaction {
            saleDao.clearAllSaleItems()
            saleDao.clearAllSales()
            productDao.clearAllProducts()
            rawMaterialDao.clearAll()
            inventoryMovementDao.clearAll()

            settingsDao.insertOrUpdate(SampleData.initialSettings)
            productDao.insertProducts(SampleData.initialProducts)
            rawMaterialDao.insertRawMaterials(SampleData.initialRawMaterials)

            val sampleSales = SampleData.generateInitialSales()
            for ((sale, items) in sampleSales) {
                val saleId = saleDao.insertSale(sale)
                val itemsWithId = items.map { it.copy(saleId = saleId) }
                saleDao.insertSaleItems(itemsWithId)
            }
        }
    }

    suspend fun clearAllData() = withContext(Dispatchers.IO) {
        posDatabase.withTransaction {
            posDatabase.returnsRefundsDao().clearAllReturnItems()
            posDatabase.returnsRefundsDao().clearAllReturns()
            posDatabase.returnsRefundsDao().clearAllRefunds()
            posDatabase.productModernizationDao().clearAllVariants()
            posDatabase.productModernizationDao().clearAllWholesaleTiers()
            posDatabase.productModernizationDao().clearAllInventoryLots()
            posDatabase.productModernizationDao().clearAllPromotions()
            saleDao.clearAllSaleItems()
            saleDao.clearAllSales()
            productDao.clearAllProducts()
            rawMaterialDao.clearAll()
            inventoryMovementDao.clearAll()
        }
    }

    // =========================================================================
    // POS EXPENSES MANAGEMENT MODULE REPOSITORY OPERATIONS
    // =========================================================================

    suspend fun addExpenseVendor(
        name: String,
        defaultCategory: String = "",
        phone: String = "",
        gstin: String = ""
    ): Result<com.example.data.model.ExpenseVendorEntity> = withContext(Dispatchers.IO) {
        try {
            val trimmed = name.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Vendor name cannot be empty."))
            }
            val existing = posDatabase.purchaseDao().getAllExpenseVendorsSync()
                .firstOrNull { it.name.equals(trimmed, ignoreCase = true) }
            if (existing != null) {
                return@withContext Result.success(existing)
            }
            val newId = "VEND-${1000 + posDatabase.purchaseDao().getAllExpenseVendorsSync().size + 1}_${System.currentTimeMillis() % 1000}"
            val entity = com.example.data.model.ExpenseVendorEntity(
                id = newId,
                name = trimmed,
                phone = phone.trim(),
                gstin = gstin.trim(),
                defaultCategory = defaultCategory.trim()
            )
            posDatabase.purchaseDao().insertExpenseVendor(entity)
            enqueueSyncExpenseVendor(entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addExpenseSubcategory(
        primaryCategory: String,
        subcategoryName: String
    ): Result<com.example.data.model.ExpenseSubcategoryEntity> = withContext(Dispatchers.IO) {
        try {
            val catTrimmed = primaryCategory.trim()
            val subTrimmed = subcategoryName.trim()
            if (subTrimmed.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Subcategory name cannot be empty."))
            }
            val existing = posDatabase.purchaseDao().getAllExpenseSubcategoriesSync()
                .firstOrNull {
                    it.primaryCategory.equals(catTrimmed, ignoreCase = true) &&
                        it.name.equals(subTrimmed, ignoreCase = true)
                }
            if (existing != null) {
                return@withContext Result.success(existing)
            }
            val id = "sub_${catTrimmed.lowercase().replace(" ", "_")}_${subTrimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
            val entity = com.example.data.model.ExpenseSubcategoryEntity(
                id = id,
                primaryCategory = catTrimmed,
                name = subTrimmed,
                isDefault = false
            )
            posDatabase.purchaseDao().insertExpenseSubcategory(entity)
            enqueueSyncExpenseSubcategory(entity)
            Result.success(entity)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createExpenseWithInitialPayment(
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
        operatorName: String = "Admin",
        productId: Long = 0L,
        productName: String = "",
        purchasedQuantity: Double = 0.0,
        itemUnitCost: Double = 0.0,
        isRawMaterialPurchase: Boolean = false,
        rawMaterialId: String = "",
        vendorCreditApplied: Double = 0.0
    ): Result<Long> = withContext(Dispatchers.IO) {
        val validation = ExpensesCalculationEngine.validateNewExpense(
            totalAmount = totalAmount,
            paidNow = paidNow,
            vendorName = vendorName,
            subcategory = subcategory,
            allowExcessAsCredit = true
        )
        if (!validation.first) {
            return@withContext Result.failure(IllegalArgumentException(validation.second ?: "Invalid expense details."))
        }

        try {
            var syncedVendor: com.example.data.model.ExpenseVendorEntity? = null
            var syncedSubcategory: com.example.data.model.ExpenseSubcategoryEntity? = null
            var syncedPurchase: com.example.data.model.PurchaseEntity? = null
            var syncedPayment: com.example.data.model.ExpensePaymentEntity? = null
            val syncedVendorCredits = mutableListOf<com.example.data.model.VendorCreditTransactionEntity>()
            val queuedStockActions = mutableListOf<QueuedStockSyncAction>()

            val createdId = posDatabase.withTransaction {
                val cleanVendor = vendorName.trim().ifBlank { "General Vendor" }
                val cleanSub = subcategory.trim().ifBlank {
                    primaryCategory.defaultSubcategories.firstOrNull() ?: primaryCategory.displayName
                }

                // Ensure vendor exists in vendor master
                val existingVendor = posDatabase.purchaseDao().getAllExpenseVendorsSync()
                    .firstOrNull { it.name.equals(cleanVendor, ignoreCase = true) }
                val vendorId = if (existingVendor != null) {
                    existingVendor.id
                } else {
                    val vId = "VEND-${1000 + posDatabase.purchaseDao().getAllExpenseVendorsSync().size + 1}_${System.currentTimeMillis() % 1000}"
                    val newVendor = com.example.data.model.ExpenseVendorEntity(
                        id = vId,
                        name = cleanVendor,
                        defaultCategory = primaryCategory.displayName
                    )
                    posDatabase.purchaseDao().insertExpenseVendor(newVendor)
                    syncedVendor = newVendor
                    vId
                }

                // Ensure subcategory exists
                val existingSub = posDatabase.purchaseDao().getAllExpenseSubcategoriesSync()
                    .firstOrNull {
                        it.primaryCategory.equals(primaryCategory.displayName, ignoreCase = true) &&
                            it.name.equals(cleanSub, ignoreCase = true)
                    }
                if (existingSub == null) {
                    val subId = "sub_${primaryCategory.name.lowercase()}_${cleanSub.lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
                    val newSub = com.example.data.model.ExpenseSubcategoryEntity(
                        id = subId,
                        primaryCategory = primaryCategory.displayName,
                        name = cleanSub,
                        isDefault = false
                    )
                    posDatabase.purchaseDao().insertExpenseSubcategory(newSub)
                    syncedSubcategory = newSub
                }

                val count = posDatabase.purchaseDao().getAllPurchasesSync().size + 1
                val expNumber = "EXP-%03d".format(count + 20)

                // Excess payment and credit logic
                val appliedCredit = vendorCreditApplied.coerceIn(0.0, totalAmount)
                val directPaidForInvoice = paidNow.coerceIn(0.0, totalAmount - appliedCredit)
                val totalInvoicePaid = (directPaidForInvoice + appliedCredit).coerceIn(0.0, totalAmount)
                val excessPaidAsCredit = (paidNow - (totalAmount - appliedCredit)).coerceAtLeast(0.0)

                val purchase = com.example.data.model.PurchaseEntity(
                    purchaseNumber = expNumber,
                    supplierName = cleanVendor,
                    supplierGstin = existingVendor?.gstin ?: "",
                    invoiceDate = dateMillis,
                    postingDate = dateMillis,
                    taxableAmount = totalAmount,
                    totalAmount = totalAmount,
                    notes = notes.trim().ifBlank { cleanSub },
                    status = "FINALIZED",
                    createdAt = System.currentTimeMillis(),
                    expenseCategory = primaryCategory.displayName,
                    subcategory = cleanSub,
                    vendorId = vendorId,
                    description = description.trim(),
                    paidAmount = totalInvoicePaid,
                    paymentMethod = paymentMethod.trim().ifBlank { "Cash" },
                    attachmentUri = attachmentUri.trim(),
                    attachmentName = attachmentName.trim(),
                    attachmentSize = attachmentSize,
                    operatorName = operatorName.ifBlank { "Admin" },
                    productId = productId,
                    productName = productName.trim(),
                    purchasedQuantity = purchasedQuantity,
                    itemUnitCost = itemUnitCost,
                    isRawMaterialPurchase = isRawMaterialPurchase,
                    rawMaterialId = rawMaterialId.trim(),
                    vendorCreditApplied = appliedCredit,
                    vendorCreditCreated = excessPaidAsCredit
                )

                val expenseId = posDatabase.purchaseDao().insertPurchase(purchase)
                syncedPurchase = purchase.copy(id = expenseId)

                // 1. Initial direct payment recording
                if (directPaidForInvoice > 0.005) {
                    val paymentCount = posDatabase.purchaseDao().getAllExpensePaymentsSync().size + 1
                    val initPay = com.example.data.model.ExpensePaymentEntity(
                        expenseId = expenseId,
                        paymentNumber = "EPAY-%04d".format(paymentCount),
                        amount = directPaidForInvoice,
                        paymentMethod = paymentMethod.trim().ifBlank { "Cash" },
                        paymentDate = dateMillis,
                        notes = notes.trim().ifBlank {
                            if (totalInvoicePaid >= totalAmount - 0.005) "Full payment on entry" else "Initial partial payment"
                        },
                        recordedBy = operatorName.ifBlank { "Admin" },
                        createdAt = System.currentTimeMillis()
                    )
                    val initPayId = posDatabase.purchaseDao().insertExpensePayment(initPay)
                    syncedPayment = initPay.copy(id = initPayId)
                }

                // 2. If vendor credit was applied to this invoice, record transaction
                if (appliedCredit > 0.005) {
                    val vcApplied = com.example.data.model.VendorCreditTransactionEntity(
                        vendorId = vendorId,
                        vendorName = cleanVendor,
                        amount = appliedCredit,
                        transactionType = com.example.data.model.VendorCreditActionType.APPLIED_TO_INVOICE,
                        referenceInvoiceId = expenseId,
                        referenceInvoiceNumber = expNumber,
                        notes = "Applied credit to invoice $expNumber",
                        recordedBy = operatorName.ifBlank { "Admin" },
                        timestamp = dateMillis
                    )
                    val vcAppliedId = posDatabase.purchaseDao().insertVendorCreditTransaction(vcApplied)
                    syncedVendorCredits.add(vcApplied.copy(id = vcAppliedId))
                }

                // 3. If excess payment was made, record created vendor credit
                if (excessPaidAsCredit > 0.005) {
                    val vcExcess = com.example.data.model.VendorCreditTransactionEntity(
                        vendorId = vendorId,
                        vendorName = cleanVendor,
                        amount = excessPaidAsCredit,
                        transactionType = com.example.data.model.VendorCreditActionType.CREATED_EXCESS_PAYMENT,
                        referenceInvoiceId = expenseId,
                        referenceInvoiceNumber = expNumber,
                        notes = "Excess payment over invoice total ($expNumber)",
                        recordedBy = operatorName.ifBlank { "Admin" },
                        timestamp = dateMillis
                    )
                    val vcExcessId = posDatabase.purchaseDao().insertVendorCreditTransaction(vcExcess)
                    syncedVendorCredits.add(vcExcess.copy(id = vcExcessId))
                }

                // 4. Update Product Stock and Moving Weighted Average Cost via DynamicCostingEngine
                if (productId > 0L && purchasedQuantity > 0.0) {
                    val product = productDao.getProductById(productId)
                    if (product != null) {
                        val settings = settingsDao.getSettings()
                        val policyMode = try {
                            PricingPolicyMode.valueOf(settings?.pricingPolicyMode ?: "MANUAL")
                        } catch (_: Exception) {
                            PricingPolicyMode.MANUAL
                        }
                        val addQty = kotlin.math.round(purchasedQuantity).toInt().coerceAtLeast(1)
                        val unitCost = if (itemUnitCost > 0.0) itemUnitCost else (totalAmount / purchasedQuantity)
                        val priorAvg = if (product.averageCostPrice > 0.0) product.averageCostPrice else product.purchasePrice
                        val valuationResult = DynamicCostingEngine.calculatePurchaseReceiptValuation(
                            existingQuantity = product.stockQuantity.toDouble(),
                            existingAverageCost = priorAvg,
                            receivedQuantity = addQty.toDouble(),
                            grossUnitPurchaseCost = unitCost,
                            currentSellingPrice = product.sellingPrice,
                            pricingPolicyMode = policyMode,
                            markupPercent = settings?.defaultMarkupPercent ?: 25.0,
                            targetMarginPercent = settings?.defaultTargetMarginPercent ?: 20.0,
                            minMarginPercent = settings?.minMarginPercent ?: 10.0,
                            roundingIncrement = settings?.roundingIncrement ?: 1.0
                        )
                        val newQty = product.stockQuantity + addQty
                        productDao.updateProduct(
                            product.copy(
                                stockQuantity = newQty,
                                purchasePrice = valuationResult.lastPurchaseCost,
                                averageCostPrice = valuationResult.newAverageCost,
                                sellingPrice = valuationResult.updatedSellingPrice
                            )
                        )
                        val mov = com.example.data.model.InventoryMovementEntity(
                            entityId = productId.toString(),
                            entityType = "PRODUCT",
                            entityName = product.name,
                            movementType = com.example.data.model.MovementType.PURCHASE.name,
                            quantityBefore = product.stockQuantity.toDouble(),
                            quantityChange = addQty.toDouble(),
                            quantityAfter = newQty.toDouble(),
                            unit = product.unit,
                            referenceId = expNumber,
                            reason = "Procurement Invoice $expNumber ($cleanVendor) @ ₹%.2f (Avg Cost: ₹%.2f)".format(
                                java.util.Locale.US,
                                valuationResult.lastPurchaseCost,
                                valuationResult.newAverageCost
                            ),
                            timestamp = dateMillis,
                            staffName = operatorName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedStockActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = productId.toString(),
                                delta = addQty.toDouble(),
                                movementType = com.example.data.model.MovementType.PURCHASE.name,
                                unitCost = valuationResult.lastPurchaseCost,
                                referenceId = expNumber,
                                movement = mov.copy(id = movId)
                            )
                        )
                    }
                }

                // 5. Update Raw Material Stock
                if (isRawMaterialPurchase && rawMaterialId.isNotBlank() && purchasedQuantity > 0.0) {
                    val rawMat = rawMaterialDao.getRawMaterialById(rawMaterialId)
                    if (rawMat != null) {
                        val newStock = rawMat.currentStock + purchasedQuantity
                        val unitCost = if (itemUnitCost > 0.0) itemUnitCost else (totalAmount / purchasedQuantity)
                        rawMaterialDao.updateRawMaterial(
                            rawMat.copy(
                                currentStock = newStock,
                                unitCost = unitCost,
                                supplier = cleanVendor
                            )
                        )
                        queuedStockActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
                                targetLocalKey = rawMaterialId,
                                delta = purchasedQuantity,
                                movementType = com.example.data.model.MovementType.PURCHASE.name,
                                unitCost = unitCost,
                                referenceId = expNumber,
                                movement = null
                            )
                        )
                    }
                }

                expenseId
            }

            syncedVendor?.let { enqueueSyncExpenseVendor(it) }
            syncedSubcategory?.let { enqueueSyncExpenseSubcategory(it) }
            syncedPurchase?.let { enqueueSyncPurchaseOrExpense(it) }
            syncedPayment?.let { enqueueSyncExpensePayment(it) }
            syncedVendorCredits.forEach { enqueueSyncVendorCredit(it) }
            enqueueQueuedStockActions(queuedStockActions)

            Result.success(createdId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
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
        attachmentSize: Long = 0L
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            var createdVendor: com.example.data.model.ExpenseVendorEntity? = null
            var updatedPurchase: com.example.data.model.PurchaseEntity? = null
            posDatabase.withTransaction {
                val existing = posDatabase.purchaseDao().getPurchaseById(expenseId)
                    ?: throw IllegalArgumentException("Expense record not found.")
                val payments = posDatabase.purchaseDao().getPaymentsForExpenseSync(expenseId)
                val validPaid = if (payments.isNotEmpty()) {
                    payments.filter { !it.isReversed }.sumOf { it.amount }
                } else {
                    existing.paidAmount
                }

                val validation = ExpensesCalculationEngine.validateEditExpense(
                    newTotalAmount = totalAmount,
                    alreadyPaidAmount = validPaid
                )
                if (!validation.first) {
                    throw IllegalArgumentException(validation.second ?: "Invalid total amount.")
                }

                val cleanVendor = vendorName.trim().ifBlank { existing.supplierName }
                val cleanSub = subcategory.trim().ifBlank { existing.subcategory }

                // Ensure vendor exists
                val vendorEntity = posDatabase.purchaseDao().getAllExpenseVendorsSync()
                    .firstOrNull { it.name.equals(cleanVendor, ignoreCase = true) }
                val vendorId = if (vendorEntity != null) {
                    vendorEntity.id
                } else {
                    val vId = "VEND-${1000 + posDatabase.purchaseDao().getAllExpenseVendorsSync().size + 1}_${System.currentTimeMillis() % 1000}"
                    val newVendor = com.example.data.model.ExpenseVendorEntity(
                        id = vId,
                        name = cleanVendor,
                        defaultCategory = primaryCategory.displayName
                    )
                    posDatabase.purchaseDao().insertExpenseVendor(newVendor)
                    createdVendor = newVendor
                    vId
                }

                val updated = existing.copy(
                    supplierName = cleanVendor,
                    invoiceDate = dateMillis,
                    taxableAmount = totalAmount,
                    totalAmount = totalAmount,
                    expenseCategory = primaryCategory.displayName,
                    subcategory = cleanSub,
                    vendorId = vendorId,
                    description = description.trim(),
                    paidAmount = validPaid.coerceIn(0.0, totalAmount),
                    paymentMethod = paymentMethod.trim().ifBlank { existing.paymentMethod },
                    notes = notes.trim().ifBlank { existing.notes },
                    attachmentUri = attachmentUri.trim(),
                    attachmentName = attachmentName.trim(),
                    attachmentSize = attachmentSize
                )
                posDatabase.purchaseDao().updatePurchase(updated)
                updatedPurchase = updated
            }
            createdVendor?.let { enqueueSyncExpenseVendor(it) }
            updatedPurchase?.let { enqueueSyncPurchaseOrExpense(it) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordExpensePayment(
        expenseId: Long,
        amountPaidNow: Double,
        paymentMethod: String,
        paymentDateMillis: Long = System.currentTimeMillis(),
        notes: String = "",
        recordedBy: String = "Admin"
    ): Result<com.example.data.model.ExpensePaymentEntity> = withContext(Dispatchers.IO) {
        try {
            var materializedInitPay: com.example.data.model.ExpensePaymentEntity? = null
            val insertedPayment = posDatabase.withTransaction {
                val existing = posDatabase.purchaseDao().getPurchaseById(expenseId)
                    ?: throw IllegalArgumentException("Expense record not found.")
                val payments = posDatabase.purchaseDao().getPaymentsForExpenseSync(expenseId)
                val validPaid = if (payments.isNotEmpty()) {
                    payments.filter { !it.isReversed }.sumOf { it.amount }
                } else {
                    existing.paidAmount
                }
                val currentRemaining = (existing.totalAmount - validPaid).coerceAtLeast(0.0)

                val validation = ExpensesCalculationEngine.validateSettlementPayment(
                    paymentAmount = amountPaidNow,
                    currentRemainingBalance = currentRemaining
                )
                if (!validation.first) {
                    throw IllegalArgumentException(validation.second ?: "Invalid payment amount.")
                }

                // If legacy record had paidAmount > 0 but no ExpensePaymentEntity rows yet, materialize initial payment first
                if (payments.isEmpty() && existing.paidAmount > 0.005) {
                    val initEntity = com.example.data.model.ExpensePaymentEntity(
                        expenseId = expenseId,
                        paymentNumber = "EPAY-INIT-$expenseId",
                        amount = existing.paidAmount,
                        paymentMethod = existing.paymentMethod.ifBlank { "Cash" },
                        paymentDate = existing.invoiceDate,
                        notes = "Initial payment",
                        recordedBy = existing.operatorName.ifBlank { "Admin" },
                        createdAt = existing.createdAt
                    )
                    val initId = posDatabase.purchaseDao().insertExpensePayment(initEntity)
                    materializedInitPay = initEntity.copy(id = initId)
                }

                val paymentCount = posDatabase.purchaseDao().getAllExpensePaymentsSync().size + 1
                val newPayment = com.example.data.model.ExpensePaymentEntity(
                    expenseId = expenseId,
                    paymentNumber = "EPAY-%04d".format(paymentCount),
                    amount = amountPaidNow,
                    paymentMethod = paymentMethod.trim().ifBlank { "Cash" },
                    paymentDate = paymentDateMillis,
                    notes = notes.trim().ifBlank {
                        if (amountPaidNow >= currentRemaining - 0.005) "Full balance settlement" else "Partial payment"
                    },
                    recordedBy = recordedBy.ifBlank { "Admin" },
                    createdAt = System.currentTimeMillis()
                )
                val payId = posDatabase.purchaseDao().insertExpensePayment(newPayment)

                val updatedPaidTotal = (validPaid + amountPaidNow).coerceIn(0.0, existing.totalAmount)
                posDatabase.purchaseDao().updatePurchasePaidAmount(expenseId, updatedPaidTotal)

                newPayment.copy(id = payId)
            }
            materializedInitPay?.let { enqueueSyncExpensePayment(it) }
            enqueueSyncExpensePayment(insertedPayment)
            posDatabase.purchaseDao().getPurchaseById(expenseId)?.let { enqueueSyncPurchaseOrExpense(it) }
            Result.success(insertedPayment)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun reverseExpensePayment(
        paymentId: Long,
        reversalReason: String = "Reversed by user",
        reversedBy: String = "Admin"
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val reversed = posDatabase.withTransaction {
                val payment = posDatabase.purchaseDao().getExpensePaymentById(paymentId)
                    ?: throw IllegalArgumentException("Payment record not found.")
                if (payment.isReversed) {
                    throw IllegalStateException("Payment has already been reversed.")
                }
                val rev = payment.copy(
                    isReversed = true,
                    reversedAt = System.currentTimeMillis(),
                    reversalReason = "${reversalReason.trim()} (by $reversedBy)"
                )
                posDatabase.purchaseDao().updateExpensePayment(rev)

                val allPayments = posDatabase.purchaseDao().getPaymentsForExpenseSync(payment.expenseId)
                val newPaidTotal = allPayments.filter { !it.isReversed }.sumOf { it.amount }
                posDatabase.purchaseDao().updatePurchasePaidAmount(payment.expenseId, newPaidTotal.coerceAtLeast(0.0))
                rev
            }
            enqueueSyncExpensePayment(reversed)
            posDatabase.purchaseDao().getPurchaseById(reversed.expenseId)?.let { enqueueSyncPurchaseOrExpense(it) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOrVoidExpense(expenseId: Long): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            posDatabase.withTransaction {
                posDatabase.purchaseDao().updatePurchaseStatus(expenseId, "CANCELLED")
            }
            posDatabase.purchaseDao().getPurchaseById(expenseId)?.let { enqueueSyncPurchaseOrExpense(it) }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordVendorSettlement(
        vendorId: String,
        vendorName: String,
        selectedInvoiceIds: List<Long>,
        paymentAmount: Double,
        paymentMethod: String,
        settlementDateMillis: Long = System.currentTimeMillis(),
        vendorCreditUsed: Double = 0.0,
        notes: String = "",
        recordedBy: String = "Admin"
    ): Result<com.example.data.model.VendorSettlementPreview> = withContext(Dispatchers.IO) {
        try {
            val updatedPurchaseIds = mutableListOf<Long>()
            val insertedPayments = mutableListOf<com.example.data.model.ExpensePaymentEntity>()
            val insertedVendorCredits = mutableListOf<com.example.data.model.VendorCreditTransactionEntity>()
            val preview = posDatabase.withTransaction {
                val allPurchases = posDatabase.purchaseDao().getAllPurchasesSync()
                val targetPurchases = allPurchases.filter { purchase ->
                    (purchase.vendorId == vendorId || purchase.supplierName.equals(vendorName, ignoreCase = true)) &&
                        !purchase.status.equals("CANCELLED", ignoreCase = true) &&
                        (selectedInvoiceIds.isEmpty() || selectedInvoiceIds.contains(purchase.id)) &&
                        (purchase.totalAmount - purchase.paidAmount) > 0.005
                }

                val previewAllocation = InventoryCostingEngine.computeSettlementAllocation(
                    vendorId = vendorId,
                    vendorName = vendorName,
                    pendingInvoices = targetPurchases,
                    paymentAmount = paymentAmount,
                    vendorCreditUsed = vendorCreditUsed
                )

                for (allocation in previewAllocation.allocations) {
                    if (allocation.allocatedAmount > 0.005) {
                        val purchase = posDatabase.purchaseDao().getPurchaseById(allocation.invoiceId)
                        if (purchase != null) {
                            val newPaid = (purchase.paidAmount + allocation.allocatedAmount).coerceIn(0.0, purchase.totalAmount)
                            posDatabase.purchaseDao().updatePurchasePaidAmount(purchase.id, newPaid)
                            updatedPurchaseIds.add(purchase.id)

                            val paymentCount = posDatabase.purchaseDao().getAllExpensePaymentsSync().size + 1
                            val payEntity = com.example.data.model.ExpensePaymentEntity(
                                expenseId = purchase.id,
                                paymentNumber = "SPAY-%04d".format(paymentCount),
                                amount = allocation.allocatedAmount,
                                paymentMethod = paymentMethod.trim().ifBlank { "Bank Transfer" },
                                paymentDate = settlementDateMillis,
                                notes = "Batch settlement allocation ${allocation.invoiceNumber}".trim(),
                                recordedBy = recordedBy,
                                createdAt = System.currentTimeMillis()
                            )
                            val payId = posDatabase.purchaseDao().insertExpensePayment(payEntity)
                            insertedPayments.add(payEntity.copy(id = payId))
                        }
                    }
                }

                // If vendor credit was used, record credit application
                if (vendorCreditUsed > 0.005) {
                    val vcUsed = com.example.data.model.VendorCreditTransactionEntity(
                        vendorId = vendorId,
                        vendorName = vendorName,
                        amount = vendorCreditUsed,
                        transactionType = com.example.data.model.VendorCreditActionType.APPLIED_TO_INVOICE,
                        notes = "Vendor credit used in batch settlement",
                        recordedBy = recordedBy,
                        timestamp = settlementDateMillis
                    )
                    val vcUsedId = posDatabase.purchaseDao().insertVendorCreditTransaction(vcUsed)
                    insertedVendorCredits.add(vcUsed.copy(id = vcUsedId))
                }

                // If unallocated cash funds remain, convert them to vendor credit
                if (previewAllocation.unallocatedRemaining > 0.005) {
                    val vcExcess = com.example.data.model.VendorCreditTransactionEntity(
                        vendorId = vendorId,
                        vendorName = vendorName,
                        amount = previewAllocation.unallocatedRemaining,
                        transactionType = com.example.data.model.VendorCreditActionType.CREATED_EXCESS_PAYMENT,
                        notes = "Excess payment over selected dues added as vendor credit",
                        recordedBy = recordedBy,
                        timestamp = settlementDateMillis
                    )
                    val vcExcessId = posDatabase.purchaseDao().insertVendorCreditTransaction(vcExcess)
                    insertedVendorCredits.add(vcExcess.copy(id = vcExcessId))
                }

                previewAllocation
            }
            updatedPurchaseIds.distinct().forEach { id ->
                posDatabase.purchaseDao().getPurchaseById(id)?.let { enqueueSyncPurchaseOrExpense(it) }
            }
            insertedPayments.forEach { enqueueSyncExpensePayment(it) }
            insertedVendorCredits.forEach { enqueueSyncVendorCredit(it) }
            Result.success(preview)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordVendorCreditAction(
        vendorId: String,
        vendorName: String,
        amount: Double,
        transactionType: String,
        notes: String = "",
        recordedBy: String = "Admin",
        timestamp: Long = System.currentTimeMillis()
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            val tx = com.example.data.model.VendorCreditTransactionEntity(
                vendorId = vendorId,
                vendorName = vendorName,
                amount = amount,
                transactionType = transactionType,
                notes = notes,
                recordedBy = recordedBy,
                timestamp = timestamp
            )
            val id = posDatabase.purchaseDao().insertVendorCreditTransaction(tx)
            enqueueSyncVendorCredit(tx.copy(id = id))
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateAutoApplyVendorCredit(enabled: Boolean) = withContext(Dispatchers.IO) {
        val current = settingsDao.getSettings() ?: StoreSettingsEntity()
        val updated = current.copy(autoApplyVendorCredit = enabled)
        settingsDao.insertOrUpdate(updated)
        enqueueSyncSettings(updated)
    }

    // =========================================================================
    // STAFF MANAGEMENT, ATTENDANCE & PAYROLL OPERATIONS (WORKSTREAM A)
    // =========================================================================
    suspend fun getAllStaffList(): List<StaffEntity> = withContext(Dispatchers.IO) {
        posDatabase.staffDao().getAllStaff()
    }

    suspend fun getStaffMemberById(id: String): StaffEntity? = withContext(Dispatchers.IO) {
        posDatabase.staffDao().getStaffById(id)
    }

    suspend fun insertStaffMember(staff: StaffEntity) = withContext(Dispatchers.IO) {
        posDatabase.staffDao().insertStaff(staff)
        enqueueSyncStaff(staff)
    }

    suspend fun updateStaffMember(staff: StaffEntity) = withContext(Dispatchers.IO) {
        posDatabase.staffDao().updateStaff(staff)
        enqueueSyncStaff(staff)
    }

    suspend fun updateStaffMemberStatus(id: String, status: String) = withContext(Dispatchers.IO) {
        posDatabase.staffDao().updateStaffStatus(id, status)
        posDatabase.staffDao().getStaffById(id)?.let { enqueueSyncStaff(it) }
    }

    suspend fun deleteStaffMember(id: String) = withContext(Dispatchers.IO) {
        posDatabase.staffDao().deleteStaff(id)
        enqueueSyncEntityDelete(com.example.data.cloud.CloudRecordEntityType.STAFF, id)
    }

    suspend fun clockInStaff(staffId: String, staffName: String, role: String, date: String) = withContext(Dispatchers.IO) {
        val existingActive = posDatabase.staffDao().getActiveShift(staffId)
        if (existingActive == null) {
            val att = StaffAttendanceEntity(
                staffId = staffId,
                staffName = staffName,
                role = role,
                date = date,
                checkInTime = System.currentTimeMillis(),
                checkOutTime = null,
                status = "PRESENT"
            )
            val attId = posDatabase.staffDao().insertAttendance(att)
            posDatabase.staffDao().updateStaffStatus(staffId, "Active")
            enqueueSyncStaffAttendance(att.copy(id = attId))
            posDatabase.staffDao().getStaffById(staffId)?.let { enqueueSyncStaff(it) }
        }
    }

    suspend fun clockOutStaff(staffId: String) = withContext(Dispatchers.IO) {
        val activeShift = posDatabase.staffDao().getActiveShift(staffId)
        if (activeShift != null) {
            val updatedShift = activeShift.copy(
                checkOutTime = System.currentTimeMillis(),
                status = "PRESENT"
            )
            posDatabase.staffDao().updateAttendance(updatedShift)
            posDatabase.staffDao().updateStaffStatus(staffId, "Active")
            enqueueSyncStaffAttendance(updatedShift)
            posDatabase.staffDao().getStaffById(staffId)?.let { enqueueSyncStaff(it) }
        }
    }

    suspend fun toggleStaffBreak(staffId: String, onBreak: Boolean) = withContext(Dispatchers.IO) {
        val newStatus = if (onBreak) "On Break" else "Active"
        posDatabase.staffDao().updateStaffStatus(staffId, newStatus)
        posDatabase.staffDao().getStaffById(staffId)?.let { enqueueSyncStaff(it) }
    }

    fun getAttendanceForDateFlow(date: String): Flow<List<StaffAttendanceEntity>> {
        return posDatabase.staffDao().getAttendanceForDateFlow(date)
    }

    fun getPayrollForMonthFlow(month: String): Flow<List<StaffPayrollEntity>> {
        return posDatabase.staffDao().getPayrollForMonthFlow(month)
    }

    suspend fun recordStaffSalaryDisbursement(
        staffId: String,
        staffName: String,
        month: String,
        amount: Double,
        paymentMethod: String,
        notes: String = ""
    ): Result<Long> = withContext(Dispatchers.IO) {
        try {
            // 1. Record expense in Purchases table under 'Staff Payment'
            val now = System.currentTimeMillis()
            val purchase = com.example.data.model.PurchaseEntity(
                purchaseNumber = "STF-PAY-%04d".format(now % 10000),
                supplierName = staffName,
                invoiceDate = now,
                postingDate = now,
                totalAmount = amount,
                paidAmount = amount,
                expenseCategory = "Staff Payment",
                subcategory = "Salary",
                description = "Salary payout for $staffName ($month)",
                paymentMethod = paymentMethod,
                notes = notes,
                status = "FINALIZED"
            )
            val expenseId = posDatabase.purchaseDao().insertPurchase(purchase)

            // 2. Insert expense payment
            val expPay = com.example.data.model.ExpensePaymentEntity(
                expenseId = expenseId,
                paymentNumber = "EPAY-STF-%04d".format(expenseId),
                amount = amount,
                paymentMethod = paymentMethod,
                paymentDate = now,
                notes = "Salary paid to $staffName for $month",
                recordedBy = "Admin",
                createdAt = now
            )
            val expPayId = posDatabase.purchaseDao().insertExpensePayment(expPay)

            // 3. Update or insert payroll entry
            val payroll = StaffPayrollEntity(
                staffId = staffId,
                staffName = staffName,
                month = month,
                baseSalary = amount,
                paidSalary = amount,
                pendingSalary = 0.0,
                expenseId = expenseId,
                updatedAt = now
            )
            val payrollId = posDatabase.staffDao().insertPayroll(payroll)

            enqueueSyncPurchaseOrExpense(purchase.copy(id = expenseId))
            enqueueSyncExpensePayment(expPay.copy(id = expPayId))
            enqueueSyncStaffPayroll(payroll.copy(id = payrollId))

            Result.success(expenseId)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // =========================================================================
    // CUSTOMER LOYALTY OPERATIONS (WORKSTREAM B)
    // =========================================================================
    suspend fun getLoyaltySettingsSync(): LoyaltySettingsEntity = withContext(Dispatchers.IO) {
        posDatabase.loyaltyDao().getSettings() ?: LoyaltySettingsEntity()
    }

    suspend fun saveLoyaltySettings(settings: LoyaltySettingsEntity) = withContext(Dispatchers.IO) {
        posDatabase.loyaltyDao().insertSettings(settings)
        enqueueSyncLoyaltySettings(settings)
    }

    suspend fun searchCustomers(query: String): List<CustomerEntity> = withContext(Dispatchers.IO) {
        if (query.isBlank()) {
            posDatabase.customerDao().getAllCustomers().take(20)
        } else {
            posDatabase.customerDao().searchCustomers(query.trim())
        }
    }

    fun searchCustomersFlow(query: String): Flow<List<CustomerEntity>> {
        return if (query.isBlank()) {
            posDatabase.customerDao().getAllCustomersFlow()
        } else {
            posDatabase.customerDao().searchCustomersFlow(query.trim())
        }
    }

    suspend fun getCustomerByPhone(phone: String): CustomerEntity? = withContext(Dispatchers.IO) {
        posDatabase.customerDao().getCustomerByPhone(phone.trim())
    }

    suspend fun enrollCustomerInLoyalty(
        name: String,
        phone: String,
        notes: String = ""
    ): CustomerEntity = withContext(Dispatchers.IO) {
        val existing = posDatabase.customerDao().getCustomerByPhone(phone.trim())
        if (existing != null) {
            val updated = existing.copy(
                name = name.ifBlank { existing.name },
                loyaltyEnrolled = true,
                notes = notes.ifBlank { existing.notes }
            )
            posDatabase.customerDao().updateCustomer(updated)
            enqueueSyncCustomer(updated)
            updated
        } else {
            val newId = "CUST-LOYAL-${System.currentTimeMillis() % 100000}"
            val newCust = CustomerEntity(
                id = newId,
                name = name.trim().ifBlank { "Valued Customer" },
                phone = phone.trim(),
                loyaltyEnrolled = true,
                availablePoints = 0,
                redeemedPoints = 0,
                totalVisits = 0,
                totalSpend = 0.0,
                notes = notes.trim(),
                createdAt = System.currentTimeMillis()
            )
            posDatabase.customerDao().insertCustomer(newCust)
            enqueueSyncCustomer(newCust)
            newCust
        }
    }

    suspend fun awardLoyaltyPoints(
        saleId: Long?,
        customerId: String,
        customerPhone: String,
        billNumber: String,
        eligibleAmount: Double,
        pointsOverride: Int? = null
    ): Int = withContext(Dispatchers.IO) {
        val settings = getLoyaltySettingsSync()
        if (!settings.isEnabled && pointsOverride == null) return@withContext 0

        val customer = if (customerId.isNotBlank()) {
            posDatabase.customerDao().getCustomerById(customerId)
        } else if (customerPhone.isNotBlank()) {
            posDatabase.customerDao().getCustomerByPhone(customerPhone)
        } else null

        if (customer == null || !customer.loyaltyEnrolled) return@withContext 0

        val pointsToAward = pointsOverride ?: LoyaltyCalculationEngine.calculateEarnedPoints(
            billTotal = eligibleAmount,
            settings = settings
        )

        if (pointsToAward > 0) {
            val newAvailable = customer.availablePoints + pointsToAward
            val newVisits = customer.totalVisits + 1
            val newSpend = customer.totalSpend + eligibleAmount
            posDatabase.customerDao().updateCustomerStats(
                id = customer.id,
                available = newAvailable,
                redeemed = customer.redeemedPoints,
                visits = newVisits,
                spend = newSpend
            )

            val tx = LoyaltyTransactionEntity(
                customerId = customer.id,
                customerPhone = customer.phone,
                saleId = saleId,
                billNumber = billNumber,
                points = pointsToAward,
                type = "EARNED",
                billAmount = eligibleAmount,
                description = "Points earned on Bill #$billNumber",
                timestamp = System.currentTimeMillis()
            )
            val txId = posDatabase.loyaltyDao().insertTransaction(tx)
            enqueueSyncCustomerById(customer.id)
            enqueueSyncLoyaltyTransaction(tx.copy(id = txId))
        }
        pointsToAward
    }

    suspend fun redeemLoyaltyPoints(
        customerId: String,
        customerPhone: String,
        pointsToRedeem: Int,
        discountAmount: Double,
        billNumber: String
    ): Boolean = withContext(Dispatchers.IO) {
        val customer = if (customerId.isNotBlank()) {
            posDatabase.customerDao().getCustomerById(customerId)
        } else if (customerPhone.isNotBlank()) {
            posDatabase.customerDao().getCustomerByPhone(customerPhone)
        } else null

        if (customer == null || customer.availablePoints < pointsToRedeem || pointsToRedeem <= 0) {
            return@withContext false
        }

        val newAvailable = customer.availablePoints - pointsToRedeem
        val newRedeemed = customer.redeemedPoints + pointsToRedeem
        posDatabase.customerDao().updateCustomerStats(
            id = customer.id,
            available = newAvailable,
            redeemed = newRedeemed,
            visits = customer.totalVisits,
            spend = customer.totalSpend
        )

        val tx = LoyaltyTransactionEntity(
            customerId = customer.id,
            customerPhone = customer.phone,
            saleId = null,
            billNumber = billNumber,
            points = -pointsToRedeem,
            type = "REDEEMED",
            billAmount = discountAmount,
            description = "Redeemed $pointsToRedeem points (₹%.2f discount) on Bill #$billNumber".format(discountAmount),
            timestamp = System.currentTimeMillis()
        )
        val txId = posDatabase.loyaltyDao().insertTransaction(tx)
        enqueueSyncCustomerById(customer.id)
        enqueueSyncLoyaltyTransaction(tx.copy(id = txId))
        true
    }

    fun getCustomerLoyaltyTransactionsFlow(customerId: String): Flow<List<LoyaltyTransactionEntity>> {
        return posDatabase.loyaltyDao().getTransactionsForCustomerFlow(customerId)
    }

    // =========================================================================
    // CASH DRAWER FINANCIAL SESSIONS, TUTORIALS, SUPPORT & DIAGNOSTICS (v17)
    // =========================================================================

    suspend fun openCashSession(openingCash: Double, operatorName: String, notes: String = ""): com.example.data.model.CashSessionEntity = withContext(Dispatchers.IO) {
        val cleanOpening = openingCash.coerceAtLeast(0.0)
        val existingOpen = posDatabase.masterUpdateDao().getActiveCashSessionSync()
        if (existingOpen != null) {
            return@withContext existingOpen
        }
        val now = System.currentTimeMillis()
        val session = com.example.data.model.CashSessionEntity(
            openedAt = now,
            openingCash = cleanOpening,
            expectedClosingCash = cleanOpening,
            status = "OPEN",
            operatorName = operatorName.ifBlank { "Owner" },
            notes = notes.trim()
        )
        val id = posDatabase.masterUpdateDao().insertCashSession(session)
        val savedSession = session.copy(id = id)
        val openMov = com.example.data.model.CashDrawerMovementEntity(
            sessionId = id,
            movementType = "OPENING",
            amount = cleanOpening,
            reason = "Opening cash float",
            operatorName = operatorName.ifBlank { "Owner" },
            notes = notes.trim(),
            timestamp = now
        )
        val openMovId = posDatabase.masterUpdateDao().insertCashMovement(openMov)
        enqueueSyncCashSession(savedSession)
        enqueueSyncCashMovement(openMov.copy(id = openMovId))
        savedSession
    }

    suspend fun recordCashDeposit(amount: Double, reason: String, operatorName: String, notes: String = ""): Result<Unit> = withContext(Dispatchers.IO) {
        if (amount <= 0.0) return@withContext Result.failure(IllegalArgumentException("Deposit amount must be greater than zero."))
        val active = posDatabase.masterUpdateDao().getActiveCashSessionSync()
            ?: openCashSession(0.0, operatorName, "Auto-opened on cash deposit")
        val newDeposits = active.cashDeposits + amount
        val newExpected = active.openingCash + active.cashSales + active.cashCreditCollections + newDeposits - active.cashWithdrawals - active.cashRefunds
        val updatedSession = active.copy(
            cashDeposits = newDeposits,
            expectedClosingCash = newExpected
        )
        posDatabase.masterUpdateDao().updateCashSession(updatedSession)
        val depMov = com.example.data.model.CashDrawerMovementEntity(
            sessionId = active.id,
            movementType = "DEPOSIT",
            amount = amount,
            reason = reason.ifBlank { "Cash float top-up" },
            operatorName = operatorName.ifBlank { "Owner" },
            notes = notes.trim()
        )
        val depMovId = posDatabase.masterUpdateDao().insertCashMovement(depMov)
        enqueueSyncCashSession(updatedSession)
        enqueueSyncCashMovement(depMov.copy(id = depMovId))
        Result.success(Unit)
    }

    suspend fun recordCashWithdrawal(
        amount: Double,
        reason: String,
        operatorName: String,
        approvalRef: String = "",
        notes: String = ""
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (amount <= 0.0) return@withContext Result.failure(IllegalArgumentException("Withdrawal amount must be greater than zero."))
        if (reason.isBlank()) return@withContext Result.failure(IllegalArgumentException("Withdrawal reason is required."))
        val active = posDatabase.masterUpdateDao().getActiveCashSessionSync()
            ?: openCashSession(0.0, operatorName, "Auto-opened on cash withdrawal")
        val newWithdrawals = active.cashWithdrawals + amount
        val newExpected = active.openingCash + active.cashSales + active.cashCreditCollections + active.cashDeposits - newWithdrawals - active.cashRefunds
        val updatedSession = active.copy(
            cashWithdrawals = newWithdrawals,
            expectedClosingCash = newExpected
        )
        posDatabase.masterUpdateDao().updateCashSession(updatedSession)
        val wdrMov = com.example.data.model.CashDrawerMovementEntity(
            sessionId = active.id,
            movementType = "WITHDRAWAL",
            amount = amount,
            reason = reason.trim(),
            operatorName = operatorName.ifBlank { "Owner" },
            approvalRef = approvalRef.trim(),
            notes = notes.trim()
        )
        val wdrMovId = posDatabase.masterUpdateDao().insertCashMovement(wdrMov)
        enqueueSyncCashSession(updatedSession)
        enqueueSyncCashMovement(wdrMov.copy(id = wdrMovId))
        Result.success(Unit)
    }

    suspend fun recordCashSaleInActiveSession(cashAmount: Double) = withContext(Dispatchers.IO) {
        if (cashAmount <= 0.0) return@withContext
        val active = posDatabase.masterUpdateDao().getActiveCashSessionSync() ?: return@withContext
        val newCashSales = active.cashSales + cashAmount
        val newExpected = active.openingCash + newCashSales + active.cashCreditCollections + active.cashDeposits - active.cashWithdrawals - active.cashRefunds
        val updatedSession = active.copy(
            cashSales = newCashSales,
            expectedClosingCash = newExpected
        )
        posDatabase.masterUpdateDao().updateCashSession(updatedSession)
        enqueueSyncCashSession(updatedSession)
    }

    suspend fun closeAndReconcileCashSession(
        countedClosingCash: Double,
        operatorName: String,
        notes: String = ""
    ): Result<com.example.data.model.CashSessionEntity> = withContext(Dispatchers.IO) {
        val active = posDatabase.masterUpdateDao().getActiveCashSessionSync()
            ?: return@withContext Result.failure(IllegalStateException("No open cash session to close."))
        val expected = active.openingCash + active.cashSales + active.cashCreditCollections + active.cashDeposits - active.cashWithdrawals - active.cashRefunds
        val variance = countedClosingCash - expected
        val now = System.currentTimeMillis()
        val closed = active.copy(
            closedAt = now,
            expectedClosingCash = expected,
            countedClosingCash = countedClosingCash,
            cashVariance = variance,
            status = "CLOSED",
            notes = notes.ifBlank { active.notes }
        )
        posDatabase.masterUpdateDao().updateCashSession(closed)
        val recMov = com.example.data.model.CashDrawerMovementEntity(
            sessionId = active.id,
            movementType = "RECONCILIATION",
            amount = countedClosingCash,
            reason = "Session closed (Expected: ₹%.2f, Counted: ₹%.2f, Variance: ₹%.2f)".format(
                java.util.Locale.US, expected, countedClosingCash, variance
            ),
            operatorName = operatorName.ifBlank { "Owner" },
            notes = notes.trim(),
            timestamp = now
        )
        val recMovId = posDatabase.masterUpdateDao().insertCashMovement(recMov)
        enqueueSyncCashSession(closed)
        enqueueSyncCashMovement(recMov.copy(id = recMovId))
        Result.success(closed)
    }

    suspend fun saveTutorialProgress(
        tutorialId: String,
        isCompleted: Boolean,
        isSkipped: Boolean,
        lastStep: Int
    ) = withContext(Dispatchers.IO) {
        posDatabase.masterUpdateDao().upsertTutorialProgress(
            com.example.data.model.TutorialProgressEntity(
                tutorialId = tutorialId,
                version = 1,
                isCompleted = isCompleted,
                isSkipped = isSkipped,
                lastStep = lastStep,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun markTutorialCompleted(tutorialId: String) = withContext(Dispatchers.IO) {
        saveTutorialProgress(tutorialId = tutorialId, isCompleted = true, isSkipped = false, lastStep = 5)
    }

    suspend fun markTutorialSkipped(tutorialId: String) = withContext(Dispatchers.IO) {
        saveTutorialProgress(tutorialId = tutorialId, isCompleted = false, isSkipped = true, lastStep = 1)
    }

    suspend fun resetAllTutorials() = withContext(Dispatchers.IO) {
        posDatabase.masterUpdateDao().resetAllTutorials()
        val current = settingsDao.getSettings()
        if (current != null) {
            settingsDao.insertOrUpdate(current.copy(tutorialSeen = false))
        }
    }

    suspend fun submitFeedback(
        rating: Int?,
        category: String,
        comment: String,
        screenshotUri: String = ""
    ): com.example.data.model.FeedbackEntity = withContext(Dispatchers.IO) {
        val refId = "FDB-${java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())}-${(100..999).random()}"
        val entity = com.example.data.model.FeedbackEntity(
            referenceId = refId,
            rating = rating,
            category = category.ifBlank { "General Suggestion" },
            comment = comment.trim(),
            screenshotUri = screenshotUri,
            status = "SAVED_LOCALLY"
        )
        val id = posDatabase.masterUpdateDao().insertFeedback(entity)
        entity.copy(id = id)
    }

    suspend fun markFeedbackExported(feedback: com.example.data.model.FeedbackEntity) = withContext(Dispatchers.IO) {
        posDatabase.masterUpdateDao().updateFeedback(feedback.copy(status = "EXPORTED"))
    }

    suspend fun submitProblemReport(
        affectedSection: String,
        description: String,
        screenshotUri: String = "",
        errorCode: String = "",
        diagnosticJson: String = "",
        languageCode: String = "en"
    ): com.example.data.model.ProblemReportEntity = withContext(Dispatchers.IO) {
        val refId = "BUG-${java.text.SimpleDateFormat("yyyyMMdd", java.util.Locale.US).format(java.util.Date())}-${(100..999).random()}"
        val entity = com.example.data.model.ProblemReportEntity(
            referenceId = refId,
            affectedSection = affectedSection.ifBlank { "General" },
            description = description.trim(),
            screenshotUri = screenshotUri,
            errorCode = errorCode,
            diagnosticJson = diagnosticJson,
            status = "SAVED_LOCALLY"
        )
        val id = posDatabase.masterUpdateDao().insertProblemReport(entity)
        entity.copy(id = id)
    }

    suspend fun markProblemReportExported(report: com.example.data.model.ProblemReportEntity) = withContext(Dispatchers.IO) {
        posDatabase.masterUpdateDao().updateProblemReport(report.copy(status = "EXPORTED"))
    }

    suspend fun recordPrintJob(
        saleId: Long?,
        invoiceNumber: String,
        printerName: String,
        paperWidthMm: Int,
        status: String,
        errorMessage: String = ""
    ): Long = withContext(Dispatchers.IO) {
        posDatabase.masterUpdateDao().insertPrintJob(
            com.example.data.model.PrintJobEntity(
                saleId = saleId,
                invoiceNumber = invoiceNumber,
                printerName = printerName,
                paperWidthMm = paperWidthMm,
                status = status,
                errorMessage = errorMessage
            )
        )
    }

    suspend fun createEncryptedFullBackup(
        passphrase: String,
        appContext: Context? = context
    ): Result<com.example.data.util.PosBackupRestoreEngine.BackupSummary> {
        return com.example.data.util.PosBackupRestoreEngine.createEncryptedBackup(
            posDatabase = posDatabase,
            passphrase = passphrase,
            context = appContext
        )
    }

    suspend fun restoreEncryptedFullBackup(
        encryptedEnvelope: String,
        passphrase: String
    ): Result<com.example.data.util.PosBackupRestoreEngine.RestoreSummary> {
        return com.example.data.util.PosBackupRestoreEngine.restoreEncryptedBackup(
            posDatabase = posDatabase,
            encryptedEnvelope = encryptedEnvelope,
            passphrase = passphrase
        )
    }

    // =========================================================================
    // PRODUCT MANAGEMENT MODERNIZATION (v19)
    // Categories & Subcategories · Variants · Wholesale Pricing · Stock Update
    // =========================================================================

    data class FeatureDependencySummary(
        val activeVariantsCount: Int = 0,
        val activeWholesaleTiersCount: Int = 0,
        val subcategoriesCount: Int = 0,
        val recipeProductsCount: Int = 0,
        val activePromotionsCount: Int = 0
    )

    suspend fun getFeatureDependencySummary(): FeatureDependencySummary = withContext(Dispatchers.IO) {
        val modDao = posDatabase.productModernizationDao()
        val allCats = categoryDao.getAllCategories()
        val allProds = productDao.getAllProducts().firstOrNull().orEmpty()
        FeatureDependencySummary(
            activeVariantsCount = modDao.getActiveVariantCount(),
            activeWholesaleTiersCount = modDao.getActiveWholesaleTierCount(),
            subcategoriesCount = allCats.count { it.isSubcategory },
            recipeProductsCount = allProds.count { it.useRawMaterials },
            activePromotionsCount = modDao.getActivePromotionCount()
        )
    }

    suspend fun createCategory(name: String): Result<CategoryEntity> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (trimmed.isBlank()) return@withContext Result.failure(IllegalArgumentException("Category name cannot be empty"))
        if (trimmed.equals("All", ignoreCase = true) || trimmed.equals("Favorites", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Cannot use reserved category name '$trimmed'"))
        }
        val existingParent = categoryDao.getAllCategories().firstOrNull {
            !it.isSubcategory && it.name.equals(trimmed, ignoreCase = true)
        }
        if (existingParent != null) {
            return@withContext Result.failure(IllegalArgumentException("Category '$trimmed' already exists"))
        }
        val count = categoryDao.getCategoryCount()
        val slug = trimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "cat" }
        val newCat = CategoryEntity(
            id = "cat_${slug}_${System.currentTimeMillis() % 10000}",
            name = trimmed,
            sortOrder = count,
            parentCategoryId = null
        )
        categoryDao.insertCategory(newCat)
        enqueueSyncCategory(newCat)
        Result.success(newCat)
    }

    suspend fun createSubcategory(parentCategoryId: String, name: String): Result<CategoryEntity> = withContext(Dispatchers.IO) {
        val trimmed = name.trim()
        if (parentCategoryId.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Please select a valid parent category first"))
        }
        val parent = categoryDao.getCategoryById(parentCategoryId)
            ?: return@withContext Result.failure(IllegalArgumentException("Parent category does not exist"))
        if (parent.isSubcategory) {
            return@withContext Result.failure(IllegalArgumentException("Subcategories support one level under parent categories"))
        }
        if (trimmed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Subcategory name cannot be empty"))
        }
        if (trimmed.equals("All", ignoreCase = true) || trimmed.equals("Favorites", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Cannot use reserved name '$trimmed'"))
        }
        val duplicate = categoryDao.getSubcategoryByName(parentCategoryId, trimmed)
        if (duplicate != null) {
            return@withContext Result.failure(IllegalArgumentException("Subcategory '$trimmed' already exists under '${parent.name}'"))
        }
        val existingSubs = categoryDao.getSubcategories(parentCategoryId)
        val slug = trimmed.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "sub" }
        val sub = CategoryEntity(
            id = "sub_${parentCategoryId}_${slug}_${System.currentTimeMillis() % 10000}",
            name = trimmed,
            sortOrder = existingSubs.size,
            colorHex = parent.colorHex,
            parentCategoryId = parentCategoryId
        )
        categoryDao.insertCategory(sub)
        enqueueSyncCategory(sub)
        Result.success(sub)
    }

    suspend fun deleteCategorySafely(categoryId: String): Result<Unit> = withContext(Dispatchers.IO) {
        val cat = categoryDao.getCategoryById(categoryId)
            ?: return@withContext Result.failure(IllegalArgumentException("Category not found"))
        if (cat.isSubcategory) {
            val count = categoryDao.countProductsInSubcategory(categoryId)
            if (count > 0) {
                return@withContext Result.failure(
                    IllegalStateException("Cannot delete '${cat.name}': $count active product(s) are assigned to it.")
                )
            }
            categoryDao.deleteCategory(categoryId)
            enqueueSyncEntityDelete(com.example.data.cloud.CloudRecordEntityType.CATEGORY, categoryId)
            return@withContext Result.success(Unit)
        } else {
            val children = categoryDao.getSubcategories(categoryId)
            if (children.isNotEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Cannot delete '${cat.name}': remove its ${children.size} subcategory(ies) first.")
                )
            }
            val prodCount = categoryDao.countProductsInCategory(categoryId, cat.name)
            if (prodCount > 0) {
                return@withContext Result.failure(
                    IllegalStateException("Cannot delete '${cat.name}': $prodCount active product(s) belong to this category.")
                )
            }
            categoryDao.deleteCategory(categoryId)
            enqueueSyncEntityDelete(com.example.data.cloud.CloudRecordEntityType.CATEGORY, categoryId)
            return@withContext Result.success(Unit)
        }
    }

    suspend fun getVariantsForProduct(productId: Long): List<com.example.data.model.ProductVariantEntity> = withContext(Dispatchers.IO) {
        posDatabase.productModernizationDao().getVariantsForProduct(productId)
    }

    suspend fun getWholesaleTiersForProduct(productId: Long): List<com.example.data.model.WholesalePriceTierEntity> = withContext(Dispatchers.IO) {
        posDatabase.productModernizationDao().getWholesaleTiersForProduct(productId)
    }

    /**
     * Canonical transactional save for Add Product, Edit Product, and Billing Quick Add.
     * Validates:
     * - Required product name and non-negative prices
     * - Barcode uniqueness across products AND variants (rejects duplicate barcode conflicts)
     * - Wholesale tier conflict checks via WholesalePricingEngine
     * - Recipe ingredient validation via ProductStockModeEngine
     * - Writes opening stock ledger entries cleanly without double-counting variant vs parent stock
     */
    suspend fun saveProductWithExtensions(
        product: ProductEntity,
        variants: List<com.example.data.model.ProductVariantEntity> = emptyList(),
        wholesaleTiers: List<com.example.data.model.WholesalePriceTierEntity> = emptyList(),
        promotions: List<com.example.data.model.ProductPromotionEntity>? = null,
        operatorName: String = "Admin"
    ): Result<ProductEntity> = withContext(Dispatchers.IO) {
        try {
            val trimmedName = product.name.trim()
            if (trimmedName.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Product name is required"))
            }
            if (product.sellingPrice <= 0.0 && (!product.hasVariants || variants.isEmpty())) {
                return@withContext Result.failure(IllegalArgumentException("Please enter a valid selling price"))
            }

            // Validate recipe ingredients if enabled
            if (product.useRawMaterials && product.rawMaterialsJson.isNotBlank()) {
                val parsedIngs = ProductStockModeEngine.parseIngredients(product.rawMaterialsJson)
                val allRaw = rawMaterialDao.getAllRawMaterials()
                val ingCheck = ProductStockModeEngine.validateIngredients(parsedIngs, allRaw)
                if (!ingCheck.isValid) {
                    return@withContext Result.failure(IllegalArgumentException(ingCheck.errorMessage ?: "Invalid recipe ingredients"))
                }
            }

            // Validate wholesale tiers if provided
            if (wholesaleTiers.isNotEmpty()) {
                val tierErr = WholesalePricingEngine.validateTiers(wholesaleTiers)
                if (tierErr != null) {
                    return@withContext Result.failure(IllegalArgumentException(tierErr))
                }
            }

            val modDao = posDatabase.productModernizationDao()

            // Validate promotions & unique voucher codes if provided
            if (!promotions.isNullOrEmpty()) {
                val seenVoucherCodes = mutableSetOf<String>()
                for (promo in promotions) {
                    val promoErr = PromotionCalculationEngine.validatePromotion(promo)
                    if (promoErr != null) {
                        return@withContext Result.failure(IllegalArgumentException(promoErr))
                    }
                    if (promo.isActive && promo.promotionType.equals(PromotionCalculationEngine.TYPE_VOUCHER, ignoreCase = true)) {
                        val normCode = promo.normalizedVoucherCode
                        if (!seenVoucherCodes.add(normCode)) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Duplicate voucher code '$normCode' in this product.")
                            )
                        }
                        val existing = modDao.findPromotionByVoucherCode(normCode)
                        if (existing != null && existing.productId != product.id) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Voucher code '$normCode' is already used by another product.")
                            )
                        }
                    }
                }
            }

            // Validate product barcode uniqueness
            val cleanProdBarcode = product.barcode.trim()
            if (cleanProdBarcode.isNotBlank()) {
                val existingProd = productDao.getProductBySkuOrBarcode(cleanProdBarcode)
                if (existingProd != null && existingProd.id != product.id && existingProd.barcode.equals(cleanProdBarcode, ignoreCase = true)) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Barcode '$cleanProdBarcode' is already used by '${existingProd.name}'")
                    )
                }
                val existingVar = modDao.findVariantByBarcode(cleanProdBarcode)
                if (existingVar != null && existingVar.productId != product.id) {
                    return@withContext Result.failure(
                        IllegalArgumentException("Barcode '$cleanProdBarcode' is already assigned to variant '${existingVar.variantName}'")
                    )
                }
            }

            // Validate variant barcodes uniqueness (both within list and across DB)
            if (product.hasVariants && variants.isNotEmpty()) {
                val seenVarBarcodes = mutableSetOf<String>()
                for (v in variants) {
                    if (v.variantName.isBlank()) {
                        return@withContext Result.failure(IllegalArgumentException("Each variant must have a name"))
                    }
                    val vCode = v.barcode.trim()
                    if (vCode.isNotBlank()) {
                        val lower = vCode.lowercase()
                        if (!seenVarBarcodes.add(lower)) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Duplicate variant barcode '$vCode' found")
                            )
                        }
                        if (cleanProdBarcode.isNotBlank() && vCode.equals(cleanProdBarcode, ignoreCase = true)) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Variant '${v.variantName}' cannot reuse parent barcode '$vCode'")
                            )
                        }
                        val existingVar = modDao.findVariantByBarcode(vCode)
                        if (existingVar != null && existingVar.id != v.id) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Barcode '$vCode' is already assigned to variant '${existingVar.variantName}'")
                            )
                        }
                        val existingProd = productDao.getProductBySkuOrBarcode(vCode)
                        if (existingProd != null && existingProd.barcode.equals(vCode, ignoreCase = true)) {
                            return@withContext Result.failure(
                                IllegalArgumentException("Barcode '$vCode' is already used by product '${existingProd.name}'")
                            )
                        }
                    }
                }
            }

            val savedProduct = posDatabase.withTransaction {
                // Ensure parent category exists & resolve stable categoryId
                val cleanCatName = product.category.trim().ifBlank { "General" }
                ensureCategoryExists(cleanCatName)
                val parentCat = categoryDao.getAllCategories().firstOrNull {
                    !it.isSubcategory && (
                        (product.categoryId.isNotBlank() && it.id == product.categoryId) ||
                            it.name.equals(cleanCatName, ignoreCase = true)
                        )
                }
                val resolvedCategoryId = parentCat?.id ?: product.categoryId
                val resolvedSub = if (product.subcategoryId.isNotBlank()) {
                    categoryDao.getCategoryById(product.subcategoryId)
                        ?.takeIf { it.parentCategoryId == resolvedCategoryId }
                } else null

                val hasActiveVariants = product.hasVariants && variants.isNotEmpty()
                val effectiveParentStock = if (hasActiveVariants) 0 else product.stockQuantity
                val effectiveParentPrice = if (product.sellingPrice > 0.0) {
                    product.sellingPrice
                } else {
                    variants.firstOrNull { it.sellingPrice > 0.0 }?.sellingPrice ?: 0.0
                }

                val normalizedProduct = product.copy(
                    name = trimmedName,
                    category = parentCat?.name ?: cleanCatName,
                    categoryId = resolvedCategoryId,
                    subcategoryId = resolvedSub?.id ?: "",
                    subcategoryName = resolvedSub?.name ?: "",
                    sellingPrice = effectiveParentPrice,
                    stockQuantity = effectiveParentStock,
                    hasVariants = hasActiveVariants,
                    averageCostPrice = if (product.averageCostPrice > 0.0) product.averageCostPrice else product.purchasePrice
                )

                val finalId = if (normalizedProduct.id == 0L) {
                    val newId = productDao.insertProduct(normalizedProduct)
                    if (!hasActiveVariants && normalizedProduct.trackInventory &&
                        normalizedProduct.stockQuantity > 0 &&
                        normalizedProduct.inventoryStrategy != "CALCULATED_FROM_RAW"
                    ) {
                        inventoryMovementDao.insertMovement(
                            InventoryMovementEntity(
                                entityId = newId.toString(),
                                entityType = "PRODUCT",
                                entityName = normalizedProduct.name,
                                movementType = MovementType.INITIAL_STOCK.name,
                                quantityBefore = 0.0,
                                quantityChange = normalizedProduct.stockQuantity.toDouble(),
                                quantityAfter = normalizedProduct.stockQuantity.toDouble(),
                                unit = normalizedProduct.unit,
                                referenceId = "Opening Stock",
                                reason = "Opening stock upon product creation",
                                staffName = operatorName
                            )
                        )
                    }
                    newId
                } else {
                    val old = productDao.getProductById(normalizedProduct.id)
                    productDao.updateProduct(normalizedProduct)
                    if (old != null && !hasActiveVariants && normalizedProduct.trackInventory &&
                        old.stockQuantity != normalizedProduct.stockQuantity &&
                        normalizedProduct.inventoryStrategy != "CALCULATED_FROM_RAW"
                    ) {
                        val delta = normalizedProduct.stockQuantity - old.stockQuantity
                        inventoryMovementDao.insertMovement(
                            InventoryMovementEntity(
                                entityId = normalizedProduct.id.toString(),
                                entityType = "PRODUCT",
                                entityName = normalizedProduct.name,
                                movementType = MovementType.MANUAL_ADJUSTMENT.name,
                                quantityBefore = old.stockQuantity.toDouble(),
                                quantityChange = delta.toDouble(),
                                quantityAfter = normalizedProduct.stockQuantity.toDouble(),
                                unit = normalizedProduct.unit,
                                referenceId = "Product Edit",
                                reason = "Manual stock edit via product form",
                                staffName = operatorName
                            )
                        )
                    }
                    normalizedProduct.id
                }

                // Persist variants safely (preserve saved variants if feature was toggled off without passing empty override on simple edit)
                if (hasActiveVariants) {
                    val existingVariants = modDao.getVariantsForProduct(finalId)
                    val incomingIds = variants.mapNotNull { it.id.takeIf { id -> id > 0L } }.toSet()
                    existingVariants.filter { it.id !in incomingIds }.forEach { removed ->
                        modDao.deleteVariantById(removed.id)
                    }
                    variants.forEach { v ->
                        val vNormalized = v.copy(
                            productId = finalId,
                            variantName = v.variantName.trim(),
                            sku = v.sku.trim(),
                            barcode = v.barcode.trim(),
                            sellingPrice = if (v.sellingPrice > 0.0) v.sellingPrice else normalizedProduct.sellingPrice,
                            averageCostPrice = if (v.averageCostPrice > 0.0) v.averageCostPrice else v.costPrice,
                            unit = v.unit.ifBlank { normalizedProduct.unit }
                        )
                        if (vNormalized.id == 0L) {
                            val newVarId = modDao.insertVariant(vNormalized)
                            if (vNormalized.trackInventory && vNormalized.stockQuantity > 0) {
                                inventoryMovementDao.insertMovement(
                                    InventoryMovementEntity(
                                        entityId = "$finalId:VAR:$newVarId",
                                        entityType = "PRODUCT_VARIANT",
                                        entityName = "${normalizedProduct.name} (${vNormalized.variantName})",
                                        movementType = MovementType.INITIAL_STOCK.name,
                                        quantityBefore = 0.0,
                                        quantityChange = vNormalized.stockQuantity.toDouble(),
                                        quantityAfter = vNormalized.stockQuantity.toDouble(),
                                        unit = vNormalized.unit,
                                        referenceId = "Opening Stock",
                                        reason = "Initial opening stock for variant",
                                        staffName = operatorName
                                    )
                                )
                            }
                        } else {
                            val oldVar = modDao.getVariantById(vNormalized.id)
                            modDao.updateVariant(vNormalized)
                            if (oldVar != null && vNormalized.trackInventory && oldVar.stockQuantity != vNormalized.stockQuantity) {
                                val delta = vNormalized.stockQuantity - oldVar.stockQuantity
                                inventoryMovementDao.insertMovement(
                                    InventoryMovementEntity(
                                        entityId = "$finalId:VAR:${vNormalized.id}",
                                        entityType = "PRODUCT_VARIANT",
                                        entityName = "${normalizedProduct.name} (${vNormalized.variantName})",
                                        movementType = MovementType.MANUAL_ADJUSTMENT.name,
                                        quantityBefore = oldVar.stockQuantity.toDouble(),
                                        quantityChange = delta.toDouble(),
                                        quantityAfter = vNormalized.stockQuantity.toDouble(),
                                        unit = vNormalized.unit,
                                        referenceId = "Variant Edit",
                                        reason = "Manual variant stock update",
                                        staffName = operatorName
                                    )
                                )
                            }
                        }
                    }
                }

                // Persist wholesale tiers when product wholesale is enabled (preserve existing if hidden at store level)
                if (normalizedProduct.wholesaleEnabled) {
                    modDao.deleteWholesaleTiersForProduct(finalId)
                    if (wholesaleTiers.isNotEmpty()) {
                        modDao.insertWholesaleTiers(
                            wholesaleTiers.map { t ->
                                t.copy(
                                    id = 0L,
                                    productId = finalId,
                                    tierName = t.tierName.trim(),
                                    customerId = t.customerId.trim(),
                                    customerNameSnapshot = t.customerNameSnapshot.trim()
                                )
                            }
                        )
                    }
                }

                // Record batch/lot entry if batch/expiry tracking is enabled with positive stock
                if (normalizedProduct.expiryTrackingEnabled &&
                    (normalizedProduct.batchNo.isNotBlank() || normalizedProduct.expiryDate.isNotBlank()) &&
                    normalizedProduct.stockQuantity > 0
                ) {
                    val existingLots = modDao.getLotsForProduct(finalId)
                    val matchingLot = existingLots.firstOrNull {
                        it.batchNo.equals(normalizedProduct.batchNo, ignoreCase = true) &&
                            it.expiryDate.equals(normalizedProduct.expiryDate, ignoreCase = true)
                    }
                    if (matchingLot == null) {
                        modDao.insertInventoryLot(
                            com.example.data.model.ProductInventoryLotEntity(
                                productId = finalId,
                                variantId = 0L,
                                batchNo = normalizedProduct.batchNo.ifBlank { "LOT-${System.currentTimeMillis() % 10000}" },
                                expiryDate = normalizedProduct.expiryDate,
                                quantityRemaining = normalizedProduct.stockQuantity,
                                unitCost = normalizedProduct.effectiveCostPrice
                            )
                        )
                    }
                }

                // Persist product promotions & vouchers when passed explicitly (null preserves existing when feature is hidden)
                if (promotions != null) {
                    modDao.deletePromotionsForProduct(finalId)
                    val activeOrSavedPromos = promotions.filter { it.isActive }
                    if (activeOrSavedPromos.isNotEmpty()) {
                        modDao.insertPromotions(
                            activeOrSavedPromos.map { p ->
                                p.copy(
                                    id = 0L,
                                    productId = finalId,
                                    offerName = p.offerName.trim(),
                                    voucherCode = p.normalizedVoucherCode,
                                    startDate = p.startDate.trim(),
                                    endDate = p.endDate.trim()
                                )
                            }
                        )
                    }
                }

                normalizedProduct.copy(id = finalId)
            }

            val keptVariantIds = posDatabase.productModernizationDao().getVariantsForProduct(savedProduct.id).map { it.id }.toSet()
            val removedVariantIds = if (product.id > 0L && savedProduct.hasVariants) {
                posDatabase.syncOutboxDao().getRevisionsForType(
                    com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT.name
                ).mapNotNull { it.localRecordKey.toLongOrNull() }.filter { oldId ->
                    oldId !in keptVariantIds && posDatabase.productModernizationDao().getVariantById(oldId) == null
                }
            } else {
                emptyList()
            }
            enqueueSyncProductAndChildren(
                productId = savedProduct.id,
                removedVariantIds = removedVariantIds
            )
            context?.let { LowStockBackgroundService.startService(it) }
            Result.success(savedProduct)
        } catch (e: Exception) {
            Log.e("PosRepository", "saveProductWithExtensions failed", e)
            Result.failure(e)
        }
    }

    /**
     * Canonical Catalogue Stock Update (Phase 14):
     * Strictly separates:
     * 1. isPurchaseReceipt == true: Positive stock received with purchaseUnitCost ->
     *    Calculates moving weighted-average cost via DynamicCostingEngine (never alters selling price under MANUAL policy),
     *    logs a PurchaseEntity + PURCHASE InventoryMovementEntity.
     * 2. isPurchaseReceipt == false: Stock Adjustment (audit count, damage, shrinkage, correction) ->
     *    Never creates a negative purchase; logs MANUAL_ADJUSTMENT / CORRECTION / WASTAGE InventoryMovementEntity;
     *    enforces non-negative stock unless allowOutOfStock policy permits.
     */
    data class CatalogueStockUpdateResult(
        val newQuantity: Int,
        val newAverageCost: Double,
        val sellingPriceUnchanged: Double,
        val isPurchaseReceipt: Boolean,
        val referenceId: String
    )

    suspend fun recordCatalogueStockUpdate(
        productId: Long,
        variantId: Long = 0L,
        quantityChange: Int,
        isPurchaseReceipt: Boolean,
        purchaseUnitCost: Double = 0.0,
        adjustmentType: MovementType = MovementType.MANUAL_ADJUSTMENT,
        reason: String = "",
        supplierName: String = "Direct Stock Receipt",
        operatorName: String = "Admin",
        batchNo: String = "",
        expiryDate: String = ""
    ): Result<CatalogueStockUpdateResult> = withContext(Dispatchers.IO) {
        try {
            if (quantityChange == 0) {
                return@withContext Result.failure(IllegalArgumentException("Quantity change cannot be zero."))
            }
            if (isPurchaseReceipt && quantityChange < 0) {
                return@withContext Result.failure(
                    IllegalArgumentException("A stock purchase receipt must have a positive quantity. Use Stock Adjustment for reductions.")
                )
            }
            if (isPurchaseReceipt && purchaseUnitCost <= 0.0) {
                return@withContext Result.failure(
                    IllegalArgumentException("Purchase cost per unit must be greater than zero.")
                )
            }

            val queuedActions = mutableListOf<QueuedStockSyncAction>()
            var createdLot: com.example.data.model.ProductInventoryLotEntity? = null
            var createdPurchase: com.example.data.model.PurchaseEntity? = null
            val result = posDatabase.withTransaction {
                val product = productDao.getProductById(productId)
                    ?: throw IllegalArgumentException("Product not found.")
                val settings = settingsDao.getSettings()
                val allowNegative = (settings?.allowOutOfStockBilling == true) || product.allowOutOfStockSale
                val modDao = posDatabase.productModernizationDao()
                val now = System.currentTimeMillis()

                if (variantId > 0L) {
                    val variant = modDao.getVariantById(variantId)
                        ?: throw IllegalArgumentException("Variant not found.")
                    val oldQty = variant.stockQuantity
                    val newQty = oldQty + quantityChange
                    if (!allowNegative && newQty < 0) {
                        throw IllegalArgumentException("Adjustment cannot reduce variant stock below 0 (current: $oldQty).")
                    }
                    val oldAvg = if (variant.averageCostPrice > 0.0) variant.averageCostPrice else variant.costPrice

                    if (isPurchaseReceipt) {
                        val valuation = DynamicCostingEngine.calculatePurchaseReceiptValuation(
                            existingQuantity = oldQty.toDouble(),
                            existingAverageCost = oldAvg,
                            receivedQuantity = quantityChange.toDouble(),
                            grossUnitPurchaseCost = purchaseUnitCost,
                            currentSellingPrice = variant.sellingPrice,
                            pricingPolicyMode = PricingPolicyMode.MANUAL // Selling price invariant by default
                        )
                        val refNum = "STK-PO-%06d".format(now % 1000000)
                        modDao.updateVariant(
                            variant.copy(
                                stockQuantity = newQty,
                                costPrice = valuation.lastPurchaseCost,
                                averageCostPrice = valuation.newAverageCost,
                                batchNo = batchNo.ifBlank { variant.batchNo },
                                expiryDate = expiryDate.ifBlank { variant.expiryDate }
                            )
                        )
                        val pur = com.example.data.model.PurchaseEntity(
                            purchaseNumber = refNum,
                            supplierName = supplierName.ifBlank { "Direct Stock Receipt" },
                            invoiceDate = now,
                            taxableAmount = valuation.lastPurchaseCost * quantityChange,
                            totalAmount = valuation.lastPurchaseCost * quantityChange,
                            paidAmount = valuation.lastPurchaseCost * quantityChange,
                            status = "PAID",
                            paymentMethod = "CASH",
                            notes = "Catalogue stock receipt for ${product.name} (${variant.variantName}) x$quantityChange",
                            expenseCategory = "Stock Purchases",
                            productId = productId,
                            productName = "${product.name} (${variant.variantName})",
                            purchasedQuantity = quantityChange.toDouble(),
                            itemUnitCost = valuation.lastPurchaseCost,
                            operatorName = operatorName
                        )
                        val purId = posDatabase.purchaseDao().insertPurchase(pur)
                        createdPurchase = pur.copy(id = purId)
                        val mov = InventoryMovementEntity(
                            entityId = "$productId:VAR:$variantId",
                            entityType = "PRODUCT_VARIANT",
                            entityName = "${product.name} (${variant.variantName})",
                            movementType = MovementType.PURCHASE.name,
                            quantityBefore = oldQty.toDouble(),
                            quantityChange = quantityChange.toDouble(),
                            quantityAfter = newQty.toDouble(),
                            unit = variant.unit.ifBlank { product.unit },
                            referenceId = refNum,
                            reason = reason.ifBlank {
                                "Stock Purchase +$quantityChange @ ₹%.2f (Avg Cost: ₹%.2f)".format(
                                    java.util.Locale.US, valuation.lastPurchaseCost, valuation.newAverageCost
                                )
                            },
                            timestamp = now,
                            staffName = operatorName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                                targetLocalKey = variantId.toString(),
                                delta = quantityChange.toDouble(),
                                movementType = MovementType.PURCHASE.name,
                                unitCost = valuation.lastPurchaseCost,
                                referenceId = refNum,
                                movement = mov.copy(id = movId)
                            )
                        )
                        CatalogueStockUpdateResult(
                            newQuantity = newQty,
                            newAverageCost = valuation.newAverageCost,
                            sellingPriceUnchanged = variant.sellingPrice,
                            isPurchaseReceipt = true,
                            referenceId = refNum
                        )
                    } else {
                        val refNum = "STK-ADJ-%06d".format(now % 1000000)
                        modDao.updateVariant(variant.copy(stockQuantity = newQty))
                        val mov = InventoryMovementEntity(
                            entityId = "$productId:VAR:$variantId",
                            entityType = "PRODUCT_VARIANT",
                            entityName = "${product.name} (${variant.variantName})",
                            movementType = adjustmentType.name,
                            quantityBefore = oldQty.toDouble(),
                            quantityChange = quantityChange.toDouble(),
                            quantityAfter = newQty.toDouble(),
                            unit = variant.unit.ifBlank { product.unit },
                            referenceId = refNum,
                            reason = reason.ifBlank { "Catalogue stock adjustment (${adjustmentType.name})" },
                            timestamp = now,
                            staffName = operatorName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                                targetLocalKey = variantId.toString(),
                                delta = quantityChange.toDouble(),
                                movementType = adjustmentType.name,
                                referenceId = refNum,
                                movement = mov.copy(id = movId)
                            )
                        )
                        CatalogueStockUpdateResult(
                            newQuantity = newQty,
                            newAverageCost = oldAvg,
                            sellingPriceUnchanged = variant.sellingPrice,
                            isPurchaseReceipt = false,
                            referenceId = refNum
                        )
                    }
                } else {
                    val oldQty = product.stockQuantity
                    val newQty = oldQty + quantityChange
                    if (!allowNegative && newQty < 0) {
                        throw IllegalArgumentException("Adjustment cannot reduce stock below 0 (current: $oldQty).")
                    }
                    val oldAvg = if (product.averageCostPrice > 0.0) product.averageCostPrice else product.purchasePrice

                    if (isPurchaseReceipt) {
                        val valuation = DynamicCostingEngine.calculatePurchaseReceiptValuation(
                            existingQuantity = oldQty.toDouble(),
                            existingAverageCost = oldAvg,
                            receivedQuantity = quantityChange.toDouble(),
                            grossUnitPurchaseCost = purchaseUnitCost,
                            currentSellingPrice = product.sellingPrice,
                            pricingPolicyMode = PricingPolicyMode.MANUAL // Selling price invariant by default
                        )
                        val refNum = "STK-PO-%06d".format(now % 1000000)
                        productDao.updateProduct(
                            product.copy(
                                stockQuantity = newQty,
                                purchasePrice = valuation.lastPurchaseCost,
                                averageCostPrice = valuation.newAverageCost,
                                batchNo = batchNo.ifBlank { product.batchNo },
                                expiryDate = expiryDate.ifBlank { product.expiryDate }
                            )
                        )
                        val pur = com.example.data.model.PurchaseEntity(
                            purchaseNumber = refNum,
                            supplierName = supplierName.ifBlank { "Direct Stock Receipt" },
                            invoiceDate = now,
                            taxableAmount = valuation.lastPurchaseCost * quantityChange,
                            totalAmount = valuation.lastPurchaseCost * quantityChange,
                            paidAmount = valuation.lastPurchaseCost * quantityChange,
                            status = "PAID",
                            paymentMethod = "CASH",
                            notes = "Catalogue stock receipt for ${product.name} x$quantityChange",
                            expenseCategory = "Stock Purchases",
                            productId = productId,
                            productName = product.name,
                            purchasedQuantity = quantityChange.toDouble(),
                            itemUnitCost = valuation.lastPurchaseCost,
                            operatorName = operatorName
                        )
                        val purId = posDatabase.purchaseDao().insertPurchase(pur)
                        createdPurchase = pur.copy(id = purId)
                        if (batchNo.isNotBlank() || expiryDate.isNotBlank()) {
                            val newLot = com.example.data.model.ProductInventoryLotEntity(
                                productId = productId,
                                variantId = 0L,
                                batchNo = batchNo.ifBlank { refNum },
                                expiryDate = expiryDate,
                                quantityRemaining = quantityChange,
                                unitCost = valuation.lastPurchaseCost
                            )
                            val lotId = modDao.insertInventoryLot(newLot)
                            createdLot = newLot.copy(id = lotId)
                        }
                        val mov = InventoryMovementEntity(
                            entityId = productId.toString(),
                            entityType = "PRODUCT",
                            entityName = product.name,
                            movementType = MovementType.PURCHASE.name,
                            quantityBefore = oldQty.toDouble(),
                            quantityChange = quantityChange.toDouble(),
                            quantityAfter = newQty.toDouble(),
                            unit = product.unit,
                            referenceId = refNum,
                            reason = reason.ifBlank {
                                "Stock Purchase +$quantityChange @ ₹%.2f (Avg Cost: ₹%.2f)".format(
                                    java.util.Locale.US, valuation.lastPurchaseCost, valuation.newAverageCost
                                )
                            },
                            timestamp = now,
                            staffName = operatorName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = productId.toString(),
                                delta = quantityChange.toDouble(),
                                movementType = MovementType.PURCHASE.name,
                                unitCost = valuation.lastPurchaseCost,
                                referenceId = refNum,
                                movement = mov.copy(id = movId)
                            )
                        )
                        CatalogueStockUpdateResult(
                            newQuantity = newQty,
                            newAverageCost = valuation.newAverageCost,
                            sellingPriceUnchanged = product.sellingPrice,
                            isPurchaseReceipt = true,
                            referenceId = refNum
                        )
                    } else {
                        val refNum = "STK-ADJ-%06d".format(now % 1000000)
                        productDao.updateProduct(product.copy(stockQuantity = newQty))
                        val mov = InventoryMovementEntity(
                            entityId = productId.toString(),
                            entityType = "PRODUCT",
                            entityName = product.name,
                            movementType = adjustmentType.name,
                            quantityBefore = oldQty.toDouble(),
                            quantityChange = quantityChange.toDouble(),
                            quantityAfter = newQty.toDouble(),
                            unit = product.unit,
                            referenceId = refNum,
                            reason = reason.ifBlank { "Catalogue stock adjustment (${adjustmentType.name})" },
                            timestamp = now,
                            staffName = operatorName
                        )
                        val movId = inventoryMovementDao.insertMovement(mov)
                        queuedActions.add(
                            QueuedStockSyncAction(
                                targetEntityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                                targetLocalKey = productId.toString(),
                                delta = quantityChange.toDouble(),
                                movementType = adjustmentType.name,
                                referenceId = refNum,
                                movement = mov.copy(id = movId)
                            )
                        )
                        CatalogueStockUpdateResult(
                            newQuantity = newQty,
                            newAverageCost = oldAvg,
                            sellingPriceUnchanged = product.sellingPrice,
                            isPurchaseReceipt = false,
                            referenceId = refNum
                        )
                    }
                }
            }

            createdLot?.let { lot ->
                if (com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) {
                    val prodCanon = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = posDatabase,
                        deviceId = cloudDeviceId(),
                        entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                        localRecordKey = productId.toString()
                    )
                    com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
                        context = context,
                        posDatabase = posDatabase,
                        entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_LOT,
                        localRecordKey = lot.id.toString(),
                        payloadJson = com.example.data.cloud.CloudRecordCodec.encodeProductLot(
                            lot = lot,
                            productCanonicalId = prodCanon,
                            variantCanonicalId = null
                        )
                    )
                }
            }
            createdPurchase?.let { enqueueSyncPurchaseOrExpense(it) }
            enqueueQueuedStockActions(queuedActions)
            context?.let { LowStockBackgroundService.startService(it) }
            Result.success(result)
        } catch (e: Exception) {
            Log.e("PosRepository", "recordCatalogueStockUpdate failed", e)
            Result.failure(e)
        }
    }

    // =========================================================================
    // PHASE 5+ CLOUD OUTBOX SYNC ENQUEUE HELPERS (OFFLINE-FIRST, ANTI-ECHO)
    // =========================================================================

    private fun cloudDeviceId(): String =
        context?.let { com.example.data.cloud.CloudDeviceIdentity.getOrCreateDeviceId(it) } ?: "pos_local"

    private suspend fun enqueueSyncSettings(settings: StoreSettingsEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.SETTINGS,
            localRecordKey = "1",
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeStoreSettings(settings)
        )
    }

    private suspend fun enqueueSyncCategory(category: CategoryEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.CATEGORY,
            localRecordKey = category.id,
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeCategory(category)
        )
    }

    private suspend fun enqueueSyncCategoryById(categoryId: String) {
        val cat = categoryDao.getCategoryById(categoryId) ?: return
        enqueueSyncCategory(cat)
    }

    private suspend fun enqueueSyncCustomer(customer: CustomerEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.CUSTOMER,
            localRecordKey = customer.id,
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeCustomer(customer)
        )
    }

    private suspend fun enqueueSyncCustomerById(customerId: String) {
        val cust = posDatabase.customerDao().getCustomerById(customerId) ?: return
        enqueueSyncCustomer(cust)
    }

    private suspend fun enqueueSyncProductAndChildren(
        productId: Long,
        removedVariantIds: List<Long> = emptyList()
    ) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) {
            return
        }
        val product = productDao.getProductById(productId) ?: return
        val deviceId = cloudDeviceId()
        val productCanonicalId = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
            posDatabase = posDatabase,
            deviceId = deviceId,
            entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
            localRecordKey = product.id.toString()
        )
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
            localRecordKey = product.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeProduct(product)
        )

        val modDao = posDatabase.productModernizationDao()
        removedVariantIds.forEach { removedId ->
            com.example.data.cloud.CloudSyncEngine.enqueueLocalDelete(
                context = context,
                posDatabase = posDatabase,
                entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                localRecordKey = removedId.toString()
            )
        }

        val variants = modDao.getVariantsForProduct(product.id)
        val variantCanonicalById = mutableMapOf<Long, String>()
        variants.forEach { v ->
            val vCanonical = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                localRecordKey = v.id.toString()
            )
            variantCanonicalById[v.id] = vCanonical
            com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
                context = context,
                posDatabase = posDatabase,
                entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                localRecordKey = v.id.toString(),
                payloadJson = com.example.data.cloud.CloudRecordCodec.encodeProductVariant(
                    variant = v,
                    productCanonicalId = productCanonicalId
                )
            )
        }

        modDao.getWholesaleTiersForProduct(product.id).forEach { tier ->
            com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
                context = context,
                posDatabase = posDatabase,
                entityType = com.example.data.cloud.CloudRecordEntityType.WHOLESALE_TIER,
                localRecordKey = tier.id.toString(),
                payloadJson = com.example.data.cloud.CloudRecordCodec.encodeWholesaleTier(
                    tier = tier,
                    productCanonicalId = productCanonicalId,
                    variantCanonicalId = variantCanonicalById[tier.variantId]
                )
            )
        }

        modDao.getLotsForProduct(product.id).forEach { lot ->
            com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
                context = context,
                posDatabase = posDatabase,
                entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_LOT,
                localRecordKey = lot.id.toString(),
                payloadJson = com.example.data.cloud.CloudRecordCodec.encodeProductLot(
                    lot = lot,
                    productCanonicalId = productCanonicalId,
                    variantCanonicalId = variantCanonicalById[lot.variantId]
                )
            )
        }

        modDao.getPromotionsForProduct(product.id).forEach { promo ->
            com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
                context = context,
                posDatabase = posDatabase,
                entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_PROMOTION,
                localRecordKey = promo.id.toString(),
                payloadJson = com.example.data.cloud.CloudRecordCodec.encodeProductPromotion(
                    promo = promo,
                    productCanonicalId = productCanonicalId
                )
            )
        }
    }

    private suspend fun enqueueSyncEntityDelete(
        entityType: com.example.data.cloud.CloudRecordEntityType,
        localRecordKey: String
    ) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalDelete(
            context = context,
            posDatabase = posDatabase,
            entityType = entityType,
            localRecordKey = localRecordKey
        )
    }

    private data class QueuedStockSyncAction(
        val targetEntityType: com.example.data.cloud.CloudRecordEntityType,
        val targetLocalKey: String,
        val delta: Double,
        val movementType: String,
        val unitCost: Double = 0.0,
        val referenceId: String = "",
        val movement: InventoryMovementEntity? = null
    )

    private suspend fun enqueueQueuedStockActions(actions: List<QueuedStockSyncAction>) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) {
            return
        }
        actions.forEach { action ->
            if (action.delta != 0.0) {
                enqueueSyncStockDelta(
                    targetEntityType = action.targetEntityType,
                    targetLocalKey = action.targetLocalKey,
                    delta = action.delta,
                    movementType = action.movementType,
                    unitCost = action.unitCost,
                    referenceId = action.referenceId
                )
            }
            action.movement?.let { mov ->
                enqueueSyncInventoryMovement(
                    movement = mov,
                    targetEntityType = action.targetEntityType,
                    targetLocalKey = action.targetLocalKey
                )
            }
        }
    }

    private suspend fun enqueueSyncRawMaterial(rawMaterial: RawMaterialEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL,
            localRecordKey = rawMaterial.id,
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeRawMaterial(rawMaterial)
        )
    }

    private suspend fun enqueueSyncSale(saleId: Long) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) {
            return
        }
        val saleWithItems = saleDao.getSaleWithItemsById(saleId) ?: return
        val deviceId = cloudDeviceId()
        val prodMap = mutableMapOf<Long, String>()
        val varMap = mutableMapOf<Long, String>()
        saleWithItems.items.forEach { item ->
            if (item.productId > 0L && !prodMap.containsKey(item.productId)) {
                prodMap[item.productId] = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = posDatabase,
                    deviceId = deviceId,
                    entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                    localRecordKey = item.productId.toString()
                )
            }
            if (item.variantId > 0L && !varMap.containsKey(item.variantId)) {
                varMap[item.variantId] = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = posDatabase,
                    deviceId = deviceId,
                    entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT,
                    localRecordKey = item.variantId.toString()
                )
            }
        }
        val opId = "SALE_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_" +
            com.example.data.cloud.CloudRecordCodec.sanitizeIdSegment(saleWithItems.sale.receiptNumber, 48)
        val json = com.example.data.cloud.CloudRecordCodec.encodeSaleWithItems(
            sale = saleWithItems.sale,
            items = saleWithItems.items,
            operationId = opId,
            productCanonicalById = prodMap,
            variantCanonicalById = varMap
        )
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.SALE,
            localRecordKey = saleId.toString(),
            payloadJson = json
        )
    }

    private suspend fun enqueueSyncStockDelta(
        targetEntityType: com.example.data.cloud.CloudRecordEntityType,
        targetLocalKey: String,
        delta: Double,
        movementType: String,
        unitCost: Double = 0.0,
        referenceId: String = ""
    ) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) {
            return
        }
        val fallbackJson = when (targetEntityType) {
            com.example.data.cloud.CloudRecordEntityType.PRODUCT -> {
                targetLocalKey.toLongOrNull()?.let { productDao.getProductById(it) }
                    ?.let { com.example.data.cloud.CloudRecordCodec.encodeProduct(it) } ?: ""
            }
            com.example.data.cloud.CloudRecordEntityType.PRODUCT_VARIANT -> {
                val variant = targetLocalKey.toLongOrNull()?.let { posDatabase.productModernizationDao().getVariantById(it) }
                if (variant != null) {
                    val prodCanon = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                        posDatabase = posDatabase,
                        deviceId = cloudDeviceId(),
                        entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                        localRecordKey = variant.productId.toString()
                    )
                    com.example.data.cloud.CloudRecordCodec.encodeProductVariant(variant, prodCanon)
                } else ""
            }
            com.example.data.cloud.CloudRecordEntityType.RAW_MATERIAL -> {
                rawMaterialDao.getRawMaterialById(targetLocalKey)
                    ?.let { com.example.data.cloud.CloudRecordCodec.encodeRawMaterial(it) } ?: ""
            }
            else -> ""
        }
        com.example.data.cloud.CloudSyncEngine.enqueueStockDelta(
            context = context,
            posDatabase = posDatabase,
            targetEntityType = targetEntityType,
            targetLocalKey = targetLocalKey,
            delta = delta,
            movementType = movementType,
            unitCost = unitCost,
            referenceId = referenceId,
            fallbackPayloadJson = fallbackJson
        )
    }

    private suspend fun enqueueSyncInventoryMovement(
        movement: InventoryMovementEntity,
        targetEntityType: com.example.data.cloud.CloudRecordEntityType,
        targetLocalKey: String
    ) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) {
            return
        }
        val targetCanon = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
            posDatabase = posDatabase,
            deviceId = cloudDeviceId(),
            entityType = targetEntityType,
            localRecordKey = targetLocalKey
        )
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.INVENTORY_MOVEMENT,
            localRecordKey = movement.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeInventoryMovement(movement, targetCanon)
        )
    }

    private suspend fun enqueueSyncPurchaseOrExpense(purchase: com.example.data.model.PurchaseEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val prodCanon = if (purchase.productId > 0L) {
            com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                localRecordKey = purchase.productId.toString()
            )
        } else ""
        val entityType = com.example.data.cloud.CloudRecordCodec.classifyPurchaseOrExpenseType(purchase)
        val opId = "${entityType.name}_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_" +
            com.example.data.cloud.CloudRecordCodec.sanitizeIdSegment(purchase.purchaseNumber, 48)
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = entityType,
            localRecordKey = purchase.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodePurchaseOrExpense(
                purchase = purchase,
                operationId = opId,
                productCanonicalId = prodCanon
            )
        )
    }

    private suspend fun enqueueSyncExpenseVendor(vendor: com.example.data.model.ExpenseVendorEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.EXPENSE_VENDOR,
            localRecordKey = vendor.id,
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeExpenseVendor(vendor)
        )
    }

    private suspend fun enqueueSyncExpenseSubcategory(sub: com.example.data.model.ExpenseSubcategoryEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.EXPENSE_SUBCATEGORY,
            localRecordKey = sub.id,
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeExpenseSubcategory(sub)
        )
    }

    private suspend fun enqueueSyncExpensePayment(payment: com.example.data.model.ExpensePaymentEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val parentPurchase = posDatabase.purchaseDao().getPurchaseById(payment.expenseId)
        val parentType = if (parentPurchase != null) {
            com.example.data.cloud.CloudRecordCodec.classifyPurchaseOrExpenseType(parentPurchase)
        } else {
            com.example.data.cloud.CloudRecordEntityType.EXPENSE
        }
        val deviceId = cloudDeviceId()
        val expenseCanon = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
            posDatabase = posDatabase,
            deviceId = deviceId,
            entityType = parentType,
            localRecordKey = payment.expenseId.toString()
        )
        val opId = "EPAY_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_" +
            com.example.data.cloud.CloudRecordCodec.sanitizeIdSegment(payment.paymentNumber.ifBlank { payment.id.toString() }, 48)
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.EXPENSE_PAYMENT,
            localRecordKey = payment.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeExpensePayment(
                payment = payment,
                expenseCanonicalId = expenseCanon,
                operationId = opId
            )
        )
    }

    private suspend fun enqueueSyncVendorCredit(tx: com.example.data.model.VendorCreditTransactionEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val refInvCanon = if (tx.referenceInvoiceId != null && tx.referenceInvoiceId > 0L) {
            val refPurchase = posDatabase.purchaseDao().getPurchaseById(tx.referenceInvoiceId)
            val refType = if (refPurchase != null) {
                com.example.data.cloud.CloudRecordCodec.classifyPurchaseOrExpenseType(refPurchase)
            } else {
                com.example.data.cloud.CloudRecordEntityType.EXPENSE
            }
            com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = refType,
                localRecordKey = tx.referenceInvoiceId.toString()
            )
        } else ""
        val opId = "VCRED_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_${tx.id}_${tx.timestamp}"
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.VENDOR_CREDIT,
            localRecordKey = tx.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeVendorCreditTransaction(
                tx = tx,
                referenceInvoiceCanonicalId = refInvCanon,
                operationId = opId
            )
        )
    }

    private suspend fun enqueueSyncCreditDebitNote(note: com.example.data.model.CreditDebitNoteEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val opId = "CDN_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_" +
            com.example.data.cloud.CloudRecordCodec.sanitizeIdSegment(note.noteNumber, 48)
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.CREDIT_DEBIT_NOTE,
            localRecordKey = note.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeCreditDebitNote(
                note = note,
                operationId = opId
            )
        )
    }

    private suspend fun enqueueSyncCustomerPayment(payment: com.example.data.model.CustomerPaymentEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val refBillCanon = if (payment.referenceBillId != null && payment.referenceBillId > 0L) {
            com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = com.example.data.cloud.CloudRecordEntityType.SALE,
                localRecordKey = payment.referenceBillId.toString()
            )
        } else ""
        val opId = "CPAY_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_" +
            com.example.data.cloud.CloudRecordCodec.sanitizeIdSegment(payment.paymentNumber.ifBlank { payment.id.toString() }, 48)
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.CUSTOMER_PAYMENT,
            localRecordKey = payment.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeCustomerPayment(
                payment = payment,
                referenceBillCanonicalId = refBillCanon,
                operationId = opId
            )
        )
    }

    private suspend fun enqueueSyncSalesReturn(returnId: Long) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val retWithItems = posDatabase.returnsRefundsDao().getReturnWithItemsById(returnId) ?: return
        val deviceId = cloudDeviceId()
        val saleCanon = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
            posDatabase = posDatabase,
            deviceId = deviceId,
            entityType = com.example.data.cloud.CloudRecordEntityType.SALE,
            localRecordKey = retWithItems.salesReturn.saleId.toString()
        )
        val prodMap = mutableMapOf<Long, String>()
        retWithItems.items.forEach { item ->
            if (item.productId > 0L && !prodMap.containsKey(item.productId)) {
                prodMap[item.productId] = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                    posDatabase = posDatabase,
                    deviceId = deviceId,
                    entityType = com.example.data.cloud.CloudRecordEntityType.PRODUCT,
                    localRecordKey = item.productId.toString()
                )
            }
        }
        val saleItems = saleDao.getSaleItemsBySaleId(retWithItems.salesReturn.saleId)
        val saleItemIndexMap = mutableMapOf<Long, Int>()
        saleItems.forEachIndexed { idx, sItem ->
            saleItemIndexMap[sItem.id] = idx
        }
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.SALES_RETURN,
            localRecordKey = returnId.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeSalesReturnWithItems(
                salesReturn = retWithItems.salesReturn,
                items = retWithItems.items,
                saleCanonicalId = saleCanon,
                productCanonicalById = prodMap,
                saleItemIndexById = saleItemIndexMap
            )
        )
    }

    private suspend fun enqueueSyncRefundRecord(refund: com.example.data.model.RefundRecordEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val saleCanon = if (refund.saleId > 0L) {
            com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = com.example.data.cloud.CloudRecordEntityType.SALE,
                localRecordKey = refund.saleId.toString()
            )
        } else ""
        val returnCanon = if (refund.returnId != null && refund.returnId > 0L) {
            com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = com.example.data.cloud.CloudRecordEntityType.SALES_RETURN,
                localRecordKey = refund.returnId.toString()
            )
        } else ""
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.REFUND_RECORD,
            localRecordKey = refund.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeRefundRecord(
                refund = refund,
                saleCanonicalId = saleCanon,
                returnCanonicalId = returnCanon
            )
        )
    }

    private suspend fun enqueueSyncStaff(staff: StaffEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.STAFF,
            localRecordKey = staff.id,
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeStaff(staff)
        )
    }

    private suspend fun enqueueSyncStaffAttendance(att: StaffAttendanceEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.STAFF_ATTENDANCE,
            localRecordKey = att.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeStaffAttendance(att)
        )
    }

    private suspend fun enqueueSyncStaffPayroll(payroll: StaffPayrollEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val expCanon = if (payroll.expenseId != null && payroll.expenseId > 0L) {
            com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = com.example.data.cloud.CloudRecordEntityType.EXPENSE,
                localRecordKey = payroll.expenseId.toString()
            )
        } else ""
        val opId = "PAYR_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_" +
            "${com.example.data.cloud.CloudRecordCodec.sanitizeIdSegment(payroll.staffId, 24)}_" +
            com.example.data.cloud.CloudRecordCodec.sanitizeIdSegment(payroll.month, 20)
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.STAFF_PAYROLL,
            localRecordKey = payroll.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeStaffPayroll(
                payroll = payroll,
                expenseCanonicalId = expCanon,
                operationId = opId
            )
        )
    }

    private suspend fun enqueueSyncCashSession(session: com.example.data.model.CashSessionEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.CASH_SESSION,
            localRecordKey = session.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeCashSession(
                session = session,
                originDeviceId = deviceId
            )
        )
    }

    private suspend fun enqueueSyncCashMovement(movement: com.example.data.model.CashDrawerMovementEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val sessCanon = com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
            posDatabase = posDatabase,
            deviceId = deviceId,
            entityType = com.example.data.cloud.CloudRecordEntityType.CASH_SESSION,
            localRecordKey = movement.sessionId.toString()
        )
        val opId = "CMOV_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_${movement.id}_${movement.timestamp}"
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.CASH_MOVEMENT,
            localRecordKey = movement.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeCashMovement(
                movement = movement,
                sessionCanonicalId = sessCanon,
                originDeviceId = deviceId,
                operationId = opId
            )
        )
    }

    private suspend fun enqueueSyncLoyaltySettings(settings: LoyaltySettingsEntity) {
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.LOYALTY_SETTINGS,
            localRecordKey = "1",
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeLoyaltySettings(settings)
        )
    }

    private suspend fun enqueueSyncLoyaltyTransaction(tx: LoyaltyTransactionEntity) {
        if (!com.example.data.cloud.CloudSyncEngine.shouldEnqueueForScope(PosDatabase.activeScopeKey)) return
        val deviceId = cloudDeviceId()
        val saleCanon = if (tx.saleId != null && tx.saleId > 0L) {
            com.example.data.cloud.CloudSyncEngine.resolveOrAllocateCanonicalId(
                posDatabase = posDatabase,
                deviceId = deviceId,
                entityType = com.example.data.cloud.CloudRecordEntityType.SALE,
                localRecordKey = tx.saleId.toString()
            )
        } else ""
        val opId = "LOY_${com.example.data.cloud.CloudDeviceIdentity.shortPrefix(deviceId)}_${tx.id}_${tx.timestamp}"
        com.example.data.cloud.CloudSyncEngine.enqueueLocalUpsert(
            context = context,
            posDatabase = posDatabase,
            entityType = com.example.data.cloud.CloudRecordEntityType.LOYALTY_TRANSACTION,
            localRecordKey = tx.id.toString(),
            payloadJson = com.example.data.cloud.CloudRecordCodec.encodeLoyaltyTransaction(
                tx = tx,
                saleCanonicalId = saleCanon,
                operationId = opId
            )
        )
    }
}
