package com.example.ui.screens.account

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.HeadsetMic
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.ExpenseVendorEntity
import com.example.data.model.StoreSettingsEntity
import com.example.ui.components.MarkOsElevatedCard
import com.example.ui.components.MarkOsElevationTokens
import com.example.ui.theme.LocalPosStrings
import com.example.ui.theme.PosLanguage

// Authoritative Mark OS Account design tokens matching approved reference image & HTML spec
object AccountDesignTokens {
    val PageBackground = Color(0xFFF5F6FA)
    val PrimaryText = Color(0xFF161C2A)
    val SecondaryText = Color(0xFF566277)
    val ProfileCardNavy = Color(0xFF20283A)
    val ProfileCardNavyStart = Color(0xFF1B2232)
    val ProfileCardNavyGlow = Color(0xFF43516B)
    val BrandIndigo = Color(0xFF4F46E5)
    val BrandIndigoTint = Color(0xFFF0EDFC)

    // Exact pastel tile surfaces from approved HTML/image specification
    val PastelBlueSurface = Color(0xFFEAF2FC)
    val PastelVioletSurface = Color(0xFFF0EDFC)
    val PastelAmberSurface = Color(0xFFFCF3E4)
    val PastelGreenSurface = Color(0xFFE9F6EF)

    // Functional icon accents paired with each pastel surface
    val AccentBlue = Color(0xFF2563EB)
    val AccentViolet = Color(0xFF4F46E5)
    val AccentAmber = Color(0xFFB96908)
    val AccentGreen = Color(0xFF087E58)
    val WhatsAppGreen = Color(0xFF078D43)

    // Plan, Integration, Support & Logout surfaces
    val PlanGradientStart = Color(0xFFF0E9FC)
    val PlanGradientEnd = Color(0xFFE4E5FB)
    val PlanIconBg = Color(0xFFFFF2DA)
    val PlanIconTint = Color(0xFFC87908)

    val IntegrationCardSurface = Color(0xFFF1F0FA)
    val IntegrationIconSurface = Color(0xFFE8E5FC)

    val CardBackground = Color(0xFFFFFFFF)
    val DividerColor = Color(0xFFE8EAF0)
    val SubtleBorderColor = Color(0xFFE4E8F0)
    val ChevronMuted = Color(0xFF536074)

    val LogoutRed = Color(0xFFC81D32)
    val LogoutSurface = Color(0xFFFBE8EB)

    val PlannedBadgeBg = Color(0xFFFFFFFF)
    val PlannedBadgeText = Color(0xFF566277)
}

internal data class AccountTileSpec(
    val title: String,
    val icon: ImageVector? = null,
    val customIcon: (@Composable () -> Unit)? = null,
    val iconTint: Color = AccountDesignTokens.BrandIndigo,
    val surfaceColor: Color,
    val testTag: String,
    val onClick: () -> Unit
)

/**
 * Pure helper so app version string is always dynamically sourced from BuildConfig
 * and easily verifiable in JVM tests.
 */
object AccountVersionHelper {
    fun formattedAppVersion(
        versionName: String = BuildConfig.VERSION_NAME
    ): String {
        val clean = versionName.trim().ifBlank { "1.0" }
        return if (clean.startsWith("v", ignoreCase = true)) clean else "v$clean"
    }

    fun resolveDisplayRole(
        cashierName: String,
        staffRolesByName: Map<String, String>
    ): String {
        val trimmed = cashierName.trim()
        if (trimmed.isEmpty()) return "Staff"
        val matched = staffRolesByName.entries.firstOrNull {
            it.key.equals(trimmed, ignoreCase = true)
        }?.value?.trim()
        if (!matched.isNullOrEmpty()) return matched
        return trimmed
    }
}

@Composable
fun AccountMainDashboard(
    currentSettings: StoreSettingsEntity,
    resolvedRole: String,
    appVersionLabel: String,
    onEditStoreProfile: () -> Unit,
    onOpenStoreSettings: () -> Unit,
    onOpenProductSettings: () -> Unit,
    onOpenTaxSettings: () -> Unit,
    onOpenBillingCheckout: () -> Unit,
    onOpenAppCustomization: () -> Unit,
    onOpenLanguageCurrency: () -> Unit = onOpenAppCustomization,
    onOpenMoreTools: () -> Unit = {},
    onOpenCustomers: () -> Unit,
    onOpenStaff: () -> Unit,
    onOpenSuppliers: () -> Unit,
    onOpenLoyalty: () -> Unit,
    onOpenOnlineStorePlanned: () -> Unit,
    onOpenManageWhatsApp: () -> Unit,
    onOpenWhatsAppMarketing: () -> Unit,
    onOpenGoogleBusiness: () -> Unit,
    onOpenPrinterSetup: () -> Unit,
    onOpenCashDrawer: () -> Unit,
    onOpenSyncDevices: () -> Unit,
    onOpenIntegrationsPlanned: () -> Unit,
    onOpenPlanOverview: () -> Unit,
    onOpenHelpTutorials: () -> Unit,
    onOpenContactSupport: () -> Unit,
    onOpenTermsPrivacy: () -> Unit,
    onOpenAboutApp: () -> Unit,
    onOpenLogout: () -> Unit,
    modifier: Modifier = Modifier,
    cloudWorkspaceBadge: String? = null,
    onCloudWorkspaceBadgeClick: (() -> Unit)? = null
) {
    val strings = LocalPosStrings.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(AccountDesignTokens.PageBackground),
        contentAlignment = Alignment.TopCenter
    ) {
        // Horizontal padding lives in contentPadding (not Modifier.padding) so elevated card
        // shadows diffuse cleanly into the 16dp side gutters without clipping.
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .testTag("account_main_scroll"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            // 1. Account Header (Title + subtitle + compact top-right settings gear for More Account Tools)
            item(key = "account_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .testTag("account_header"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.navAccount,
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontSize = 25.sp,
                                fontWeight = FontWeight.SemiBold,
                                lineHeight = 30.sp,
                                letterSpacing = (-0.2).sp
                            ),
                            color = AccountDesignTokens.PrimaryText,
                            modifier = Modifier.testTag("account_title")
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = strings.accountSubtitle,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Normal,
                                lineHeight = 17.sp
                            ),
                            color = AccountDesignTokens.SecondaryText
                        )
                    }
                    IconButton(
                        onClick = onOpenMoreTools,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("account_more_tools_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = strings.moreAccountTools,
                            tint = AccountDesignTokens.PrimaryText,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            // 2. Store Profile (Compact dark-navy card #20283A)
            item(key = "store_profile_card") {
                StoreProfileDarkCard(
                    storeName = currentSettings.storeName.ifBlank { "My POS Store" },
                    roleLabel = resolvedRole,
                    storePhone = currentSettings.storePhone,
                    cloudWorkspaceBadge = cloudWorkspaceBadge,
                    onCloudWorkspaceBadgeClick = onCloudWorkspaceBadgeClick,
                    editProfileLabel = strings.editProfile,
                    storeSettingsLabel = strings.storeSettings,
                    onClickProfile = onEditStoreProfile,
                    onClickStoreSettings = onOpenStoreSettings,
                    modifier = Modifier.padding(bottom = 13.dp)
                )
            }

            // 3. Subscription Plan (Compact lavender gradient card, honest Standard Plan / Included)
            item(key = "plan_overview_card") {
                MarkOsElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 19.dp)
                        .testTag("account_plan_card"),
                    shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                    containerColor = AccountDesignTokens.PlanGradientStart,
                    elevation = MarkOsElevationTokens.LowLiftElevation,
                    onClick = onOpenPlanOverview
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        AccountDesignTokens.PlanGradientStart,
                                        AccountDesignTokens.PlanGradientEnd
                                    )
                                )
                            )
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(AccountDesignTokens.PlanIconBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = AccountReferenceIcons.PlanCrown,
                                contentDescription = strings.standardPlan,
                                tint = AccountDesignTokens.PlanIconTint,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    text = strings.standardPlan,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontSize = 14.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 19.sp
                                    ),
                                    color = AccountDesignTokens.PrimaryText
                                )
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = AccountDesignTokens.CardBackground
                                ) {
                                    Text(
                                        text = strings.planIncluded,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Medium
                                        ),
                                        color = AccountDesignTokens.BrandIndigo,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = strings.essentialPosFeatures,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal,
                                    lineHeight = 16.sp
                                ),
                                color = AccountDesignTokens.SecondaryText,
                                modifier = Modifier.testTag("account_plan_subtitle")
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = strings.standardPlan,
                            tint = AccountDesignTokens.ChevronMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // 4. Business Setup (Exact 3x2 grid of 6 equal pastel cards in mandatory order)
            item(key = "business_setup_section") {
                val tiles = listOf(
                    AccountTileSpec(
                        title = strings.storeSettings,
                        icon = Icons.Outlined.Storefront,
                        iconTint = AccountDesignTokens.AccentBlue,
                        surfaceColor = AccountDesignTokens.PastelBlueSurface,
                        testTag = "menu_store_setting",
                        onClick = onOpenStoreSettings
                    ),
                    AccountTileSpec(
                        title = strings.productSettings,
                        icon = AccountReferenceIcons.ProductCube,
                        iconTint = AccountDesignTokens.AccentViolet,
                        surfaceColor = AccountDesignTokens.PastelVioletSurface,
                        testTag = "account_product_settings",
                        onClick = onOpenProductSettings
                    ),
                    AccountTileSpec(
                        title = strings.taxSettings,
                        icon = AccountReferenceIcons.TaxPercentBadge,
                        iconTint = AccountDesignTokens.AccentAmber,
                        surfaceColor = AccountDesignTokens.PastelAmberSurface,
                        testTag = "account_tax_settings",
                        onClick = onOpenTaxSettings
                    ),
                    AccountTileSpec(
                        title = strings.appCustomization,
                        icon = Icons.Outlined.Tune,
                        iconTint = AccountDesignTokens.AccentGreen,
                        surfaceColor = AccountDesignTokens.PastelGreenSurface,
                        testTag = "account_app_customization",
                        onClick = onOpenAppCustomization
                    ),
                    AccountTileSpec(
                        title = strings.languageCurrency,
                        icon = Icons.Outlined.Translate,
                        iconTint = AccountDesignTokens.AccentBlue,
                        surfaceColor = AccountDesignTokens.PastelBlueSurface,
                        testTag = "account_language_currency",
                        onClick = onOpenLanguageCurrency
                    ),
                    AccountTileSpec(
                        title = strings.billingCheckout,
                        icon = Icons.Outlined.CreditCard,
                        iconTint = AccountDesignTokens.AccentViolet,
                        surfaceColor = AccountDesignTokens.PastelVioletSurface,
                        testTag = "account_billing_checkout",
                        onClick = onOpenBillingCheckout
                    )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 19.dp)
                        .testTag("section_business_setup"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccountSectionHeading(
                        title = strings.businessSetup,
                        subtitle = strings.businessSetupSubtitle
                    )
                    PastelAccountGrid(
                        tiles = tiles,
                        columns = 3,
                        minCardHeight = 92.dp
                    )
                }
            }

            // 5. People & Customers (Exact 3-card single horizontal row: Customers | Staff | Suppliers)
            item(key = "people_customers_section") {
                val tiles = listOf(
                    AccountTileSpec(
                        title = strings.quickActionCustomers,
                        icon = Icons.Outlined.Group,
                        iconTint = AccountDesignTokens.AccentViolet,
                        surfaceColor = AccountDesignTokens.PastelVioletSurface,
                        testTag = "menu_regular_customers",
                        onClick = onOpenCustomers
                    ),
                    AccountTileSpec(
                        title = strings.staffLabel,
                        icon = Icons.Outlined.Badge,
                        iconTint = AccountDesignTokens.AccentBlue,
                        surfaceColor = AccountDesignTokens.PastelBlueSurface,
                        testTag = "menu_manage_staff",
                        onClick = onOpenStaff
                    ),
                    AccountTileSpec(
                        title = strings.suppliersLabel,
                        icon = Icons.Outlined.LocalShipping,
                        iconTint = AccountDesignTokens.AccentAmber,
                        surfaceColor = AccountDesignTokens.PastelAmberSurface,
                        testTag = "account_suppliers",
                        onClick = onOpenSuppliers
                    )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 19.dp)
                        .testTag("section_people_customers"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccountSectionHeading(
                        title = strings.peoplePartners,
                        subtitle = strings.peoplePartnersSubtitle
                    )
                    PastelAccountGrid(
                        tiles = tiles,
                        columns = 3,
                        minCardHeight = 84.dp
                    )
                }
            }

            // 6. Communication & Growth (Exact 3-card single horizontal row matching authoritative reference)
            item(key = "communication_growth_section") {
                val tiles = listOf(
                    AccountTileSpec(
                        title = strings.whatsAppBusiness,
                        icon = AccountReferenceIcons.WhatsAppBusiness,
                        iconTint = AccountDesignTokens.WhatsAppGreen,
                        surfaceColor = AccountDesignTokens.PastelBlueSurface,
                        testTag = "menu_manage_whatsapp",
                        onClick = onOpenManageWhatsApp
                    ),
                    AccountTileSpec(
                        title = strings.whatsAppMarketing,
                        icon = Icons.Outlined.Campaign,
                        iconTint = AccountDesignTokens.AccentViolet,
                        surfaceColor = AccountDesignTokens.PastelVioletSurface,
                        testTag = "menu_whatsapp_marketing",
                        onClick = onOpenWhatsAppMarketing
                    ),
                    AccountTileSpec(
                        title = strings.googleBusinessShort,
                        customIcon = {
                            GoogleBusinessGIcon(
                                contentDescription = strings.googleBusinessShort,
                                size = 26.dp
                            )
                        },
                        surfaceColor = AccountDesignTokens.PastelAmberSurface,
                        testTag = "menu_google_profile_manager",
                        onClick = onOpenGoogleBusiness
                    )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 19.dp)
                        .testTag("section_communication_growth"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccountSectionHeading(
                        title = strings.communicationGrowth,
                        subtitle = strings.communicationGrowthSubtitle
                    )
                    PastelAccountGrid(
                        tiles = tiles,
                        columns = 3,
                        minCardHeight = 86.dp
                    )
                }
            }

            // 7. Operations & Devices (Exact 3-card single horizontal row with cash drawer icon & equal heights)
            item(key = "operations_devices_section") {
                val tiles = listOf(
                    AccountTileSpec(
                        title = strings.printerSetup,
                        icon = Icons.Outlined.Print,
                        iconTint = AccountDesignTokens.AccentBlue,
                        surfaceColor = AccountDesignTokens.PastelBlueSurface,
                        testTag = "menu_printer",
                        onClick = onOpenPrinterSetup
                    ),
                    AccountTileSpec(
                        title = strings.cashDrawerSession,
                        icon = AccountReferenceIcons.CashDrawer,
                        iconTint = AccountDesignTokens.AccentAmber,
                        surfaceColor = AccountDesignTokens.PastelAmberSurface,
                        testTag = "menu_cash_drawer",
                        onClick = onOpenCashDrawer
                    ),
                    AccountTileSpec(
                        title = strings.syncDevices,
                        icon = Icons.Outlined.Sync,
                        iconTint = AccountDesignTokens.AccentGreen,
                        surfaceColor = AccountDesignTokens.PastelGreenSurface,
                        testTag = "account_sync_devices",
                        onClick = onOpenSyncDevices
                    )
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 19.dp)
                        .testTag("section_operations_devices"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccountSectionHeading(
                        title = strings.operationsDevices,
                        subtitle = strings.operationsDevicesSubtitle
                    )
                    PastelAccountGrid(
                        tiles = tiles,
                        columns = 3,
                        minCardHeight = 86.dp
                    )
                }
            }

            // 8. Apps & Integrations (Single compact lavender-tinted elevated card with honest Planned state)
            item(key = "apps_integrations_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 19.dp)
                        .testTag("section_apps_integrations"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccountSectionHeading(
                        title = strings.appsIntegrations,
                        subtitle = strings.appsIntegrationsSubtitle
                    )
                    MarkOsElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("account_integrations_card"),
                        shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                        containerColor = AccountDesignTokens.IntegrationCardSurface,
                        elevation = MarkOsElevationTokens.InteractiveGridElevation,
                        border = MarkOsElevationTokens.SubtleTileHighlightBorder,
                        onClick = onOpenIntegrationsPlanned
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 64.dp)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("account_integrations_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AccountDesignTokens.IntegrationIconSurface),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = strings.integrationsLabel,
                                    tint = AccountDesignTokens.BrandIndigo,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(
                                        text = strings.integrationsLabel,
                                        style = MaterialTheme.typography.bodyLarge.copy(
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Medium,
                                            lineHeight = 18.sp
                                        ),
                                        color = AccountDesignTokens.PrimaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = AccountDesignTokens.PlannedBadgeBg
                                    ) {
                                        Text(
                                            text = strings.plannedBadge,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Medium
                                            ),
                                            color = AccountDesignTokens.PlannedBadgeText,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.5.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = strings.connectBusinessServices,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Normal,
                                        lineHeight = 16.sp
                                    ),
                                    color = AccountDesignTokens.SecondaryText
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = null,
                                tint = AccountDesignTokens.ChevronMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            // 9. Support & About (Compact white elevated container with 4 exact navigation rows)
            item(key = "support_about_section") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .testTag("section_support_about"),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AccountSectionHeading(
                        title = strings.supportAbout,
                        subtitle = strings.supportAboutSubtitle
                    )
                    MarkOsElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_about_card"),
                        shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                        containerColor = AccountDesignTokens.CardBackground,
                        elevation = MarkOsElevationTokens.LowLiftElevation
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                        ) {
                            AccountSimpleRow(
                                icon = Icons.Outlined.MenuBook,
                                iconTint = AccountDesignTokens.BrandIndigo,
                                title = strings.helpTutorials,
                                testTag = "menu_support",
                                onClick = onOpenHelpTutorials
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 48.dp, end = 12.dp),
                                thickness = 0.8.dp,
                                color = AccountDesignTokens.DividerColor
                            )
                            AccountSimpleRow(
                                icon = Icons.Outlined.HeadsetMic,
                                iconTint = AccountDesignTokens.BrandIndigo,
                                title = strings.contactSupport,
                                testTag = "account_contact_support",
                                onClick = onOpenContactSupport
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 48.dp, end = 12.dp),
                                thickness = 0.8.dp,
                                color = AccountDesignTokens.DividerColor
                            )
                            AccountSimpleRow(
                                icon = Icons.Outlined.VerifiedUser,
                                iconTint = AccountDesignTokens.BrandIndigo,
                                title = strings.termsPrivacy,
                                testTag = "account_terms_privacy",
                                onClick = onOpenTermsPrivacy
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 48.dp, end = 12.dp),
                                thickness = 0.8.dp,
                                color = AccountDesignTokens.DividerColor
                            )
                            AccountSimpleRow(
                                icon = Icons.Outlined.Info,
                                iconTint = AccountDesignTokens.BrandIndigo,
                                title = strings.aboutApp,
                                trailingText = appVersionLabel,
                                testTag = "account_about_app",
                                onClick = onOpenAboutApp
                            )
                        }
                    }
                }
            }

            // 10. Log Out (Separate compact pale-red elevated action card)
            item(key = "logout_section") {
                MarkOsElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("menu_logout_card"),
                    shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                    containerColor = AccountDesignTokens.LogoutSurface,
                    elevation = MarkOsElevationTokens.SubtleActionElevation,
                    onClick = onOpenLogout
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Logout,
                            contentDescription = strings.logOut,
                            tint = AccountDesignTokens.LogoutRed,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = strings.logOut,
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Medium
                            ),
                            color = AccountDesignTokens.LogoutRed
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StoreProfileDarkCard(
    storeName: String,
    roleLabel: String,
    storePhone: String,
    editProfileLabel: String,
    storeSettingsLabel: String,
    onClickProfile: () -> Unit,
    onClickStoreSettings: () -> Unit,
    modifier: Modifier = Modifier,
    cloudWorkspaceBadge: String? = null,
    onCloudWorkspaceBadgeClick: (() -> Unit)? = null
) {
    MarkOsElevatedCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("profile_store_card"),
        shape = RoundedCornerShape(MarkOsElevationTokens.HeroCornerRadius),
        containerColor = AccountDesignTokens.ProfileCardNavy,
        elevation = MarkOsElevationTokens.HeroCardElevation,
        onClick = onClickProfile
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            AccountDesignTokens.ProfileCardNavyStart,
                            AccountDesignTokens.ProfileCardNavy
                        )
                    )
                )
                .drawBehind {
                    // Restrained radial highlight at lower-right matching HTML radial-gradient
                    val sheenCenter = Offset(size.width * 1.04f, size.height * 1.02f)
                    val sheenRadius = size.width * 0.62f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                AccountDesignTokens.ProfileCardNavyGlow.copy(alpha = 0.55f),
                                AccountDesignTokens.ProfileCardNavyGlow.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = sheenCenter,
                            radius = sheenRadius
                        ),
                        radius = sheenRadius,
                        center = sheenCenter
                    )
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF465570))
                        .border(1.dp, Color(0xFF71809B).copy(alpha = 0.35f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.logo_pos_temptory),
                        contentDescription = "Store Logo",
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.width(14.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = storeName,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            lineHeight = 22.sp
                        ),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("account_store_name")
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color(0xFF42516B)
                        ) {
                            Text(
                                text = roleLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = Color.White,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 2.5.dp)
                                    .testTag("account_role_badge")
                            )
                        }

                        if (!cloudWorkspaceBadge.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xFF4F46E5),
                                modifier = Modifier
                                    .then(
                                        if (onCloudWorkspaceBadgeClick != null) {
                                            Modifier.clickable(onClick = onCloudWorkspaceBadgeClick)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .testTag("account_cloud_workspace_badge")
                            ) {
                                Text(
                                    text = cloudWorkspaceBadge,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.5.dp)
                                )
                            }
                        }
                    }

                    if (storePhone.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Phone,
                                contentDescription = null,
                                tint = Color(0xFFE5E9F1),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = storePhone.trim(),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Normal
                                ),
                                color = Color(0xFFE5E9F1),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = editProfileLabel,
                    tint = Color.White,
                    modifier = Modifier.size(19.dp)
                )
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = Color.White.copy(alpha = 0.12f)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClickProfile)
                        .padding(vertical = 6.dp)
                        .testTag("profile_card_edit_profile_label"),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Text(
                        text = editProfileLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color(0xFFF0F2F7)
                    )
                }
                Row(
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onClickStoreSettings)
                        .padding(start = 6.dp, top = 6.dp, bottom = 6.dp)
                        .testTag("profile_card_store_settings_link"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = storeSettingsLabel,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Medium
                        ),
                        color = Color(0xFFF0F2F7)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = storeSettingsLabel,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountSectionHeading(
    title: String,
    subtitle: String?
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .width(4.5.dp)
                .height(23.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(AccountDesignTokens.BrandIndigo)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = 21.sp,
                    letterSpacing = 0.sp
                ),
                color = AccountDesignTokens.PrimaryText
            )
            if (!subtitle.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(1.5.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Normal,
                        lineHeight = 16.sp
                    ),
                    color = AccountDesignTokens.SecondaryText
                )
            }
        }
    }
}

@Composable
private fun PastelAccountGrid(
    tiles: List<AccountTileSpec>,
    columns: Int,
    minCardHeight: Dp
) {
    val rows = tiles.chunked(columns)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowTiles ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowTiles.forEach { tile ->
                    AccountPastelGridCard(
                        tile = tile,
                        minHeight = minCardHeight,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                if (rowTiles.size < columns) {
                    repeat(columns - rowTiles.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun AccountPastelGridCard(
    tile: AccountTileSpec,
    minHeight: Dp,
    modifier: Modifier = Modifier
) {
    MarkOsElevatedCard(
        modifier = modifier.testTag(tile.testTag),
        shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
        containerColor = tile.surfaceColor,
        elevation = MarkOsElevationTokens.InteractiveGridElevation,
        border = MarkOsElevationTokens.SubtleTileHighlightBorder,
        onClick = tile.onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .heightIn(min = minHeight)
                .padding(start = 6.dp, end = 6.dp, top = 14.dp, bottom = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Box(
                modifier = Modifier.size(28.dp),
                contentAlignment = Alignment.Center
            ) {
                if (tile.customIcon != null) {
                    tile.customIcon.invoke()
                } else if (tile.icon != null) {
                    Icon(
                        imageVector = tile.icon,
                        contentDescription = tile.title,
                        tint = tile.iconTint,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = tile.title,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 16.5.sp,
                    letterSpacing = 0.sp
                ),
                color = AccountDesignTokens.PrimaryText,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AccountSimpleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    trailingText: String? = null,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                lineHeight = 18.sp
            ),
            color = AccountDesignTokens.PrimaryText,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (trailingText != null) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Normal
                ),
                color = AccountDesignTokens.SecondaryText,
                modifier = Modifier
                    .padding(end = 4.dp)
                    .testTag("${testTag}_value")
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AccountDesignTokens.ChevronMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

// =============================================================================
// Secondary Account Tools Menu (Top-right Settings Gear)
// Preserves Quick Access shortcuts, Loyalty Program, and Online Store (Planned)
// without altering the approved main Account page layout composition.
// =============================================================================
@Composable
fun MoreAccountToolsDialog(
    onDismiss: () -> Unit,
    onOpenCustomers: () -> Unit,
    onOpenStaff: () -> Unit,
    onOpenProductSettings: () -> Unit,
    onOpenPrinterSetup: () -> Unit,
    onOpenLoyalty: () -> Unit,
    onOpenOnlineStorePlanned: () -> Unit
) {
    val strings = LocalPosStrings.current

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(20.dp),
        containerColor = AccountDesignTokens.CardBackground,
        tonalElevation = MarkOsElevationTokens.DialogElevation,
        title = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("more_account_tools_dialog"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = strings.moreAccountTools,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = AccountDesignTokens.PrimaryText
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("more_account_tools_close")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = strings.cancel,
                        tint = AccountDesignTokens.SecondaryText,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Preserved Quick Access shortcuts
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = strings.quickAccess,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = AccountDesignTokens.SecondaryText
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickAccessToolChip(
                            title = strings.quickActionCustomers,
                            icon = Icons.Outlined.Group,
                            tint = AccountDesignTokens.AccentViolet,
                            bg = AccountDesignTokens.PastelVioletSurface,
                            testTag = "quick_access_customers",
                            onClick = {
                                onDismiss()
                                onOpenCustomers()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        QuickAccessToolChip(
                            title = strings.staffLabel,
                            icon = Icons.Outlined.Badge,
                            tint = AccountDesignTokens.AccentBlue,
                            bg = AccountDesignTokens.PastelBlueSurface,
                            testTag = "quick_access_staff",
                            onClick = {
                                onDismiss()
                                onOpenStaff()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QuickAccessToolChip(
                            title = strings.productSettings,
                            icon = Icons.Outlined.Inventory2,
                            tint = AccountDesignTokens.AccentViolet,
                            bg = AccountDesignTokens.PastelVioletSurface,
                            testTag = "quick_access_product_settings",
                            onClick = {
                                onDismiss()
                                onOpenProductSettings()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                        QuickAccessToolChip(
                            title = strings.printerSetup,
                            icon = Icons.Outlined.Print,
                            tint = AccountDesignTokens.AccentGreen,
                            bg = AccountDesignTokens.PastelGreenSurface,
                            testTag = "quick_access_printer_setup",
                            onClick = {
                                onDismiss()
                                onOpenPrinterSetup()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        )
                    }
                }

                HorizontalDivider(color = AccountDesignTokens.DividerColor)

                // Preserved Loyalty Program & Online Store (Planned)
                Column(modifier = Modifier.fillMaxWidth()) {
                    MoreAccountToolRow(
                        icon = Icons.Outlined.CardGiftcard,
                        title = strings.loyaltyProgram,
                        badge = null,
                        testTag = "menu_loyalty_program",
                        onClick = {
                            onDismiss()
                            onOpenLoyalty()
                        }
                    )
                    HorizontalDivider(color = AccountDesignTokens.DividerColor)
                    MoreAccountToolRow(
                        icon = Icons.Outlined.Storefront,
                        title = strings.onlineStore,
                        badge = strings.plannedBadge,
                        testTag = "account_online_store",
                        onClick = {
                            onDismiss()
                            onOpenOnlineStorePlanned()
                        }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.done, color = AccountDesignTokens.BrandIndigo, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
private fun QuickAccessToolChip(
    title: String,
    icon: ImageVector,
    tint: Color,
    bg: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 15.5.sp
                ),
                color = AccountDesignTokens.PrimaryText,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun MoreAccountToolRow(
    icon: ImageVector,
    title: String,
    badge: String?,
    testTag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = title,
            tint = AccountDesignTokens.BrandIndigo,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            ),
            color = AccountDesignTokens.PrimaryText,
            modifier = Modifier.weight(1f)
        )
        if (!badge.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AccountDesignTokens.PageBackground
            ) {
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = AccountDesignTokens.SecondaryText,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = AccountDesignTokens.ChevronMuted,
            modifier = Modifier.size(18.dp)
        )
    }
}

// =============================================================================
// Sub-screen: Tax Settings (reuses StoreSettingsEntity fields directly)
// =============================================================================
@Composable
fun TaxSettingsSubScreen(
    currentSettings: StoreSettingsEntity,
    onSave: (StoreSettingsEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var enableTax by remember(currentSettings) { mutableStateOf(currentSettings.enableTaxCompliance) }
    var taxId by remember(currentSettings) { mutableStateOf(currentSettings.taxId) }
    var defaultRateText by remember(currentSettings) {
        mutableStateOf(
            if (currentSettings.defaultTaxRate == 0.0) "0"
            else currentSettings.defaultTaxRate.toString().removeSuffix(".0")
        )
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AccountDesignTokens.PageBackground)
            .testTag("tax_settings_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            MarkOsElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                containerColor = AccountDesignTokens.CardBackground,
                elevation = MarkOsElevationTokens.StandardCardElevation
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Enable GST / Tax Fields",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = AccountDesignTokens.PrimaryText
                            )
                            Text(
                                text = "Show GST rate, HSN/SAC and tax breakdowns in products and bills.",
                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                                color = AccountDesignTokens.SecondaryText
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = enableTax,
                            onCheckedChange = { enableTax = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AccountDesignTokens.BrandIndigo
                            ),
                            modifier = Modifier.testTag("tax_settings_enable_switch")
                        )
                    }

                    HorizontalDivider(color = AccountDesignTokens.DividerColor)

                    OutlinedTextField(
                        value = taxId,
                        onValueChange = { taxId = it },
                        label = { Text("GSTIN / Tax Registration ID") },
                        placeholder = { Text("e.g., 27AABCU9603R1ZM") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tax_settings_gstin_input")
                    )

                    OutlinedTextField(
                        value = defaultRateText,
                        onValueChange = { input ->
                            if (input.isEmpty() || input.matches(Regex("^\\d{0,2}(\\.\\d{0,2})?$"))) {
                                defaultRateText = input
                            }
                        },
                        label = { Text("Default Tax Rate (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tax_settings_rate_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("0", "5", "12", "18", "28").forEach { rate ->
                            val selected = defaultRateText == rate
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (selected) AccountDesignTokens.BrandIndigo else Color(0xFFF1F5F9),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { defaultRateText = rate }
                            ) {
                                Text(
                                    text = "$rate%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (selected) Color.White else AccountDesignTokens.PrimaryText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            val parsedRate = defaultRateText.toDoubleOrNull()?.coerceIn(0.0, 100.0) ?: 0.0
                            onSave(
                                currentSettings.copy(
                                    enableTaxCompliance = enableTax,
                                    taxId = taxId.trim(),
                                    defaultTaxRate = parsedRate
                                )
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccountDesignTokens.BrandIndigo),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("tax_settings_save_button")
                    ) {
                        Text("Save Tax Settings", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// =============================================================================
// Sub-screen: Language & Currency (reuses the exact same persisted StoreSettingsEntity state)
// =============================================================================
@Composable
fun LanguageCurrencySubScreen(
    currentSettings: StoreSettingsEntity,
    onSelectLanguage: (String) -> Unit,
    onSelectCurrencySymbol: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AccountDesignTokens.PageBackground)
            .testTag("language_currency_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LanguageSelectionCard(
                currentLanguageCode = currentSettings.languageCode,
                onSelectLanguage = onSelectLanguage
            )
        }
        item {
            CurrencyDisplaySelectionCard(
                currentCurrencySymbol = currentSettings.currencySymbol,
                onSelectCurrencySymbol = onSelectCurrencySymbol
            )
        }
    }
}

// =============================================================================
// Sub-screen: App Customization (Language, Currency symbol, Appearance planned)
// =============================================================================
@Composable
fun AppCustomizationSubScreen(
    currentSettings: StoreSettingsEntity,
    onSelectLanguage: (String) -> Unit,
    onSelectCurrencySymbol: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AccountDesignTokens.PageBackground)
            .testTag("app_customization_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Language (shared single-source-of-truth card)
        item {
            LanguageSelectionCard(
                currentLanguageCode = currentSettings.languageCode,
                onSelectLanguage = onSelectLanguage
            )
        }

        // 2. Currency Display Symbol (shared single-source-of-truth card)
        item {
            CurrencyDisplaySelectionCard(
                currentCurrencySymbol = currentSettings.currencySymbol,
                onSelectCurrencySymbol = onSelectCurrencySymbol
            )
        }

        // 3. Appearance (Clearly marked Planned)
        item {
            MarkOsElevatedCard(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                containerColor = AccountDesignTokens.CardBackground,
                elevation = MarkOsElevationTokens.StandardCardElevation
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Appearance",
                            tint = AccountDesignTokens.SecondaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Appearance & Dark Theme",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = AccountDesignTokens.PrimaryText
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = AccountDesignTokens.PageBackground
                            ) {
                                Text(
                                    text = "Planned",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = AccountDesignTokens.PlannedBadgeText,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Theme and display density preferences will be available in a future update.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                            color = AccountDesignTokens.SecondaryText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LanguageSelectionCard(
    currentLanguageCode: String,
    onSelectLanguage: (String) -> Unit
) {
    MarkOsElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
        containerColor = AccountDesignTokens.CardBackground,
        elevation = MarkOsElevationTokens.StandardCardElevation
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Language,
                    contentDescription = "Language",
                    tint = AccountDesignTokens.BrandIndigo,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Language",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = AccountDesignTokens.PrimaryText
                )
            }
            Text(
                text = "Applies across supported screens and receipts.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = AccountDesignTokens.SecondaryText
            )

            PosLanguage.entries.forEach { lang ->
                val isSelected = lang.code == currentLanguageCode
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectLanguage(lang.code) }
                        .testTag("customization_lang_${lang.code}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) AccountDesignTokens.BrandIndigoTint else AccountDesignTokens.PageBackground,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) AccountDesignTokens.BrandIndigo else AccountDesignTokens.DividerColor
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${lang.nativeLabel} (${lang.englishLabel})",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) AccountDesignTokens.BrandIndigo else AccountDesignTokens.PrimaryText
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "Selected",
                                tint = AccountDesignTokens.BrandIndigo,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CurrencyDisplaySelectionCard(
    currentCurrencySymbol: String,
    onSelectCurrencySymbol: (String) -> Unit
) {
    val currencies = remember {
        listOf(
            "₹" to "Indian Rupee (₹)",
            "$" to "US Dollar ($)",
            "€" to "Euro (€)",
            "£" to "British Pound (£)",
            "د.إ" to "UAE Dirham (د.إ)"
        )
    }

    MarkOsElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
        containerColor = AccountDesignTokens.CardBackground,
        elevation = MarkOsElevationTokens.StandardCardElevation
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.PointOfSale,
                    contentDescription = "Currency",
                    tint = Color(0xFF059669),
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Currency Display",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = AccountDesignTokens.PrimaryText
                )
            }
            Text(
                text = "Updates the currency symbol shown on prices and receipts without converting existing numbers.",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.5.sp),
                color = AccountDesignTokens.SecondaryText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                currencies.take(3).forEach { (symbol, label) ->
                    val selected = currentCurrencySymbol == symbol
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectCurrencySymbol(symbol) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) AccountDesignTokens.BrandIndigoTint else AccountDesignTokens.PageBackground,
                        border = BorderStroke(
                            1.dp,
                            if (selected) AccountDesignTokens.BrandIndigo else AccountDesignTokens.DividerColor
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = symbol,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = if (selected) AccountDesignTokens.BrandIndigo else AccountDesignTokens.PrimaryText
                            )
                            Text(
                                text = label.substringBefore(" ("),
                                fontSize = 11.sp,
                                color = AccountDesignTokens.SecondaryText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

// =============================================================================
// Sub-screen: Suppliers / Vendors (Reuses existing expenseVendors repository)
// =============================================================================
@Composable
fun SuppliersSubScreen(
    vendors: List<ExpenseVendorEntity>,
    onAddVendor: (name: String, category: String, phone: String, gstin: String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(AccountDesignTokens.PageBackground)
            .testTag("suppliers_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${vendors.size} Saved Suppliers",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = AccountDesignTokens.PrimaryText
                    )
                    Text(
                        text = "Shared with Purchases and Expenses",
                        style = MaterialTheme.typography.bodySmall,
                        color = AccountDesignTokens.SecondaryText
                    )
                }
                Button(
                    onClick = { showAddDialog = true },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccountDesignTokens.BrandIndigo),
                    modifier = Modifier.testTag("suppliers_add_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add")
                }
            }
        }

        if (vendors.isEmpty()) {
            item {
                MarkOsElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                    containerColor = AccountDesignTokens.CardBackground,
                    elevation = MarkOsElevationTokens.StandardCardElevation
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalShipping,
                            contentDescription = null,
                            tint = AccountDesignTokens.ChevronMuted,
                            modifier = Modifier.size(32.dp)
                        )
                        Text(
                            text = "No suppliers added yet",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = AccountDesignTokens.PrimaryText
                        )
                        Text(
                            text = "Add your regular wholesalers or distributors to reuse them during purchases and expense entry.",
                            style = MaterialTheme.typography.bodySmall,
                            color = AccountDesignTokens.SecondaryText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(vendors, key = { it.id }) { vendor ->
                MarkOsElevatedCard(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
                    containerColor = AccountDesignTokens.CardBackground,
                    elevation = MarkOsElevationTokens.StandardCardElevation
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFFFFBEB)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocalShipping,
                                contentDescription = vendor.name,
                                tint = Color(0xFFD97706),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vendor.name,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = AccountDesignTokens.PrimaryText
                            )
                            val meta = listOfNotNull(
                                vendor.defaultCategory.takeIf { it.isNotBlank() },
                                vendor.phone.takeIf { it.isNotBlank() },
                                vendor.gstin.takeIf { it.isNotBlank() }?.let { "GSTIN: $it" }
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AccountDesignTokens.SecondaryText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("Inventory") }
        var phone by remember { mutableStateOf("") }
        var gstin by remember { mutableStateOf("") }
        var errorText by remember { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Supplier", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = {
                            name = it
                            errorText = null
                        },
                        label = { Text("Supplier Name *") },
                        singleLine = true,
                        isError = errorText != null,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("Default Category") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Phone (Optional)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gstin,
                        onValueChange = { gstin = it },
                        label = { Text("GSTIN (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (errorText != null) {
                        Text(errorText!!, color = AccountDesignTokens.LogoutRed, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.trim().isEmpty()) {
                            errorText = "Supplier name is required."
                        } else {
                            onAddVendor(name.trim(), category.trim().ifBlank { "General" }, phone.trim(), gstin.trim())
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccountDesignTokens.BrandIndigo)
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            },
            shape = RoundedCornerShape(16.dp)
        )
    }
}

// =============================================================================
// Honest Planned & Informational Modals (no fake integrations or fake dates)
// =============================================================================
@Composable
fun AccountPlannedFeatureDialog(
    title: String,
    summary: String,
    highlights: List<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(title, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = AccountDesignTokens.PlannedBadgeBg
                ) {
                    Text(
                        text = "Planned",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = AccountDesignTokens.PlannedBadgeText,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccountDesignTokens.SecondaryText
                )
                highlights.forEach { item ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text("•", color = AccountDesignTokens.BrandIndigo, fontWeight = FontWeight.Bold)
                        Text(
                            text = item,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                            color = AccountDesignTokens.PrimaryText
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = AccountDesignTokens.BrandIndigo)
            ) {
                Text("Got it")
            }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun SyncAndDevicesDialog(
    syncPreferenceEnabled: Boolean,
    onToggleSyncPreference: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sync & Devices", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "This device operates offline-first using local storage. Cloud multi-device pairing is not yet connected.",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                    color = AccountDesignTokens.SecondaryText
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AccountDesignTokens.PageBackground,
                    border = BorderStroke(1.dp, AccountDesignTokens.DividerColor)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Sync Preference",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = AccountDesignTokens.PrimaryText
                            )
                            Text(
                                text = if (syncPreferenceEnabled) "Ready when cloud sync is configured" else "Local-only mode",
                                style = MaterialTheme.typography.bodySmall,
                                color = AccountDesignTokens.SecondaryText
                            )
                        }
                        Switch(
                            checked = syncPreferenceEnabled,
                            onCheckedChange = onToggleSyncPreference,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AccountDesignTokens.BrandIndigo
                            ),
                            modifier = Modifier.testTag("sync_switch")
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        shape = RoundedCornerShape(16.dp)
    )
}

@Composable
fun AboutAppDialog(
    appVersionLabel: String,
    versionCode: Int = BuildConfig.VERSION_CODE,
    onDismiss: () -> Unit,
    onReplayLaunchAnimation: (() -> Unit)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("About App", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Mark OS",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = AccountDesignTokens.PrimaryText
                )
                Text(
                    text = "Clarity. Control. Confidence.",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = AccountDesignTokens.BrandIndigo,
                    modifier = Modifier.testTag("about_app_tagline_text")
                )
                Text(
                    text = "Version $appVersionLabel (Build $versionCode)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccountDesignTokens.SecondaryText,
                    modifier = Modifier.testTag("about_app_version_text")
                )
                Text(
                    text = "Designed for retail stores, restaurants, groceries and small businesses with local-first billing, stock tracking and GST reporting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = AccountDesignTokens.SecondaryText
                )
                if (BuildConfig.DEBUG && onReplayLaunchAnimation != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            onDismiss()
                            onReplayLaunchAnimation()
                        },
                        modifier = Modifier.testTag("debug_replay_launch_button")
                    ) {
                        Text(
                            text = "Replay Launch Animation (Debug)",
                            color = AccountDesignTokens.BrandIndigo,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
        shape = RoundedCornerShape(16.dp)
    )
}
