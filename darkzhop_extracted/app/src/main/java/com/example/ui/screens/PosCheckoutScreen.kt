package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Cake
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalAtm
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Wallet
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CartItem
import com.example.data.model.CategoryEntity
import com.example.data.model.ProductEntity
import com.example.data.util.CurrencyFormatter
import com.example.ui.components.BarcodeScannerModal
import com.example.ui.components.CategoryOptionsBottomSheet
import com.example.ui.components.GridColumnToggleButton
import com.example.ui.components.RenameCategoryDialog
import com.example.ui.components.ReorderCategoriesModalSheet
import com.example.ui.components.ThermalReceiptDialog
import com.example.ui.screens.billing.BillCompletionDialog
import com.example.ui.screens.billing.BillCompletionResult
import com.example.ui.screens.billing.UnifiedCheckoutScreen
import com.example.ui.screens.catalog.BrandIndigo
import com.example.ui.screens.catalog.BrandIndigoDark
import com.example.ui.screens.catalog.BrandIndigoLight
import com.example.ui.screens.catalog.CardBorderColor
import com.example.ui.screens.catalog.DarkText
import com.example.ui.screens.catalog.GrayText
import com.example.ui.screens.catalog.MintGreenBg
import com.example.ui.screens.catalog.MintGreenText
import com.example.ui.screens.catalog.AmberWarningText
import com.example.ui.screens.catalog.ProductGraphicBox
import com.example.ui.screens.catalog.RedDangerText
import com.example.ui.viewmodel.OrderCourseRow
import com.example.ui.viewmodel.PosViewModel

val PrimaryBlue = Color(0xFF4F46E5) // BrandIndigo from Catalogue design
val PrimaryBlueLight = Color(0xFFEEF2FF)
val PrimaryBlueBorder = Color(0xFFC7D2FE)

/**
 * Redesigned Billing / New Bill product-selection screen strictly adhering to the reference image:
 *
 * 1. Top Area:
 *    - New Bill header with Store name (e.g. Raja Cafe)
 *    - Top right actions: Theme switch, Notification bell with red badge, Cashier avatar [R] Admin v
 *    - Order mode selector [ 🍽️ Dine In v ], Table selector [ 📋 Table: T2 v ], and QR/Scanner button [ ⛶ ]
 *    - Rounded Search bar: "Search products, SKU, or category..." + Voice/Mic icon
 *    - Horizontal category filter chips: [ All ] [ Veg Starters ] [ Main Course ] [ Beverages ] [ Desserts ] [ Quick Bites ]
 *
 * 2. Product Grid & Card:
 *    - Compact 3-column grid for high density and easy browsing
 *    - Product image at the top with Favorite Heart in top-right corner
 *    - Small rounded-square "+" button INSIDE product image at BOTTOM-RIGHT (or stepper pill [ - 2 + ] when quantity > 0)
 *    - Product Name (bold)
 *    - Price & Unit (left) and Stock with colored status badge (right)
 *    - Compact metadata row: SKU (left) and Expiry date (right)
 *
 * 3. Sticky Bottom Cart Bar:
 *    - Your Cart (count) with shopping cart badge
 *    - Table / Order mode info (e.g. T2 • Dine In)
 *    - Prominent Total amount (e.g. ₹380.00)
 *    - View Cart -> action button opening the full bill checkout & payment modal
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosCheckoutScreen(
    viewModel: PosViewModel,
    modifier: Modifier = Modifier
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val categoryEntities by viewModel.categoryEntities.collectAsStateWithLifecycle()
    val allVariants by viewModel.productVariants.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val effectivePermissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()
    val canCreateBill = com.example.data.model.MarkOsPermission.CREATE_BILL.key in effectivePermissions
    val canCreateCreditSale = com.example.data.model.MarkOsPermission.CREATE_CREDIT_SALE.key in effectivePermissions
    val canApplyBillDiscount = com.example.data.model.MarkOsPermission.APPLY_BILL_DISCOUNT.key in effectivePermissions
    val canPrintShareInvoice = com.example.data.model.MarkOsPermission.PRINT_SHARE_INVOICE.key in effectivePermissions
    val checkoutState by viewModel.checkoutState.collectAsStateWithLifecycle()
    val showBarcodeScanner by viewModel.showBarcodeScanner.collectAsStateWithLifecycle()

    if (!canCreateBill) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFFF8FAFC))
                .padding(24.dp)
                .testTag("billing_access_restricted_view"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Billing Access Restricted",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                    Text(
                        text = "Your account does not currently have permission to create POS bills. Ask the business owner to enable Create Bill under Manage Staff.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayText,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    val orderRows by viewModel.orderRows.collectAsStateWithLifecycle()
    val activeRowId by viewModel.activeRowId.collectAsStateWithLifecycle()
    val orderType by viewModel.orderType.collectAsStateWithLifecycle()
    val selectedTable by viewModel.selectedTable.collectAsStateWithLifecycle()
    val showOnlyFavorites by viewModel.showOnlyFavorites.collectAsStateWithLifecycle()
    val posSearchQuery by viewModel.posSearchQuery.collectAsStateWithLifecycle()
    val selectedPosCategory by viewModel.selectedPosCategory.collectAsStateWithLifecycle()
    val selectedPosSubcategoryId by viewModel.selectedPosSubcategoryId.collectAsStateWithLifecycle()

    val currency = settings.currencySymbol

    // Grid layout columns preference (Default: 2 Columns, toggleable to 3 Columns)
    val context = LocalContext.current
    val sharedPrefs = remember(context) {
        context.getSharedPreferences("pos_billing_prefs", Context.MODE_PRIVATE)
    }
    var gridColumns by remember {
        mutableIntStateOf(sharedPrefs.getInt("billing_grid_columns", 2))
    }
    var showGridMenu by remember { mutableStateOf(false) }

    // Category Management Modals
    var categoryForOptions by remember { mutableStateOf<CategoryEntity?>(null) }
    var categoryToRename by remember { mutableStateOf<CategoryEntity?>(null) }
    var showReorderSheet by remember { mutableStateOf(false) }

    // Modals state
    var showPaymentModal by remember { mutableStateOf(false) }
    var showCartSheet by remember { mutableStateOf(false) }
    var showCustomProductDialog by remember { mutableStateOf(false) }
    var showRowNoteDialog by remember { mutableStateOf(false) }
    var activeItemForNote by remember { mutableStateOf<CartItem?>(null) }
    var activeRowNoteText by remember { mutableStateOf("") }

    // Dropdown menus
    var showOrderTypeMenu by remember { mutableStateOf(false) }
    var showTableMenu by remember { mutableStateOf(false) }

    // Order Management Slot Modals & Dialogs
    var showSlotOptionsModal by remember { mutableStateOf<OrderCourseRow?>(null) }
    var showSlotLockModal by remember { mutableStateOf(false) }
    var slotToRename by remember { mutableStateOf<OrderCourseRow?>(null) }
    var renameSlotText by remember { mutableStateOf("") }
    var slotToDelete by remember { mutableStateOf<OrderCourseRow?>(null) }
    var slotToClear by remember { mutableStateOf<OrderCourseRow?>(null) }
    var slotToMoveFrom by remember { mutableStateOf<OrderCourseRow?>(null) }
    var showAddSlotDialog by remember { mutableStateOf(false) }
    var newSlotNameText by remember { mutableStateOf("") }

    // Unified 5-Step / 6-Step Mobile Billing Workflow
    var isInCheckoutWorkflow by remember { mutableStateOf(false) }
    var billCompletionResult by remember { mutableStateOf<BillCompletionResult?>(null) }

    var showAddToLoyaltyDialog by remember { mutableStateOf(false) }
    var customerToAddToLoyalty by remember { mutableStateOf<Pair<String, String>?>(null) }
    var productForManualQty by remember { mutableStateOf<Pair<ProductEntity, Int>?>(null) }
    var productForVariantPicker by remember { mutableStateOf<ProductEntity?>(null) }
    var showQuickAddProductOverlay by remember { mutableStateOf(false) }
    var newlyQuickAddedProduct by remember { mutableStateOf<ProductEntity?>(null) }

    // Cashier Quick Add Product Overlay (preserves exact active cart, table/slot, and customer!)
    if (showQuickAddProductOverlay) {
        com.example.ui.screens.catalog.AddProductScreen(
            viewModel = viewModel,
            onNavigateBack = { showQuickAddProductOverlay = false },
            initialPrefillName = posSearchQuery.trim(),
            stayInCurrentScreen = true,
            onProductCreated = { createdProd ->
                viewModel.setPosSearchQuery("")
                newlyQuickAddedProduct = createdProd
            },
            modifier = modifier
        )
        return
    }

    if (isInCheckoutWorkflow) {
        val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
        val appliedVoucherCode by viewModel.appliedVoucherCode.collectAsStateWithLifecycle()
        val currentActiveSlot = orderRows.find { it.id == activeRowId } ?: orderRows.firstOrNull()
        UnifiedCheckoutScreen(
            cartItems = cart,
            settings = settings,
            tableName = currentActiveSlot?.label ?: selectedTable,
            allCustomers = allCustomers,
            currencySymbol = currency,
            onBackToProducts = { isInCheckoutWorkflow = false },
            onClearCart = { viewModel.clearActiveRow() },
            onQuantityChange = { prodId, delta ->
                if (delta != 0) {
                    viewModel.updateCartItemQuantity(prodId, delta)
                }
            },
            onSetQuantity = { prodId, targetQty ->
                viewModel.setCartItemQuantity(prodId, targetQty)
            },
            onRemoveItem = { prodId -> viewModel.removeCartItem(prodId) },
            onVariantQuantityChange = { prodId, varId, delta ->
                if (delta != 0) viewModel.updateCartItemQuantity(prodId, delta, varId)
            },
            onVariantSetQuantity = { prodId, varId, targetQty ->
                viewModel.setCartItemQuantity(prodId, targetQty, varId)
            },
            onVariantRemoveItem = { prodId, varId ->
                viewModel.removeCartItem(prodId, varId)
            },
            onCustomerChanged = { custId, custName ->
                viewModel.repriceCartForCustomer(custId, custName)
            },
            appliedVoucherCode = appliedVoucherCode,
            onApplyVoucherCode = { code -> viewModel.applyVoucherCode(code) },
            onClearVoucherCode = { viewModel.clearAppliedVoucher() },
            onCompleteAndPrint = { ordType, att, cName, cPhone, cId, payMethod, tendered, change, calc, note, splits ->
                val isCreditPayment = payMethod.equals("Credit", ignoreCase = true) ||
                    splits.any { it.method.name.contains("CREDIT", ignoreCase = true) }
                if (isCreditPayment && !canCreateCreditSale) {
                    viewModel.showCustomSnackbar("Access restricted: Create Credit Sale permission is disabled")
                    return@UnifiedCheckoutScreen
                }
                if (calc.overallDiscountTotal > 0.005 && !canApplyBillDiscount) {
                    viewModel.showCustomSnackbar("Access restricted: Apply Bill Discount permission is disabled")
                    return@UnifiedCheckoutScreen
                }
                if (calc.itemDiscountsTotal > 0.005 && com.example.data.model.MarkOsPermission.APPLY_ITEM_DISCOUNT.key !in effectivePermissions) {
                    viewModel.showCustomSnackbar("Access restricted: Apply Item Discount permission is disabled")
                    return@UnifiedCheckoutScreen
                }
                viewModel.processUnifiedCheckout(
                    orderType = ordType,
                    attendee = att,
                    customerName = cName,
                    customerPhone = cPhone,
                    customerId = cId,
                    paymentMethod = payMethod,
                    amountTendered = tendered,
                    changeGiven = change,
                    calculation = calc,
                    billNote = note,
                    splitAllocations = splits,
                    onResult = { result ->
                        billCompletionResult = result
                    }
                )
            },
            modifier = modifier
        )

        // Screen 6: Bill Completion / Printing dialog (Board L Screen 7)
        billCompletionResult?.let { result ->
            BillCompletionDialog(
                result = result,
                currencySymbol = currency,
                onNewBill = {
                    billCompletionResult = null
                    isInCheckoutWorkflow = false
                },
                onViewBill = {
                    billCompletionResult = null
                    isInCheckoutWorkflow = false
                    result.completedSale?.let { sale ->
                        viewModel.openReceiptDialog(sale)
                    }
                },
                onRetryPrint = {
                    if (!canPrintShareInvoice) {
                        viewModel.showCustomSnackbar("Access restricted: Print/Share Invoice permission is disabled")
                    } else {
                        result.completedSale?.let { sale ->
                            viewModel.printSaleReceipt(sale)
                        }
                    }
                },
                onDismiss = {
                    billCompletionResult = null
                    isInCheckoutWorkflow = false
                },
                onAddToLoyalty = {
                    customerToAddToLoyalty = Pair(result.customerName, result.customerPhone)
                    showAddToLoyaltyDialog = true
                }
            )
        }

        if (showAddToLoyaltyDialog) {
            com.example.ui.components.JoinLoyaltyProgramDialog(
                initialName = customerToAddToLoyalty?.first ?: "",
                initialPhone = customerToAddToLoyalty?.second ?: "",
                onDismiss = { showAddToLoyaltyDialog = false },
                onSaveCustomer = { name, phone, notes, _ ->
                    viewModel.enrollCustomerInLoyalty(name, phone, notes)
                    viewModel.showCustomSnackbar("Customer $name successfully enrolled in Loyalty Program!")
                    showAddToLoyaltyDialog = false
                }
            )
        }
        return
    }

    // Active row info
    val activeRow = orderRows.find { it.id == activeRowId } ?: orderRows.firstOrNull()

    // Canonical PARENT category options with stable IDs: All | Favorites | Parent Categories...
    val allCategoriesList = remember(categoryEntities, products) {
        val systemAll = CategoryEntity(id = "system_all", name = "All", sortOrder = -2, isSystem = true)
        val systemFav = CategoryEntity(id = "system_favorites", name = "Favorites", sortOrder = -1, isSystem = true)
        val businessCats = if (categoryEntities.isEmpty()) {
            val dbCats = products.map { it.category }.filter { it.isNotBlank() }.distinct()
            val base = if (dbCats.isEmpty()) {
                listOf("Beverages", "Desserts", "Main Course", "Starters")
            } else {
                dbCats
            }
            base.mapIndexed { idx, name ->
                CategoryEntity(id = "cat_${name.lowercase().replace(" ", "_")}", name = name, sortOrder = idx)
            }
        } else {
            categoryEntities.filterNot {
                it.isSubcategory ||
                    it.name.equals("All", ignoreCase = true) ||
                    it.name.equals("Favorites", ignoreCase = true)
            }
        }
        listOf(systemAll, systemFav) + businessCats
    }

    // Selected parent category entity and its child subcategories (for Conditional Vertical Subcategory Rail)
    val selectedParentEntity = remember(categoryEntities, selectedPosCategory) {
        if (selectedPosCategory.equals("All", ignoreCase = true) || selectedPosCategory.equals("Favorites", ignoreCase = true)) {
            null
        } else {
            categoryEntities.firstOrNull { !it.isSubcategory && it.name.equals(selectedPosCategory, ignoreCase = true) }
        }
    }
    val activeSubcategories = remember(categoryEntities, selectedParentEntity, settings.enableSubcategories) {
        if (!settings.enableSubcategories || selectedParentEntity == null) emptyList()
        else categoryEntities.filter { it.parentCategoryId == selectedParentEntity.id }.sortedBy { it.sortOrder }
    }
    val showSubcategoryRail = settings.enableSubcategories && posSearchQuery.isBlank() && activeSubcategories.isNotEmpty()

    val filteredProducts = remember(
        products,
        allVariants,
        posSearchQuery,
        selectedPosCategory,
        selectedParentEntity,
        selectedPosSubcategoryId
    ) {
        val cleanSearch = posSearchQuery.trim()
        products.filter { prod ->
            if (!prod.isActive) return@filter false
            if (cleanSearch.isNotBlank()) {
                // Global search across active products AND their variants regardless of active category/subcategory
                val matchesProd = prod.name.contains(cleanSearch, ignoreCase = true) ||
                    prod.sku.contains(cleanSearch, ignoreCase = true) ||
                    prod.barcode.contains(cleanSearch, ignoreCase = true) ||
                    prod.productCode.contains(cleanSearch, ignoreCase = true) ||
                    prod.brand.contains(cleanSearch, ignoreCase = true) ||
                    prod.category.contains(cleanSearch, ignoreCase = true) ||
                    prod.subcategoryName.contains(cleanSearch, ignoreCase = true)
                val matchesVariant = allVariants.any { v ->
                    v.productId == prod.id && v.isActive && (
                        v.variantName.contains(cleanSearch, ignoreCase = true) ||
                            v.barcode.equals(cleanSearch, ignoreCase = true) ||
                            v.sku.contains(cleanSearch, ignoreCase = true)
                        )
                }
                matchesProd || matchesVariant
            } else {
                val matchesCategory = when {
                    selectedPosCategory.equals("All", ignoreCase = true) -> true
                    selectedPosCategory.equals("Favorites", ignoreCase = true) -> prod.isFavorite
                    selectedParentEntity != null -> {
                        (prod.categoryId.isNotBlank() && prod.categoryId == selectedParentEntity.id) ||
                            prod.category.equals(selectedParentEntity.name, ignoreCase = true)
                    }
                    else -> prod.category.equals(selectedPosCategory, ignoreCase = true)
                }
                val matchesSubcategory = selectedPosSubcategoryId.isNullOrBlank() ||
                    prod.subcategoryId == selectedPosSubcategoryId
                matchesCategory && matchesSubcategory
            }
        }
    }

    // Financial calculations for active cart (uses resolved variant/wholesale pricing!)
    val subtotal = remember(cart) {
        cart.sumOf { it.totalPrice }
    }
    val totalCartItemCount = remember(cart) {
        cart.sumOf { it.quantity }
    }
    val discountAmount = checkoutState.discountAmount
    val discountedSubtotal = (subtotal - discountAmount).coerceAtLeast(0.0)
    val taxRate = settings.defaultTaxRate
    val taxAmount = remember(discountedSubtotal, taxRate) {
        discountedSubtotal * (taxRate / 100.0)
    }
    val totalAmount = remember(discountedSubtotal, taxAmount) {
        discountedSubtotal + taxAmount
    }

    // Map cart item quantities by product id (summed across variants for badge accuracy)
    val cartQtyMap = remember(cart) {
        cart.groupBy { it.product.id }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    fun onProductTapInBilling(product: ProductEntity) {
        val activeVars = allVariants.filter { it.productId == product.id && it.isActive }
        if (product.hasVariants && activeVars.isNotEmpty()) {
            productForVariantPicker = product
        } else {
            viewModel.addToCart(product)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFFAFAFC))
            .testTag("pos_checkout_screen")
    ) {
        val isWideScreen = maxWidth >= 760.dp

        if (isWideScreen) {
            // Side-by-side tablet layout
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Left Column (Product Grid & Controls)
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .background(Color.White, RoundedCornerShape(14.dp))
                        .border(BorderStroke(1.dp, Color(0xFFE2E8F0)), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    BillingTopControls(
                        posSearchQuery = posSearchQuery,
                        onSearchQueryChange = { viewModel.setPosSearchQuery(it) },
                        onScanBarcodeClick = { viewModel.setShowBarcodeScanner(true) },
                        categories = allCategoriesList,
                        selectedCategory = selectedPosCategory,
                        onCategorySelect = { cat ->
                            if (selectedPosCategory.equals(cat, ignoreCase = true) && cat.equals("Favorites", ignoreCase = true)) {
                                viewModel.setPosCategory("All")
                            } else {
                                viewModel.setPosCategory(cat)
                            }
                        },
                        onCategoryLongPress = { cat ->
                            categoryForOptions = cat
                        },
                        gridColumns = gridColumns,
                        onToggleGridColumns = {
                            gridColumns = if (gridColumns == 2) 3 else 2
                            sharedPrefs.edit().putInt("billing_grid_columns", gridColumns).apply()
                        },
                        orderRows = orderRows,
                        activeRowId = activeRowId,
                        activeCartCount = totalCartItemCount,
                        onSelectSlot = { viewModel.selectOrderRow(it) },
                        onAddSlot = { viewModel.addOrderSlot() },
                        onLongPressAddSlot = { showSlotLockModal = true },
                        onSlotOptions = { showSlotOptionsModal = it }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Product Grid (with Conditional Left Vertical Subcategory Rail when parent has subcategories)
                    Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        if (showSubcategoryRail) {
                            BillingVerticalSubcategoryRail(
                                subcategories = activeSubcategories,
                                selectedSubcategoryId = selectedPosSubcategoryId,
                                onSelectSubcategory = { viewModel.setPosSubcategory(it) }
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(gridColumns),
                            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        ) {
                            items(filteredProducts, key = { it.id }) { product ->
                                val currentQty = cartQtyMap[product.id] ?: 0
                                val hasActiveVars = product.hasVariants && allVariants.any { it.productId == product.id && it.isActive }
                                PosBillingProductCard(
                                    product = product,
                                    currency = currency,
                                    currentQtyInCart = currentQty,
                                    onAddToCart = { onProductTapInBilling(product) },
                                    onQuantityChange = { delta ->
                                        if (hasActiveVars && delta > 0) {
                                            productForVariantPicker = product
                                        } else {
                                            viewModel.updateCartItemQuantity(product.id, delta)
                                        }
                                    },
                                    onTapQuantity = { productForManualQty = product to currentQty },
                                    onToggleFavorite = { viewModel.toggleProductFavorite(product) },
                                    columns = gridColumns
                                )
                            }
                        }
                    }
                }

                // Right Column (Bill Table & Finalize Panel)
                Box(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                ) {
                    BillTableAndFinalizeSection(
                        activeRow = activeRow,
                        cart = cart,
                        currency = currency,
                        subtotal = subtotal,
                        discountAmount = discountAmount,
                        taxAmount = taxAmount,
                        taxRate = taxRate,
                        totalAmount = totalAmount,
                        onQuantityChange = { prodId, delta -> viewModel.updateCartItemQuantity(prodId, delta) },
                        onTapQuantity = { item -> productForManualQty = item.product to item.quantity },
                        onRemoveItem = { viewModel.removeCartItem(it) },
                        onEditItemNote = { activeItemForNote = it },
                        onEditRowNote = {
                            activeRowNoteText = activeRow?.note ?: ""
                            showRowNoteDialog = true
                        },
                        onClearRow = { viewModel.clearActiveRow() },
                        onMoveRow = {
                            val nextRow = orderRows.firstOrNull { it.id != activeRowId }?.id ?: "T3"
                            viewModel.moveActiveRowTo(nextRow)
                        },
                        onFinalizePay = { showPaymentModal = true },
                        onAddMoreItems = { /* Stay on grid */ }
                    )
                }
            }
        } else {
            // Mobile layout matching reference image
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                // Hierarchy: SEARCH -> CATEGORY FILTERS -> ORDER/TABLE SLOTS
                BillingTopControls(
                    posSearchQuery = posSearchQuery,
                    onSearchQueryChange = { viewModel.setPosSearchQuery(it) },
                    onScanBarcodeClick = { viewModel.setShowBarcodeScanner(true) },
                    categories = allCategoriesList,
                    selectedCategory = selectedPosCategory,
                    onCategorySelect = { cat ->
                        if (selectedPosCategory.equals(cat, ignoreCase = true) && cat.equals("Favorites", ignoreCase = true)) {
                            viewModel.setPosCategory("All")
                        } else {
                            viewModel.setPosCategory(cat)
                        }
                    },
                    onCategoryLongPress = { cat ->
                        categoryForOptions = cat
                    },
                    gridColumns = gridColumns,
                    onToggleGridColumns = {
                        gridColumns = if (gridColumns == 2) 3 else 2
                        sharedPrefs.edit().putInt("billing_grid_columns", gridColumns).apply()
                    },
                    orderRows = orderRows,
                    activeRowId = activeRowId,
                    activeCartCount = totalCartItemCount,
                    onSelectSlot = { viewModel.selectOrderRow(it) },
                    onAddSlot = { viewModel.addOrderSlot() },
                    onLongPressAddSlot = { showSlotLockModal = true },
                    onSlotOptions = { showSlotOptionsModal = it }
                )

                // 2. Main Product Grid (2 or 3 Column Layout)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    if (filteredProducts.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            val isFavoritesView = selectedPosCategory.equals("Favorites", ignoreCase = true)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (isFavoritesView) Icons.Default.FavoriteBorder else Icons.Default.Inventory2,
                                    contentDescription = null,
                                    tint = if (isFavoritesView) Color(0xFFE11D48) else GrayText,
                                    modifier = Modifier.size(48.dp)
                                )
                                Text(
                                    text = if (isFavoritesView) "No Favorite Products" else "No Products Found",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = DarkText
                                )
                                Text(
                                    text = if (isFavoritesView) {
                                        "Tap the heart icon on any product to mark it as a favorite"
                                    } else {
                                        "Try a different search term or category"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GrayText
                                )
                                if (settings.enableCashierQuickAdd && !isFavoritesView) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Button(
                                        onClick = { showQuickAddProductOverlay = true },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("billing_quick_add_product_button")
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (posSearchQuery.isNotBlank()) "Add '${posSearchQuery.trim()}'" else "Add New Product",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        val effectiveMobileCols = if (showSubcategoryRail) minOf(gridColumns, 2) else gridColumns
                        Row(modifier = Modifier.fillMaxSize()) {
                            // Conditional Vertical Subcategory Rail (ONLY when parent has child subcategories!)
                            if (showSubcategoryRail) {
                                BillingVerticalSubcategoryRail(
                                    subcategories = activeSubcategories,
                                    selectedSubcategoryId = selectedPosSubcategoryId,
                                    onSelectSubcategory = { viewModel.setPosSubcategory(it) }
                                )
                            }
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(effectiveMobileCols),
                                contentPadding = PaddingValues(
                                    start = if (showSubcategoryRail) 8.dp else if (effectiveMobileCols == 3) 12.dp else 16.dp,
                                    end = if (effectiveMobileCols == 3) 12.dp else 16.dp,
                                    top = 6.dp,
                                    bottom = 88.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(if (effectiveMobileCols == 3) 8.dp else 12.dp),
                                verticalArrangement = Arrangement.spacedBy(if (effectiveMobileCols == 3) 8.dp else 12.dp),
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            ) {
                                items(filteredProducts, key = { it.id }) { product ->
                                    val currentQty = cartQtyMap[product.id] ?: 0
                                    val hasActiveVars = product.hasVariants && allVariants.any { it.productId == product.id && it.isActive }
                                    PosBillingProductCard(
                                        product = product,
                                        currency = currency,
                                        currentQtyInCart = currentQty,
                                        onAddToCart = { onProductTapInBilling(product) },
                                        onQuantityChange = { delta ->
                                            if (hasActiveVars && delta > 0) {
                                                productForVariantPicker = product
                                            } else {
                                                viewModel.updateCartItemQuantity(product.id, delta)
                                            }
                                        },
                                        onTapQuantity = { productForManualQty = product to currentQty },
                                        onToggleFavorite = { viewModel.toggleProductFavorite(product) },
                                        columns = effectiveMobileCols
                                    )
                                }
                            }
                        }
                    }

                    // 3. Compact Sticky Cart Summary Bar (floating above bottom navigation)
                    if (totalCartItemCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .clickable { isInCheckoutWorkflow = true }
                                .testTag("sticky_cart_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Left: Cart Icon with Badge + Subtitle Info
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(end = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ShoppingCart,
                                            contentDescription = "Cart",
                                            tint = DarkText,
                                            modifier = Modifier.size(24.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .offset(x = 6.dp, y = (-6).dp)
                                                .size(18.dp)
                                                .clip(CircleShape)
                                                .background(PrimaryBlue),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$totalCartItemCount",
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }

                                    Column {
                                        Text(
                                            text = "$totalCartItemCount ${if (totalCartItemCount == 1) "item" else "items"} in Cart",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = DarkText
                                        )
                                        Text(
                                            text = "${activeRow?.label ?: "Table"} • $orderType",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                            color = GrayText
                                        )
                                    }
                                }

                                // Right: Total Price + View Cart Button
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "$currency%.2f".format(totalAmount),
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 16.sp),
                                        fontWeight = FontWeight.Bold,
                                        color = DarkText
                                    )

                                    Button(
                                        onClick = { isInCheckoutWorkflow = true },
                                        shape = RoundedCornerShape(20.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = PrimaryBlue,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                        modifier = Modifier
                                            .height(36.dp)
                                            .testTag("view_cart_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "View Cart",
                                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.sp),
                                                fontWeight = FontWeight.Bold
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Billing Variant Picker Dialog
    productForVariantPicker?.let { prod ->
        val prodVariants = remember(prod.id, allVariants) {
            allVariants.filter { it.productId == prod.id && it.isActive }
        }
        com.example.ui.screens.catalog.BillingVariantPickerDialog(
            product = prod,
            variants = prodVariants,
            currencySymbol = currency,
            allowOutOfStock = settings.allowOutOfStockBilling || prod.allowOutOfStockSale,
            onSelectVariant = { chosen ->
                viewModel.addToCart(prod, chosen)
                productForVariantPicker = null
            },
            onDismiss = { productForVariantPicker = null }
        )
    }

    // Post-Quick-Add Immediate Add-to-Cart Prompt (keeps exact active bill intact!)
    newlyQuickAddedProduct?.let { created ->
        AlertDialog(
            onDismissRequest = { newlyQuickAddedProduct = null },
            containerColor = Color.White,
            title = { Text("Product Added to Catalogue", fontWeight = FontWeight.Bold) },
            text = {
                Text("'${created.name}' is saved. Would you like to add 1 unit to the current bill?")
            },
            confirmButton = {
                Button(
                    onClick = {
                        onProductTapInBilling(created)
                        newlyQuickAddedProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    modifier = Modifier.testTag("quick_add_to_cart_confirm_btn")
                ) {
                    Text("Add to Bill (Qty 1)")
                }
            },
            dismissButton = {
                TextButton(onClick = { newlyQuickAddedProduct = null }) {
                    Text("Not Now")
                }
            }
        )
    }

    // Modal Bottom Sheet: Full Bill Review & Finalize
    if (showCartSheet) {
        val cartSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = cartSheetState,
            containerColor = Color.White,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.88f)
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Order Details (${activeRow?.id ?: "T2"})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = "$selectedTable • $orderType • $totalCartItemCount items",
                            style = MaterialTheme.typography.bodySmall,
                            color = GrayText
                        )
                    }
                    IconButton(onClick = { showCartSheet = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = Color(0xFFE2E8F0))

                Box(modifier = Modifier.weight(1f)) {
                    BillTableAndFinalizeSection(
                        activeRow = activeRow,
                        cart = cart,
                        currency = currency,
                        subtotal = subtotal,
                        discountAmount = discountAmount,
                        taxAmount = taxAmount,
                        taxRate = taxRate,
                        totalAmount = totalAmount,
                        onQuantityChange = { prodId, delta -> viewModel.updateCartItemQuantity(prodId, delta) },
                        onRemoveItem = { viewModel.removeCartItem(it) },
                        onEditItemNote = { activeItemForNote = it },
                        onEditRowNote = {
                            activeRowNoteText = activeRow?.note ?: ""
                            showRowNoteDialog = true
                        },
                        onClearRow = { viewModel.clearActiveRow() },
                        onMoveRow = {
                            val nextRow = orderRows.firstOrNull { it.id != activeRowId }?.id ?: "T3"
                            viewModel.moveActiveRowTo(nextRow)
                        },
                        onFinalizePay = {
                            showCartSheet = false
                            isInCheckoutWorkflow = true
                        },
                        onAddMoreItems = { showCartSheet = false }
                    )
                }
            }
        }
    }

    // Modal: Payment & Receipt Dialog
    if (showPaymentModal) {
        val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
        PaymentSummaryModal(
            totalAmount = totalAmount,
            subtotal = subtotal,
            discountAmount = discountAmount,
            taxAmount = taxAmount,
            currency = currency,
            checkoutState = checkoutState,
            customers = allCustomers,
            onCustomerSelect = { id, name, phone -> viewModel.setCheckoutCustomer(id, name, phone) },
            onPaymentMethodSelect = { viewModel.setCheckoutPaymentMethod(it) },
            onAmountTenderedChange = { viewModel.setAmountTenderedText(it) },
            onDismiss = { showPaymentModal = false },
            onConfirmPay = {
                viewModel.completeCheckout()
                showPaymentModal = false
            }
        )
    }

    // Modal: Thermal Receipt Dialog
    if (checkoutState.showReceiptDialog && checkoutState.completedSale != null) {
        ThermalReceiptDialog(
            saleWithItems = checkoutState.completedSale!!,
            settings = settings,
            onDismiss = { viewModel.dismissReceiptDialog() },
            onPrintOrShare = { viewModel.dismissReceiptDialog() }
        )
    }

    // Modal: Barcode Scanner (CameraX + ML Kit with absence-aware state machine & beep feedback)
    if (showBarcodeScanner) {
        BarcodeScannerModal(
            availableProducts = products,
            cartItems = cart,
            cartItemCount = cart.sumOf { it.quantity },
            mode = com.example.ui.components.BarcodeScannerMode.BILLING,
            enableSound = settings.enableSoundHaptics,
            enableVibration = settings.enableSoundHaptics,
            currencySymbol = currency,
            onBarcodeScanned = { code ->
                viewModel.handleBarcodeScan(code)
            },
            onBillingBarcodeScan = { code ->
                viewModel.handleBarcodeScanWithResult(code)
            },
            onAdjustCartQuantity = { prodId, delta ->
                viewModel.updateCartItemQuantity(prodId, delta)
            },
            onDismiss = { viewModel.setShowBarcodeScanner(false) },
            onViewCart = { viewModel.setShowBarcodeScanner(false) }
        )
    }

    // Dialog: Manual Cart Quantity Entry (POS-007)
    productForManualQty?.let { (targetProd, currentQty) ->
        com.example.ui.components.ManualQuantityDialog(
            productName = targetProd.name,
            currentQuantity = currentQty,
            unit = targetProd.unit,
            availableStock = viewModel.getEffectiveStock(targetProd),
            unitPrice = targetProd.sellingPrice,
            currencySymbol = currency,
            onConfirmQuantity = { newQty ->
                viewModel.setCartItemQuantity(targetProd.id, newQty)
            },
            onDismiss = { productForManualQty = null }
        )
    }

    // Dialog: Row Note
    if (showRowNoteDialog) {
        AlertDialog(
            onDismissRequest = { showRowNoteDialog = false },
            title = { Text("Row Note for ${activeRow?.id ?: "Table"}") },
            text = {
                OutlinedTextField(
                    value = activeRowNoteText,
                    onValueChange = { activeRowNoteText = it },
                    placeholder = { Text("e.g. Serve after 15 mins, extra spicy") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        activeRow?.id?.let { viewModel.setRowNote(it, activeRowNoteText) }
                        showRowNoteDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Save Note")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRowNoteDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Edit Item Note
    if (activeItemForNote != null) {
        var itemNoteText by remember { mutableStateOf(activeItemForNote?.itemNote ?: "") }
        AlertDialog(
            onDismissRequest = { activeItemForNote = null },
            title = { Text("Item Note: ${activeItemForNote?.product?.name}") },
            text = {
                OutlinedTextField(
                    value = itemNoteText,
                    onValueChange = { itemNoteText = it },
                    placeholder = { Text("e.g. Less spicy, no onion") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        activeItemForNote?.let { item ->
                            viewModel.updateCartItemDetails(
                                productId = item.product.id,
                                quantity = item.quantity,
                                discountPercent = item.customDiscountPercent,
                                itemNote = itemNoteText
                            )
                        }
                        activeItemForNote = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeItemForNote = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Add Custom Product
    if (showCustomProductDialog) {
        var customName by remember { mutableStateOf("") }
        var customPrice by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCustomProductDialog = false },
            title = { Text("Add Custom Product") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = customName,
                        onValueChange = { customName = it },
                        label = { Text("Product Name") },
                        placeholder = { Text("e.g. Special Mocktail") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customPrice,
                        onValueChange = { customPrice = it },
                        label = { Text("Price ($currency)") },
                        placeholder = { Text("e.g. 150") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val price = customPrice.toDoubleOrNull() ?: 0.0
                        if (customName.isNotBlank() && price > 0) {
                            viewModel.addCustomProduct(customName.trim(), price)
                            showCustomProductDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Add to Bill")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCustomProductDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal Bottom Sheet: Slot Options
    if (showSlotOptionsModal != null) {
        val targetSlot = showSlotOptionsModal!!
        val slotItemCount = targetSlot.items.sumOf { it.quantity }
        val slotTotal = targetSlot.items.sumOf { it.totalPrice }

        ModalBottomSheet(
            onDismissRequest = { showSlotOptionsModal = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFFEFF6FF),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.TableRestaurant,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Order Slot: ${targetSlot.label}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DarkText
                                )
                                if (targetSlot.isLocked) {
                                    Icon(
                                        imageVector = Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "$slotItemCount items • $currency%.2f".format(slotTotal),
                                style = MaterialTheme.typography.bodySmall,
                                color = GrayText
                            )
                        }
                    }

                    IconButton(onClick = { showSlotOptionsModal = null }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = GrayText)
                    }
                }

                HorizontalDivider(color = Color(0xFFE2E8F0))

                // Actions List
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // 1. Rename Slot
                    if (settings.allowRenamingSlots) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    slotToRename = targetSlot
                                    renameSlotText = targetSlot.label
                                    showSlotOptionsModal = null
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Edit, contentDescription = null, tint = Color(0xFF3B82F6))
                                Column {
                                    Text("Rename Slot", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkText)
                                    Text("Change name of this slot/table", style = MaterialTheme.typography.labelSmall, color = GrayText)
                                }
                            }
                        }
                    }

                    // 2. Lock / Unlock Slot
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.toggleSlotLock(targetSlot.id)
                                showSlotOptionsModal = null
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Icon(
                                imageVector = if (targetSlot.isLocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                contentDescription = null,
                                tint = if (targetSlot.isLocked) Color(0xFF10B981) else Color(0xFF3B82F6)
                            )
                            Column {
                                Text(
                                    text = if (targetSlot.isLocked) "Unlock Slot" else "Lock Slot",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = DarkText
                                )
                                Text(
                                    text = if (targetSlot.isLocked) "Allow modifying or clearing slot" else "Protect slot against accidental changes",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GrayText
                                )
                            }
                        }
                    }

                    // 3. Move / Transfer Items
                    if (slotItemCount > 0 && orderRows.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    slotToMoveFrom = targetSlot
                                    showSlotOptionsModal = null
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = Color(0xFF8B5CF6))
                                Column {
                                    Text("Transfer Items to Another Slot", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkText)
                                    Text("Move all items in this slot to another table/order", style = MaterialTheme.typography.labelSmall, color = GrayText)
                                }
                            }
                        }
                    }

                    // 4. Clear Items
                    if (slotItemCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    slotToClear = targetSlot
                                    showSlotOptionsModal = null
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = null, tint = Color(0xFFF59E0B))
                                Column {
                                    Text("Clear Slot Items", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = DarkText)
                                    Text("Remove all items from this order slot", style = MaterialTheme.typography.labelSmall, color = GrayText)
                                }
                            }
                        }
                    }

                    // 5. Delete Slot
                    if (settings.allowDeleteSlot && orderRows.size > 1) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    slotToDelete = targetSlot
                                    showSlotOptionsModal = null
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp, horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(imageVector = Icons.Default.DeleteOutline, contentDescription = null, tint = Color(0xFFEF4444))
                                Column {
                                    Text("Delete Slot", style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold), color = Color(0xFFEF4444))
                                    Text("Remove this order slot completely", style = MaterialTheme.typography.labelSmall, color = GrayText)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    // Dialog: Add Slot
    if (showAddSlotDialog) {
        AlertDialog(
            onDismissRequest = { showAddSlotDialog = false },
            title = { Text("Add Order Slot") },
            text = {
                OutlinedTextField(
                    value = newSlotNameText,
                    onValueChange = { newSlotNameText = it },
                    placeholder = { Text("e.g. Table ${orderRows.size + 1} or T${orderRows.size + 1}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addOrderSlot(newSlotNameText)
                        showAddSlotDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Add Slot")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddSlotDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Rename Slot
    if (slotToRename != null) {
        AlertDialog(
            onDismissRequest = { slotToRename = null },
            title = { Text("Rename Slot: ${slotToRename?.label}") },
            text = {
                OutlinedTextField(
                    value = renameSlotText,
                    onValueChange = { renameSlotText = it },
                    placeholder = { Text("Enter slot name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        slotToRename?.let { viewModel.renameOrderSlot(it.id, renameSlotText) }
                        slotToRename = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { slotToRename = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Transfer Items
    if (slotToMoveFrom != null) {
        val otherSlots = orderRows.filter { it.id != slotToMoveFrom?.id }
        AlertDialog(
            onDismissRequest = { slotToMoveFrom = null },
            title = { Text("Transfer Items from ${slotToMoveFrom?.label}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Select target slot to receive ${slotToMoveFrom?.items?.sumOf { it.quantity }} items:", style = MaterialTheme.typography.bodyMedium)
                    otherSlots.forEach { destSlot ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    slotToMoveFrom?.let { from ->
                                        viewModel.moveSlotItems(from.id, destSlot.id)
                                    }
                                    slotToMoveFrom = null
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(destSlot.label, fontWeight = FontWeight.Bold, color = DarkText)
                                Text("${destSlot.items.sumOf { it.quantity }} items", style = MaterialTheme.typography.labelSmall, color = GrayText)
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { slotToMoveFrom = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Clear Slot
    if (slotToClear != null) {
        AlertDialog(
            onDismissRequest = { slotToClear = null },
            title = { Text("Clear Items in ${slotToClear?.label}?") },
            text = { Text("All items in this slot will be removed.") },
            confirmButton = {
                Button(
                    onClick = {
                        slotToClear?.let { viewModel.clearSlotItems(it.id) }
                        slotToClear = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { slotToClear = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Dialog: Delete Slot Confirmation
    if (slotToDelete != null) {
        AlertDialog(
            onDismissRequest = { slotToDelete = null },
            title = { Text("Delete Slot: ${slotToDelete?.label}?") },
            text = { Text("Are you sure you want to delete this slot? Any items will be removed.") },
            confirmButton = {
                Button(
                    onClick = {
                        slotToDelete?.let { viewModel.deleteOrderSlot(it.id) }
                        slotToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444))
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { slotToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Modal Bottom Sheet: Slot Locking & Management
    if (showSlotLockModal) {
        ModalBottomSheet(
            onDismissRequest = { showSlotLockModal = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Slot Management & Locking",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = DarkText
                        )
                        Text(
                            text = "Lock slots so permanent tables remain active after billing",
                            style = MaterialTheme.typography.bodySmall,
                            color = GrayText
                        )
                    }
                    IconButton(onClick = { showSlotLockModal = false }) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = GrayText)
                    }
                }

                HorizontalDivider(color = Color(0xFFE2E8F0))

                // Quick Action: Lock / Unlock All Slots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { viewModel.lockAllSlots(true) },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Lock All", style = MaterialTheme.typography.labelMedium)
                    }

                    OutlinedButton(
                        onClick = { viewModel.lockAllSlots(false) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Unlock All", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Text(
                    text = "Individual Slots",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = DarkText
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(orderRows, key = { it.id }) { slot ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFF8FAFC),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = if (slot.isLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                                        contentDescription = null,
                                        tint = if (slot.isLocked) BrandIndigo else GrayText,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column {
                                        Text(
                                            text = slot.label,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                            color = DarkText
                                        )
                                        Text(
                                            text = if (slot.isLocked) "Permanent Table (Persists after payment)" else "Temporary Slot (Auto-removes after payment)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GrayText
                                        )
                                    }
                                }

                                Switch(
                                    checked = slot.isLocked,
                                    onCheckedChange = { viewModel.toggleSlotLock(slot.id) },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = Color.White,
                                        checkedTrackColor = BrandIndigo
                                    )
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }

    // Category Management Context Options & Dialogs for Billing
    categoryForOptions?.let { cat ->
        CategoryOptionsBottomSheet(
            category = cat,
            onDismiss = { categoryForOptions = null },
            onRenameClick = { target ->
                categoryToRename = target
            },
            onReorderClick = {
                showReorderSheet = true
            }
        )
    }

    categoryToRename?.let { cat ->
        RenameCategoryDialog(
            category = cat,
            existingCategories = categoryEntities.filterNot { it.isSubcategory },
            onDismiss = { categoryToRename = null },
            onConfirmRename = { newName ->
                viewModel.renameCategory(cat.id, cat.name, newName)
            }
        )
    }

    if (showReorderSheet) {
        ReorderCategoriesModalSheet(
            categories = categoryEntities.filterNot { it.isSubcategory },
            onDismiss = { showReorderSheet = false },
            onSaveOrder = { orderedIds ->
                viewModel.saveCategoryOrder(orderedIds)
            }
        )
    }
}

/**
 * Redesigned Clean, Compact Billing Top Controls combining the Catalogue layout language
 * with Order Management functionality.
 *
 * Screen Hierarchy:
 * 1. SEARCH BAR (with integrated Barcode Scanner on right, no mic, matches Catalogue design)
 * 2. CATEGORY FILTERS ([All] [♥ Favorites] [Beverages] [Desserts] [Main Course] ...)
 * 3. ORDER MANAGEMENT SLOTS ([T1] [T2] [T3] [+] without parent outer container)
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BillingTopControls(
    posSearchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onScanBarcodeClick: () -> Unit,
    categories: List<CategoryEntity>,
    selectedCategory: String,
    onCategorySelect: (String) -> Unit,
    onCategoryLongPress: (CategoryEntity) -> Unit,
    gridColumns: Int,
    onToggleGridColumns: () -> Unit,
    orderRows: List<OrderCourseRow>,
    activeRowId: String,
    activeCartCount: Int,
    onSelectSlot: (String) -> Unit,
    onAddSlot: () -> Unit,
    onLongPressAddSlot: () -> Unit,
    onSlotOptions: (OrderCourseRow) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // 1. Search Bar with embedded Barcode Scanner Icon on the Right
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp)
        ) {
            OutlinedTextField(
                value = posSearchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = {
                    Text(
                        text = "Search by name, SKU, or category",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp),
                        color = GrayText
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = GrayText,
                        modifier = Modifier.size(20.dp)
                    )
                },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(end = 4.dp)
                    ) {
                        if (posSearchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchQueryChange("") },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("clear_search_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Clear,
                                    contentDescription = "Clear search",
                                    tint = GrayText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        IconButton(
                            onClick = onScanBarcodeClick,
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("barcode_scanner_icon_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "Scan Barcode",
                                tint = BrandIndigo,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.White,
                    unfocusedContainerColor = Color.White,
                    focusedBorderColor = BrandIndigo,
                    unfocusedBorderColor = CardBorderColor
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("pos_product_search")
            )
        }

        // 2. Category Filter Chips (Single horizontal scrollable row with Favorites) & Grid Column Toggle Button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val haptic = LocalHapticFeedback.current

            LazyRow(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 16.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(categories, key = { it.id }) { cat ->
                    val isSelected = selectedCategory.equals(cat.name, ignoreCase = true)
                    val isFav = cat.name.equals("Favorites", ignoreCase = true)
                    val isSystem = cat.isSystem || cat.name.equals("All", ignoreCase = true) || isFav

                    val chipBackground = when {
                        isFav && isSelected -> Color(0xFFE11D48) // Solid vibrant rose/red fill when selected
                        isFav -> Color(0xFFFFF1F2)               // Soft pastel rose/pink background
                        isSelected -> BrandIndigo               // Selected category blue/indigo fill
                        else -> Color(0xFFF1F5F9)               // Unselected clean neutral
                    }

                    val chipBorder = when {
                        isFav && isSelected -> null
                        isFav -> BorderStroke(1.dp, Color(0xFFFECDD3)) // Delicate rose border
                        isSelected -> null
                        else -> BorderStroke(1.dp, Color(0xFFE2E8F0))
                    }

                    val chipTextColor = when {
                        isFav && isSelected -> Color.White
                        isFav -> Color(0xFFBE123C)              // Deep rose/crimson text
                        isSelected -> Color.White
                        else -> DarkText
                    }

                    val heartIconTint = when {
                        isSelected -> Color.White
                        else -> Color(0xFFE11D48)               // Vibrant red heart icon
                    }

                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = chipBackground,
                        border = chipBorder,
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .combinedClickable(
                                onClick = { onCategorySelect(cat.name) },
                                onLongClick = {
                                    if (!isSystem) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onCategoryLongPress(cat)
                                    }
                                }
                            )
                            .testTag("filter_category_${cat.name.lowercase().replace(" ", "_")}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (isFav) {
                                Icon(
                                    imageVector = Icons.Default.Favorite,
                                    contentDescription = "Favorites",
                                    tint = heartIconTint,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                            Text(
                                text = cat.name,
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                fontWeight = if (isSelected || isFav) FontWeight.Bold else FontWeight.Medium,
                                color = chipTextColor
                            )
                        }
                    }
                }
            }

            // Minimalist 4-square grid toggle button fixed at the far right
            GridColumnToggleButton(
                gridColumns = gridColumns,
                onToggle = onToggleGridColumns,
                modifier = Modifier.padding(end = 16.dp),
                testTag = "billing_grid_column_toggle"
            )
        }

        // 3. Order Management / Table Slots: [ T1 ] [ T2 ] [ T3 ] [ + ]
        // Directly on the background without any large outer box
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp, bottom = 2.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items(orderRows, key = { it.id }) { slot ->
                val isActive = slot.id == activeRowId
                val itemCount = if (isActive) activeCartCount else slot.items.sumOf { it.quantity }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isActive) BrandIndigo else Color.White,
                    border = BorderStroke(
                        1.dp,
                        if (isActive) BrandIndigoDark else CardBorderColor
                    ),
                    shadowElevation = if (isActive) 1.dp else 0.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = { onSelectSlot(slot.id) },
                            onLongClick = { onSlotOptions(slot) }
                        )
                        .testTag("order_slot_tab_${slot.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = slot.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 13.sp
                            ),
                            color = if (isActive) Color.White else DarkText
                        )

                        if (itemCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (isActive) Color.White.copy(alpha = 0.25f) else Color(0xFFEEF2FF),
                                modifier = Modifier.padding(start = 2.dp)
                            ) {
                                Text(
                                    text = "$itemCount",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isActive) Color.White else BrandIndigo,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.5.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Green ADD Button: [ + ]
            item {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFF10B981),
                    contentColor = Color.White,
                    shadowElevation = 0.5.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .combinedClickable(
                            onClick = onAddSlot,
                            onLongClick = onLongPressAddSlot
                        )
                        .testTag("add_order_slot_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add Slot",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Compact 3-Column Product Card strictly adhering to the reference:
 * - Product image at top
 * - Favorite heart icon on TOP-RIGHT of image
 * - Small rounded-square "+" button INSIDE image at BOTTOM-RIGHT (or stepper pill [ - 2 + ] when quantity > 0)
 * - Product Name (Bold)
 * - Price & Unit (Left) + Stock status pill (Right on same row)
 * - Metadata row: SKU (Left) + Expiry (Right)
 */
@Composable
fun PosBillingProductCard(
    product: ProductEntity,
    currency: String,
    currentQtyInCart: Int,
    onAddToCart: () -> Unit,
    onQuantityChange: (Int) -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier,
    columns: Int = 2,
    onTapQuantity: (() -> Unit)? = null
) {
    val isThreeColumn = columns >= 3
    val cardRadius = if (isThreeColumn) 10.dp else 12.dp
    val imageHeight = if (isThreeColumn) 82.dp else 96.dp

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cardRadius))
            .clickable { onAddToCart() }
            .testTag("billing_product_card_${product.id}"),
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            // 1. Product Image Area with Favorite Heart (top-right) and +/Stepper Button (bottom-right)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(imageHeight)
                    .clip(RoundedCornerShape(topStart = cardRadius, topEnd = cardRadius))
            ) {
                // Dish image or fallback artwork
                PosProductImageVisual(
                    product = product,
                    modifier = Modifier.fillMaxSize()
                )

                // Favorite Heart Button (Top-Right of image - clean floating heart)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                        .size(if (isThreeColumn) 24.dp else 28.dp)
                        .clip(CircleShape)
                        .clickable { onToggleFavorite() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (product.isFavorite) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                        contentDescription = if (product.isFavorite) "Favorited" else "Favorite",
                        tint = if (product.isFavorite) Color(0xFFE53935) else Color(0xFF8898AA),
                        modifier = Modifier.size(if (isThreeColumn) 16.dp else 18.dp)
                    )
                }

                // Small Rounded-Square "+" Button or Stepper Pill (Bottom of image overlay)
                AnimatedContent(
                    targetState = currentQtyInCart > 0,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(180)) + androidx.compose.animation.scaleIn(
                            initialScale = 0.8f,
                            animationSpec = tween(180),
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.9f, 0.9f)
                        )) togetherWith (fadeOut(animationSpec = tween(150)) + androidx.compose.animation.scaleOut(
                            targetScale = 0.8f,
                            animationSpec = tween(150),
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.9f, 0.9f)
                        ))
                    },
                    label = "billing_qty_overlay_${product.id}",
                    modifier = Modifier.fillMaxSize()
                ) { hasQty ->
                    if (hasQty) {
                        // Blue expanded stepper pill [ - qty + ]
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = PrimaryBlue,
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .fillMaxWidth(0.96f)
                                    .height(28.dp)
                                    .testTag("stepper_${product.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 3.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { onQuantityChange(-1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Remove,
                                            contentDescription = "Decrease",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable(enabled = onTapQuantity != null) { onTapQuantity?.invoke() }
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                            .testTag("qty_tap_${product.id}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$currentQtyInCart",
                                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 12.5.sp),
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White
                                        )
                                    }

                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(RoundedCornerShape(4.dp))
                                            .clickable { onQuantityChange(1) },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Increase",
                                            tint = Color.White,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        // Small white rounded-square button with blue + icon
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(end = 5.dp, bottom = 5.dp),
                            contentAlignment = Alignment.BottomEnd
                        ) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = Color.White,
                                border = BorderStroke(1.2.dp, PrimaryBlue),
                                shadowElevation = 2.dp,
                                modifier = Modifier
                                    .size(if (isThreeColumn) 26.dp else 28.dp)
                                    .clickable { onAddToCart() }
                                    .testTag("add_btn_${product.id}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Add,
                                        contentDescription = "Add to cart",
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(if (isThreeColumn) 15.dp else 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Below Image: Product Information Hierarchy (Left: Name & Price, Right: Unit & Stock below Unit)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = if (isThreeColumn) 5.dp else 6.dp,
                        vertical = if (isThreeColumn) 5.dp else 6.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (isThreeColumn) 2.dp else 2.5.dp)
            ) {
                // ROW 1: Product Name (Left) + Unit (Right)
                val formattedUnit = if (product.unit.isNotBlank()) {
                    val rawUnit = product.unit.trim()
                    if (rawUnit.matches(Regex("^\\d+.*"))) rawUnit else "1 $rawUnit"
                } else {
                    "1 pcs"
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = if (isThreeColumn) 11.5.sp else 12.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = DarkText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )

                    Spacer(modifier = Modifier.width(4.dp))

                    Text(
                        text = formattedUnit,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = if (isThreeColumn) 9.sp else 10.sp
                        ),
                        fontWeight = FontWeight.Medium,
                        color = GrayText,
                        maxLines = 1
                    )
                }

                // ROW 2: Selling Price (Left) + Stock badge directly BELOW Unit on the Right
                val formattedPrice = CurrencyFormatter.formatInr(product.sellingPrice, currency)
                val (stockTextColor, stockBgColor) = when {
                    product.stockQuantity <= 0 -> Pair(RedDangerText, Color(0xFFFEE2E2))
                    product.isLowStock -> Pair(AmberWarningText, Color(0xFFFEF3C7))
                    else -> Pair(MintGreenText, Color(0xFFDCFCE7))
                }

                val unitLabel = if (product.unit.isNotBlank()) {
                    val raw = product.unit.trim()
                    if (raw.matches(Regex("^1\\s+.*"))) raw.substring(1).trim() else raw
                } else "pcs"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formattedPrice,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = if (isThreeColumn) 11.5.sp else 12.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = DarkText,
                        maxLines = 1
                    )

                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = stockBgColor
                    ) {
                        Text(
                            text = if (isThreeColumn) "${product.stockQuantity} $unitLabel" else "Stock: ${product.stockQuantity} $unitLabel",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (isThreeColumn) 8.5.sp else 9.5.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = stockTextColor,
                            modifier = Modifier.padding(
                                horizontal = if (isThreeColumn) 3.5.dp else 4.dp,
                                vertical = 1.dp
                            )
                        )
                    }
                }

                // ROW 3: Expiry Date (ONLY if enabled and valid date exists)
                val cleanExp = product.expiryDate.trim()
                val hasValidExpiry = cleanExp.isNotBlank() && cleanExp != "-" &&
                    !cleanExp.equals("no expiry", ignoreCase = true) &&
                    !cleanExp.equals("n/a", ignoreCase = true) &&
                    !cleanExp.equals("none", ignoreCase = true) &&
                    !cleanExp.equals("null", ignoreCase = true)

                if (hasValidExpiry) {
                    val formattedExpiry = cleanExp
                        .removePrefix("Exp:")
                        .removePrefix("EXP:")
                        .removePrefix("exp:")
                        .removePrefix("Exp")
                        .removePrefix("EXP")
                        .removePrefix("exp")
                        .trim()

                    Text(
                        text = formattedExpiry,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = GrayText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/**
 * Dish photo or food artwork fallback
 */
@Composable
private fun PosProductImageVisual(
    product: ProductEntity,
    modifier: Modifier = Modifier
) {
    if (product.imageUrl.isNotBlank()) {
        AsyncImage(
            model = product.imageUrl,
            contentDescription = product.name,
            contentScale = ContentScale.Crop,
            modifier = modifier
        )
    } else {
        val lower = product.name.lowercase()
        val (bgGradient, icon) = when {
            lower.contains("salad") || lower.contains("fruit") -> {
                Pair(
                    listOf(Color(0xFFE8F5E9), Color(0xFFC8E6C9)),
                    Icons.Default.Fastfood
                )
            }
            lower.contains("pizza") -> {
                Pair(
                    listOf(Color(0xFFFFF3E0), Color(0xFFFFCC80)),
                    Icons.Default.LocalPizza
                )
            }
            lower.contains("soup") || lower.contains("curry") || lower.contains("special") -> {
                Pair(
                    listOf(Color(0xFFFFF8E1), Color(0xFFFFE082)),
                    Icons.Default.Restaurant
                )
            }
            lower.contains("pakoda") || lower.contains("manchurian") || lower.contains("papad") || lower.contains("tikka") -> {
                Pair(
                    listOf(Color(0xFFFFEBEE), Color(0xFFFFCDD2)),
                    Icons.Default.Fastfood
                )
            }
            lower.contains("cake") || lower.contains("dessert") || lower.contains("ice") -> {
                Pair(
                    listOf(Color(0xFFFCE4EC), Color(0xFFF8BBD0)),
                    Icons.Default.Cake
                )
            }
            lower.contains("coffee") || lower.contains("tea") || lower.contains("drink") || lower.contains("beverage") -> {
                Pair(
                    listOf(Color(0xFFEDE7F6), Color(0xFFD1C4E9)),
                    Icons.Default.LocalCafe
                )
            }
            else -> {
                Pair(
                    listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0)),
                    Icons.Default.Restaurant
                )
            }
        }

        Box(
            modifier = modifier.background(Brush.verticalGradient(bgGradient)),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = product.name,
                    tint = Color(0xFF475569),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

/**
 * Bill Table & Finalize Section (used in tablet side panel and mobile Cart Sheet)
 */
@Composable
private fun BillTableAndFinalizeSection(
    activeRow: OrderCourseRow?,
    cart: List<CartItem>,
    currency: String,
    subtotal: Double,
    discountAmount: Double,
    taxAmount: Double,
    taxRate: Double,
    totalAmount: Double,
    onQuantityChange: (Long, Int) -> Unit,
    onTapQuantity: ((CartItem) -> Unit)? = null,
    onRemoveItem: (Long) -> Unit,
    onEditItemNote: (CartItem) -> Unit,
    onEditRowNote: () -> Unit,
    onClearRow: () -> Unit,
    onMoveRow: () -> Unit,
    onFinalizePay: () -> Unit,
    onAddMoreItems: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White, RoundedCornerShape(12.dp))
            .border(BorderStroke(1.dp, CardBorderColor), RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Active Row Header & Note
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${activeRow?.id ?: "T2"} - ${activeRow?.label ?: "Main Course"}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )

            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFF1F5F9),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.clickable { onEditRowNote() }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Add note",
                        tint = GrayText,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = if (activeRow?.note?.isNotBlank() == true) activeRow.note else "Add row note",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = if (activeRow?.note?.isNotBlank() == true) PrimaryBlue else GrayText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Table Header: Item | Price | Qty | Amount | Note | Action
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color(0xFFF1F5F9),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Item",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = GrayText,
                    modifier = Modifier.weight(0.36f)
                )
                Text(
                    text = "Price",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = GrayText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.18f)
                )
                Text(
                    text = "Qty",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = GrayText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.20f)
                )
                Text(
                    text = "Amount",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = GrayText,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(0.18f)
                )
                Text(
                    text = "Action",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = GrayText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(0.14f)
                )
            }
        }

        // Items List
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (cart.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "No items in cart",
                            style = MaterialTheme.typography.bodyMedium,
                            color = GrayText
                        )
                        OutlinedButton(
                            onClick = onAddMoreItems,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, PrimaryBlueBorder)
                        ) {
                            Text("Select items from Menu", color = PrimaryBlue, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(cart, key = { it.product.id }) { item ->
                        BillTableRowItem(
                            item = item,
                            currency = currency,
                            onQuantityChange = { delta -> onQuantityChange(item.product.id, delta) },
                            onTapQuantity = { onTapQuantity?.invoke(item) },
                            onRemove = { onRemoveItem(item.product.id) },
                            onEditNote = { onEditItemNote(item) }
                        )
                    }
                }
            }
        }

        // Bill Summary Box: Subtotal, Tax, Discount, Total
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFFF8FAFC),
            border = BorderStroke(1.dp, CardBorderColor),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Subtotal",
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayText
                    )
                    Text(
                        text = "$currency%.2f".format(subtotal),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Tax (%.0f%%)".format(taxRate),
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayText
                    )
                    Text(
                        text = "$currency%.2f".format(taxAmount),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText
                    )
                }

                if (discountAmount > 0) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Discount",
                            style = MaterialTheme.typography.bodySmall,
                            color = MintGreenText
                        )
                        Text(
                            text = "- $currency%.2f".format(discountAmount),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MintGreenText
                        )
                    }
                }

                HorizontalDivider(color = Color(0xFFE2E8F0))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Total",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                    Text(
                        text = "$currency%.2f".format(totalAmount),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }
            }
        }

        // Action Buttons Row: Clear, Move, Finalize
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = Color(0xFFFEE2E2),
                modifier = Modifier
                    .weight(0.32f)
                    .clickable { onClearRow() }
                    .testTag("clear_row_button")
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Clear",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFDC2626)
                    )
                }
            }

            Button(
                onClick = onFinalizePay,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .weight(0.68f)
                    .testTag("finalize_pay_button")
            ) {
                Text(
                    text = "Proceed to Pay",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Individual Table Item Row
 */
@Composable
private fun BillTableRowItem(
    item: CartItem,
    currency: String,
    onQuantityChange: (Int) -> Unit,
    onRemove: () -> Unit,
    onEditNote: () -> Unit,
    onTapQuantity: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF8FAFC),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Item Name
            Column(modifier = Modifier.weight(0.36f)) {
                Text(
                    text = item.product.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = DarkText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.itemNote.isNotBlank()) {
                    Text(
                        text = item.itemNote,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = PrimaryBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Price
            Text(
                text = "$currency%.0f".format(item.product.sellingPrice),
                style = MaterialTheme.typography.bodySmall,
                color = DarkText,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(0.18f)
            )

            // Qty Stepper: [-] 1 [+]
            Row(
                modifier = Modifier.weight(0.20f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier.size(20.dp).clickable { onQuantityChange(-1) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Remove,
                            contentDescription = "Decrease",
                            tint = DarkText,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }

                Text(
                    text = "${item.quantity}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = PrimaryBlue,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable(enabled = onTapQuantity != null) { onTapQuantity?.invoke() }
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                        .testTag("bill_row_qty_tap_${item.product.id}")
                )

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    modifier = Modifier.size(20.dp).clickable { onQuantityChange(1) }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Increase",
                            tint = DarkText,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }

            // Amount
            Text(
                text = "$currency%.0f".format(item.product.sellingPrice * item.quantity),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Bold,
                color = DarkText,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.18f)
            )

            // Remove Action
            IconButton(
                onClick = onRemove,
                modifier = Modifier
                    .weight(0.14f)
                    .size(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = "Remove item",
                    tint = Color(0xFFEF4444),
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}

/**
 * Payment Summary Modal with Tender, Change calculation, and Receipt printing
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentSummaryModal(
    totalAmount: Double,
    subtotal: Double,
    discountAmount: Double,
    taxAmount: Double,
    currency: String,
    checkoutState: com.example.ui.viewmodel.CheckoutState,
    customers: List<com.example.data.model.CustomerEntity> = emptyList(),
    onCustomerSelect: (id: String, name: String, phone: String) -> Unit = { _, _, _ -> },
    onPaymentMethodSelect: (String) -> Unit,
    onAmountTenderedChange: (String) -> Unit,
    onDismiss: () -> Unit,
    onConfirmPay: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val amountTendered = checkoutState.amountTenderedText.toDoubleOrNull() ?: totalAmount
    val changeDue = (amountTendered - totalAmount).coerceAtLeast(0.0)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Payment Summary",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = DarkText
                )
                IconButton(onClick = onDismiss) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            // Payable Amount Hero
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFEFF6FF),
                border = BorderStroke(1.dp, PrimaryBlueBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total Payable Amount",
                            style = MaterialTheme.typography.labelMedium,
                            color = GrayText
                        )
                        Text(
                            text = "$currency%.2f".format(totalAmount),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                    }

                    if (discountAmount > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MintGreenBg
                        ) {
                            Text(
                                text = "Saved $currency%.2f".format(discountAmount),
                                color = MintGreenText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            // Payment Methods Grid
            Text(
                text = "Select Payment Method",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )

            val paymentMethods = listOf(
                Triple("CASH", "Cash", Icons.Default.LocalAtm),
                Triple("QR_UPI", "UPI / QR", Icons.Default.QrCode),
                Triple("CARD", "Card", Icons.Default.CreditCard),
                Triple("CREDIT", "Credit", Icons.Filled.ReceiptLong),
                Triple("SPLIT", "Split", Icons.Default.Wallet)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                paymentMethods.forEach { (id, label, icon) ->
                    val isSelected = checkoutState.selectedPaymentMethod == id
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) PrimaryBlue else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (isSelected) PrimaryBlue else Color(0xFFE2E8F0)),
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onPaymentMethodSelect(id) }
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = label,
                                tint = if (isSelected) Color.White else DarkText,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) Color.White else DarkText
                            )
                        }
                    }
                }
            }

            // Cash Tender & Change calculation if CASH
            if (checkoutState.selectedPaymentMethod == "CASH") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Amount Tendered (Cash Received)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText
                    )
                    OutlinedTextField(
                        value = checkoutState.amountTenderedText,
                        onValueChange = onAmountTenderedChange,
                        placeholder = { Text("$currency%.2f".format(totalAmount)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Change Due Display
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFF0FDF4),
                        border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Change Due to Customer:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MintGreenText
                            )
                            Text(
                                text = "$currency%.2f".format(changeDue),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MintGreenText
                            )
                        }
                    }
                }
            }

            // Customer Account selection if CREDIT
            if (checkoutState.selectedPaymentMethod == "CREDIT") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Customer Account (Credit / Khata)",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText
                    )

                    OutlinedTextField(
                        value = checkoutState.customerName,
                        onValueChange = { onCustomerSelect("", it, checkoutState.customerPhone) },
                        placeholder = { Text("Enter customer name") },
                        label = { Text("Customer Name *") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Person,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_checkout_credit_customer")
                    )

                    OutlinedTextField(
                        value = checkoutState.customerPhone,
                        onValueChange = { onCustomerSelect(checkoutState.customerId, checkoutState.customerName, it) },
                        placeholder = { Text("Mobile number (optional)") },
                        label = { Text("Customer Mobile") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Phone,
                                contentDescription = null,
                                tint = GrayText,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("input_checkout_credit_phone")
                    )

                    if (customers.isNotEmpty()) {
                        Text(
                            text = "Or choose existing customer:",
                            style = MaterialTheme.typography.labelSmall,
                            color = GrayText
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            items(customers.take(6)) { cust ->
                                val isSelected = checkoutState.customerId == cust.id || checkoutState.customerName.equals(cust.name, ignoreCase = true)
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) PrimaryBlue else Color(0xFFF1F5F9),
                                    border = BorderStroke(1.dp, if (isSelected) PrimaryBlue else Color(0xFFE2E8F0)),
                                    modifier = Modifier.clickable {
                                        onCustomerSelect(cust.id, cust.name, cust.phone)
                                    }
                                ) {
                                    Text(
                                        text = cust.name,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSelected) Color.White else DarkText,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFFFEF3C7),
                        border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ReceiptLong,
                                contentDescription = null,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (checkoutState.customerName.isNotBlank())
                                    "Bill of $currency%.2f will be added to ${checkoutState.customerName}'s Credit Report".format(totalAmount)
                                else
                                    "Enter customer name to add this bill to their credit report",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF92400E)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Confirm Payment Button
            Button(
                onClick = onConfirmPay,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrimaryBlue,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("confirm_payment_print_button")
            ) {
                Text(
                    text = "Confirm Payment & Print Receipt",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Conditional Left Vertical Subcategory Rail for Billing.
 * Rendered ONLY when Product Settings -> Enable Subcategories is ON and the active
 * parent category has at least one child subcategory. Disappears completely with zero
 * reserved width otherwise.
 */
@Composable
private fun BillingVerticalSubcategoryRail(
    subcategories: List<CategoryEntity>,
    selectedSubcategoryId: String?,
    onSelectSubcategory: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .width(84.dp)
            .fillMaxHeight()
            .testTag("billing_subcategory_rail"),
        color = Color(0xFFF8FAFC),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            item(key = "subcat_all") {
                val isSelected = selectedSubcategoryId.isNullOrBlank()
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) PrimaryBlue else Color.White,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) PrimaryBlue else Color(0xFFE2E8F0)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onSelectSubcategory(null) }
                        .testTag("billing_subcat_all")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else DarkText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            items(subcategories, key = { it.id }) { sub ->
                val isSelected = selectedSubcategoryId == sub.id
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) PrimaryBlue else Color.White,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) PrimaryBlue else Color(0xFFE2E8F0)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable { onSelectSubcategory(sub.id) }
                        .testTag("billing_subcat_${sub.id}")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = sub.name,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.5.sp),
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            color = if (isSelected) Color.White else DarkText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

