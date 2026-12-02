package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.DisposableEffect
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MeetingRoom
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.TableRestaurant
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Chat
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.WarningAmber
import com.example.service.LowStockNotificationHelper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.hardware.PaperWidth
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.PosViewModel

// Color palette exactly matching the reference design
private val PageBackground = Color(0xFFF8FAFC)
private val CardBg = Color(0xFFFFFFFF)
private val CardBorderColor = Color(0xFFF1F5F9)
private val PrimaryTextColor = Color(0xFF0F172A)
private val SecondaryTextColor = Color(0xFF64748B)
private val ChevronColor = Color(0xFF94A3B8)

private val AvatarBg = Color(0xFFEDE9FE)
private val AvatarText = Color(0xFF7C3AED)

private val PurpleIconColor = Color(0xFF8B5CF6)
private val WhatsAppGreenColor = Color(0xFF22C55E)
private val MarketingBlueColor = Color(0xFF3B82F6)
private val GoogleRedColor = Color(0xFFEA4335)
private val SyncCloudBlue = Color(0xFF0284C7)
private val StaffCoralRed = Color(0xFFF43F5E)
private val LogoutOrange = Color(0xFFF97316)
private val CrownGoldColor = Color(0xFFF59E0B)

private val PremiumBannerBg = Color(0xFFFFFBEB)
private val PremiumBannerBorder = Color(0xFFFDE68A)
private val PremiumBannerText = Color(0xFF1E293B)
private val PremiumBannerSubtitle = Color(0xFF78716C)
private val PremiumChevron = Color(0xFFB45309)

private enum class SettingsSubNavigation {
    MAIN_PROFILE,
    STORE_SETTINGS,
    PRODUCT_SETTINGS,
    INVENTORY_SETTINGS,
    ORDER_MANAGEMENT_SETTINGS,
    LOYALTY_PROGRAM,
    TAX_SETTINGS,
    APP_CUSTOMIZATION,
    LANGUAGE_CURRENCY,
    SUPPLIERS,
    SYNC_AND_DEVICES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: PosViewModel,
    modifier: Modifier = Modifier,
    cloudViewModel: com.example.ui.viewmodel.CloudConnectionViewModel? = null,
    onBack: () -> Unit = {},
    onReplayLaunchAnimation: (() -> Unit)? = null,
    openSyncAndDevicesDirectly: Boolean = false,
    onConsumedDirectSyncNavigation: () -> Unit = {},
    onConfirmLogout: (() -> Unit)? = null
) {
    val activityContext = LocalContext.current
    val resolvedCloudViewModel: com.example.ui.viewmodel.CloudConnectionViewModel = cloudViewModel
        ?: androidx.lifecycle.viewmodel.compose.viewModel(
            factory = remember(activityContext) {
                com.example.ui.viewmodel.CloudConnectionViewModel.provideFactory(
                    activityContext.applicationContext
                )
            }
        )
    val cloudUiState by resolvedCloudViewModel.uiState.collectAsStateWithLifecycle()
    val cloudSyncEnabled by resolvedCloudViewModel.syncPreferenceEnabled.collectAsStateWithLifecycle()

    val currentSettings by viewModel.settings.collectAsStateWithLifecycle()
    val effectivePermissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()
    val configuredStaff by viewModel.configuredStaff.collectAsStateWithLifecycle()
    val expenseVendors by viewModel.expenseVendors.collectAsStateWithLifecycle()

    fun requirePerm(vararg perms: com.example.data.model.MarkOsPermission, label: String, onAllowed: () -> Unit) {
        if (cloudUiState.isOwnerOfActiveBusiness || perms.any { it.key in effectivePermissions }) {
            onAllowed()
        } else {
            viewModel.showCustomSnackbar("Access restricted: $label permission is disabled by owner")
        }
    }

    var currentNav by remember {
        mutableStateOf(
            if (openSyncAndDevicesDirectly) SettingsSubNavigation.SYNC_AND_DEVICES
            else SettingsSubNavigation.MAIN_PROFILE
        )
    }
    androidx.compose.runtime.LaunchedEffect(openSyncAndDevicesDirectly) {
        if (openSyncAndDevicesDirectly) {
            currentNav = SettingsSubNavigation.SYNC_AND_DEVICES
            onConsumedDirectSyncNavigation()
        }
    }
    var returnNavForProductSettings by remember { mutableStateOf(SettingsSubNavigation.MAIN_PROFILE) }
    var returnNavForOrderManagement by remember { mutableStateOf(SettingsSubNavigation.MAIN_PROFILE) }

    val navigateBack: () -> Unit = {
        currentNav = when (currentNav) {
            SettingsSubNavigation.ORDER_MANAGEMENT_SETTINGS -> returnNavForOrderManagement
            SettingsSubNavigation.PRODUCT_SETTINGS -> returnNavForProductSettings
            SettingsSubNavigation.INVENTORY_SETTINGS -> SettingsSubNavigation.STORE_SETTINGS
            SettingsSubNavigation.STORE_SETTINGS,
            SettingsSubNavigation.LOYALTY_PROGRAM,
            SettingsSubNavigation.TAX_SETTINGS,
            SettingsSubNavigation.APP_CUSTOMIZATION,
            SettingsSubNavigation.LANGUAGE_CURRENCY,
            SettingsSubNavigation.SUPPLIERS,
            SettingsSubNavigation.SYNC_AND_DEVICES -> SettingsSubNavigation.MAIN_PROFILE
            SettingsSubNavigation.MAIN_PROFILE -> {
                onBack()
                SettingsSubNavigation.MAIN_PROFILE
            }
        }
    }

    BackHandler(enabled = currentNav != SettingsSubNavigation.MAIN_PROFILE) {
        navigateBack()
    }

    var multiDeviceSyncEnabled by remember { mutableStateOf(false) }

    // Modal dialog visibility states
    var showProfileEditModal by remember { mutableStateOf(false) }
    var showRegularCustomersModal by remember { mutableStateOf(false) }
    var showManageWhatsAppModal by remember { mutableStateOf(false) }
    var showWhatsAppMarketingModal by remember { mutableStateOf(false) }
    var showGoogleProfileModal by remember { mutableStateOf(false) }
    var showStaffModal by remember { mutableStateOf(false) }
    var showPrinterModal by remember { mutableStateOf(false) }
    var showCashDrawerModal by remember { mutableStateOf(false) }
    var showSyncDevicesModal by remember { mutableStateOf(false) }
    var showSupportModal by remember { mutableStateOf(false) }
    var showContactSupportModal by remember { mutableStateOf(false) }
    var showTermsPrivacyModal by remember { mutableStateOf(false) }
    var showAboutAppModal by remember { mutableStateOf(false) }
    var showOnlineStorePlannedModal by remember { mutableStateOf(false) }
    var showIntegrationsPlannedModal by remember { mutableStateOf(false) }
    var showPlanOverviewModal by remember { mutableStateOf(false) }
    var showMoreAccountToolsModal by remember { mutableStateOf(false) }
    var showLogoutModal by remember { mutableStateOf(false) }

    val allCustomersList by viewModel.allCustomers.collectAsStateWithLifecycle()
    var selectedCustomerForLoyalty by remember { mutableStateOf<com.example.data.model.CustomerEntity?>(null) }
    var showLoyaltyEnrollModal by remember { mutableStateOf(false) }

    val staffRolesMap = remember(configuredStaff) {
        configuredStaff.associate { it.displayName to it.role }
    }
    val resolvedRole = remember(currentSettings.cashierName, staffRolesMap) {
        com.example.ui.screens.account.AccountVersionHelper.resolveDisplayRole(
            cashierName = currentSettings.cashierName,
            staffRolesByName = staffRolesMap
        )
    }
    val appVersionLabel = remember {
        com.example.ui.screens.account.AccountVersionHelper.formattedAppVersion()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(com.example.ui.screens.account.AccountDesignTokens.PageBackground)
            .testTag("settings_screen")
    ) {
        // Show Back Top Bar ONLY on sub-screens; Account root shows clean left-aligned title without Back arrow
        if (currentNav != SettingsSubNavigation.MAIN_PROFILE) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = CardBg,
                shadowElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = navigateBack,
                        modifier = Modifier.testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = com.example.ui.screens.account.AccountDesignTokens.PrimaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Text(
                        text = when (currentNav) {
                            SettingsSubNavigation.ORDER_MANAGEMENT_SETTINGS -> "Billing & Checkout"
                            SettingsSubNavigation.PRODUCT_SETTINGS -> "Product Settings"
                            SettingsSubNavigation.INVENTORY_SETTINGS -> "Inventory Settings"
                            SettingsSubNavigation.STORE_SETTINGS -> "Store Settings"
                            SettingsSubNavigation.LOYALTY_PROGRAM -> "Loyalty Program"
                            SettingsSubNavigation.TAX_SETTINGS -> "Tax Settings"
                            SettingsSubNavigation.APP_CUSTOMIZATION -> "App Customization"
                            SettingsSubNavigation.LANGUAGE_CURRENCY -> "Language & Currency"
                            SettingsSubNavigation.SUPPLIERS -> "Suppliers"
                            SettingsSubNavigation.SYNC_AND_DEVICES -> com.example.ui.theme.LocalPosStrings.current.syncDevices
                            SettingsSubNavigation.MAIN_PROFILE -> "Account"
                        },
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = com.example.ui.screens.account.AccountDesignTokens.PrimaryText
                    )
                }
            }
        }

        // =========================================================================
        // Main Content: Switching based on current navigation
        // =========================================================================
        when (currentNav) {
            SettingsSubNavigation.MAIN_PROFILE -> {
                val cloudWorkspaceBadge = remember(cloudUiState) {
                    when {
                        cloudUiState.sessionMode == com.example.data.cloud.CloudAppSessionMode.LOCAL_ONLY -> "Local Mode"
                        cloudUiState.isSignedIn && cloudUiState.activeBusinessDisplayTitle.isNotBlank() -> {
                            val roleLabel = cloudUiState.activeRole?.name ?: "MEMBER"
                            "Cloud • ${cloudUiState.activeBusinessDisplayTitle} ($roleLabel)"
                        }
                        cloudUiState.isSignedIn -> "Cloud • Setup Workspace"
                        else -> null
                    }
                }
                com.example.ui.screens.account.AccountMainDashboard(
                    currentSettings = currentSettings,
                    resolvedRole = resolvedRole,
                    appVersionLabel = appVersionLabel,
                    onEditStoreProfile = {
                        requirePerm(com.example.data.model.MarkOsPermission.EDIT_BUSINESS_PROFILE, label = "Edit Business Profile") {
                            showProfileEditModal = true
                        }
                    },
                    onOpenStoreSettings = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.VIEW_BUSINESS_SETTINGS,
                            com.example.data.model.MarkOsPermission.EDIT_PRODUCT_GST_BILLING_SETTINGS,
                            label = "Business Settings"
                        ) {
                            currentNav = SettingsSubNavigation.STORE_SETTINGS
                        }
                    },
                    onOpenProductSettings = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.EDIT_PRODUCT_GST_BILLING_SETTINGS,
                            label = "Product & Billing Settings"
                        ) {
                            returnNavForProductSettings = SettingsSubNavigation.MAIN_PROFILE
                            currentNav = SettingsSubNavigation.PRODUCT_SETTINGS
                        }
                    },
                    onOpenTaxSettings = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.EDIT_PRODUCT_GST_BILLING_SETTINGS,
                            label = "GST & Tax Settings"
                        ) {
                            currentNav = SettingsSubNavigation.TAX_SETTINGS
                        }
                    },
                    onOpenBillingCheckout = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.EDIT_PRODUCT_GST_BILLING_SETTINGS,
                            label = "Billing & Checkout Settings"
                        ) {
                            returnNavForOrderManagement = SettingsSubNavigation.MAIN_PROFILE
                            currentNav = SettingsSubNavigation.ORDER_MANAGEMENT_SETTINGS
                        }
                    },
                    onOpenAppCustomization = { currentNav = SettingsSubNavigation.APP_CUSTOMIZATION },
                    onOpenLanguageCurrency = { currentNav = SettingsSubNavigation.LANGUAGE_CURRENCY },
                    onOpenMoreTools = { showMoreAccountToolsModal = true },
                    onOpenCustomers = {
                        requirePerm(com.example.data.model.MarkOsPermission.VIEW_CUSTOMERS, label = "Customers") {
                            showRegularCustomersModal = true
                        }
                    },
                    onOpenStaff = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.VIEW_OPERATIONAL_STAFF,
                            com.example.data.model.MarkOsPermission.ADD_EDIT_OPERATIONAL_STAFF,
                            label = "Manage Staff"
                        ) {
                            showStaffModal = true
                        }
                    },
                    onOpenSuppliers = {
                        requirePerm(com.example.data.model.MarkOsPermission.VIEW_SUPPLIERS, label = "Suppliers") {
                            currentNav = SettingsSubNavigation.SUPPLIERS
                        }
                    },
                    onOpenLoyalty = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.VIEW_LOYALTY,
                            com.example.data.model.MarkOsPermission.MANAGE_LOYALTY,
                            label = "Loyalty Program"
                        ) {
                            currentNav = SettingsSubNavigation.LOYALTY_PROGRAM
                        }
                    },
                    onOpenOnlineStorePlanned = { showOnlineStorePlannedModal = true },
                    onOpenManageWhatsApp = { showManageWhatsAppModal = true },
                    onOpenWhatsAppMarketing = { showWhatsAppMarketingModal = true },
                    onOpenGoogleBusiness = { showGoogleProfileModal = true },
                    onOpenPrinterSetup = { showPrinterModal = true },
                    onOpenCashDrawer = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.OPEN_CASH_SESSION,
                            com.example.data.model.MarkOsPermission.VIEW_CASH_DRAWER_HISTORY,
                            label = "Cash Drawer"
                        ) {
                            showCashDrawerModal = true
                        }
                    },
                    onOpenSyncDevices = { currentNav = SettingsSubNavigation.SYNC_AND_DEVICES },
                    onOpenIntegrationsPlanned = { showIntegrationsPlannedModal = true },
                    onOpenPlanOverview = { showPlanOverviewModal = true },
                    onOpenHelpTutorials = { showSupportModal = true },
                    onOpenContactSupport = { showContactSupportModal = true },
                    onOpenTermsPrivacy = { showTermsPrivacyModal = true },
                    onOpenAboutApp = { showAboutAppModal = true },
                    onOpenLogout = { showLogoutModal = true },
                    modifier = Modifier.weight(1f),
                    cloudWorkspaceBadge = cloudWorkspaceBadge,
                    onCloudWorkspaceBadgeClick = { currentNav = SettingsSubNavigation.SYNC_AND_DEVICES }
                )
            }

            SettingsSubNavigation.STORE_SETTINGS -> {
                StoreSettingsContent(
                    onOpenProductSettings = {
                        returnNavForProductSettings = SettingsSubNavigation.STORE_SETTINGS
                        currentNav = SettingsSubNavigation.PRODUCT_SETTINGS
                    },
                    onOpenInventory = { currentNav = SettingsSubNavigation.INVENTORY_SETTINGS },
                    onOpenOrderManagement = {
                        returnNavForOrderManagement = SettingsSubNavigation.STORE_SETTINGS
                        currentNav = SettingsSubNavigation.ORDER_MANAGEMENT_SETTINGS
                    },
                    onEditStoreProfile = { showProfileEditModal = true },
                    onOpenPrinter = { showPrinterModal = true }
                )
            }

            SettingsSubNavigation.PRODUCT_SETTINGS -> {
                com.example.ui.screens.catalog.ProductSettingsScreen(
                    settings = currentSettings,
                    onUpdateSettings = { transform -> viewModel.updateProductSettings(transform) },
                    onLoadDependencySummary = { cb -> viewModel.loadFeatureDependencySummary(cb) }
                )
            }

            SettingsSubNavigation.INVENTORY_SETTINGS -> {
                InventorySettingsContent(
                    currentSettings = currentSettings,
                    onToggleTrackProductStock = { viewModel.setTrackProductStock(it) },
                    onToggleEnableRawMaterial = { viewModel.setEnableRawMaterial(it) },
                    onToggleLowStockAlert = { viewModel.setLowStockAlertEnabled(it) },
                    onSetLowStockThreshold = { viewModel.setLowStockThreshold(it) },
                    onSendTestNotification = { viewModel.sendTestLowStockNotification() }
                )
            }

            SettingsSubNavigation.ORDER_MANAGEMENT_SETTINGS -> {
                val orderRows by viewModel.orderRows.collectAsStateWithLifecycle()
                OrderManagementSettingsContent(
                    currentSettings = currentSettings,
                    orderRows = orderRows,
                    onSaveSettings = { enabled, firstSlot, behaviour, allowRename, allowDelete, lockByDefault ->
                        viewModel.updateOrderManagementSettings(
                            enabled = enabled,
                            defaultFirstSlotName = firstSlot,
                            slotBehaviour = behaviour,
                            allowRenaming = allowRename,
                            allowDelete = allowDelete,
                            lockSlotsByDefault = lockByDefault
                        )
                    },
                    onAddSlot = { viewModel.addOrderSlot(it) },
                    onRenameSlot = { id, name -> viewModel.renameOrderSlot(id, name) },
                    onDeleteSlot = { viewModel.deleteOrderSlot(it) },
                    onToggleLock = { viewModel.toggleSlotLock(it) },
                    onResetSlots = { viewModel.resetOrderSlotsToDefault() }
                )
            }

            SettingsSubNavigation.LOYALTY_PROGRAM -> {
                LoyaltyProgramScreen(
                    viewModel = viewModel,
                    onBack = { currentNav = SettingsSubNavigation.MAIN_PROFILE }
                )
            }

            SettingsSubNavigation.TAX_SETTINGS -> {
                com.example.ui.screens.account.TaxSettingsSubScreen(
                    currentSettings = currentSettings,
                    onSave = { updated ->
                        viewModel.saveSettings(updated)
                        viewModel.showCustomSnackbar("Tax settings saved.")
                    }
                )
            }

            SettingsSubNavigation.APP_CUSTOMIZATION -> {
                com.example.ui.screens.account.AppCustomizationSubScreen(
                    currentSettings = currentSettings,
                    onSelectLanguage = { code ->
                        viewModel.updateStoreLanguage(code)
                    },
                    onSelectCurrencySymbol = { symbol ->
                        viewModel.saveSettings(currentSettings.copy(currencySymbol = symbol))
                        viewModel.showCustomSnackbar("Currency symbol updated to $symbol")
                    }
                )
            }

            SettingsSubNavigation.LANGUAGE_CURRENCY -> {
                com.example.ui.screens.account.LanguageCurrencySubScreen(
                    currentSettings = currentSettings,
                    onSelectLanguage = { code ->
                        viewModel.updateStoreLanguage(code)
                    },
                    onSelectCurrencySymbol = { symbol ->
                        viewModel.saveSettings(currentSettings.copy(currencySymbol = symbol))
                        viewModel.showCustomSnackbar("Currency symbol updated to $symbol")
                    }
                )
            }

            SettingsSubNavigation.SUPPLIERS -> {
                com.example.ui.screens.account.SuppliersSubScreen(
                    vendors = expenseVendors,
                    onAddVendor = { name, category, phone, gstin ->
                        viewModel.addExpenseVendor(
                            name = name,
                            defaultCategory = category,
                            phone = phone,
                            gstin = gstin
                        )
                    }
                )
            }

            SettingsSubNavigation.SYNC_AND_DEVICES -> {
                com.example.ui.screens.account.SyncAndDevicesScreen(
                    uiState = cloudUiState,
                    storeSettings = currentSettings,
                    syncPreferenceEnabled = cloudSyncEnabled,
                    onToggleSyncPreference = { enabled ->
                        resolvedCloudViewModel.setSyncPreferenceEnabled(enabled)
                        viewModel.showCustomSnackbar(
                            if (enabled) "Multi-device cloud sync enabled for active workspace."
                            else "Cloud sync paused on this device; changes queue locally."
                        )
                    },
                    onContinueWithGoogle = {
                        resolvedCloudViewModel.signInWithGoogle(activityContext)
                    },
                    onVerifyCloudDatabase = {
                        resolvedCloudViewModel.verifyCloudDatabaseConnection()
                    },
                    onRequestCreateOrUpdateProfile = {
                        resolvedCloudViewModel.requestProfileCreateOrUpdateConfirmation()
                    },
                    onConfirmCreateOrUpdateProfile = { langCode, displayName, privatePhone ->
                        resolvedCloudViewModel.confirmCreateOrUpdateUserProfile(
                            preferredLanguageCode = langCode,
                            displayNameOverride = displayName,
                            privatePhoneOverride = privatePhone
                        )
                    },
                    onDismissProfileConfirmDialog = {
                        resolvedCloudViewModel.dismissProfileCreateConfirmation()
                    },
                    onOpenRegisterBusiness = {
                        resolvedCloudViewModel.openBusinessRegistrationReview(currentSettings)
                    },
                    onDismissRegisterBusiness = {
                        resolvedCloudViewModel.dismissBusinessRegistrationReview()
                    },
                    onConfirmRegisterBusiness = { draft ->
                        resolvedCloudViewModel.confirmRegisterBusiness(draft, currentSettings.languageCode)
                    },
                    onSelectActiveBusiness = { businessId ->
                        resolvedCloudViewModel.selectActiveBusiness(businessId, currentSettings.languageCode)
                    },
                    onSelectActiveOutlet = { outletId ->
                        resolvedCloudViewModel.selectActiveOutlet(outletId, currentSettings.languageCode)
                    },
                    onRetryLastAction = {
                        resolvedCloudViewModel.retryLastAction()
                    },
                    onSignOut = {
                        if (onConfirmLogout != null) {
                            onConfirmLogout()
                        } else {
                            resolvedCloudViewModel.performFullLogout {
                                viewModel.resetActiveSessionForLogout()
                            }
                        }
                    },
                    onOpenLocalBackup = {
                        requirePerm(
                            com.example.data.model.MarkOsPermission.CREATE_OR_BACKUP_RESTORE_ADMIN,
                            label = "Backup & Restore"
                        ) {
                            showSupportModal = true
                        }
                    },
                    onRegisterSyntheticBusiness = {
                        resolvedCloudViewModel.registerSyntheticDevelopmentBusiness()
                    },
                    onConfigureDebugEmulator = { enabled, host, authPort, fsPort ->
                        resolvedCloudViewModel.configureDebugEmulator(enabled, host, authPort, fsPort)
                    },
                    modifier = Modifier.weight(1f),
                    onAcceptInvitation = { invitationId ->
                        resolvedCloudViewModel.acceptPendingInvitation(
                            invitationId = invitationId,
                            preferredLanguageCode = currentSettings.languageCode
                        )
                    },
                    onRefreshInvitations = {
                        resolvedCloudViewModel.refreshPendingInvitations()
                    },
                    onOpenTeamManagement = {
                        showStaffModal = true
                    },
                    onSyncNow = {
                        resolvedCloudViewModel.triggerManualSyncNow()
                    },
                    onRequestLocalToCloudImport = {
                        resolvedCloudViewModel.requestLocalToCloudImportPreview()
                    },
                    onDismissLocalToCloudImport = {
                        resolvedCloudViewModel.dismissLocalToCloudImportDialog()
                    },
                    onConfirmLocalToCloudImport = {
                        resolvedCloudViewModel.confirmExecuteLocalToCloudImport()
                    }
                )
            }
        }
    }

    // =========================================================================
    // MODALS & DIALOGS
    // =========================================================================

    // Modal 1: Edit Store & Terminal Profile
    if (showProfileEditModal) {
        StoreProfileEditDialog(
            currentSettings = currentSettings,
            onDismiss = { showProfileEditModal = false },
            onSave = { updated ->
                viewModel.saveSettings(updated)
                showProfileEditModal = false
                viewModel.showCustomSnackbar("Store profile details updated successfully")
            }
        )
    }

    // Modal 2: Regular Customers & Loyalty Search
    if (showRegularCustomersModal) {
        com.example.ui.components.CustomerSearchDialog(
            allCustomers = allCustomersList,
            onCustomerSelected = { customer ->
                selectedCustomerForLoyalty = customer
                showRegularCustomersModal = false
            },
            onAddNewCustomer = {
                showRegularCustomersModal = false
                showLoyaltyEnrollModal = true
            },
            onDismiss = { showRegularCustomersModal = false }
        )
    }

    if (showLoyaltyEnrollModal) {
        com.example.ui.components.JoinLoyaltyProgramDialog(
            onDismiss = { showLoyaltyEnrollModal = false },
            onSaveCustomer = { name, phone, notes, _ ->
                viewModel.enrollCustomerInLoyalty(name, phone, notes)
                showLoyaltyEnrollModal = false
                viewModel.showCustomSnackbar("Customer $name enrolled in Loyalty Program!")
            }
        )
    }

    selectedCustomerForLoyalty?.let { cust ->
        com.example.ui.screens.CustomerLoyaltyProfileDialog(
            customer = cust,
            viewModel = viewModel,
            onDismiss = { selectedCustomerForLoyalty = null }
        )
    }

    // Modal 3: Manage WhatsApp
    if (showManageWhatsAppModal) {
        ManageWhatsAppDialog(
            storePhone = currentSettings.storePhone,
            onDismiss = { showManageWhatsAppModal = false },
            onSendTest = {
                val target = currentSettings.storePhone.ifBlank { "your configured store number" }
                viewModel.showCustomSnackbar("Test WhatsApp receipt preview prepared for $target")
            }
        )
    }

    // Modal 4: WhatsApp Marketing
    if (showWhatsAppMarketingModal) {
        WhatsAppMarketingDialog(
            onDismiss = { showWhatsAppMarketingModal = false },
            onLaunchCampaign = { title ->
                viewModel.showCustomSnackbar("Campaign '$title' prepared for ${allCustomersList.size} customers.")
                showWhatsAppMarketingModal = false
            }
        )
    }

    // Modal 5: Google Business Profile
    if (showGoogleProfileModal) {
        GoogleProfileManagerDialog(
            storeName = currentSettings.storeName,
            onDismiss = { showGoogleProfileModal = false }
        )
    }

    // Modal 6: Manage Staff
    if (showStaffModal) {
        com.example.ui.components.ManageStaffDialog(
            viewModel = viewModel,
            onDismiss = { showStaffModal = false },
            cloudUiState = cloudUiState,
            cloudViewModel = resolvedCloudViewModel
        )
    }

    // Modal 7: Printer Setup
    if (showPrinterModal) {
        PrinterHardwareDialog(
            viewModel = viewModel,
            onDismiss = { showPrinterModal = false }
        )
    }

    // Modal 7B: Cash Drawer & Session
    if (showCashDrawerModal) {
        com.example.ui.components.CashDrawerManagementDialog(
            viewModel = viewModel,
            currencySymbol = currentSettings.currencySymbol,
            onDismiss = { showCashDrawerModal = false }
        )
    }

    // Modal 7C: Sync & Devices
    if (showSyncDevicesModal) {
        com.example.ui.screens.account.SyncAndDevicesDialog(
            syncPreferenceEnabled = cloudSyncEnabled,
            onToggleSyncPreference = { enabled ->
                resolvedCloudViewModel.setSyncPreferenceEnabled(enabled)
                viewModel.showCustomSnackbar(
                    if (enabled) "Multi-device cloud sync enabled."
                    else "Cloud sync paused on this device."
                )
            },
            onDismiss = { showSyncDevicesModal = false }
        )
    }

    // Modal 8: Help & Tutorials Center
    if (showSupportModal) {
        com.example.ui.components.HelpAndSupportCenterDialog(
            viewModel = viewModel,
            onStartGuidedTutorial = { step ->
                showSupportModal = false
                viewModel.startGuidedTutorial(step)
            },
            onDismiss = { showSupportModal = false }
        )
    }

    // Modal 8B: Contact Support (Honest — routes into built-in Feedback & Bug Report center)
    if (showContactSupportModal) {
        AlertDialog(
            onDismissRequest = { showContactSupportModal = false },
            title = { Text("Contact Support", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Text(
                    text = "Report a problem, submit feedback, or access encrypted local backups directly from the Help & Support Center.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = com.example.ui.screens.account.AccountDesignTokens.SecondaryText
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showContactSupportModal = false
                        showSupportModal = true
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.example.ui.screens.account.AccountDesignTokens.BrandIndigo
                    )
                ) {
                    Text("Open Support Center")
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactSupportModal = false }) { Text("Close") }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Modal 8C: Terms & Privacy Policy (Honest local-first summary)
    if (showTermsPrivacyModal) {
        AlertDialog(
            onDismissRequest = { showTermsPrivacyModal = false },
            title = { Text("Terms & Privacy Policy", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Your store products, invoices, expenses, staff records, and customer lists are stored locally on this device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = com.example.ui.screens.account.AccountDesignTokens.PrimaryText
                    )
                    Text(
                        text = "Use the encrypted backup tool inside Help & Tutorials to export or restore your store database safely.",
                        style = MaterialTheme.typography.bodySmall,
                        color = com.example.ui.screens.account.AccountDesignTokens.SecondaryText
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showTermsPrivacyModal = false }) { Text("Close") }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }

    // Modal 8D: About App (Dynamic version from BuildConfig)
    if (showAboutAppModal) {
        com.example.ui.screens.account.AboutAppDialog(
            appVersionLabel = appVersionLabel,
            onDismiss = { showAboutAppModal = false },
            onReplayLaunchAnimation = onReplayLaunchAnimation
        )
    }

    // Modal 8E: Online Store (Planned)
    if (showOnlineStorePlannedModal) {
        com.example.ui.screens.account.AccountPlannedFeatureDialog(
            title = "Online Store",
            summary = "An integrated online storefront and web order workflow is planned for a future release.",
            highlights = listOf(
                "Share your catalogue online with live product availability",
                "Receive customer pickup and delivery orders directly in POS",
                "Sync pricing and promotions automatically from Catalogue"
            ),
            onDismiss = { showOnlineStorePlannedModal = false }
        )
    }

    // Modal 8F: Apps & Integrations (Planned)
    if (showIntegrationsPlannedModal) {
        com.example.ui.screens.account.AccountPlannedFeatureDialog(
            title = "Apps & Integrations",
            summary = "External business service connectors are planned for upcoming releases.",
            highlights = listOf(
                "Accounting software exports and GST reconciliation",
                "Payment gateway and UPI settlement connectors",
                "Online delivery partner integrations"
            ),
            onDismiss = { showIntegrationsPlannedModal = false }
        )
    }

    // Modal 8G: Plan Overview (Honest — no fake Active status or fake expiry date)
    if (showPlanOverviewModal) {
        com.example.ui.screens.account.AccountPlannedFeatureDialog(
            title = "Mark OS Standard Plan",
            summary = "All core billing, catalogue, GST, inventory, and reporting features in this build are currently included.",
            highlights = listOf(
                "No paid subscription is active on this device",
                "Online storefront and cloud sync plans are planned for future releases"
            ),
            onDismiss = { showPlanOverviewModal = false }
        )
    }

    // Modal 8H: Secondary More Account Tools (preserves Quick Access, Loyalty Program, Online Store)
    if (showMoreAccountToolsModal) {
        com.example.ui.screens.account.MoreAccountToolsDialog(
            onDismiss = { showMoreAccountToolsModal = false },
            onOpenCustomers = { showRegularCustomersModal = true },
            onOpenStaff = { showStaffModal = true },
            onOpenProductSettings = {
                returnNavForProductSettings = SettingsSubNavigation.MAIN_PROFILE
                currentNav = SettingsSubNavigation.PRODUCT_SETTINGS
            },
            onOpenPrinterSetup = { showPrinterModal = true },
            onOpenLoyalty = { currentNav = SettingsSubNavigation.LOYALTY_PROGRAM },
            onOpenOnlineStorePlanned = { showOnlineStorePlannedModal = true }
        )
    }

    // Modal 9: Real Log Out Confirmation (fixes existing Account screen Logout button)
    if (showLogoutModal) {
        val signedInAccount = cloudUiState.authenticatedAccount
        val activeBizName = cloudUiState.activeBusiness?.displayName
            ?: cloudUiState.activeMembership?.businessDisplayName
        val pendingChanges = cloudUiState.pendingUnsyncedChangesCount

        AlertDialog(
            onDismissRequest = { if (!cloudUiState.isLoggingOut) showLogoutModal = false },
            title = {
                Text(
                    text = "Confirm Log Out",
                    fontWeight = FontWeight.Bold,
                    color = PrimaryTextColor
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (signedInAccount != null) {
                            val bizSuffix = activeBizName?.let { " ($it)" }.orEmpty()
                            "Sign out of ${signedInAccount.primaryIdentityLabel}$bizSuffix on this device? You will be returned to the sign-in screen."
                        } else {
                            "Exit the current local session for ${currentSettings.cashierName.ifBlank { "Owner" }} and return to the Mark OS sign-in screen?"
                        },
                        color = PrimaryTextColor,
                        fontSize = 14.sp
                    )

                    if (pendingChanges > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEF3C7),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A))
                        ) {
                            Text(
                                text = "$pendingChanges unsynchronized change(s) are still pending. Your local changes are preserved safely, but consider syncing before switching devices.",
                                fontSize = 12.5.sp,
                                color = Color(0xFF92400E),
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    } else {
                        Text(
                            text = if (signedInAccount != null) {
                                "Your cloud business records remain safe in Mark OS Cloud, and this device's active session will be cleared."
                            } else {
                                "Your local records stay safely stored on this device."
                            },
                            fontSize = 12.5.sp,
                            color = SecondaryTextColor
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showLogoutModal = false
                        currentNav = SettingsSubNavigation.MAIN_PROFILE
                        if (onConfirmLogout != null) {
                            onConfirmLogout()
                        } else {
                            resolvedCloudViewModel.performFullLogout {
                                viewModel.resetActiveSessionForLogout()
                            }
                        }
                    },
                    enabled = !cloudUiState.isLoggingOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = com.example.ui.screens.account.AccountDesignTokens.LogoutRed
                    ),
                    modifier = Modifier.testTag("confirm_logout_dialog_button")
                ) {
                    Text(
                        text = if (cloudUiState.isLoggingOut) "Signing Out..." else "Log Out",
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showLogoutModal = false },
                    enabled = !cloudUiState.isLoggingOut,
                    modifier = Modifier.testTag("cancel_logout_dialog_button")
                ) {
                    Text("Cancel")
                }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }
}

// =============================================================================
// Helper Component: Single Menu Row with Icon, Title, Optional Crown, and Chevron
// =============================================================================
@Composable
private fun ProfileMenuRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    hasCrown: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 15.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )

        Spacer(modifier = Modifier.width(14.dp))

        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            ),
            color = PrimaryTextColor,
            modifier = Modifier.weight(1f)
        )

        if (hasCrown) {
            // Gold crown badge 👑
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFEF3C7)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.WorkspacePremium,
                    contentDescription = "Premium Feature",
                    tint = CrownGoldColor,
                    modifier = Modifier.size(14.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = "Open",
            tint = ChevronColor,
            modifier = Modifier.size(22.dp)
        )
    }
}

// =============================================================================
// Dialog 1: Store & Terminal Profile Edit
// =============================================================================
@Composable
private fun StoreProfileEditDialog(
    currentSettings: com.example.data.model.StoreSettingsEntity,
    onDismiss: () -> Unit,
    onSave: (com.example.data.model.StoreSettingsEntity) -> Unit
) {
    var storeName by remember { mutableStateOf(currentSettings.storeName) }
    var storePhone by remember { mutableStateOf(currentSettings.storePhone) }
    var storeAddress by remember { mutableStateOf(currentSettings.storeAddress) }
    var storeEmail by remember { mutableStateOf(currentSettings.storeEmail) }
    var taxId by remember { mutableStateOf(currentSettings.taxId) }
    var cashierName by remember { mutableStateOf(currentSettings.cashierName) }
    var currencySymbol by remember { mutableStateOf(currentSettings.currencySymbol) }
    var defaultTaxRateText by remember { mutableStateOf(currentSettings.defaultTaxRate.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Edit Store Profile", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it },
                    label = { Text("Store / Business Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = storePhone,
                    onValueChange = { storePhone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = storeAddress,
                    onValueChange = { storeAddress = it },
                    label = { Text("Address") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = cashierName,
                        onValueChange = { cashierName = it },
                        label = { Text("Cashier") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = taxId,
                        onValueChange = { taxId = it },
                        label = { Text("Tax / GSTIN") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = defaultTaxRateText.toDoubleOrNull() ?: 5.0
                    onSave(
                        currentSettings.copy(
                            storeName = storeName,
                            storePhone = storePhone,
                            storeAddress = storeAddress,
                            storeEmail = storeEmail,
                            taxId = taxId,
                            cashierName = cashierName,
                            currencySymbol = currencySymbol,
                            defaultTaxRate = rate
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text("Save Changes", color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Dialog 2: Regular Customers
// =============================================================================
@Composable
private fun RegularCustomersDialog(
    customers: List<Triple<String, String, String>> = emptyList(),
    onDismiss: () -> Unit
) {

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Person, contentDescription = null, tint = PurpleIconColor)
                Text("Regular Customers", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Top loyal patrons & dining history:",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryTextColor
                )

                customers.forEach { (name, phone, meta) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        border = BorderStroke(1.dp, CardBorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFEDE9FE)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = name.first().toString(),
                                    fontWeight = FontWeight.Bold,
                                    color = PurpleIconColor
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = PrimaryTextColor)
                                Text(phone, fontSize = 12.sp, color = SecondaryTextColor)
                                Text(meta, fontSize = 11.sp, color = Color(0xFF059669), fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PurpleIconColor)
            ) {
                Text("Done", color = Color.White)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Dialog 3: Manage WhatsApp
// =============================================================================
@Composable
private fun ManageWhatsAppDialog(
    storePhone: String,
    onDismiss: () -> Unit,
    onSendTest: () -> Unit
) {
    var autoSendReceipts by remember { mutableStateOf(true) }
    var sendOrderUpdates by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Outlined.Chat, contentDescription = null, tint = WhatsAppGreenColor)
                Text("Manage WhatsApp", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(WhatsAppGreenColor))
                        Text(
                            text = "WhatsApp Business Connected: ${storePhone.ifBlank { "+91 8925624885" }}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                            color = Color(0xFF166534)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-send PDF Bill on Checkout", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Text("Sends instant digital thermal receipt link", fontSize = 11.5.sp, color = SecondaryTextColor)
                    }
                    Switch(checked = autoSendReceipts, onCheckedChange = { autoSendReceipts = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Order Ready Alerts (KDS)", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Text("Notify customer when order is plated", fontSize = 11.5.sp, color = SecondaryTextColor)
                    }
                    Switch(checked = sendOrderUpdates, onCheckedChange = { sendOrderUpdates = it })
                }

                OutlinedButton(
                    onClick = onSendTest,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.Send, contentDescription = null, tint = WhatsAppGreenColor, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send Sample Bill to WhatsApp", color = WhatsAppGreenColor, fontSize = 13.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = WhatsAppGreenColor)
            ) {
                Text("Close", color = Color.White)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Dialog 4: WhatsApp Marketing
// =============================================================================
@Composable
private fun WhatsAppMarketingDialog(
    onDismiss: () -> Unit,
    onLaunchCampaign: (String) -> Unit
) {
    val campaigns = remember {
        listOf(
            "Weekend 20% OFF Combo Feast" to "Send to 124 Regular Customers",
            "Happy Hours 1+1 Beverages (4 PM - 7 PM)" to "Send to All Dine-in Patrons",
            "Chef's New Starters Menu Launch" to "Send to Inactive Guests (30+ days)"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Campaign, contentDescription = null, tint = MarketingBlueColor)
                Text("WhatsApp Marketing", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Launch high-conversion festive & weekend broadcasts:",
                    style = MaterialTheme.typography.bodySmall,
                    color = SecondaryTextColor
                )

                campaigns.forEach { (title, audience) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        border = BorderStroke(1.dp, CardBorderColor)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = PrimaryTextColor)
                            Text(audience, fontSize = 12.sp, color = SecondaryTextColor)
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(
                                onClick = { onLaunchCampaign(title) },
                                shape = RoundedCornerShape(8.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MarketingBlueColor),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Launch Campaign", fontSize = 12.sp, color = Color.White)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Dialog 5: Google Profile Manager
// =============================================================================
@Composable
private fun GoogleProfileManagerDialog(
    storeName: String,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Language, contentDescription = null, tint = GoogleRedColor)
                Text("Google Profile Manager", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA))
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF059669), modifier = Modifier.size(16.dp))
                            Text("Google Business: Verified", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF991B1B))
                        }
                        Text(
                            text = "${storeName.ifBlank { "Foodie Restaurant" }} • ★ 4.8 / 5.0 (248 Google Reviews)",
                            fontSize = 12.sp,
                            color = PrimaryTextColor,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                    border = BorderStroke(1.dp, CardBorderColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.QrCode, contentDescription = null, tint = GoogleRedColor, modifier = Modifier.size(32.dp))
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Instant Review QR Code", fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                            Text("Print on receipts to boost 5-star ratings", fontSize = 11.5.sp, color = SecondaryTextColor)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = GoogleRedColor)
            ) {
                Text("Done", color = Color.White)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Dialog 6: Staff Management
// =============================================================================
@Composable
private fun StaffManagementDialog(
    staffEntries: List<Triple<String, String, String>> = emptyList(),
    onDismiss: () -> Unit
) {
    val staffList = staffEntries

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.People, contentDescription = null, tint = StaffCoralRed)
                Text("Manage Staff", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                staffList.forEach { (name, role, status) ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                        border = BorderStroke(1.dp, CardBorderColor)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFFFFE4E6)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = name.first().toString(),
                                    fontWeight = FontWeight.Bold,
                                    color = StaffCoralRed
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, color = PrimaryTextColor)
                                Text(role, fontSize = 12.sp, color = SecondaryTextColor)
                            }
                            Surface(
                                shape = RoundedCornerShape(100.dp),
                                color = if (status == "Active") Color(0xFFD1FAE5) else Color(0xFFFEF3C7)
                            ) {
                                Text(
                                    text = status,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (status == "Active") Color(0xFF065F46) else Color(0xFF92400E)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = StaffCoralRed)
            ) {
                Text("Close", color = Color.White)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Dialog 7: Printer Customization / Thermal Printer Hub (Matches Image Screen 5)
// =============================================================================
@Composable
private fun PrinterHardwareDialog(
    viewModel: PosViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val hardwareManager = remember { com.example.data.hardware.HardwareManager.getInstance(context) }
    val hardwareState by hardwareManager.state.collectAsStateWithLifecycle()

    DisposableEffect(Unit) {
        hardwareManager.refreshPeripherals()
        onDispose {
            viewModel.stopBluetoothDiscovery()
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.values.all { it }
        hardwareManager.refreshPeripherals()
        if (allGranted) {
            viewModel.startBluetoothDiscovery()
        }
    }

    fun requestPermissionsAndScan() {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION
            )
        }
        if (hardwareManager.hasRequiredBluetoothPermissions()) {
            viewModel.startBluetoothDiscovery()
        } else {
            btPermissionLauncher.launch(required)
        }
    }

    AlertDialog(
        onDismissRequest = {
            viewModel.stopBluetoothDiscovery()
            onDismiss()
        },
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Print, contentDescription = null, tint = Color(0xFF4338CA))
                Text("Thermal Printer Hub", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Honest Runtime Status Pill (POS-002): NEVER shows CONNECTED unless socket is genuinely open
                val pState = hardwareState.printerState
                val isTrulyConnected = pState == com.example.data.hardware.PrinterConnectionState.CONNECTED ||
                    pState == com.example.data.hardware.PrinterConnectionState.PRINTING
                val isError = pState == com.example.data.hardware.PrinterConnectionState.CONNECTION_FAILED ||
                    pState == com.example.data.hardware.PrinterConnectionState.PRINT_FAILED ||
                    pState == com.example.data.hardware.PrinterConnectionState.BLUETOOTH_DISABLED ||
                    pState == com.example.data.hardware.PrinterConnectionState.PERMISSION_REQUIRED
                val statusBg = when {
                    isTrulyConnected -> Color(0xFFDCFCE7)
                    isError -> Color(0xFFFEE2E2)
                    else -> Color(0xFFFEF3C7)
                }
                val statusFg = when {
                    isTrulyConnected -> Color(0xFF15803D)
                    isError -> Color(0xFFB91C1C)
                    else -> Color(0xFFB45309)
                }
                val selectedPrinter = hardwareState.selectedPrinter
                val statusDetail = if (selectedPrinter.addressOrPath.isNotBlank()) {
                    "${pState.displayLabel} • ${selectedPrinter.name}"
                } else {
                    pState.displayLabel
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("printer_status_pill")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(statusFg)
                        )
                        Text(
                            text = "Status: $statusDetail",
                            style = MaterialTheme.typography.labelMedium,
                            color = statusFg,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                if (hardwareState.lastErrorMessage.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFFFEF2F2),
                        border = BorderStroke(1.dp, Color(0xFFFECACA)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = hardwareState.lastErrorMessage,
                            fontSize = 11.5.sp,
                            color = Color(0xFF991B1B),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                // Scan Nearby Bluetooth Classic Devices or Open System Print (A4)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (hardwareState.isDiscovering) {
                                viewModel.stopBluetoothDiscovery()
                            } else {
                                requestPermissionsAndScan()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("btn_scan_bluetooth_printers")
                    ) {
                        Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (hardwareState.isDiscovering) "Stop Scan" else "Scan Nearby",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            hardwareManager.printA4InvoiceWithSystemPrintManager(
                                activityContext = context,
                                jobName = "POS_Sample_A4_Invoice",
                                storeName = viewModel.settings.value.storeName.ifBlank { "My POS Store" },
                                receiptNumber = "INV-TEST-001",
                                items = listOf(Triple("Sample Item", 1, 100.0)),
                                totalAmount = 100.0,
                                currencySymbol = viewModel.settings.value.currencySymbol
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("A4 System Print", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }

                // Explicit Connect / Disconnect / Retry row for selected Bluetooth printer (POS-015)
                if (selectedPrinter.type == com.example.data.hardware.ConnectionType.BLUETOOTH &&
                    selectedPrinter.addressOrPath.isNotBlank()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isTrulyConnected) {
                            OutlinedButton(
                                onClick = { viewModel.disconnectPrinter() },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_printer_disconnect")
                            ) {
                                Text("Disconnect ${selectedPrinter.name}", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626))
                            }
                        } else {
                            Button(
                                onClick = { viewModel.connectSelectedPrinter() },
                                enabled = pState != com.example.data.hardware.PrinterConnectionState.CONNECTING,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4338CA)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("btn_printer_connect")
                            ) {
                                Text(
                                    text = when (pState) {
                                        com.example.data.hardware.PrinterConnectionState.CONNECTING -> "Connecting..."
                                        com.example.data.hardware.PrinterConnectionState.CONNECTION_FAILED,
                                        com.example.data.hardware.PrinterConnectionState.PRINT_FAILED -> "Retry Connect (${selectedPrinter.name})"
                                        else -> "Connect to ${selectedPrinter.name}"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                // Paired Bluetooth / USB / System Printers
                if (hardwareState.pairedPrinters.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Paired Bluetooth / USB / System Printers:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = SecondaryTextColor
                        )
                        hardwareState.pairedPrinters.take(5).forEach { dev ->
                            val isSelected = selectedPrinter.id == dev.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { viewModel.selectPrinter(dev) },
                                color = if (isSelected) Color(0xFFEEF2FF) else Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, if (isSelected) Color(0xFF4338CA) else CardBorderColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dev.name, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = PrimaryTextColor)
                                        Text(
                                            "${dev.type.name} • ${dev.addressOrPath}",
                                            fontSize = 10.sp,
                                            color = SecondaryTextColor
                                        )
                                    }
                                    Text(
                                        text = when {
                                            dev.isConnected -> "Connected"
                                            isSelected -> "Selected"
                                            else -> "Select"
                                        },
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dev.isConnected) Color(0xFF15803D) else Color(0xFF4338CA)
                                    )
                                }
                            }
                        }
                    }
                }

                // Nearby Discovered (Unpaired) Bluetooth Classic Devices
                if (hardwareState.discoveredPrinters.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "Nearby Discovered Bluetooth Printers (${hardwareState.discoveredPrinters.size}):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF4338CA)
                        )
                        hardwareState.discoveredPrinters.take(5).forEach { dev ->
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable {
                                        viewModel.selectPrinter(dev)
                                        viewModel.connectSelectedPrinter()
                                    },
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFC7D2FE))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dev.name, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                                        Text(dev.addressOrPath, fontSize = 10.sp, color = SecondaryTextColor)
                                    }
                                    Text("Pair & Connect", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4338CA))
                                }
                            }
                        }
                    }
                }

                // Paper Width: 58mm / 80mm segmented buttons matching Image Screen 5
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Paper Width:", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = hardwareState.paperWidth == PaperWidth.MM_58,
                            onClick = { viewModel.setPaperWidth(PaperWidth.MM_58) },
                            label = { Text("58mm", fontWeight = FontWeight.Bold) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("chip_paper_58mm")
                        )
                        FilterChip(
                            selected = hardwareState.paperWidth == PaperWidth.MM_80,
                            onClick = { viewModel.setPaperWidth(PaperWidth.MM_80) },
                            label = { Text("80mm", fontWeight = FontWeight.Bold) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("chip_paper_80mm")
                        )
                    }
                }

                // Auto print on checkout toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto print on checkout", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = hardwareState.autoPrintReceiptOnCheckout,
                        onCheckedChange = { viewModel.setAutoPrintReceipt(it) },
                        modifier = Modifier.testTag("switch_auto_print_checkout")
                    )
                }

                // Auto-kick cash drawer toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-kick cash drawer", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    Switch(
                        checked = hardwareState.autoKickDrawerOnCash,
                        onCheckedChange = { viewModel.setAutoKickDrawer(it) },
                        modifier = Modifier.testTag("switch_auto_kick_drawer")
                    )
                }

                // Actions: Test Print (outlined) & Kick Drawer (green button) matching Image Screen 5
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.printTestReceipt() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_printer_test_print")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, tint = Color(0xFF4338CA), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test Print", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = PrimaryTextColor)
                    }

                    Button(
                        onClick = { viewModel.kickCashDrawer() },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF059669)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_printer_kick_drawer")
                    ) {
                        Icon(Icons.Default.MeetingRoom, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Kick Drawer", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    viewModel.stopBluetoothDiscovery()
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4338CA)),
                modifier = Modifier.testTag("btn_printer_done")
            ) {
                Text("Done", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        shape = RoundedCornerShape(20.dp)
    )
}

// =============================================================================
// Dialog 8: Support
// =============================================================================
@Composable
private fun SupportDialog(
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.Headphones, contentDescription = null, tint = MarketingBlueColor)
                Text("POS Helpdesk & Support", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0FDF4)),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Chat, contentDescription = null, tint = WhatsAppGreenColor)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("WhatsApp Support Chat", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text("+91 8925624885 • 24/7 Priority", fontSize = 12.sp, color = SecondaryTextColor)
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Phone, contentDescription = null, tint = MarketingBlueColor)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Toll-Free POS Hotline", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text("1800-419-7890 • Mon-Sun 8 AM - 11 PM", fontSize = 12.sp, color = SecondaryTextColor)
                        }
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF8FAFC)),
                    border = BorderStroke(1.dp, CardBorderColor)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, tint = SecondaryTextColor)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Email Helpdesk", fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Text("support@foodierestaurantpos.com", fontSize = 12.sp, color = SecondaryTextColor)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = MarketingBlueColor)
            ) {
                Text("Close", color = Color.White)
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Dialog 9: Buy Premium Plan Showcase
// =============================================================================
@Composable
private fun BuyPremiumPlanDialog(
    onDismiss: () -> Unit,
    onActivateTrial: () -> Unit
) {
    val features = remember {
        listOf(
            "👑 Unlimited Automated WhatsApp PDF Bills",
            "👑 Multi-device Real-Time Cloud Sync (KDS & Tablets)",
            "👑 Google Profile Manager & Review Booster",
            "👑 Automated Marketing Broadcasts to Regulars",
            "👑 Multi-Staff Roles with Secure PIN Locks",
            "👑 Detailed P&L Sales Analytics & GST Reports"
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = CrownGoldColor)
                Text("Upgrade to Premium", fontWeight = FontWeight.Bold, fontSize = 18.sp)
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PremiumBannerBg,
                    border = BorderStroke(1.dp, PremiumBannerBorder)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = "Special Restaurant Deal: ₹499 / month",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color(0xFF92400E)
                        )
                        Text(
                            text = "Includes 14 days free trial. Cancel anytime.",
                            fontSize = 12.sp,
                            color = Color(0xFFB45309)
                        )
                    }
                }

                features.forEach { feature ->
                    Text(
                        text = feature,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                        color = PrimaryTextColor
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onActivateTrial,
                colors = ButtonDefaults.buttonColors(containerColor = CrownGoldColor)
            ) {
                Text("Start 14-Day Free Trial", color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Maybe Later")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

// =============================================================================
// Store Settings Screen Content
// =============================================================================
@Composable
private fun StoreSettingsContent(
    onOpenProductSettings: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenOrderManagement: () -> Unit,
    onEditStoreProfile: () -> Unit,
    onOpenPrinter: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Store Settings",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = PrimaryTextColor,
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 4.dp)
                    .testTag("store_settings_title")
            )
        }

        // 0. Product Settings Card (Account -> Store Settings -> Product Settings)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenProductSettings)
                    .testTag("menu_product_settings_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEEF2FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Product Settings",
                            tint = Color(0xFF4F46E5),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Product Settings",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Subcategories, variants, wholesale pricing, expiry & quick add",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SecondaryTextColor
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open Product Settings",
                        tint = ChevronColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 1. Prominent Inventory Settings Card (Leads to Inventory Settings)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenInventory)
                    .testTag("menu_inventory_settings_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEFF6FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = "Inventory Settings",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Inventory Settings",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Track product stock & raw material auto-deduction",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SecondaryTextColor
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open",
                        tint = ChevronColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 1.5 Order Management Card (Exact match to reference Screen 1)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(onClick = onOpenOrderManagement)
                    .testTag("menu_order_management_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEFF6FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.TableRestaurant,
                            contentDescription = "Order Management",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Order Management",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Manage multiple active orders\nfor tables or customers",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SecondaryTextColor
                        )
                    }

                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open",
                        tint = ChevronColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 2. Store Configuration Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    ProfileMenuRow(
                        icon = Icons.Default.Store,
                        iconTint = PurpleIconColor,
                        title = "Store Profile & Contact",
                        hasCrown = false,
                        onClick = onEditStoreProfile,
                        testTag = "menu_store_profile_row"
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = CardBorderColor,
                        thickness = 1.dp
                    )

                    ProfileMenuRow(
                        icon = Icons.Default.Print,
                        iconTint = MarketingBlueColor,
                        title = "Receipt Customization",
                        hasCrown = false,
                        onClick = onOpenPrinter,
                        testTag = "menu_store_receipt_row"
                    )
                }
            }
        }
    }
}

// =============================================================================
// Order Management Settings Screen Content (Matches Attached Reference Image)
// =============================================================================
@Composable
private fun OrderManagementSettingsContent(
    currentSettings: com.example.data.model.StoreSettingsEntity,
    orderRows: List<com.example.ui.viewmodel.OrderCourseRow>,
    onSaveSettings: (Boolean, String, String, Boolean, Boolean, Boolean) -> Unit,
    onAddSlot: (String) -> Unit,
    onRenameSlot: (String, String) -> Unit,
    onDeleteSlot: (String) -> Unit,
    onToggleLock: (String) -> Unit,
    onResetSlots: () -> Unit,
    modifier: Modifier = Modifier
) {
    var enabled by remember(currentSettings) { mutableStateOf(currentSettings.orderManagementEnabled) }
    var firstSlotName by remember(currentSettings) { mutableStateOf(currentSettings.defaultFirstSlotName) }
    var slotBehaviour by remember(currentSettings) { mutableStateOf(currentSettings.slotBehaviourAfterBilling) }
    var allowRename by remember(currentSettings) { mutableStateOf(currentSettings.allowRenamingSlots) }
    var allowDelete by remember(currentSettings) { mutableStateOf(currentSettings.allowDeleteSlot) }
    var lockByDefault by remember(currentSettings) { mutableStateOf(currentSettings.lockSlotsByDefault) }

    var showAddDialog by remember { mutableStateOf(false) }
    var newSlotLabelInput by remember { mutableStateOf("") }
    var slotToRename by remember { mutableStateOf<com.example.ui.viewmodel.OrderCourseRow?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var slotToDelete by remember { mutableStateOf<com.example.ui.viewmodel.OrderCourseRow?>(null) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Order Management",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = PrimaryTextColor,
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 4.dp)
                    .testTag("order_management_settings_title")
            )
        }

        // ---------------------------------------------------------------------
        // SECTION 1: Enable Order Management Card
        // ---------------------------------------------------------------------
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_mgmt_enable_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable Order Management",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = PrimaryTextColor
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Use multiple order slots (T1, T2...)\nfor tables or customers",
                                style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                                color = SecondaryTextColor
                            )
                        }

                        Switch(
                            checked = enabled,
                            onCheckedChange = { enabled = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF2563EB)
                            ),
                            modifier = Modifier.testTag("order_mgmt_enable_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (enabled) Color(0xFFEFF6FF) else Color(0xFFF1F5F9),
                        border = BorderStroke(1.dp, if (enabled) Color(0xFFBFDBFE) else Color(0xFFE2E8F0)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (enabled) {
                                "Order-slot functionality will appear on the billing screen."
                            } else {
                                "When OFF: The billing screen works in normal single-order mode. The T1/T2/T3 order-slot bar will not be shown."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = if (enabled) Color(0xFF1D4ED8) else Color(0xFF64748B),
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // ---------------------------------------------------------------------
        // SECTION 2: Default First Slot Name
        // ---------------------------------------------------------------------
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_mgmt_first_slot_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Default First Slot Name",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PrimaryTextColor
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Name for the first order slot",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = SecondaryTextColor
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = firstSlotName,
                        onValueChange = { firstSlotName = it },
                        placeholder = { Text("T1") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("order_mgmt_first_slot_input"),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // SECTION 3: Default Slot Behaviour
        // ---------------------------------------------------------------------
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_mgmt_behaviour_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Text(
                        text = "Default Slot Behaviour",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = PrimaryTextColor
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Choose what happens after billing",
                        style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                        color = SecondaryTextColor
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // OPTION 1: Keep slots after billing (Locked mode)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (slotBehaviour == "LOCKED") Color(0xFFEFF6FF) else Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (slotBehaviour == "LOCKED") Color(0xFF2563EB) else CardBorderColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { slotBehaviour = "LOCKED" }
                            .testTag("order_mgmt_opt_locked")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = slotBehaviour == "LOCKED",
                                onClick = { slotBehaviour = "LOCKED" },
                                colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF2563EB))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Keep slots after billing (Locked mode)",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PrimaryTextColor
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Slots remain, items are cleared",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = SecondaryTextColor
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // OPTION 2: Auto-remove slot after billing (Unlocked mode)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (slotBehaviour == "AUTO_REMOVE") Color(0xFFEFF6FF) else Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (slotBehaviour == "AUTO_REMOVE") Color(0xFF2563EB) else CardBorderColor
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { slotBehaviour = "AUTO_REMOVE" }
                            .testTag("order_mgmt_opt_autoremove")
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = slotBehaviour == "AUTO_REMOVE",
                                onClick = { slotBehaviour = "AUTO_REMOVE" },
                                colors = RadioButtonDefaults.colors(selectedColor = Color(0xFF2563EB))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Auto-remove slot after billing (Unlocked mode)",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = PrimaryTextColor
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "Completed slots are removed automatically",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                    color = SecondaryTextColor
                                )
                            }
                        }
                    }
                }
            }
        }

        // ---------------------------------------------------------------------
        // SECTION 4: Allow Renaming Slots
        // ---------------------------------------------------------------------
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_mgmt_rename_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow Renaming Slots",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Rename table/order slots\n(e.g. Outdoor 1, Family 2)",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SecondaryTextColor
                        )
                    }

                    Switch(
                        checked = allowRename,
                        onCheckedChange = { allowRename = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF2563EB)
                        ),
                        modifier = Modifier.testTag("order_mgmt_rename_switch")
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // SECTION 5: Allow Delete Slot
        // ---------------------------------------------------------------------
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_mgmt_delete_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow Delete Slot",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Allow deleting a slot with confirmation",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SecondaryTextColor
                        )
                    }

                    Switch(
                        checked = allowDelete,
                        onCheckedChange = { allowDelete = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF2563EB)
                        ),
                        modifier = Modifier.testTag("order_mgmt_delete_switch")
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // SECTION 6: Lock Slots by Default
        // ---------------------------------------------------------------------
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_mgmt_lock_default_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lock Slots by Default",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Protect slots from accidental removal",
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = SecondaryTextColor
                        )
                    }

                    Switch(
                        checked = lockByDefault,
                        onCheckedChange = { lockByDefault = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF2563EB)
                        ),
                        modifier = Modifier.testTag("order_mgmt_lock_switch")
                    )
                }
            }
        }

        // ---------------------------------------------------------------------
        // SECTION 7: Active Slots Manager & Preview
        // ---------------------------------------------------------------------
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("order_mgmt_active_slots_card"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Active Slots (${orderRows.size})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = PrimaryTextColor
                        )

                        TextButton(
                            onClick = {
                                newSlotLabelInput = ""
                                showAddDialog = true
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = Color(0xFF2563EB)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add Slot", color = Color(0xFF2563EB), fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        orderRows.forEach { slot ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFF8FAFC),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (slot.isLocked) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Locked",
                                                tint = Color(0xFF2563EB),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Text(
                                            text = slot.label,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = PrimaryTextColor
                                        )
                                        val itemCount = slot.items.sumOf { it.quantity }
                                        if (itemCount > 0) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = Color(0xFFEFF6FF)
                                            ) {
                                                Text(
                                                    text = "$itemCount items",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                    color = Color(0xFF2563EB),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        IconButton(
                                            onClick = { onToggleLock(slot.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Lock,
                                                contentDescription = "Lock",
                                                tint = if (slot.isLocked) Color(0xFF2563EB) else Color(0xFF94A3B8),
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        if (allowRename) {
                                            IconButton(
                                                onClick = {
                                                    slotToRename = slot
                                                    renameInput = slot.label
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Edit,
                                                    contentDescription = "Rename",
                                                    tint = Color(0xFF64748B),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        if (allowDelete && orderRows.size > 1) {
                                            IconButton(
                                                onClick = { slotToDelete = slot },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Outlined.DeleteOutline,
                                                    contentDescription = "Delete",
                                                    tint = Color(0xFFEF4444),
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = onResetSlots,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color(0xFF64748B))
                    ) {
                        Text("Reset Slots to Default ($firstSlotName)")
                    }
                }
            }
        }

        // ---------------------------------------------------------------------
        // SECTION 8: Save Changes Button
        // ---------------------------------------------------------------------
        item {
            Button(
                onClick = {
                    onSaveSettings(
                        enabled,
                        firstSlotName,
                        slotBehaviour,
                        allowRename,
                        allowDelete,
                        lockByDefault
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("save_order_management_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF2563EB),
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "Save Changes",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }
        }
    }

    // Dialog: Add Slot
    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Order Slot") },
            text = {
                OutlinedTextField(
                    value = newSlotLabelInput,
                    onValueChange = { newSlotLabelInput = it },
                    placeholder = { Text("e.g. Table ${orderRows.size + 1} or T${orderRows.size + 1}") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddSlot(newSlotLabelInput)
                        showAddDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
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
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    placeholder = { Text("Enter slot name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        slotToRename?.let { onRenameSlot(it.id, renameInput) }
                        slotToRename = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2563EB))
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

    // Dialog: Delete Slot Confirmation
    if (slotToDelete != null) {
        AlertDialog(
            onDismissRequest = { slotToDelete = null },
            title = { Text("Delete Slot: ${slotToDelete?.label}?") },
            text = {
                Text("Are you sure you want to delete this order slot? Any items in this slot will be removed.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        slotToDelete?.let { onDeleteSlot(it.id) }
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
}

// =============================================================================
// Inventory Settings Screen Content (Matches Attached Reference Image + Low Stock Background Alert Service)
// =============================================================================
@Composable
private fun InventorySettingsContent(
    currentSettings: com.example.data.model.StoreSettingsEntity,
    onToggleTrackProductStock: (Boolean) -> Unit,
    onToggleEnableRawMaterial: (Boolean) -> Unit,
    onToggleLowStockAlert: (Boolean) -> Unit,
    onSetLowStockThreshold: (Int) -> Unit,
    onSendTestNotification: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasNotificationPermission by remember {
        mutableStateOf(LowStockNotificationHelper.hasNotificationPermission(context))
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        hasNotificationPermission = isGranted
        if (isGranted) {
            onToggleLowStockAlert(true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Title: "Inventory Settings"
        item {
            Text(
                text = "Inventory Settings",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = PrimaryTextColor,
                modifier = Modifier
                    .padding(top = 2.dp, bottom = 4.dp)
                    .testTag("inventory_settings_title")
            )
        }

        // Card 1: Track Product Stock
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_track_product_stock"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEFF6FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Track Product Stock",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Track Product Stock",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Reduce product stock when sold",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp
                            ),
                            color = SecondaryTextColor
                        )
                    }

                    Switch(
                        checked = currentSettings.trackProductStock,
                        onCheckedChange = onToggleTrackProductStock,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF2563EB),
                            uncheckedThumbColor = Color(0xFFCBD5E1),
                            uncheckedTrackColor = Color(0xFFF1F5F9)
                        ),
                        modifier = Modifier.testTag("switch_track_product_stock")
                    )
                }
            }
        }

        // Card 2: Enable Raw Material
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_enable_raw_material"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFEFF6FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Eco,
                            contentDescription = "Enable Raw Material",
                            tint = Color(0xFF2563EB),
                            modifier = Modifier.size(24.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enable Raw Material",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = PrimaryTextColor
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = "Use ingredients to make this product",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 13.sp
                            ),
                            color = SecondaryTextColor
                        )
                    }

                    Switch(
                        checked = currentSettings.enableRawMaterial,
                        onCheckedChange = onToggleEnableRawMaterial,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Color(0xFF2563EB),
                            uncheckedThumbColor = Color(0xFFCBD5E1),
                            uncheckedTrackColor = Color(0xFFF1F5F9)
                        ),
                        modifier = Modifier.testTag("switch_enable_raw_material")
                    )
                }
            }
        }

        // Card 3: Low Stock Push Notifications
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_low_stock_notifications"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFEF3C7)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NotificationsActive,
                                contentDescription = "Low Stock Notifications",
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Low Stock Push Alerts",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = PrimaryTextColor
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Send device push notification when stock falls below threshold",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp
                                ),
                                color = SecondaryTextColor
                            )
                        }

                        Switch(
                            checked = currentSettings.lowStockAlertEnabled,
                            onCheckedChange = { isChecked ->
                                if (isChecked && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    onToggleLowStockAlert(isChecked)
                                }
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Color(0xFF2563EB),
                                uncheckedThumbColor = Color(0xFFCBD5E1),
                                uncheckedTrackColor = Color(0xFFF1F5F9)
                            ),
                            modifier = Modifier.testTag("switch_low_stock_alerts")
                        )
                    }

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFFECACA)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "⚠️ Notification permission is required for alerts",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = Color(0xFFDC2626),
                                        fontWeight = FontWeight.Medium
                                    ),
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = {
                                        permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                ) {
                                    Text("Grant", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Card 4: User-Defined Low Stock Threshold
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_low_stock_threshold"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFFFFBEB)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Threshold",
                                tint = Color(0xFFB45309),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Low Stock Alert Threshold",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = PrimaryTextColor
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Trigger notification when stock quantity is at or below this count",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 13.sp
                                ),
                                color = SecondaryTextColor
                            )
                        }
                    }

                    // Stepper Controls
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFFF8FAFC))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (currentSettings.lowStockThreshold > 0) {
                                    onSetLowStockThreshold(currentSettings.lowStockThreshold - 1)
                                }
                            },
                            enabled = currentSettings.lowStockThreshold > 0,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .testTag("button_decrement_threshold")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Remove,
                                contentDescription = "Decrease Threshold",
                                tint = if (currentSettings.lowStockThreshold > 0) Color(0xFF1E293B) else Color(0xFF94A3B8)
                            )
                        }

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${currentSettings.lowStockThreshold} units",
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 22.sp
                                ),
                                color = Color(0xFF2563EB),
                                modifier = Modifier.testTag("text_current_threshold")
                            )
                            Text(
                                text = "minimum stock level",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 11.5.sp,
                                    color = Color(0xFF64748B)
                                )
                            )
                        }

                        IconButton(
                            onClick = {
                                onSetLowStockThreshold(currentSettings.lowStockThreshold + 1)
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                                .testTag("button_increment_threshold")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = "Increase Threshold",
                                tint = Color(0xFF1E293B)
                            )
                        }
                    }

                    // Quick Threshold Preset Chips
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Presets:",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                color = SecondaryTextColor
                            )
                        )
                        listOf(2, 5, 10, 15, 20).forEach { presetVal ->
                            val isSelected = currentSettings.lowStockThreshold == presetVal
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isSelected) Color(0xFF2563EB) else Color(0xFFF1F5F9),
                                border = if (isSelected) null else BorderStroke(1.dp, Color(0xFFE2E8F0)),
                                modifier = Modifier
                                    .clickable { onSetLowStockThreshold(presetVal) }
                                    .testTag("preset_threshold_$presetVal")
                            ) {
                                Text(
                                    text = "$presetVal",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSelected) Color.White else Color(0xFF334155)
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Card 5: Background Service Test & Diagnostics
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("card_test_notification"),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardBg),
                border = BorderStroke(1.dp, CardBorderColor),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFFF0FDF4)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = "Service Status",
                                tint = Color(0xFF16A34A),
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Background Service Active",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = PrimaryTextColor
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "Runs every 15 mins & immediately on checkout or stock update",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 12.5.sp
                                ),
                                color = SecondaryTextColor
                            )
                        }
                    }

                    Button(
                        onClick = onSendTestNotification,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF2563EB),
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp)
                            .testTag("button_send_test_notification")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Send Test Alert to Device",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
        }

        // Informational Box: Exactly as shown in screenshot
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("info_raw_material_banner"),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEFF6FF)),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = Color(0xFF2563EB),
                        modifier = Modifier
                            .size(20.dp)
                            .padding(top = 1.dp)
                    )
                    Text(
                        text = "When enabled, raw material stock will automatically reduce based on the quantity used per unit when this product is sold.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 20.sp
                        ),
                        color = Color(0xFF334155),
                        fontWeight = FontWeight.Normal
                    )
                }
            }
        }
    }
}
