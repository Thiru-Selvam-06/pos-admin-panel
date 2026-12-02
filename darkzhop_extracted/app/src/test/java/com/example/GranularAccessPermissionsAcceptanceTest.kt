package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.cloud.CloudAppSessionMode
import com.example.data.cloud.CloudBusinessMember
import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudOutletRecord
import com.example.data.cloud.CloudOutletScope
import com.example.data.cloud.CloudRecordCodec
import com.example.data.cloud.CloudRecordEntityType
import com.example.data.cloud.CloudStaffInviteDraft
import com.example.data.cloud.CloudSyncApplicator
import com.example.data.cloud.CloudTeamAccessRepository
import com.example.data.local.PosDatabase
import com.example.data.model.MarkOsPermission
import com.example.data.model.MarkOsPermissionModule
import com.example.data.model.MarkOsPermissionRegistry
import com.example.data.model.ProductEntity
import com.example.data.model.ProductInventoryLotEntity
import com.example.data.model.ProductVariantEntity
import com.example.data.model.PurchaseEntity
import com.example.data.model.RawMaterialEntity
import com.example.data.model.SaleEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StaffPayrollEntity
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

/**
 * Acceptance test suite for Mark OS Owner-Controlled Granular Access Permissions.
 *
 * Verifies:
 * 1. All 13 permission modules and all 14 individual report permissions are wired cleanly.
 * 2. Role templates (OWNER, MANAGER, CASHIER, ACCOUNTANT, ATTENDEE) and dependency resolution.
 * 3. Distinct member-level custom permissions on the same role (Cashier A vs Cashier B,
 *    Manager A vs Manager B, Accountant A vs Accountant B).
 * 4. CloudSyncApplicator sensitive-cost redaction and unauthorized entity filtering on Room v21.
 * 5. Live revocation cache sanitization (product_inventory_lots, expense vs purchase separation,
 *    payroll & salary masking).
 * 6. CloudTeamAccessRepository invite payload validation with custom permissions.
 * 7. Backward compatibility of legacy 4-checkbox local StaffEntity.permissionsJson vs __GRANULAR_V1__.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class GranularAccessPermissionsAcceptanceTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
    }

    @After
    fun tearDown() {
        PosDatabase.setActiveWorkspaceScope(context, PosDatabase.SCOPE_LOCAL_ONLY)
    }

    @Test
    fun registry_coversAll13ModulesAndAll14IndividualReports() {
        assertEquals(13, MarkOsPermissionModule.entries.size)
        MarkOsPermissionModule.entries.forEach { module ->
            val perms = MarkOsPermission.byModule(module)
            assertTrue("Module ${module.id} must have at least one permission", perms.isNotEmpty())
        }

        val all14ReportIds = listOf(
            "fast_slow_moving",
            "stock_summary",
            "sale_summary",
            "profit_and_loss",
            "running_balance",
            "purchase_report",
            "gstr_1",
            "gstr_2",
            "gstr_3b",
            "balance_sheet",
            "payment_insights",
            "credit_udhaar_ledger",
            "expense_analytics",
            "staff_attendance_payroll"
        )
        val mappedPermissions = all14ReportIds.map { MarkOsPermissionRegistry.permissionForReportId(it) }
        assertEquals(14, mappedPermissions.toSet().size)
        assertFalse(MarkOsPermission.VIEW_OWN_REPORTS in mappedPermissions)
        mappedPermissions.forEach { perm ->
            assertEquals(MarkOsPermissionModule.REPORTS_ACCOUNTING, perm.module)
        }
    }

    @Test
    fun dependencyResolution_addsPrerequisitesAndCascadesRemovalWithoutRemovingMandatoryBase() {
        val resolved = MarkOsPermissionRegistry.resolveWithDependencies(
            listOf(MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS.key)
        )
        assertTrue(MarkOsPermission.VIEW_DASHBOARD.key in resolved)
        assertTrue(MarkOsPermission.VIEW_OWN_REPORTS.key in resolved)
        assertTrue(MarkOsPermission.VIEW_COST_PRICES.key in resolved)
        assertTrue(MarkOsPermission.VIEW_PRODUCTS.key in resolved)
        assertTrue(MarkOsPermission.VIEW_SALES_HISTORY.key in resolved)
        assertTrue(MarkOsPermission.VIEW_EXPENSES.key in resolved)
        assertTrue(MarkOsPermission.VIEW_PURCHASES.key in resolved)

        val afterRevokingCost = MarkOsPermissionRegistry.removeWithDependents(
            resolved,
            MarkOsPermission.VIEW_COST_PRICES.key
        )
        assertFalse(MarkOsPermission.VIEW_COST_PRICES.key in afterRevokingCost)
        assertFalse(MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS.key in afterRevokingCost)
        assertTrue(MarkOsPermission.VIEW_PRODUCTS.key in afterRevokingCost)

        val afterTryingToRemoveDashboard = MarkOsPermissionRegistry.removeWithDependents(
            afterRevokingCost,
            MarkOsPermission.VIEW_DASHBOARD.key
        )
        assertTrue(MarkOsPermission.VIEW_DASHBOARD.key in afterTryingToRemoveDashboard)
    }

    @Test
    fun roleTemplatesAndIndividualCustomization_supportCashierAvsCashierB_ManagerAvsB_AccountantAvsB() {
        assertEquals(
            MarkOsPermission.ALL_KEYS,
            MarkOsPermissionRegistry.effectivePermissionsForCloudMember(
                role = CloudBusinessRole.OWNER,
                storedPermissions = emptyList(),
                permissionsCustomized = false
            )
        )

        // Cashier A: Billing-only
        val cashierAPerms = MarkOsPermissionRegistry.effectivePermissionsForCloudMember(
            role = CloudBusinessRole.CASHIER,
            storedPermissions = listOf(MarkOsPermission.CREATE_BILL.key),
            permissionsCustomized = true
        )
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierAPerms, CloudRecordEntityType.SALE))
        assertFalse(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierAPerms, CloudRecordEntityType.SALES_RETURN))
        assertFalse(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierAPerms, CloudRecordEntityType.REFUND_RECORD))
        assertFalse(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierAPerms, CloudRecordEntityType.EXPENSE))
        assertFalse(MarkOsPermissionRegistry.canReadEntityType(CloudBusinessRole.CASHIER, cashierAPerms, CloudRecordEntityType.EXPENSE))
        assertFalse(MarkOsPermission.VIEW_COST_PRICES.key in cashierAPerms)

        // Cashier B: Same CASHIER role, with refunds, customers, expenses, and Stock Summary report
        val cashierBPerms = MarkOsPermissionRegistry.effectivePermissionsForCloudMember(
            role = CloudBusinessRole.CASHIER,
            storedPermissions = listOf(
                MarkOsPermission.CREATE_BILL.key,
                MarkOsPermission.ISSUE_REFUND.key,
                MarkOsPermission.ADD_CUSTOMERS.key,
                MarkOsPermission.CREATE_EXPENSES.key,
                MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY.key
            ),
            permissionsCustomized = true
        )
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierBPerms, CloudRecordEntityType.SALE))
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierBPerms, CloudRecordEntityType.SALES_RETURN))
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierBPerms, CloudRecordEntityType.REFUND_RECORD))
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierBPerms, CloudRecordEntityType.CUSTOMER))
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.CASHIER, cashierBPerms, CloudRecordEntityType.EXPENSE))
        assertTrue(MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY.key in cashierBPerms)
        assertFalse(MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS.key in cashierBPerms)
        assertFalse(MarkOsPermissionRegistry.canReadEntityType(CloudBusinessRole.CASHIER, cashierBPerms, CloudRecordEntityType.STAFF_PAYROLL))

        // Manager A (Inventory, no payroll) vs Manager B (Inventory + payroll + P&L)
        val managerAPerms = MarkOsPermissionRegistry.removeWithDependents(
            MarkOsPermissionRegistry.DEFAULT_MANAGER_PERMISSIONS,
            MarkOsPermission.VIEW_SALARIES.key
        )
        assertTrue(MarkOsPermissionRegistry.canUpdateEntityType(CloudBusinessRole.MANAGER, managerAPerms, CloudRecordEntityType.PRODUCT))
        assertFalse(MarkOsPermissionRegistry.canReadEntityType(CloudBusinessRole.MANAGER, managerAPerms, CloudRecordEntityType.STAFF_PAYROLL))
        assertFalse(MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL.key in managerAPerms)

        val managerBPerms = MarkOsPermissionRegistry.DEFAULT_MANAGER_PERMISSIONS
        assertTrue(MarkOsPermissionRegistry.canReadEntityType(CloudBusinessRole.MANAGER, managerBPerms, CloudRecordEntityType.STAFF_PAYROLL))
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.MANAGER, managerBPerms, CloudRecordEntityType.STAFF_PAYROLL))
        assertTrue(MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS.key in managerBPerms)

        // Accountant A (Default read-only) vs Accountant B (Custom write on expenses & supplier payments)
        val accountantAPerms = MarkOsPermissionRegistry.DEFAULT_ACCOUNTANT_PERMISSIONS
        assertTrue(MarkOsPermissionRegistry.canReadEntityType(CloudBusinessRole.ACCOUNTANT, accountantAPerms, CloudRecordEntityType.EXPENSE))
        assertFalse(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.ACCOUNTANT, accountantAPerms, CloudRecordEntityType.EXPENSE))
        assertFalse(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.ACCOUNTANT, accountantAPerms, CloudRecordEntityType.EXPENSE_PAYMENT))

        val accountantBPerms = MarkOsPermissionRegistry.resolveWithDependencies(
            accountantAPerms + setOf(
                MarkOsPermission.CREATE_EXPENSES.key,
                MarkOsPermission.RECORD_EXPENSE_PAYMENTS.key,
                MarkOsPermission.RECORD_SUPPLIER_PAYMENT.key
            )
        )
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.ACCOUNTANT, accountantBPerms, CloudRecordEntityType.EXPENSE))
        assertTrue(MarkOsPermissionRegistry.canCreateEntityType(CloudBusinessRole.ACCOUNTANT, accountantBPerms, CloudRecordEntityType.EXPENSE_PAYMENT))
    }

    @Test
    fun syncApplicator_redactsConfidentialCostsAndSanitizesLocalCacheOnLiveRevocation() = runBlocking(Dispatchers.IO) {
        val scopeKey = PosDatabase.resolveWorkspaceScopeKey(
            sessionMode = CloudAppSessionMode.AUTHENTICATED,
            uid = "uid_cashier_a",
            businessId = "biz_granular_test",
            outletId = "outlet_main"
        )
        val db = PosDatabase.getDatabaseForScope(context, scopeKey)
        db.clearAllTables()

        val nowTs = Timestamp(Date(1_764_350_000_000L))
        val product = ProductEntity(
            sku = "SKU-COST-01",
            name = "Artisan Espresso Beans",
            category = "Beverages",
            sellingPrice = 450.0,
            purchasePrice = 210.0,
            averageCostPrice = 215.0,
            stockQuantity = 40
        )
        val rawMaterial = RawMaterialEntity(
            id = "rm_milk_01",
            name = "Full Cream Milk",
            currentStock = 25.0,
            unit = "L",
            unitCost = 62.5
        )
        val expense = PurchaseEntity(
            purchaseNumber = "EXP-1001",
            supplierName = "City Power Utility",
            expenseCategory = "Shop Expense",
            totalAmount = 3200.0,
            paidAmount = 3200.0
        )
        val stockPurchase = PurchaseEntity(
            purchaseNumber = "PUR-2001",
            supplierName = "Wholesale Roasters",
            expenseCategory = "Stock Purchases",
            totalAmount = 12000.0,
            paidAmount = 12000.0
        )
        val payroll = StaffPayrollEntity(
            staffId = "STAFF-001",
            staffName = "Aarav",
            month = "November 2026",
            baseSalary = 28000.0,
            paidSalary = 28000.0
        )

        val remoteRecords = listOf(
            CloudOutletRecord(
                id = "prod_rec_1",
                entityType = CloudRecordEntityType.PRODUCT.name,
                localRecordKey = "1",
                payloadJson = CloudRecordCodec.encodeProduct(product),
                revision = 1L,
                updatedAt = nowTs,
                deviceId = "dev_owner"
            ),
            CloudOutletRecord(
                id = "rm_rec_1",
                entityType = CloudRecordEntityType.RAW_MATERIAL.name,
                localRecordKey = rawMaterial.id,
                payloadJson = CloudRecordCodec.encodeRawMaterial(rawMaterial),
                revision = 1L,
                updatedAt = nowTs,
                deviceId = "dev_owner"
            ),
            CloudOutletRecord(
                id = "exp_rec_1",
                entityType = CloudRecordEntityType.EXPENSE.name,
                localRecordKey = "10",
                payloadJson = CloudRecordCodec.encodePurchaseOrExpense(expense, operationId = "op_exp_1"),
                revision = 1L,
                updatedAt = nowTs,
                deviceId = "dev_owner"
            ),
            CloudOutletRecord(
                id = "pur_rec_1",
                entityType = CloudRecordEntityType.PURCHASE.name,
                localRecordKey = "11",
                payloadJson = CloudRecordCodec.encodePurchaseOrExpense(stockPurchase, operationId = "op_pur_1"),
                revision = 1L,
                updatedAt = nowTs,
                deviceId = "dev_owner"
            ),
            CloudOutletRecord(
                id = "pay_rec_1",
                entityType = CloudRecordEntityType.STAFF_PAYROLL.name,
                localRecordKey = "12",
                payloadJson = CloudRecordCodec.encodeStaffPayroll(payroll, operationId = "op_pay_1"),
                revision = 1L,
                updatedAt = nowTs,
                deviceId = "dev_owner"
            )
        )

        // 1. Apply for Cashier A (has VIEW_PRODUCTS & VIEW_RAW_MATERIALS, NO VIEW_COST_PRICES, NO EXPENSE, NO PURCHASE, NO SALARIES)
        val cashierAPerms = MarkOsPermissionRegistry.resolveWithDependencies(
            listOf(
                MarkOsPermission.CREATE_BILL.key,
                MarkOsPermission.VIEW_RAW_MATERIALS.key
            )
        )
        val cashierApplicator = CloudSyncApplicator(
            posDatabase = db,
            localDeviceId = "dev_cashier_a",
            role = CloudBusinessRole.CASHIER,
            effectivePermissions = cashierAPerms
        )
        val applyResult = cashierApplicator.applyRemoteRecords(remoteRecords)
        assertEquals(2, applyResult.appliedCount)
        assertEquals(3, applyResult.skippedCount)

        val storedProduct = db.productDao().getAllProductsSync().first()
        assertEquals(450.0, storedProduct.sellingPrice, 0.001)
        assertEquals(0.0, storedProduct.purchasePrice, 0.001)
        assertEquals(0.0, storedProduct.averageCostPrice, 0.001)

        val storedRm = db.rawMaterialDao().getAllRawMaterials().first()
        assertEquals(0.0, storedRm.unitCost, 0.001)
        assertTrue(db.purchaseDao().getAllPurchasesSync().isEmpty())
        assertTrue(db.staffDao().getAllPayrollSync().isEmpty())

        // 2. Seed rich cached data (simulating previously elevated Manager before Owner revokes permissions live)
        val prodId = storedProduct.id
        db.productDao().updateProduct(storedProduct.copy(purchasePrice = 210.0, averageCostPrice = 215.0))
        db.productModernizationDao().insertVariant(
            ProductVariantEntity(
                productId = prodId,
                variantName = "500g Pack",
                sellingPrice = 450.0,
                costPrice = 210.0,
                averageCostPrice = 215.0
            )
        )
        db.productModernizationDao().insertInventoryLot(
            ProductInventoryLotEntity(
                productId = prodId,
                batchNo = "LOT-01",
                quantityRemaining = 20,
                unitCost = 210.0
            )
        )
        db.rawMaterialDao().insertRawMaterial(rawMaterial.copy(unitCost = 62.5))
        db.purchaseDao().insertPurchase(expense)
        db.purchaseDao().insertPurchase(stockPurchase)
        db.staffDao().insertStaff(StaffEntity(id = "STAFF-001", name = "Aarav", monthlySalary = 28000.0))
        db.staffDao().insertPayroll(payroll)
        db.saleDao().insertSale(
            SaleEntity(
                receiptNumber = "INV-9001",
                subtotal = 450.0,
                taxRate = 0.0,
                taxAmount = 0.0,
                discountAmount = 0.0,
                totalAmount = 450.0,
                totalCost = 210.0,
                paymentMethod = "Cash",
                amountTendered = 450.0,
                changeGiven = 0.0
            )
        )

        // Owner revokes VIEW_COST_PRICES, VIEW_EXPENSES, VIEW_SALARIES, and SALE visibility — while keeping VIEW_PURCHASES & VIEW_OPERATIONAL_STAFF
        val revokedPerms = MarkOsPermissionRegistry.resolveWithDependencies(
            listOf(
                MarkOsPermission.VIEW_PRODUCTS.key,
                MarkOsPermission.VIEW_RAW_MATERIALS.key,
                MarkOsPermission.VIEW_PURCHASES.key,
                MarkOsPermission.VIEW_OPERATIONAL_STAFF.key
            )
        )
        val liveRevokeApplicator = CloudSyncApplicator(
            posDatabase = db,
            localDeviceId = "dev_cashier_a",
            role = CloudBusinessRole.MANAGER,
            effectivePermissions = revokedPerms
        )
        liveRevokeApplicator.sanitizeLocalCacheForPermissions()

        val sanitizedProd = db.productDao().getProductById(prodId)!!
        assertEquals(0.0, sanitizedProd.purchasePrice, 0.001)
        assertEquals(0.0, sanitizedProd.averageCostPrice, 0.001)
        assertEquals(0.0, db.productModernizationDao().getVariantsForProduct(prodId).first().costPrice, 0.001)
        assertEquals(0.0, db.productModernizationDao().getLotsForProduct(prodId).first().unitCost, 0.001)
        assertEquals(0.0, db.rawMaterialDao().getAllRawMaterials().first().unitCost, 0.001)

        val remainingPurchases = db.purchaseDao().getAllPurchasesSync()
        assertEquals(1, remainingPurchases.size)
        assertEquals("PUR-2001", remainingPurchases.first().purchaseNumber)

        assertTrue(db.staffDao().getAllPayrollSync().isEmpty())
        val remainingStaff = db.staffDao().getStaffById("STAFF-001")
        assertNotNull(remainingStaff)
        assertEquals(0.0, remainingStaff!!.monthlySalary, 0.001)

        assertTrue(db.saleDao().getAllSalesWithItemsSync().isEmpty())
    }

    @Test
    fun teamInvitePayloadValidation_preservesCustomPermissionsAndBlocksOwnerRole() {
        val customPerms = listOf(
            MarkOsPermission.CREATE_BILL.key,
            MarkOsPermission.CREATE_EXPENSES.key,
            MarkOsPermission.VIEW_REPORT_SALE_SUMMARY.key
        )
        val result = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "uid_owner_01",
            draft = CloudStaffInviteDraft(
                businessId = "biz_pilot_01",
                businessDisplayName = "Mark Cafe",
                ownerUserId = "uid_owner_01",
                invitedName = "Riya Sharma",
                rawPhoneInput = "+919876543210",
                role = CloudBusinessRole.CASHIER,
                outletScope = CloudOutletScope.ASSIGNED_OUTLETS,
                assignedOutletIds = listOf("outlet_main"),
                permissions = customPerms,
                permissionsCustomized = false
            )
        )
        assertTrue(result.isSuccess)
        val payload = result.getOrThrow()
        assertTrue(payload.permissionsCustomized)
        assertTrue(MarkOsPermission.CREATE_EXPENSES.key in payload.permissions)
        assertTrue(MarkOsPermission.VIEW_EXPENSES.key in payload.permissions)
        assertEquals(true, payload.documentMap["permissionsCustomized"])

        val ownerInviteAttempt = CloudTeamAccessRepository.validateAndBuildInvitePayload(
            inviterUid = "uid_owner_01",
            draft = CloudStaffInviteDraft(
                businessId = "biz_pilot_01",
                businessDisplayName = "Mark Cafe",
                ownerUserId = "uid_owner_01",
                invitedName = "Blocked Owner",
                rawPhoneInput = "+919876543211",
                role = CloudBusinessRole.OWNER,
                outletScope = CloudOutletScope.ALL_OUTLETS,
                assignedOutletIds = emptyList(),
                permissions = MarkOsPermission.ALL_KEYS.toList()
            )
        )
        assertTrue(ownerInviteAttempt.isFailure)
    }

    @Test
    fun localStaffPermissionsJson_preservesLegacy4FlagsSafelyAndRoundTripsGranularV1() {
        val legacyParsed = MarkOsPermissionRegistry.parseLocalStaffPermissionsJson(
            roleName = "Cashier",
            permissionsJson = """["CREATE_BILL","MANAGE_LOYALTY"]"""
        )
        assertTrue(MarkOsPermission.CREATE_BILL.key in legacyParsed)
        assertTrue(MarkOsPermission.MANAGE_LOYALTY.key in legacyParsed)
        assertFalse(MarkOsPermission.VIEW_COST_PRICES.key in legacyParsed)
        assertFalse(MarkOsPermission.VIEW_SALARIES.key in legacyParsed)
        assertFalse(MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS.key in legacyParsed)
        assertFalse(MarkOsPermission.MANAGE_STOCK.key in legacyParsed)

        val customInput = setOf(
            MarkOsPermission.CREATE_BILL.key,
            MarkOsPermission.CREATE_EXPENSES.key
        )
        val encoded = MarkOsPermissionRegistry.encodeLocalStaffPermissionsJson(customInput)
        assertTrue(encoded.contains(MarkOsPermissionRegistry.GRANULAR_MARKER))

        val decoded = MarkOsPermissionRegistry.parseLocalStaffPermissionsJson(
            roleName = "Cashier",
            permissionsJson = encoded
        )
        assertTrue(MarkOsPermission.CREATE_BILL.key in decoded)
        assertTrue(MarkOsPermission.CREATE_EXPENSES.key in decoded)
        assertTrue(MarkOsPermission.VIEW_EXPENSES.key in decoded)
        assertFalse(MarkOsPermission.ISSUE_REFUND.key in decoded)
        assertFalse(MarkOsPermission.VIEW_COST_PRICES.key in decoded)

        val memberMap = CloudBusinessMember(
            businessId = "biz_1",
            userId = "uid_cashier_b",
            role = CloudBusinessRole.CASHIER.name,
            outletScope = CloudOutletScope.ALL_OUTLETS.name,
            permissions = decoded.sorted(),
            permissionsCustomized = true
        ).toCreateMap()
        assertEquals(true, memberMap["permissionsCustomized"])
        @Suppress("UNCHECKED_CAST")
        val storedList = memberMap["permissions"] as List<String>
        assertTrue(MarkOsPermission.CREATE_EXPENSES.key in storedList)
    }
}
