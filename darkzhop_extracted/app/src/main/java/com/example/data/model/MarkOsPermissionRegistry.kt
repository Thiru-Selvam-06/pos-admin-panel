package com.example.data.model

import com.example.data.cloud.CloudBusinessRole
import com.example.data.cloud.CloudRecordEntityType
import org.json.JSONArray
import java.util.Locale

/**
 * Canonical module grouping for Mark OS Owner-Controlled Granular Access Permissions.
 * Covers all 13 implemented customer-facing application areas.
 */
enum class MarkOsPermissionModule(
    val id: String,
    val title: String,
    val subtitle: String
) {
    HOME_DASHBOARD(
        id = "HOME_DASHBOARD",
        title = "Home & Dashboard",
        subtitle = "Sales totals, profit summary, sales history, analytics & quick actions"
    ),
    BILLING_CHECKOUT(
        id = "BILLING_CHECKOUT",
        title = "Billing & Checkout",
        subtitle = "POS billing, discounts, price changes, credit sales & receipt sharing"
    ),
    PRODUCTS_CATALOGUE(
        id = "PRODUCTS_CATALOGUE",
        title = "Products & Catalogue",
        subtitle = "Products, cost prices, margins, categories, variants, pricing tiers & promotions"
    ),
    INVENTORY_RAW_MATERIALS(
        id = "INVENTORY_RAW_MATERIALS",
        title = "Inventory & Raw Materials",
        subtitle = "Stock levels, adjustments, low-stock alerts & raw material ledger"
    ),
    CUSTOMERS_CREDIT(
        id = "CUSTOMERS_CREDIT",
        title = "Customers & Credit",
        subtitle = "Customer directory, credit limits, credit ledger & payment collections"
    ),
    PURCHASES_SUPPLIERS(
        id = "PURCHASES_SUPPLIERS",
        title = "Purchases & Suppliers",
        subtitle = "Purchases, supplier payments, suppliers, vendor credits & credit/debit notes"
    ),
    EXPENSES(
        id = "EXPENSES",
        title = "Expenses",
        subtitle = "Operating expenses, expense payments, categories & subcategories"
    ),
    RETURNS_REFUNDS(
        id = "RETURNS_REFUNDS",
        title = "Returns & Refunds",
        subtitle = "Sales returns, cash/UPI refunds, credit adjustments & return restocking"
    ),
    STAFF_ATTENDANCE(
        id = "STAFF_ATTENDANCE",
        title = "Staff & Attendance",
        subtitle = "Attendance, operational staff profiles, salary records & salary payments"
    ),
    CASH_DRAWER(
        id = "CASH_DRAWER",
        title = "Cash Drawer",
        subtitle = "Opening/closing cash sessions, cash in/out movements & drawer history"
    ),
    REPORTS_ACCOUNTING(
        id = "REPORTS_ACCOUNTING",
        title = "Reports & Accounting",
        subtitle = "Individual access control for each financial, tax, inventory & operational report"
    ),
    LOYALTY_COMMUNICATION(
        id = "LOYALTY_COMMUNICATION",
        title = "Loyalty & Communication",
        subtitle = "Loyalty points, reward redemption, loyalty rules & customer WhatsApp/receipt sharing"
    ),
    BUSINESS_SETTINGS(
        id = "BUSINESS_SETTINGS",
        title = "Business Settings",
        subtitle = "Store profile, tax/GST, billing preferences, outlets & backup/restore"
    )
}

/**
 * Single canonical registry of all Mark OS permissions.
 *
 * Legacy permission identifiers (`CREATE_BILL`, `MANAGE_LOYALTY`, `VIEW_OWN_REPORTS`, `MANAGE_STOCK`)
 * are preserved as primary or alias keys so existing local `StaffEntity.permissionsJson` and tests
 * remain 100% compatible without migration breakage.
 */
enum class MarkOsPermission(
    val key: String,
    val module: MarkOsPermissionModule,
    val title: String,
    val description: String,
    val prerequisites: Set<String> = emptySet(),
    val isMandatoryBase: Boolean = false
) {
    // 1. Home & Dashboard
    VIEW_DASHBOARD(
        key = "VIEW_DASHBOARD",
        module = MarkOsPermissionModule.HOME_DASHBOARD,
        title = "View Home Dashboard",
        description = "Access the main Home screen and workspace overview",
        isMandatoryBase = true
    ),
    VIEW_TODAY_SALES(
        key = "VIEW_TODAY_SALES",
        module = MarkOsPermissionModule.HOME_DASHBOARD,
        title = "View Today's Sales Summary",
        description = "See today's gross sales total and transaction count on Home",
        prerequisites = setOf("VIEW_DASHBOARD")
    ),
    VIEW_TODAY_PROFIT(
        key = "VIEW_TODAY_PROFIT",
        module = MarkOsPermissionModule.HOME_DASHBOARD,
        title = "View Today's Profit Summary",
        description = "See net profit and margin metrics on the Home summary banner",
        prerequisites = setOf("VIEW_DASHBOARD", "VIEW_TODAY_SALES", "VIEW_COST_PRICES")
    ),
    VIEW_SALES_HISTORY(
        key = "VIEW_SALES_HISTORY",
        module = MarkOsPermissionModule.HOME_DASHBOARD,
        title = "View Sales History & Past Bills",
        description = "Browse and inspect completed invoices and payment breakdowns",
        prerequisites = setOf("VIEW_DASHBOARD")
    ),
    VIEW_SALES_ANALYTICS(
        key = "VIEW_SALES_ANALYTICS",
        module = MarkOsPermissionModule.HOME_DASHBOARD,
        title = "View Sales Analytics Charts",
        description = "View revenue trends, top-selling items and payment mode analytics",
        prerequisites = setOf("VIEW_DASHBOARD", "VIEW_TODAY_SALES")
    ),
    USE_QUICK_ACTIONS(
        key = "USE_QUICK_ACTIONS",
        module = MarkOsPermissionModule.HOME_DASHBOARD,
        title = "Use Quick Action Shortcuts",
        description = "Launch permitted quick actions from the Home dashboard",
        prerequisites = setOf("VIEW_DASHBOARD")
    ),

    // 2. Billing & Checkout
    CREATE_BILL(
        key = "CREATE_BILL",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Create Bill & Take Payment",
        description = "Ring up items in POS cart and collect cash, UPI, card or split payments",
        prerequisites = setOf("VIEW_PRODUCTS")
    ),
    EDIT_HOLD_CART(
        key = "EDIT_HOLD_CART",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Edit or Hold Active Cart",
        description = "Park/resume held bills and edit line items before checkout",
        prerequisites = setOf("CREATE_BILL")
    ),
    APPLY_ITEM_DISCOUNT(
        key = "APPLY_ITEM_DISCOUNT",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Apply Line-Item Discounts",
        description = "Grant percentage or flat discounts on individual cart items",
        prerequisites = setOf("CREATE_BILL")
    ),
    APPLY_BILL_DISCOUNT(
        key = "APPLY_BILL_DISCOUNT",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Apply Full-Bill Discounts & Coupons",
        description = "Apply overall invoice discount or manual promotional deduction",
        prerequisites = setOf("CREATE_BILL")
    ),
    MODIFY_SELLING_PRICE_DURING_BILLING(
        key = "MODIFY_SELLING_PRICE_DURING_BILLING",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Override Selling Price During Billing",
        description = "Change unit selling price in the cart for custom/negotiated rates",
        prerequisites = setOf("CREATE_BILL")
    ),
    CREATE_CREDIT_SALE(
        key = "CREATE_CREDIT_SALE",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Complete Credit / Udhaar Sale",
        description = "Check out bills on customer credit (Pay Later / partial credit)",
        prerequisites = setOf("CREATE_BILL", "VIEW_CUSTOMERS")
    ),
    CHANGE_ORDER_TYPE(
        key = "CHANGE_ORDER_TYPE",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Change Order Type (Dine-In / Takeaway / Delivery)",
        description = "Switch order service mode and table/delivery tags during checkout",
        prerequisites = setOf("CREATE_BILL")
    ),
    PRINT_SHARE_INVOICE(
        key = "PRINT_SHARE_INVOICE",
        module = MarkOsPermissionModule.BILLING_CHECKOUT,
        title = "Print or Share Invoice / Receipt",
        description = "Print thermal receipts or share PDF/text invoices with customers",
        prerequisites = setOf("CREATE_BILL")
    ),

    // 3. Products & Catalogue
    VIEW_PRODUCTS(
        key = "VIEW_PRODUCTS",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "View Products & Selling Prices",
        description = "Browse catalogue items, SKUs, barcodes and retail selling prices"
    ),
    VIEW_COST_PRICES(
        key = "VIEW_COST_PRICES",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "View Purchase Cost Prices",
        description = "See confidential purchase cost, landing cost and lot cost on products",
        prerequisites = setOf("VIEW_PRODUCTS")
    ),
    VIEW_PROFIT_MARGINS(
        key = "VIEW_PROFIT_MARGINS",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "View Product Profit Margins",
        description = "See per-item margin percentage and profit per unit",
        prerequisites = setOf("VIEW_PRODUCTS", "VIEW_COST_PRICES")
    ),
    ADD_PRODUCTS(
        key = "ADD_PRODUCTS",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "Add New Products",
        description = "Create new catalogue items, barcodes and opening stock",
        prerequisites = setOf("VIEW_PRODUCTS")
    ),
    EDIT_PRODUCTS(
        key = "EDIT_PRODUCTS",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "Edit Existing Products",
        description = "Modify product names, selling prices, GST slabs and attributes",
        prerequisites = setOf("VIEW_PRODUCTS")
    ),
    DELETE_ARCHIVE_PRODUCTS(
        key = "DELETE_ARCHIVE_PRODUCTS",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "Delete or Archive Products",
        description = "Remove or archive products from the active catalogue",
        prerequisites = setOf("VIEW_PRODUCTS", "EDIT_PRODUCTS")
    ),
    MANAGE_CATEGORIES(
        key = "MANAGE_CATEGORIES",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "Manage Categories & Subcategories",
        description = "Create, rename or delete product categories and subcategories",
        prerequisites = setOf("VIEW_PRODUCTS")
    ),
    MANAGE_VARIANTS(
        key = "MANAGE_VARIANTS",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "Manage Product Variants",
        description = "Configure size, weight, color and pack variants",
        prerequisites = setOf("VIEW_PRODUCTS", "EDIT_PRODUCTS")
    ),
    MANAGE_BULK_CUSTOMER_PRICING(
        key = "MANAGE_BULK_CUSTOMER_PRICING",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "Manage Wholesale & Customer Tier Pricing",
        description = "Configure quantity slabs and special B2B customer pricing",
        prerequisites = setOf("VIEW_PRODUCTS", "EDIT_PRODUCTS")
    ),
    MANAGE_PROMOTIONS(
        key = "MANAGE_PROMOTIONS",
        module = MarkOsPermissionModule.PRODUCTS_CATALOGUE,
        title = "Manage Product Promotions & Offers",
        description = "Create and toggle bundle offers, happy hours and item promotions",
        prerequisites = setOf("VIEW_PRODUCTS", "EDIT_PRODUCTS")
    ),

    // 4. Inventory & Raw Materials
    VIEW_STOCK(
        key = "VIEW_STOCK",
        module = MarkOsPermissionModule.INVENTORY_RAW_MATERIALS,
        title = "View Stock Quantities & Lots",
        description = "See current on-hand stock levels and batch/expiry details",
        prerequisites = setOf("VIEW_PRODUCTS")
    ),
    MANAGE_STOCK(
        key = "MANAGE_STOCK",
        module = MarkOsPermissionModule.INVENTORY_RAW_MATERIALS,
        title = "Adjust Stock & Record Wastage",
        description = "Perform manual stock additions, deductions, audit corrections and wastage",
        prerequisites = setOf("VIEW_PRODUCTS", "VIEW_STOCK")
    ),
    VIEW_LOW_STOCK_ALERTS(
        key = "VIEW_LOW_STOCK_ALERTS",
        module = MarkOsPermissionModule.INVENTORY_RAW_MATERIALS,
        title = "View Low-Stock & Expiry Alerts",
        description = "See reorder warnings and near-expiry inventory notifications",
        prerequisites = setOf("VIEW_PRODUCTS", "VIEW_STOCK")
    ),
    VIEW_RAW_MATERIALS(
        key = "VIEW_RAW_MATERIALS",
        module = MarkOsPermissionModule.INVENTORY_RAW_MATERIALS,
        title = "View Raw Materials",
        description = "View raw material inventory and recipe consumption ledger"
    ),
    MANAGE_RAW_MATERIALS(
        key = "MANAGE_RAW_MATERIALS",
        module = MarkOsPermissionModule.INVENTORY_RAW_MATERIALS,
        title = "Add, Edit & Adjust Raw Materials",
        description = "Create raw materials and log stock additions or production usage",
        prerequisites = setOf("VIEW_RAW_MATERIALS")
    ),

    // 5. Customers & Credit
    VIEW_CUSTOMERS(
        key = "VIEW_CUSTOMERS",
        module = MarkOsPermissionModule.CUSTOMERS_CREDIT,
        title = "View Customer Directory",
        description = "Search and view customer profiles and contact details"
    ),
    ADD_CUSTOMERS(
        key = "ADD_CUSTOMERS",
        module = MarkOsPermissionModule.CUSTOMERS_CREDIT,
        title = "Add New Customers",
        description = "Register new customers during billing or in Customer Directory",
        prerequisites = setOf("VIEW_CUSTOMERS")
    ),
    EDIT_CUSTOMERS(
        key = "EDIT_CUSTOMERS",
        module = MarkOsPermissionModule.CUSTOMERS_CREDIT,
        title = "Edit Customer Details & Credit Limits",
        description = "Update customer phone, GSTIN, address and allowed credit limit",
        prerequisites = setOf("VIEW_CUSTOMERS")
    ),
    VIEW_CUSTOMER_CREDIT_LEDGER(
        key = "VIEW_CUSTOMER_CREDIT_LEDGER",
        module = MarkOsPermissionModule.CUSTOMERS_CREDIT,
        title = "View Customer Credit / Udhaar Ledger",
        description = "See outstanding customer receivables and credit transaction history",
        prerequisites = setOf("VIEW_CUSTOMERS")
    ),
    RECORD_CUSTOMER_PAYMENT(
        key = "RECORD_CUSTOMER_PAYMENT",
        module = MarkOsPermissionModule.CUSTOMERS_CREDIT,
        title = "Collect Customer Credit Payments",
        description = "Record cash/UPI/bank settlements against outstanding customer dues",
        prerequisites = setOf("VIEW_CUSTOMERS", "VIEW_CUSTOMER_CREDIT_LEDGER")
    ),

    // 6. Purchases & Suppliers
    VIEW_PURCHASES(
        key = "VIEW_PURCHASES",
        module = MarkOsPermissionModule.PURCHASES_SUPPLIERS,
        title = "View Purchases & Supplier Bills",
        description = "Inspect purchase invoices, inward stock entries and supplier payables"
    ),
    CREATE_PURCHASES(
        key = "CREATE_PURCHASES",
        module = MarkOsPermissionModule.PURCHASES_SUPPLIERS,
        title = "Create Purchase Entries",
        description = "Record new supplier purchase bills and inward inventory",
        prerequisites = setOf("VIEW_PURCHASES", "VIEW_SUPPLIERS")
    ),
    EDIT_PURCHASES(
        key = "EDIT_PURCHASES",
        module = MarkOsPermissionModule.PURCHASES_SUPPLIERS,
        title = "Edit Purchase Entries",
        description = "Update purchase invoice details and line items",
        prerequisites = setOf("VIEW_PURCHASES", "CREATE_PURCHASES")
    ),
    RECORD_SUPPLIER_PAYMENT(
        key = "RECORD_SUPPLIER_PAYMENT",
        module = MarkOsPermissionModule.PURCHASES_SUPPLIERS,
        title = "Record Supplier Payments",
        description = "Pay pending supplier invoices and log payment vouchers",
        prerequisites = setOf("VIEW_PURCHASES", "VIEW_SUPPLIERS")
    ),
    VIEW_SUPPLIERS(
        key = "VIEW_SUPPLIERS",
        module = MarkOsPermissionModule.PURCHASES_SUPPLIERS,
        title = "View Suppliers / Vendors",
        description = "Browse supplier profiles, contact details and payable balances"
    ),
    MANAGE_SUPPLIERS(
        key = "MANAGE_SUPPLIERS",
        module = MarkOsPermissionModule.PURCHASES_SUPPLIERS,
        title = "Add & Edit Suppliers",
        description = "Create and update vendor profiles and GST details",
        prerequisites = setOf("VIEW_SUPPLIERS")
    ),
    MANAGE_VENDOR_CREDITS_NOTES(
        key = "MANAGE_VENDOR_CREDITS_NOTES",
        module = MarkOsPermissionModule.PURCHASES_SUPPLIERS,
        title = "Manage Vendor Credits & Credit/Debit Notes",
        description = "Issue or apply supplier credit notes, debit notes and vendor advances",
        prerequisites = setOf("VIEW_PURCHASES", "VIEW_SUPPLIERS")
    ),

    // 7. Expenses
    VIEW_EXPENSES(
        key = "VIEW_EXPENSES",
        module = MarkOsPermissionModule.EXPENSES,
        title = "View Business Expenses",
        description = "View operating expense vouchers and payment status"
    ),
    CREATE_EXPENSES(
        key = "CREATE_EXPENSES",
        module = MarkOsPermissionModule.EXPENSES,
        title = "Create Expense Entries",
        description = "Log store expenses such as rent, utilities, transport and supplies",
        prerequisites = setOf("VIEW_EXPENSES")
    ),
    EDIT_EXPENSES(
        key = "EDIT_EXPENSES",
        module = MarkOsPermissionModule.EXPENSES,
        title = "Edit Expense Entries & Categories",
        description = "Modify existing expense records and manage expense subcategories",
        prerequisites = setOf("VIEW_EXPENSES", "CREATE_EXPENSES")
    ),
    DELETE_EXPENSES(
        key = "DELETE_EXPENSES",
        module = MarkOsPermissionModule.EXPENSES,
        title = "Delete Non-Finalized Expense Drafts",
        description = "Remove erroneous expense subcategories or draft entries",
        prerequisites = setOf("VIEW_EXPENSES", "EDIT_EXPENSES")
    ),
    RECORD_EXPENSE_PAYMENTS(
        key = "RECORD_EXPENSE_PAYMENTS",
        module = MarkOsPermissionModule.EXPENSES,
        title = "Record Expense Payments",
        description = "Settle unpaid expense bills and record payment mode",
        prerequisites = setOf("VIEW_EXPENSES")
    ),

    // 8. Returns & Refunds
    VIEW_RETURNS(
        key = "VIEW_RETURNS",
        module = MarkOsPermissionModule.RETURNS_REFUNDS,
        title = "View Sales Returns & Refund History",
        description = "Inspect customer return records and refund vouchers",
        prerequisites = setOf("VIEW_SALES_HISTORY")
    ),
    CREATE_SALES_RETURN(
        key = "CREATE_SALES_RETURN",
        module = MarkOsPermissionModule.RETURNS_REFUNDS,
        title = "Process Customer Sales Return",
        description = "Initiate item returns against past customer invoices",
        prerequisites = setOf("VIEW_SALES_HISTORY", "VIEW_RETURNS")
    ),
    ISSUE_REFUND(
        key = "ISSUE_REFUND",
        module = MarkOsPermissionModule.RETURNS_REFUNDS,
        title = "Issue Cash / UPI / Store Credit Refund",
        description = "Disburse monetary refunds or credit adjustments for returned items",
        prerequisites = setOf("VIEW_SALES_HISTORY", "VIEW_RETURNS", "CREATE_SALES_RETURN")
    ),
    RESTOCK_RETURNED_ITEMS(
        key = "RESTOCK_RETURNED_ITEMS",
        module = MarkOsPermissionModule.RETURNS_REFUNDS,
        title = "Restock Returned Items to Inventory",
        description = "Return undamaged items back into sellable product stock",
        prerequisites = setOf("VIEW_SALES_HISTORY", "VIEW_RETURNS", "CREATE_SALES_RETURN")
    ),

    // 9. Staff & Attendance
    MARK_OWN_ATTENDANCE(
        key = "MARK_OWN_ATTENDANCE",
        module = MarkOsPermissionModule.STAFF_ATTENDANCE,
        title = "Mark Own Attendance & Breaks",
        description = "Clock in, clock out and log break times for own shift"
    ),
    VIEW_STAFF_ATTENDANCE(
        key = "VIEW_STAFF_ATTENDANCE",
        module = MarkOsPermissionModule.STAFF_ATTENDANCE,
        title = "View Team Attendance Logs",
        description = "View daily check-in/out times and attendance status of staff",
        prerequisites = setOf("VIEW_OPERATIONAL_STAFF")
    ),
    MANAGE_STAFF_ATTENDANCE(
        key = "MANAGE_STAFF_ATTENDANCE",
        module = MarkOsPermissionModule.STAFF_ATTENDANCE,
        title = "Manage Team Attendance",
        description = "Clock in/out or adjust attendance status for operational staff",
        prerequisites = setOf("VIEW_OPERATIONAL_STAFF", "VIEW_STAFF_ATTENDANCE")
    ),
    VIEW_OPERATIONAL_STAFF(
        key = "VIEW_OPERATIONAL_STAFF",
        module = MarkOsPermissionModule.STAFF_ATTENDANCE,
        title = "View Operational Staff Directory",
        description = "View POS attendant names, roles and shift statuses"
    ),
    ADD_EDIT_OPERATIONAL_STAFF(
        key = "ADD_EDIT_OPERATIONAL_STAFF",
        module = MarkOsPermissionModule.STAFF_ATTENDANCE,
        title = "Add or Edit POS Attendants",
        description = "Create or edit local POS attendant profiles (excluding Owner permissions)",
        prerequisites = setOf("VIEW_OPERATIONAL_STAFF")
    ),
    VIEW_SALARIES(
        key = "VIEW_SALARIES",
        module = MarkOsPermissionModule.STAFF_ATTENDANCE,
        title = "View Staff Salaries & Payroll Ledger",
        description = "View confidential monthly salary amounts and salary payment history",
        prerequisites = setOf("VIEW_OPERATIONAL_STAFF")
    ),
    RECORD_SALARY_PAYMENTS(
        key = "RECORD_SALARY_PAYMENTS",
        module = MarkOsPermissionModule.STAFF_ATTENDANCE,
        title = "Record Staff Salary Disbursements",
        description = "Disburse and log salary advances or monthly payroll payments",
        prerequisites = setOf("VIEW_OPERATIONAL_STAFF", "VIEW_SALARIES")
    ),

    // 10. Cash Drawer
    OPEN_CASH_SESSION(
        key = "OPEN_CASH_SESSION",
        module = MarkOsPermissionModule.CASH_DRAWER,
        title = "Open Cash Drawer Session",
        description = "Start a shift cash drawer with opening float balance"
    ),
    RECORD_CASH_IN_OUT(
        key = "RECORD_CASH_IN_OUT",
        module = MarkOsPermissionModule.CASH_DRAWER,
        title = "Record Cash In / Petty Cash Out",
        description = "Add or remove petty cash movements in the active drawer session",
        prerequisites = setOf("VIEW_CASH_DRAWER_HISTORY")
    ),
    CLOSE_CASH_SESSION(
        key = "CLOSE_CASH_SESSION",
        module = MarkOsPermissionModule.CASH_DRAWER,
        title = "Close & Reconcile Cash Drawer Session",
        description = "Count closing physical cash and close the active drawer shift",
        prerequisites = setOf("OPEN_CASH_SESSION", "VIEW_CASH_DRAWER_HISTORY")
    ),
    VIEW_CASH_DRAWER_HISTORY(
        key = "VIEW_CASH_DRAWER_HISTORY",
        module = MarkOsPermissionModule.CASH_DRAWER,
        title = "View Cash Drawer History & Variance",
        description = "Inspect cash sessions, expected vs actual cash and shift logs"
    ),

    // 11. Reports & Accounting (Legacy alias + 14 individual report permissions + Export)
    VIEW_OWN_REPORTS(
        key = "VIEW_OWN_REPORTS",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Access Reports Hub",
        description = "Open the Reports & Accounting screen to view permitted reports"
    ),
    VIEW_REPORT_FAST_SLOW_MOVING(
        key = "VIEW_REPORT_FAST_SLOW_MOVING",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Fast & Slow Moving Items Report",
        description = "View product velocity and dead-stock movement analysis",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_PRODUCTS")
    ),
    VIEW_REPORT_STOCK_SUMMARY(
        key = "VIEW_REPORT_STOCK_SUMMARY",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Stock Summary & Valuation Report",
        description = "View inventory quantities, stock value and reorder status",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_PRODUCTS", "VIEW_STOCK")
    ),
    VIEW_REPORT_SALE_SUMMARY(
        key = "VIEW_REPORT_SALE_SUMMARY",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Sales Summary Report",
        description = "View daily/periodic sales totals, invoice counts and payment splits",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_SALES_HISTORY")
    ),
    VIEW_REPORT_PROFIT_AND_LOSS(
        key = "VIEW_REPORT_PROFIT_AND_LOSS",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Profit & Loss (P&L) Statement",
        description = "View revenue, COGS, gross profit, operating expenses and net profit",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_SALES_HISTORY", "VIEW_COST_PRICES", "VIEW_EXPENSES", "VIEW_PURCHASES")
    ),
    VIEW_REPORT_RUNNING_BALANCE(
        key = "VIEW_REPORT_RUNNING_BALANCE",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Running Balance & Cashflow Report",
        description = "View chronological inflows, outflows and running treasury balance",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_SALES_HISTORY", "VIEW_EXPENSES")
    ),
    VIEW_REPORT_PURCHASE_REPORT(
        key = "VIEW_REPORT_PURCHASE_REPORT",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Purchase Register Report",
        description = "View periodic supplier purchases and input tax breakdown",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_PURCHASES")
    ),
    VIEW_REPORT_GSTR_1(
        key = "VIEW_REPORT_GSTR_1",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "GSTR-1 Outward Supplies Report",
        description = "View B2B/B2C outward GST tax liability and HSN summary",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_SALES_HISTORY")
    ),
    VIEW_REPORT_GSTR_2(
        key = "VIEW_REPORT_GSTR_2",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "GSTR-2 Inward Purchases ITC Report",
        description = "View inward GST input tax credit from supplier purchases",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_PURCHASES")
    ),
    VIEW_REPORT_GSTR_3B(
        key = "VIEW_REPORT_GSTR_3B",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "GSTR-3B Monthly GST Summary",
        description = "View consolidated outward tax vs input tax credit net GST payable",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_SALES_HISTORY", "VIEW_PURCHASES")
    ),
    VIEW_REPORT_BALANCE_SHEET(
        key = "VIEW_REPORT_BALANCE_SHEET",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Balance Sheet Report",
        description = "View business assets, inventory valuation, receivables, payables and equity",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_COST_PRICES", "VIEW_PURCHASES", "VIEW_EXPENSES")
    ),
    VIEW_REPORT_PAYMENT_INSIGHTS(
        key = "VIEW_REPORT_PAYMENT_INSIGHTS",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Payment Mode Insights Report",
        description = "View Cash, UPI, Card and Credit collection analytics",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_SALES_HISTORY")
    ),
    VIEW_REPORT_CREDIT_UDHAAR(
        key = "VIEW_REPORT_CREDIT_UDHAAR",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Customer Credit (Udhaar) Aging Report",
        description = "View outstanding customer receivables and collection history",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_CUSTOMERS", "VIEW_CUSTOMER_CREDIT_LEDGER")
    ),
    VIEW_REPORT_EXPENSE_ANALYTICS(
        key = "VIEW_REPORT_EXPENSE_ANALYTICS",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Expense Analytics Report",
        description = "View category-wise operating expenses and vendor spend trends",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_EXPENSES")
    ),
    VIEW_REPORT_STAFF_PAYROLL(
        key = "VIEW_REPORT_STAFF_PAYROLL",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Staff Attendance & Payroll Report",
        description = "View staff attendance summaries and salary disbursement ledger",
        prerequisites = setOf("VIEW_OWN_REPORTS", "VIEW_OPERATIONAL_STAFF", "VIEW_SALARIES")
    ),
    EXPORT_SHARE_REPORTS(
        key = "EXPORT_SHARE_REPORTS",
        module = MarkOsPermissionModule.REPORTS_ACCOUNTING,
        title = "Export & Share Reports (CSV / PDF)",
        description = "Export or share any report that the member is permitted to view",
        prerequisites = setOf("VIEW_OWN_REPORTS")
    ),

    // 12. Loyalty & Communication
    VIEW_LOYALTY(
        key = "VIEW_LOYALTY",
        module = MarkOsPermissionModule.LOYALTY_COMMUNICATION,
        title = "View Customer Loyalty Points",
        description = "See customer loyalty tiers, points balance and reward history",
        prerequisites = setOf("VIEW_CUSTOMERS")
    ),
    MANAGE_LOYALTY(
        key = "MANAGE_LOYALTY",
        module = MarkOsPermissionModule.LOYALTY_COMMUNICATION,
        title = "Enroll Customers, Award & Redeem Loyalty Points",
        description = "Enroll customers in loyalty program and earn/redeem points on bills",
        prerequisites = setOf("VIEW_CUSTOMERS", "VIEW_LOYALTY")
    ),
    EDIT_LOYALTY_SETTINGS(
        key = "EDIT_LOYALTY_SETTINGS",
        module = MarkOsPermissionModule.LOYALTY_COMMUNICATION,
        title = "Configure Loyalty Program Rules",
        description = "Change points earning rate, redemption value and tier thresholds",
        prerequisites = setOf("VIEW_CUSTOMERS", "VIEW_LOYALTY", "MANAGE_LOYALTY")
    ),
    SEND_CUSTOMER_RECEIPTS_REMINDERS(
        key = "SEND_CUSTOMER_RECEIPTS_REMINDERS",
        module = MarkOsPermissionModule.LOYALTY_COMMUNICATION,
        title = "Send Customer Receipts & Payment Reminders",
        description = "Send digital receipts and credit payment reminders via WhatsApp/SMS",
        prerequisites = setOf("VIEW_CUSTOMERS")
    ),

    // 13. Business Settings
    VIEW_BUSINESS_SETTINGS(
        key = "VIEW_BUSINESS_SETTINGS",
        module = MarkOsPermissionModule.BUSINESS_SETTINGS,
        title = "View Store & Business Settings",
        description = "View store profile, GST configuration and terminal preferences"
    ),
    EDIT_BUSINESS_PROFILE(
        key = "EDIT_BUSINESS_PROFILE",
        module = MarkOsPermissionModule.BUSINESS_SETTINGS,
        title = "Edit Store Profile & Receipt Header",
        description = "Update store name, address, phone, UPI ID and receipt footer",
        prerequisites = setOf("VIEW_BUSINESS_SETTINGS")
    ),
    EDIT_PRODUCT_GST_BILLING_SETTINGS(
        key = "EDIT_PRODUCT_GST_BILLING_SETTINGS",
        module = MarkOsPermissionModule.BUSINESS_SETTINGS,
        title = "Edit Product, GST, Billing & Order Settings",
        description = "Modify tax rules, invoice numbering, rounding and active order modes",
        prerequisites = setOf("VIEW_BUSINESS_SETTINGS")
    ),
    VIEW_OUTLETS(
        key = "VIEW_OUTLETS",
        module = MarkOsPermissionModule.BUSINESS_SETTINGS,
        title = "View Business Outlets",
        description = "View assigned and available store outlets"
    ),
    CREATE_OR_BACKUP_RESTORE_ADMIN(
        key = "CREATE_OR_BACKUP_RESTORE_ADMIN",
        module = MarkOsPermissionModule.BUSINESS_SETTINGS,
        title = "Access Local Backup & Export Tools",
        description = "Create local database backups or export diagnostic snapshots",
        prerequisites = setOf("VIEW_BUSINESS_SETTINGS")
    );

    companion object {
        private val BY_KEY: Map<String, MarkOsPermission> = entries.associateBy { it.key }

        val ALL_KEYS: Set<String> = entries.map { it.key }.toSet()

        fun fromKeyOrNull(key: String?): MarkOsPermission? {
            if (key.isNullOrBlank()) return null
            return BY_KEY[key.trim().uppercase(Locale.US)]
        }

        fun byModule(module: MarkOsPermissionModule): List<MarkOsPermission> =
            entries.filter { it.module == module }
    }
}

/**
 * Role templates, dependency resolution, backward-compatible migration, and entity-level
 * read/write authorization rules for Mark OS granular permissions.
 */
object MarkOsPermissionRegistry {

    /**
     * Starting template for MANAGER:
     * Broad operational access across billing, catalogue, inventory, purchases, expenses, returns,
     * attendance, cash drawer, and operational reports.
     * Note: Owner can customize any individual Manager's permissions at any time (e.g. removing
     * salary viewing, P&L report, or business settings editing).
     */
    val DEFAULT_MANAGER_PERMISSIONS: Set<String> = resolveWithDependencies(
        setOf(
            // Home
            MarkOsPermission.VIEW_DASHBOARD.key,
            MarkOsPermission.VIEW_TODAY_SALES.key,
            MarkOsPermission.VIEW_TODAY_PROFIT.key,
            MarkOsPermission.VIEW_SALES_HISTORY.key,
            MarkOsPermission.VIEW_SALES_ANALYTICS.key,
            MarkOsPermission.USE_QUICK_ACTIONS.key,
            // Billing
            MarkOsPermission.CREATE_BILL.key,
            MarkOsPermission.EDIT_HOLD_CART.key,
            MarkOsPermission.APPLY_ITEM_DISCOUNT.key,
            MarkOsPermission.APPLY_BILL_DISCOUNT.key,
            MarkOsPermission.MODIFY_SELLING_PRICE_DURING_BILLING.key,
            MarkOsPermission.CREATE_CREDIT_SALE.key,
            MarkOsPermission.CHANGE_ORDER_TYPE.key,
            MarkOsPermission.PRINT_SHARE_INVOICE.key,
            // Products
            MarkOsPermission.VIEW_PRODUCTS.key,
            MarkOsPermission.VIEW_COST_PRICES.key,
            MarkOsPermission.VIEW_PROFIT_MARGINS.key,
            MarkOsPermission.ADD_PRODUCTS.key,
            MarkOsPermission.EDIT_PRODUCTS.key,
            MarkOsPermission.DELETE_ARCHIVE_PRODUCTS.key,
            MarkOsPermission.MANAGE_CATEGORIES.key,
            MarkOsPermission.MANAGE_VARIANTS.key,
            MarkOsPermission.MANAGE_BULK_CUSTOMER_PRICING.key,
            MarkOsPermission.MANAGE_PROMOTIONS.key,
            // Inventory
            MarkOsPermission.VIEW_STOCK.key,
            MarkOsPermission.MANAGE_STOCK.key,
            MarkOsPermission.VIEW_LOW_STOCK_ALERTS.key,
            MarkOsPermission.VIEW_RAW_MATERIALS.key,
            MarkOsPermission.MANAGE_RAW_MATERIALS.key,
            // Customers
            MarkOsPermission.VIEW_CUSTOMERS.key,
            MarkOsPermission.ADD_CUSTOMERS.key,
            MarkOsPermission.EDIT_CUSTOMERS.key,
            MarkOsPermission.VIEW_CUSTOMER_CREDIT_LEDGER.key,
            MarkOsPermission.RECORD_CUSTOMER_PAYMENT.key,
            // Purchases
            MarkOsPermission.VIEW_PURCHASES.key,
            MarkOsPermission.CREATE_PURCHASES.key,
            MarkOsPermission.EDIT_PURCHASES.key,
            MarkOsPermission.RECORD_SUPPLIER_PAYMENT.key,
            MarkOsPermission.VIEW_SUPPLIERS.key,
            MarkOsPermission.MANAGE_SUPPLIERS.key,
            MarkOsPermission.MANAGE_VENDOR_CREDITS_NOTES.key,
            // Expenses
            MarkOsPermission.VIEW_EXPENSES.key,
            MarkOsPermission.CREATE_EXPENSES.key,
            MarkOsPermission.EDIT_EXPENSES.key,
            MarkOsPermission.DELETE_EXPENSES.key,
            MarkOsPermission.RECORD_EXPENSE_PAYMENTS.key,
            // Returns
            MarkOsPermission.VIEW_RETURNS.key,
            MarkOsPermission.CREATE_SALES_RETURN.key,
            MarkOsPermission.ISSUE_REFUND.key,
            MarkOsPermission.RESTOCK_RETURNED_ITEMS.key,
            // Staff & Attendance
            MarkOsPermission.MARK_OWN_ATTENDANCE.key,
            MarkOsPermission.VIEW_STAFF_ATTENDANCE.key,
            MarkOsPermission.MANAGE_STAFF_ATTENDANCE.key,
            MarkOsPermission.VIEW_OPERATIONAL_STAFF.key,
            MarkOsPermission.ADD_EDIT_OPERATIONAL_STAFF.key,
            MarkOsPermission.VIEW_SALARIES.key,
            MarkOsPermission.RECORD_SALARY_PAYMENTS.key,
            // Cash Drawer
            MarkOsPermission.OPEN_CASH_SESSION.key,
            MarkOsPermission.RECORD_CASH_IN_OUT.key,
            MarkOsPermission.CLOSE_CASH_SESSION.key,
            MarkOsPermission.VIEW_CASH_DRAWER_HISTORY.key,
            // Reports
            MarkOsPermission.VIEW_OWN_REPORTS.key,
            MarkOsPermission.VIEW_REPORT_FAST_SLOW_MOVING.key,
            MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY.key,
            MarkOsPermission.VIEW_REPORT_SALE_SUMMARY.key,
            MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS.key,
            MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE.key,
            MarkOsPermission.VIEW_REPORT_PURCHASE_REPORT.key,
            MarkOsPermission.VIEW_REPORT_GSTR_1.key,
            MarkOsPermission.VIEW_REPORT_GSTR_2.key,
            MarkOsPermission.VIEW_REPORT_GSTR_3B.key,
            MarkOsPermission.VIEW_REPORT_BALANCE_SHEET.key,
            MarkOsPermission.VIEW_REPORT_PAYMENT_INSIGHTS.key,
            MarkOsPermission.VIEW_REPORT_CREDIT_UDHAAR.key,
            MarkOsPermission.VIEW_REPORT_EXPENSE_ANALYTICS.key,
            MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL.key,
            MarkOsPermission.EXPORT_SHARE_REPORTS.key,
            // Loyalty
            MarkOsPermission.VIEW_LOYALTY.key,
            MarkOsPermission.MANAGE_LOYALTY.key,
            MarkOsPermission.EDIT_LOYALTY_SETTINGS.key,
            MarkOsPermission.SEND_CUSTOMER_RECEIPTS_REMINDERS.key,
            // Settings
            MarkOsPermission.VIEW_BUSINESS_SETTINGS.key,
            MarkOsPermission.EDIT_PRODUCT_GST_BILLING_SETTINGS.key,
            MarkOsPermission.VIEW_OUTLETS.key
        )
    )

    /**
     * Starting template for CASHIER:
     * Checkout, cart discounts, customer selection/addition, credit collection, sales returns,
     * cash drawer operations, loyalty point award/redemption, own attendance, and basic sales summary.
     * Excludes confidential cost prices, profit margins, P&L, balance sheet, purchases, expenses,
     * and staff salaries by default (unless explicitly enabled by Owner for a specific Cashier).
     */
    val DEFAULT_CASHIER_PERMISSIONS: Set<String> = resolveWithDependencies(
        setOf(
            // Home
            MarkOsPermission.VIEW_DASHBOARD.key,
            MarkOsPermission.VIEW_TODAY_SALES.key,
            MarkOsPermission.VIEW_SALES_HISTORY.key,
            MarkOsPermission.USE_QUICK_ACTIONS.key,
            // Billing
            MarkOsPermission.CREATE_BILL.key,
            MarkOsPermission.EDIT_HOLD_CART.key,
            MarkOsPermission.APPLY_ITEM_DISCOUNT.key,
            MarkOsPermission.APPLY_BILL_DISCOUNT.key,
            MarkOsPermission.CREATE_CREDIT_SALE.key,
            MarkOsPermission.CHANGE_ORDER_TYPE.key,
            MarkOsPermission.PRINT_SHARE_INVOICE.key,
            // Products & Stock (selling view only, no cost prices)
            MarkOsPermission.VIEW_PRODUCTS.key,
            MarkOsPermission.VIEW_STOCK.key,
            MarkOsPermission.VIEW_LOW_STOCK_ALERTS.key,
            // Customers
            MarkOsPermission.VIEW_CUSTOMERS.key,
            MarkOsPermission.ADD_CUSTOMERS.key,
            MarkOsPermission.EDIT_CUSTOMERS.key,
            MarkOsPermission.VIEW_CUSTOMER_CREDIT_LEDGER.key,
            MarkOsPermission.RECORD_CUSTOMER_PAYMENT.key,
            // Returns
            MarkOsPermission.VIEW_RETURNS.key,
            MarkOsPermission.CREATE_SALES_RETURN.key,
            MarkOsPermission.ISSUE_REFUND.key,
            MarkOsPermission.RESTOCK_RETURNED_ITEMS.key,
            // Attendance
            MarkOsPermission.MARK_OWN_ATTENDANCE.key,
            // Cash Drawer
            MarkOsPermission.OPEN_CASH_SESSION.key,
            MarkOsPermission.RECORD_CASH_IN_OUT.key,
            MarkOsPermission.CLOSE_CASH_SESSION.key,
            MarkOsPermission.VIEW_CASH_DRAWER_HISTORY.key,
            // Reports (only basic sales summary by default)
            MarkOsPermission.VIEW_OWN_REPORTS.key,
            MarkOsPermission.VIEW_REPORT_SALE_SUMMARY.key,
            // Loyalty
            MarkOsPermission.VIEW_LOYALTY.key,
            MarkOsPermission.MANAGE_LOYALTY.key,
            MarkOsPermission.SEND_CUSTOMER_RECEIPTS_REMINDERS.key
        )
    )

    /**
     * Starting template for ACCOUNTANT:
     * Full read access to financial reports, GST reports, P&L, balance sheet, sales history,
     * purchases, expenses, customer credit ledger, and report exports, without operational
     * POS billing or catalogue deletion by default (unless customized by Owner).
     */
    val DEFAULT_ACCOUNTANT_PERMISSIONS: Set<String> = resolveWithDependencies(
        setOf(
            // Home
            MarkOsPermission.VIEW_DASHBOARD.key,
            MarkOsPermission.VIEW_TODAY_SALES.key,
            MarkOsPermission.VIEW_TODAY_PROFIT.key,
            MarkOsPermission.VIEW_SALES_HISTORY.key,
            MarkOsPermission.VIEW_SALES_ANALYTICS.key,
            // Catalogue & Inventory read-only + cost prices
            MarkOsPermission.VIEW_PRODUCTS.key,
            MarkOsPermission.VIEW_COST_PRICES.key,
            MarkOsPermission.VIEW_PROFIT_MARGINS.key,
            MarkOsPermission.VIEW_STOCK.key,
            MarkOsPermission.VIEW_RAW_MATERIALS.key,
            // Customers & Credit read-only
            MarkOsPermission.VIEW_CUSTOMERS.key,
            MarkOsPermission.VIEW_CUSTOMER_CREDIT_LEDGER.key,
            // Purchases & Expenses read-only
            MarkOsPermission.VIEW_PURCHASES.key,
            MarkOsPermission.VIEW_SUPPLIERS.key,
            MarkOsPermission.VIEW_EXPENSES.key,
            // Returns & Cash Drawer read-only
            MarkOsPermission.VIEW_RETURNS.key,
            MarkOsPermission.VIEW_CASH_DRAWER_HISTORY.key,
            // Staff & Payroll read-only
            MarkOsPermission.VIEW_OPERATIONAL_STAFF.key,
            MarkOsPermission.VIEW_STAFF_ATTENDANCE.key,
            MarkOsPermission.VIEW_SALARIES.key,
            // All 14 Reports + Export
            MarkOsPermission.VIEW_OWN_REPORTS.key,
            MarkOsPermission.VIEW_REPORT_FAST_SLOW_MOVING.key,
            MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY.key,
            MarkOsPermission.VIEW_REPORT_SALE_SUMMARY.key,
            MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS.key,
            MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE.key,
            MarkOsPermission.VIEW_REPORT_PURCHASE_REPORT.key,
            MarkOsPermission.VIEW_REPORT_GSTR_1.key,
            MarkOsPermission.VIEW_REPORT_GSTR_2.key,
            MarkOsPermission.VIEW_REPORT_GSTR_3B.key,
            MarkOsPermission.VIEW_REPORT_BALANCE_SHEET.key,
            MarkOsPermission.VIEW_REPORT_PAYMENT_INSIGHTS.key,
            MarkOsPermission.VIEW_REPORT_CREDIT_UDHAAR.key,
            MarkOsPermission.VIEW_REPORT_EXPENSE_ANALYTICS.key,
            MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL.key,
            MarkOsPermission.EXPORT_SHARE_REPORTS.key,
            // Settings view
            MarkOsPermission.VIEW_BUSINESS_SETTINGS.key,
            MarkOsPermission.VIEW_OUTLETS.key
        )
    )

    /**
     * Starting template for ATTENDEE / Basic Floor Helper:
     * Attendance and basic product price/stock lookup only.
     */
    val DEFAULT_ATTENDEE_PERMISSIONS: Set<String> = resolveWithDependencies(
        setOf(
            MarkOsPermission.VIEW_DASHBOARD.key,
            MarkOsPermission.VIEW_PRODUCTS.key,
            MarkOsPermission.VIEW_STOCK.key,
            MarkOsPermission.MARK_OWN_ATTENDANCE.key
        )
    )

    fun defaultPermissionsForRole(role: CloudBusinessRole): Set<String> = when (role) {
        CloudBusinessRole.OWNER -> MarkOsPermission.ALL_KEYS
        CloudBusinessRole.MANAGER -> DEFAULT_MANAGER_PERMISSIONS
        CloudBusinessRole.CASHIER -> DEFAULT_CASHIER_PERMISSIONS
        CloudBusinessRole.ACCOUNTANT -> DEFAULT_ACCOUNTANT_PERMISSIONS
    }

    fun defaultPermissionsForRoleName(roleName: String?): Set<String> {
        val clean = roleName?.trim()?.uppercase(Locale.US).orEmpty()
        return when (clean) {
            "OWNER" -> MarkOsPermission.ALL_KEYS
            "MANAGER" -> DEFAULT_MANAGER_PERMISSIONS
            "ACCOUNTANT" -> DEFAULT_ACCOUNTANT_PERMISSIONS
            "ATTENDEE", "HELPER" -> DEFAULT_ATTENDEE_PERMISSIONS
            else -> DEFAULT_CASHIER_PERMISSIONS
        }
    }

    /**
     * Transitively includes any required prerequisite permissions for the selected [rawKeys]
     * and always includes `VIEW_DASHBOARD`.
     */
    fun resolveWithDependencies(rawKeys: Collection<String>): Set<String> {
        val valid = rawKeys.mapNotNull { MarkOsPermission.fromKeyOrNull(it)?.key }.toMutableSet()
        valid.add(MarkOsPermission.VIEW_DASHBOARD.key)
        var changed = true
        while (changed) {
            changed = false
            for (key in valid.toList()) {
                val perm = MarkOsPermission.fromKeyOrNull(key) ?: continue
                for (req in perm.prerequisites) {
                    if (valid.add(req)) {
                        changed = true
                    }
                }
            }
        }
        return valid
    }

    /**
     * Removes [targetKey] and any dependent permissions that list [targetKey] as a prerequisite.
     */
    fun removeWithDependents(currentKeys: Set<String>, targetKey: String): Set<String> {
        val perm = MarkOsPermission.fromKeyOrNull(targetKey) ?: return currentKeys
        if (perm.isMandatoryBase) return currentKeys
        val remaining = currentKeys.toMutableSet()
        remaining.remove(perm.key)
        var changed = true
        while (changed) {
            changed = false
            for (key in remaining.toList()) {
                val p = MarkOsPermission.fromKeyOrNull(key) ?: continue
                if (p.prerequisites.any { it !in remaining }) {
                    remaining.remove(key)
                    changed = true
                }
            }
        }
        return remaining
    }

    /**
     * Parses effective permissions for a Cloud member document.
     * - `OWNER` always receives `MarkOsPermission.ALL_KEYS`.
     * - If `permissionsCustomized == true` (or `customPermissions` is non-empty), uses the member's
     *   stored custom permissions resolved with dependencies.
     * - If `permissionsCustomized == false` and `customPermissions` is empty (legacy member doc),
     *   falls back safely to `defaultPermissionsForRole(role)`.
     */
    fun effectivePermissionsForCloudMember(
        role: CloudBusinessRole,
        storedPermissions: List<String>?,
        permissionsCustomized: Boolean
    ): Set<String> {
        if (role == CloudBusinessRole.OWNER) {
            return MarkOsPermission.ALL_KEYS
        }
        return if (permissionsCustomized || !storedPermissions.isNullOrEmpty()) {
            resolveWithDependencies(storedPermissions.orEmpty())
        } else {
            defaultPermissionsForRole(role)
        }
    }

    /**
     * Parses `StaffEntity.permissionsJson` for local POS attendants / Cash Share staff.
     *
     * Handles both:
     * 1. New granular permission sets (saved with `"__GRANULAR_V1__"` marker or containing granular keys).
     * 2. Legacy 4-checkbox JSON arrays (`["CREATE_BILL","MANAGE_LOYALTY","VIEW_OWN_REPORTS","MANAGE_STOCK"]`),
     *    expanding those 4 legacy flags into their corresponding operational capabilities without
     *    granting unauthorized sensitive permissions (like cost prices, P&L, or salary viewing).
     */
    fun parseLocalStaffPermissionsJson(
        roleName: String,
        permissionsJson: String?
    ): Set<String> {
        if (roleName.trim().equals("Owner", ignoreCase = true)) {
            return MarkOsPermission.ALL_KEYS
        }
        val rawTokens = mutableSetOf<String>()
        if (!permissionsJson.isNullOrBlank()) {
            runCatching {
                val arr = JSONArray(permissionsJson)
                for (i in 0 until arr.length()) {
                    val token = arr.optString(i, "").trim().uppercase(Locale.US)
                    if (token.isNotEmpty()) rawTokens.add(token)
                }
            }.onFailure {
                permissionsJson.split(",", "[", "]", "\"")
                    .map { it.trim().uppercase(Locale.US) }
                    .filter { it.isNotEmpty() }
                    .forEach { rawTokens.add(it) }
            }
        }

        if (rawTokens.isEmpty()) {
            return defaultPermissionsForRoleName(roleName)
        }

        val isGranularV1 = rawTokens.remove(GRANULAR_MARKER) ||
            rawTokens.any { it !in LEGACY_FOUR_KEYS && MarkOsPermission.fromKeyOrNull(it) != null }

        if (isGranularV1) {
            return resolveWithDependencies(rawTokens)
        }

        // Legacy 4-key expansion: map only the enabled legacy keys to their safe operational permissions
        val expanded = mutableSetOf(
            MarkOsPermission.VIEW_DASHBOARD.key,
            MarkOsPermission.VIEW_PRODUCTS.key,
            MarkOsPermission.VIEW_STOCK.key,
            MarkOsPermission.MARK_OWN_ATTENDANCE.key,
            MarkOsPermission.USE_QUICK_ACTIONS.key
        )
        if ("CREATE_BILL" in rawTokens) {
            expanded.addAll(
                listOf(
                    MarkOsPermission.CREATE_BILL.key,
                    MarkOsPermission.EDIT_HOLD_CART.key,
                    MarkOsPermission.APPLY_ITEM_DISCOUNT.key,
                    MarkOsPermission.APPLY_BILL_DISCOUNT.key,
                    MarkOsPermission.CREATE_CREDIT_SALE.key,
                    MarkOsPermission.CHANGE_ORDER_TYPE.key,
                    MarkOsPermission.PRINT_SHARE_INVOICE.key,
                    MarkOsPermission.VIEW_TODAY_SALES.key,
                    MarkOsPermission.VIEW_SALES_HISTORY.key,
                    MarkOsPermission.VIEW_CUSTOMERS.key,
                    MarkOsPermission.ADD_CUSTOMERS.key,
                    MarkOsPermission.VIEW_CUSTOMER_CREDIT_LEDGER.key,
                    MarkOsPermission.RECORD_CUSTOMER_PAYMENT.key,
                    MarkOsPermission.VIEW_RETURNS.key,
                    MarkOsPermission.CREATE_SALES_RETURN.key,
                    MarkOsPermission.ISSUE_REFUND.key,
                    MarkOsPermission.RESTOCK_RETURNED_ITEMS.key,
                    MarkOsPermission.OPEN_CASH_SESSION.key,
                    MarkOsPermission.RECORD_CASH_IN_OUT.key,
                    MarkOsPermission.CLOSE_CASH_SESSION.key,
                    MarkOsPermission.VIEW_CASH_DRAWER_HISTORY.key
                )
            )
        }
        if ("MANAGE_LOYALTY" in rawTokens) {
            expanded.addAll(
                listOf(
                    MarkOsPermission.VIEW_CUSTOMERS.key,
                    MarkOsPermission.ADD_CUSTOMERS.key,
                    MarkOsPermission.EDIT_CUSTOMERS.key,
                    MarkOsPermission.VIEW_LOYALTY.key,
                    MarkOsPermission.MANAGE_LOYALTY.key,
                    MarkOsPermission.SEND_CUSTOMER_RECEIPTS_REMINDERS.key
                )
            )
        }
        if ("VIEW_OWN_REPORTS" in rawTokens) {
            expanded.addAll(
                listOf(
                    MarkOsPermission.VIEW_OWN_REPORTS.key,
                    MarkOsPermission.VIEW_SALES_HISTORY.key,
                    MarkOsPermission.VIEW_REPORT_SALE_SUMMARY.key,
                    MarkOsPermission.VIEW_REPORT_PAYMENT_INSIGHTS.key
                )
            )
        }
        if ("MANAGE_STOCK" in rawTokens) {
            expanded.addAll(
                listOf(
                    MarkOsPermission.VIEW_PRODUCTS.key,
                    MarkOsPermission.ADD_PRODUCTS.key,
                    MarkOsPermission.EDIT_PRODUCTS.key,
                    MarkOsPermission.MANAGE_CATEGORIES.key,
                    MarkOsPermission.MANAGE_VARIANTS.key,
                    MarkOsPermission.VIEW_STOCK.key,
                    MarkOsPermission.MANAGE_STOCK.key,
                    MarkOsPermission.VIEW_LOW_STOCK_ALERTS.key,
                    MarkOsPermission.VIEW_RAW_MATERIALS.key,
                    MarkOsPermission.MANAGE_RAW_MATERIALS.key,
                    MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY.key,
                    MarkOsPermission.VIEW_REPORT_FAST_SLOW_MOVING.key
                )
            )
        }
        return resolveWithDependencies(expanded)
    }

    fun encodeLocalStaffPermissionsJson(permissions: Collection<String>): String {
        val resolved = resolveWithDependencies(permissions).sorted()
        val arr = JSONArray()
        arr.put(GRANULAR_MARKER)
        resolved.forEach { arr.put(it) }
        return arr.toString()
    }

    /**
     * Evaluates whether a member with [effectivePermissions] is allowed to READ a specific
     * [CloudRecordEntityType] from Firestore `/records/{recordId}`.
     * Mirrors `canMemberReadRecordEntity` in `firestore.rules` 1:1.
     */
    fun canReadEntityType(
        role: CloudBusinessRole,
        effectivePermissions: Set<String>,
        entityType: CloudRecordEntityType
    ): Boolean {
        if (role == CloudBusinessRole.OWNER) return true
        fun hasAny(vararg perms: MarkOsPermission): Boolean =
            perms.any { it.key in effectivePermissions }

        return when (entityType) {
            CloudRecordEntityType.SETTINGS -> true
            CloudRecordEntityType.CATEGORY,
            CloudRecordEntityType.PRODUCT,
            CloudRecordEntityType.PRODUCT_VARIANT,
            CloudRecordEntityType.WHOLESALE_TIER,
            CloudRecordEntityType.PRODUCT_LOT,
            CloudRecordEntityType.PRODUCT_PROMOTION -> hasAny(
                MarkOsPermission.VIEW_PRODUCTS,
                MarkOsPermission.CREATE_BILL,
                MarkOsPermission.VIEW_STOCK,
                MarkOsPermission.MANAGE_STOCK,
                MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY,
                MarkOsPermission.VIEW_REPORT_FAST_SLOW_MOVING,
                MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS,
                MarkOsPermission.VIEW_REPORT_BALANCE_SHEET
            )
            CloudRecordEntityType.RAW_MATERIAL -> hasAny(
                MarkOsPermission.VIEW_RAW_MATERIALS,
                MarkOsPermission.MANAGE_RAW_MATERIALS,
                MarkOsPermission.VIEW_STOCK,
                MarkOsPermission.MANAGE_STOCK,
                MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY
            )
            CloudRecordEntityType.CUSTOMER -> hasAny(
                MarkOsPermission.VIEW_CUSTOMERS,
                MarkOsPermission.CREATE_BILL,
                MarkOsPermission.CREATE_CREDIT_SALE,
                MarkOsPermission.VIEW_CUSTOMER_CREDIT_LEDGER,
                MarkOsPermission.RECORD_CUSTOMER_PAYMENT,
                MarkOsPermission.VIEW_LOYALTY,
                MarkOsPermission.MANAGE_LOYALTY,
                MarkOsPermission.VIEW_REPORT_CREDIT_UDHAAR
            )
            CloudRecordEntityType.SALE -> hasAny(
                MarkOsPermission.CREATE_BILL,
                MarkOsPermission.VIEW_TODAY_SALES,
                MarkOsPermission.VIEW_SALES_HISTORY,
                MarkOsPermission.VIEW_SALES_ANALYTICS,
                MarkOsPermission.VIEW_RETURNS,
                MarkOsPermission.CREATE_SALES_RETURN,
                MarkOsPermission.VIEW_REPORT_SALE_SUMMARY,
                MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS,
                MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE,
                MarkOsPermission.VIEW_REPORT_GSTR_1,
                MarkOsPermission.VIEW_REPORT_GSTR_3B,
                MarkOsPermission.VIEW_REPORT_BALANCE_SHEET,
                MarkOsPermission.VIEW_REPORT_PAYMENT_INSIGHTS
            )
            CloudRecordEntityType.INVENTORY_MOVEMENT -> hasAny(
                MarkOsPermission.VIEW_STOCK,
                MarkOsPermission.MANAGE_STOCK,
                MarkOsPermission.CREATE_BILL,
                MarkOsPermission.CREATE_PURCHASES,
                MarkOsPermission.RESTOCK_RETURNED_ITEMS,
                MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY
            )
            CloudRecordEntityType.EXPENSE_VENDOR -> hasAny(
                MarkOsPermission.VIEW_SUPPLIERS,
                MarkOsPermission.MANAGE_SUPPLIERS,
                MarkOsPermission.VIEW_PURCHASES,
                MarkOsPermission.CREATE_PURCHASES,
                MarkOsPermission.VIEW_EXPENSES,
                MarkOsPermission.CREATE_EXPENSES
            )
            CloudRecordEntityType.EXPENSE_SUBCATEGORY,
            CloudRecordEntityType.EXPENSE,
            CloudRecordEntityType.EXPENSE_PAYMENT -> hasAny(
                MarkOsPermission.VIEW_EXPENSES,
                MarkOsPermission.CREATE_EXPENSES,
                MarkOsPermission.EDIT_EXPENSES,
                MarkOsPermission.RECORD_EXPENSE_PAYMENTS,
                MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS,
                MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE,
                MarkOsPermission.VIEW_REPORT_BALANCE_SHEET,
                MarkOsPermission.VIEW_REPORT_EXPENSE_ANALYTICS
            )
            CloudRecordEntityType.PURCHASE,
            CloudRecordEntityType.VENDOR_CREDIT,
            CloudRecordEntityType.CREDIT_DEBIT_NOTE -> hasAny(
                MarkOsPermission.VIEW_PURCHASES,
                MarkOsPermission.CREATE_PURCHASES,
                MarkOsPermission.EDIT_PURCHASES,
                MarkOsPermission.RECORD_SUPPLIER_PAYMENT,
                MarkOsPermission.MANAGE_VENDOR_CREDITS_NOTES,
                MarkOsPermission.VIEW_REPORT_PURCHASE_REPORT,
                MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS,
                MarkOsPermission.VIEW_REPORT_GSTR_2,
                MarkOsPermission.VIEW_REPORT_GSTR_3B,
                MarkOsPermission.VIEW_REPORT_BALANCE_SHEET
            )
            CloudRecordEntityType.CUSTOMER_PAYMENT -> hasAny(
                MarkOsPermission.VIEW_CUSTOMER_CREDIT_LEDGER,
                MarkOsPermission.RECORD_CUSTOMER_PAYMENT,
                MarkOsPermission.CREATE_CREDIT_SALE,
                MarkOsPermission.VIEW_REPORT_CREDIT_UDHAAR,
                MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE,
                MarkOsPermission.VIEW_REPORT_BALANCE_SHEET
            )
            CloudRecordEntityType.SALES_RETURN,
            CloudRecordEntityType.REFUND_RECORD -> hasAny(
                MarkOsPermission.VIEW_RETURNS,
                MarkOsPermission.CREATE_SALES_RETURN,
                MarkOsPermission.ISSUE_REFUND,
                MarkOsPermission.VIEW_REPORT_SALE_SUMMARY,
                MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS,
                MarkOsPermission.VIEW_REPORT_GSTR_1,
                MarkOsPermission.VIEW_REPORT_GSTR_3B
            )
            CloudRecordEntityType.STAFF -> hasAny(
                MarkOsPermission.VIEW_OPERATIONAL_STAFF,
                MarkOsPermission.ADD_EDIT_OPERATIONAL_STAFF,
                MarkOsPermission.VIEW_STAFF_ATTENDANCE,
                MarkOsPermission.MANAGE_STAFF_ATTENDANCE,
                MarkOsPermission.VIEW_SALARIES,
                MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL
            )
            CloudRecordEntityType.STAFF_ATTENDANCE -> hasAny(
                MarkOsPermission.MARK_OWN_ATTENDANCE,
                MarkOsPermission.VIEW_STAFF_ATTENDANCE,
                MarkOsPermission.MANAGE_STAFF_ATTENDANCE,
                MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL
            )
            CloudRecordEntityType.STAFF_PAYROLL -> hasAny(
                MarkOsPermission.VIEW_SALARIES,
                MarkOsPermission.RECORD_SALARY_PAYMENTS,
                MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL
            )
            CloudRecordEntityType.CASH_SESSION,
            CloudRecordEntityType.CASH_MOVEMENT -> hasAny(
                MarkOsPermission.OPEN_CASH_SESSION,
                MarkOsPermission.RECORD_CASH_IN_OUT,
                MarkOsPermission.CLOSE_CASH_SESSION,
                MarkOsPermission.VIEW_CASH_DRAWER_HISTORY,
                MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE
            )
            CloudRecordEntityType.LOYALTY_SETTINGS,
            CloudRecordEntityType.LOYALTY_TRANSACTION -> hasAny(
                MarkOsPermission.VIEW_LOYALTY,
                MarkOsPermission.MANAGE_LOYALTY,
                MarkOsPermission.EDIT_LOYALTY_SETTINGS,
                MarkOsPermission.CREATE_BILL
            )
        }
    }

    /**
     * Returns all [CloudRecordEntityType] values that a member with [effectivePermissions] is
     * authorized to read.
     */
    fun authorizedReadableEntityTypes(
        role: CloudBusinessRole,
        effectivePermissions: Set<String>
    ): List<CloudRecordEntityType> {
        if (role == CloudBusinessRole.OWNER) return CloudRecordEntityType.entries
        return CloudRecordEntityType.entries.filter {
            canReadEntityType(role, effectivePermissions, it)
        }
    }

    /**
     * Evaluates whether a member with [effectivePermissions] is allowed to CREATE a new
     * [CloudRecordEntityType] document in Firestore.
     * Mirrors `canMemberCreateRecordEntity` in `firestore.rules` 1:1.
     */
    fun canCreateEntityType(
        role: CloudBusinessRole,
        effectivePermissions: Set<String>,
        entityType: CloudRecordEntityType
    ): Boolean {
        if (role == CloudBusinessRole.OWNER) return true
        fun hasAny(vararg perms: MarkOsPermission): Boolean =
            perms.any { it.key in effectivePermissions }

        return when (entityType) {
            CloudRecordEntityType.SETTINGS -> hasAny(
                MarkOsPermission.EDIT_BUSINESS_PROFILE,
                MarkOsPermission.EDIT_PRODUCT_GST_BILLING_SETTINGS
            )
            CloudRecordEntityType.CATEGORY -> hasAny(MarkOsPermission.MANAGE_CATEGORIES)
            CloudRecordEntityType.PRODUCT -> hasAny(MarkOsPermission.ADD_PRODUCTS)
            CloudRecordEntityType.PRODUCT_VARIANT -> hasAny(
                MarkOsPermission.ADD_PRODUCTS,
                MarkOsPermission.MANAGE_VARIANTS
            )
            CloudRecordEntityType.WHOLESALE_TIER -> hasAny(
                MarkOsPermission.ADD_PRODUCTS,
                MarkOsPermission.MANAGE_BULK_CUSTOMER_PRICING
            )
            CloudRecordEntityType.PRODUCT_LOT -> hasAny(
                MarkOsPermission.ADD_PRODUCTS,
                MarkOsPermission.EDIT_PRODUCTS,
                MarkOsPermission.MANAGE_STOCK,
                MarkOsPermission.CREATE_PURCHASES
            )
            CloudRecordEntityType.PRODUCT_PROMOTION -> hasAny(MarkOsPermission.MANAGE_PROMOTIONS)
            CloudRecordEntityType.RAW_MATERIAL -> hasAny(MarkOsPermission.MANAGE_RAW_MATERIALS)
            CloudRecordEntityType.CUSTOMER -> hasAny(
                MarkOsPermission.ADD_CUSTOMERS,
                MarkOsPermission.MANAGE_LOYALTY
            )
            CloudRecordEntityType.SALE -> hasAny(MarkOsPermission.CREATE_BILL)
            CloudRecordEntityType.INVENTORY_MOVEMENT -> hasAny(
                MarkOsPermission.CREATE_BILL,
                MarkOsPermission.MANAGE_STOCK,
                MarkOsPermission.MANAGE_RAW_MATERIALS,
                MarkOsPermission.CREATE_PURCHASES,
                MarkOsPermission.RESTOCK_RETURNED_ITEMS
            )
            CloudRecordEntityType.EXPENSE_VENDOR -> hasAny(
                MarkOsPermission.MANAGE_SUPPLIERS,
                MarkOsPermission.CREATE_PURCHASES,
                MarkOsPermission.CREATE_EXPENSES
            )
            CloudRecordEntityType.EXPENSE_SUBCATEGORY -> hasAny(
                MarkOsPermission.CREATE_EXPENSES,
                MarkOsPermission.EDIT_EXPENSES
            )
            CloudRecordEntityType.PURCHASE -> hasAny(MarkOsPermission.CREATE_PURCHASES)
            CloudRecordEntityType.EXPENSE -> hasAny(MarkOsPermission.CREATE_EXPENSES)
            CloudRecordEntityType.EXPENSE_PAYMENT -> hasAny(
                MarkOsPermission.RECORD_EXPENSE_PAYMENTS,
                MarkOsPermission.RECORD_SUPPLIER_PAYMENT
            )
            CloudRecordEntityType.VENDOR_CREDIT,
            CloudRecordEntityType.CREDIT_DEBIT_NOTE -> hasAny(MarkOsPermission.MANAGE_VENDOR_CREDITS_NOTES)
            CloudRecordEntityType.CUSTOMER_PAYMENT -> hasAny(
                MarkOsPermission.RECORD_CUSTOMER_PAYMENT,
                MarkOsPermission.CREATE_CREDIT_SALE
            )
            CloudRecordEntityType.SALES_RETURN -> hasAny(MarkOsPermission.CREATE_SALES_RETURN)
            CloudRecordEntityType.REFUND_RECORD -> hasAny(MarkOsPermission.ISSUE_REFUND)
            CloudRecordEntityType.STAFF -> hasAny(MarkOsPermission.ADD_EDIT_OPERATIONAL_STAFF)
            CloudRecordEntityType.STAFF_ATTENDANCE -> hasAny(
                MarkOsPermission.MARK_OWN_ATTENDANCE,
                MarkOsPermission.MANAGE_STAFF_ATTENDANCE
            )
            CloudRecordEntityType.STAFF_PAYROLL -> hasAny(MarkOsPermission.RECORD_SALARY_PAYMENTS)
            CloudRecordEntityType.CASH_SESSION -> hasAny(MarkOsPermission.OPEN_CASH_SESSION)
            CloudRecordEntityType.CASH_MOVEMENT -> hasAny(MarkOsPermission.RECORD_CASH_IN_OUT)
            CloudRecordEntityType.LOYALTY_SETTINGS -> hasAny(MarkOsPermission.EDIT_LOYALTY_SETTINGS)
            CloudRecordEntityType.LOYALTY_TRANSACTION -> hasAny(
                MarkOsPermission.MANAGE_LOYALTY,
                MarkOsPermission.CREATE_BILL
            )
        }
    }

    /**
     * Evaluates whether a member with [effectivePermissions] is allowed to UPDATE an existing
     * [CloudRecordEntityType] document in Firestore.
     * Mirrors `canMemberUpdateRecordEntity` in `firestore.rules` 1:1.
     */
    fun canUpdateEntityType(
        role: CloudBusinessRole,
        effectivePermissions: Set<String>,
        entityType: CloudRecordEntityType,
        isAtomicStockDelta: Boolean = false,
        stockMovementType: String = "",
        isSoftDelete: Boolean = false
    ): Boolean {
        if (isSoftDelete && entityType.isFinancialImmutable) return false
        if (role == CloudBusinessRole.OWNER) return true

        fun hasAny(vararg perms: MarkOsPermission): Boolean =
            perms.any { it.key in effectivePermissions }

        if (isAtomicStockDelta) {
            return when (entityType) {
                CloudRecordEntityType.PRODUCT,
                CloudRecordEntityType.PRODUCT_VARIANT,
                CloudRecordEntityType.PRODUCT_LOT -> {
                    val mv = stockMovementType.trim().uppercase(Locale.US)
                    if (mv in setOf("SALE", "RETURN", "RETURN_RESTOCK", "POS_CHECKOUT")) {
                        hasAny(
                            MarkOsPermission.CREATE_BILL,
                            MarkOsPermission.RESTOCK_RETURNED_ITEMS,
                            MarkOsPermission.MANAGE_STOCK,
                            MarkOsPermission.EDIT_PRODUCTS
                        )
                    } else {
                        hasAny(
                            MarkOsPermission.MANAGE_STOCK,
                            MarkOsPermission.EDIT_PRODUCTS,
                            MarkOsPermission.CREATE_PURCHASES
                        )
                    }
                }
                CloudRecordEntityType.RAW_MATERIAL -> hasAny(
                    MarkOsPermission.MANAGE_RAW_MATERIALS,
                    MarkOsPermission.MANAGE_STOCK
                )
                else -> false
            }
        }

        if (isSoftDelete) {
            return when (entityType) {
                CloudRecordEntityType.PRODUCT -> hasAny(MarkOsPermission.DELETE_ARCHIVE_PRODUCTS)
                CloudRecordEntityType.CATEGORY -> hasAny(MarkOsPermission.MANAGE_CATEGORIES)
                CloudRecordEntityType.PRODUCT_VARIANT -> hasAny(MarkOsPermission.MANAGE_VARIANTS)
                CloudRecordEntityType.WHOLESALE_TIER -> hasAny(MarkOsPermission.MANAGE_BULK_CUSTOMER_PRICING)
                CloudRecordEntityType.PRODUCT_PROMOTION -> hasAny(MarkOsPermission.MANAGE_PROMOTIONS)
                CloudRecordEntityType.RAW_MATERIAL -> hasAny(MarkOsPermission.MANAGE_RAW_MATERIALS)
                CloudRecordEntityType.EXPENSE_SUBCATEGORY -> hasAny(MarkOsPermission.DELETE_EXPENSES)
                else -> false
            }
        }

        return when (entityType) {
            CloudRecordEntityType.SETTINGS -> hasAny(
                MarkOsPermission.EDIT_BUSINESS_PROFILE,
                MarkOsPermission.EDIT_PRODUCT_GST_BILLING_SETTINGS
            )
            CloudRecordEntityType.CATEGORY -> hasAny(MarkOsPermission.MANAGE_CATEGORIES)
            CloudRecordEntityType.PRODUCT -> hasAny(
                MarkOsPermission.EDIT_PRODUCTS,
                MarkOsPermission.MANAGE_STOCK
            )
            CloudRecordEntityType.PRODUCT_VARIANT -> hasAny(
                MarkOsPermission.MANAGE_VARIANTS,
                MarkOsPermission.EDIT_PRODUCTS,
                MarkOsPermission.MANAGE_STOCK
            )
            CloudRecordEntityType.WHOLESALE_TIER -> hasAny(
                MarkOsPermission.MANAGE_BULK_CUSTOMER_PRICING,
                MarkOsPermission.EDIT_PRODUCTS
            )
            CloudRecordEntityType.PRODUCT_LOT -> hasAny(
                MarkOsPermission.EDIT_PRODUCTS,
                MarkOsPermission.MANAGE_STOCK,
                MarkOsPermission.CREATE_PURCHASES
            )
            CloudRecordEntityType.PRODUCT_PROMOTION -> hasAny(MarkOsPermission.MANAGE_PROMOTIONS)
            CloudRecordEntityType.RAW_MATERIAL -> hasAny(MarkOsPermission.MANAGE_RAW_MATERIALS)
            CloudRecordEntityType.CUSTOMER -> hasAny(
                MarkOsPermission.EDIT_CUSTOMERS,
                MarkOsPermission.ADD_CUSTOMERS,
                MarkOsPermission.CREATE_CREDIT_SALE,
                MarkOsPermission.RECORD_CUSTOMER_PAYMENT,
                MarkOsPermission.MANAGE_LOYALTY
            )
            CloudRecordEntityType.SALE -> hasAny(
                MarkOsPermission.CREATE_BILL,
                MarkOsPermission.CREATE_SALES_RETURN,
                MarkOsPermission.ISSUE_REFUND
            )
            CloudRecordEntityType.EXPENSE_VENDOR -> hasAny(MarkOsPermission.MANAGE_SUPPLIERS)
            CloudRecordEntityType.EXPENSE_SUBCATEGORY -> hasAny(MarkOsPermission.EDIT_EXPENSES)
            CloudRecordEntityType.PURCHASE -> hasAny(
                MarkOsPermission.EDIT_PURCHASES,
                MarkOsPermission.RECORD_SUPPLIER_PAYMENT
            )
            CloudRecordEntityType.EXPENSE -> hasAny(
                MarkOsPermission.EDIT_EXPENSES,
                MarkOsPermission.RECORD_EXPENSE_PAYMENTS
            )
            CloudRecordEntityType.VENDOR_CREDIT -> hasAny(
                MarkOsPermission.MANAGE_VENDOR_CREDITS_NOTES,
                MarkOsPermission.RECORD_SUPPLIER_PAYMENT
            )
            CloudRecordEntityType.STAFF -> hasAny(
                MarkOsPermission.ADD_EDIT_OPERATIONAL_STAFF,
                MarkOsPermission.MANAGE_STAFF_ATTENDANCE
            )
            CloudRecordEntityType.STAFF_ATTENDANCE -> hasAny(
                MarkOsPermission.MARK_OWN_ATTENDANCE,
                MarkOsPermission.MANAGE_STAFF_ATTENDANCE
            )
            CloudRecordEntityType.CASH_SESSION -> hasAny(
                MarkOsPermission.OPEN_CASH_SESSION,
                MarkOsPermission.RECORD_CASH_IN_OUT,
                MarkOsPermission.CLOSE_CASH_SESSION
            )
            CloudRecordEntityType.LOYALTY_SETTINGS -> hasAny(MarkOsPermission.EDIT_LOYALTY_SETTINGS)
            // Append-only ledger entities cannot be overwritten once created
            CloudRecordEntityType.INVENTORY_MOVEMENT,
            CloudRecordEntityType.EXPENSE_PAYMENT,
            CloudRecordEntityType.CREDIT_DEBIT_NOTE,
            CloudRecordEntityType.CUSTOMER_PAYMENT,
            CloudRecordEntityType.SALES_RETURN,
            CloudRecordEntityType.REFUND_RECORD,
            CloudRecordEntityType.STAFF_PAYROLL,
            CloudRecordEntityType.CASH_MOVEMENT,
            CloudRecordEntityType.LOYALTY_TRANSACTION -> false
        }
    }

    /**
     * Maps each of the 14 report identifiers in `ReportsScreen` to its dedicated report permission.
     */
    fun permissionForReportId(reportId: String): MarkOsPermission = when (reportId) {
        "fast_slow_moving" -> MarkOsPermission.VIEW_REPORT_FAST_SLOW_MOVING
        "stock_summary" -> MarkOsPermission.VIEW_REPORT_STOCK_SUMMARY
        "sale_summary" -> MarkOsPermission.VIEW_REPORT_SALE_SUMMARY
        "profit_and_loss" -> MarkOsPermission.VIEW_REPORT_PROFIT_AND_LOSS
        "running_balance" -> MarkOsPermission.VIEW_REPORT_RUNNING_BALANCE
        "purchase_report" -> MarkOsPermission.VIEW_REPORT_PURCHASE_REPORT
        "gstr_1" -> MarkOsPermission.VIEW_REPORT_GSTR_1
        "gstr_2" -> MarkOsPermission.VIEW_REPORT_GSTR_2
        "gstr_3b" -> MarkOsPermission.VIEW_REPORT_GSTR_3B
        "balance_sheet" -> MarkOsPermission.VIEW_REPORT_BALANCE_SHEET
        "payment_insights" -> MarkOsPermission.VIEW_REPORT_PAYMENT_INSIGHTS
        "credit_udhaar_ledger" -> MarkOsPermission.VIEW_REPORT_CREDIT_UDHAAR
        "expense_analytics" -> MarkOsPermission.VIEW_REPORT_EXPENSE_ANALYTICS
        "staff_attendance_payroll" -> MarkOsPermission.VIEW_REPORT_STAFF_PAYROLL
        else -> MarkOsPermission.VIEW_OWN_REPORTS
    }

    const val GRANULAR_MARKER = "__GRANULAR_V1__"
    private val LEGACY_FOUR_KEYS = setOf(
        "CREATE_BILL",
        "MANAGE_LOYALTY",
        "VIEW_OWN_REPORTS",
        "MANAGE_STOCK"
    )
}
