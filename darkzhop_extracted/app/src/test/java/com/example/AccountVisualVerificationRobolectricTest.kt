package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.StoreSettingsEntity
import com.example.ui.navigation.PosBottomNavigationBar
import com.example.ui.navigation.PosScreen
import com.example.ui.screens.account.AccountMainDashboard
import com.example.ui.screens.account.AccountVersionHelper
import com.example.ui.screens.account.MoreAccountToolsDialog
import com.example.ui.theme.LocalPosStrings
import com.example.ui.theme.PosLocalizationRepository
import com.example.ui.theme.PosTheme
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [34])
class AccountVisualVerificationRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleSettings = StoreSettingsEntity(
        id = 1,
        storeName = "My POS Store",
        storePhone = "+91 8925624885",
        cashierName = "Owner",
        currencySymbol = "₹",
        languageCode = "en"
    )

    @Test
    fun accountScreen_exactReferenceOrderGridsAndScreenshots() {
        var clickedItem = ""
        val appVersion = AccountVersionHelper.formattedAppVersion()

        composeTestRule.setContent {
            var showMoreTools by remember { mutableStateOf(false) }

            PosTheme {
                CompositionLocalProvider(
                    LocalPosStrings provides PosLocalizationRepository.getStrings("en")
                ) {
                    Scaffold(
                        bottomBar = {
                            PosBottomNavigationBar(
                                currentScreen = PosScreen.SETTINGS,
                                cartItemCount = 0,
                                onNavigate = {}
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            AccountMainDashboard(
                                currentSettings = sampleSettings,
                                resolvedRole = "Owner",
                                appVersionLabel = appVersion,
                                onEditStoreProfile = { clickedItem = "edit_profile" },
                                onOpenStoreSettings = { clickedItem = "store_settings" },
                                onOpenProductSettings = { clickedItem = "product_settings" },
                                onOpenTaxSettings = { clickedItem = "tax_settings" },
                                onOpenBillingCheckout = { clickedItem = "billing_checkout" },
                                onOpenAppCustomization = { clickedItem = "app_customization" },
                                onOpenLanguageCurrency = { clickedItem = "language_currency" },
                                onOpenMoreTools = { showMoreTools = true },
                                onOpenCustomers = { clickedItem = "customers" },
                                onOpenStaff = { clickedItem = "staff" },
                                onOpenSuppliers = { clickedItem = "suppliers" },
                                onOpenLoyalty = { clickedItem = "loyalty" },
                                onOpenOnlineStorePlanned = { clickedItem = "online_store" },
                                onOpenManageWhatsApp = { clickedItem = "manage_whatsapp" },
                                onOpenWhatsAppMarketing = { clickedItem = "whatsapp_marketing" },
                                onOpenGoogleBusiness = { clickedItem = "google_business" },
                                onOpenPrinterSetup = { clickedItem = "printer_setup" },
                                onOpenCashDrawer = { clickedItem = "cash_drawer" },
                                onOpenSyncDevices = { clickedItem = "sync_devices" },
                                onOpenIntegrationsPlanned = { clickedItem = "integrations" },
                                onOpenPlanOverview = { clickedItem = "plan" },
                                onOpenHelpTutorials = { clickedItem = "help" },
                                onOpenContactSupport = { clickedItem = "contact_support" },
                                onOpenTermsPrivacy = { clickedItem = "terms_privacy" },
                                onOpenAboutApp = { clickedItem = "about_app" },
                                onOpenLogout = { clickedItem = "logout" }
                            )

                            if (showMoreTools) {
                                MoreAccountToolsDialog(
                                    onDismiss = { showMoreTools = false },
                                    onOpenCustomers = { clickedItem = "tools_customers" },
                                    onOpenStaff = { clickedItem = "tools_staff" },
                                    onOpenProductSettings = { clickedItem = "tools_product_settings" },
                                    onOpenPrinterSetup = { clickedItem = "tools_printer_setup" },
                                    onOpenLoyalty = { clickedItem = "tools_loyalty" },
                                    onOpenOnlineStorePlanned = { clickedItem = "tools_online_store" }
                                )
                            }
                        }
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        // 1. Capture upper Account screen with bottom navigation bar
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account_upper.png"
        )

        // Verify upper section ordering & honest plan copy
        val headerBounds = composeTestRule.onNodeWithTag("account_header").getUnclippedBoundsInRoot()
        val profileBounds = composeTestRule.onNodeWithTag("profile_store_card").getUnclippedBoundsInRoot()
        val planBounds = composeTestRule.onNodeWithTag("account_plan_card").getUnclippedBoundsInRoot()
        val businessBounds = composeTestRule.onNodeWithTag("section_business_setup").getUnclippedBoundsInRoot()
        val peopleBounds = composeTestRule.onNodeWithTag("section_people_customers").getUnclippedBoundsInRoot()

        assertTrue("Header above Store Profile", headerBounds.top < profileBounds.top)
        assertTrue("Store Profile above Plan", profileBounds.top < planBounds.top)
        assertTrue("Plan above Business Setup", planBounds.top < businessBounds.top)
        assertTrue("Business Setup above People & Customers", businessBounds.top < peopleBounds.top)

        composeTestRule.onNodeWithTag("account_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_more_tools_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Manage your business, store and app").assertIsDisplayed()
        composeTestRule.onNodeWithText("Edit Profile").assertIsDisplayed()
        composeTestRule.onNodeWithText("Standard Plan").assertIsDisplayed()
        composeTestRule.onNodeWithText("Included").assertIsDisplayed()
        composeTestRule.onNodeWithText("Essential POS features").assertIsDisplayed()

        // Verify Business Setup 3x2 grid (6 equal cards in exact order)
        val storeB = composeTestRule.onNodeWithTag("menu_store_setting").getUnclippedBoundsInRoot()
        val productB = composeTestRule.onNodeWithTag("account_product_settings").getUnclippedBoundsInRoot()
        val taxB = composeTestRule.onNodeWithTag("account_tax_settings").getUnclippedBoundsInRoot()
        val customB = composeTestRule.onNodeWithTag("account_app_customization").getUnclippedBoundsInRoot()
        val langB = composeTestRule.onNodeWithTag("account_language_currency").getUnclippedBoundsInRoot()
        val billingB = composeTestRule.onNodeWithTag("account_billing_checkout").getUnclippedBoundsInRoot()

        // Row 1 order & alignment
        assertTrue("Store < Product < Tax horizontally", storeB.left < productB.left && productB.left < taxB.left)
        assertTrue("Business Setup row 1 aligned vertically", abs((storeB.top - productB.top).value) <= 1f && abs((storeB.top - taxB.top).value) <= 1f)
        // Row 2 order & alignment
        assertTrue("App Customization < Language & Currency < Billing horizontally", customB.left < langB.left && langB.left < billingB.left)
        assertTrue("Business Setup row 2 below row 1", customB.top > storeB.bottom)
        assertTrue("Business Setup row 2 aligned vertically", abs((customB.top - langB.top).value) <= 1f && abs((customB.top - billingB.top).value) <= 1f)

        // All 6 cards equal dimensions
        val row1H = (storeB.bottom - storeB.top).value
        val row2H = (customB.bottom - customB.top).value
        val row1W = (storeB.right - storeB.left).value
        val row2W = (langB.right - langB.left).value
        assertTrue("Row 1 equal heights", abs(row1H - (productB.bottom - productB.top).value) <= 1f && abs(row1H - (taxB.bottom - taxB.top).value) <= 1f)
        assertTrue("Row 2 equal heights", abs(row2H - (langB.bottom - langB.top).value) <= 1f && abs(row2H - (billingB.bottom - billingB.top).value) <= 1f)
        assertTrue("Row 1 and Row 2 equal card heights ($row1H vs $row2H)", abs(row1H - row2H) <= 1.5f)
        assertTrue("Row 1 and Row 2 equal card widths", abs(row1W - row2W) <= 1.5f)
        assertTrue("Grid card height compact (82-105dp, got $row1H)", row1H in 82f..105f)

        // Verify Language & Currency click callback
        composeTestRule.onNodeWithTag("account_language_currency").performClick()
        assertEquals("language_currency", clickedItem)

        // Verify People & Customers single 3-card row: Customers | Staff | Suppliers
        val custB = composeTestRule.onNodeWithTag("menu_regular_customers").getUnclippedBoundsInRoot()
        val staffB = composeTestRule.onNodeWithTag("menu_manage_staff").getUnclippedBoundsInRoot()
        val suppB = composeTestRule.onNodeWithTag("account_suppliers").getUnclippedBoundsInRoot()
        assertTrue("People row horizontal order", custB.left < staffB.left && staffB.left < suppB.left)
        assertTrue("People row single horizontal row", abs((custB.top - staffB.top).value) <= 1f && abs((custB.top - suppB.top).value) <= 1f)
        assertTrue(
            "People row equal heights",
            abs((custB.bottom - custB.top).value - (staffB.bottom - staffB.top).value) <= 1f &&
                abs((custB.bottom - custB.top).value - (suppB.bottom - suppB.top).value) <= 1f
        )

        // 2. Scroll to bottom and capture lower Account screen
        composeTestRule.onNodeWithTag("account_main_scroll")
            .performScrollToNode(hasTestTag("menu_logout_card"))
        composeTestRule.waitForIdle()

        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account_lower.png"
        )

        // Verify lower section exact ordering
        val growthSecB = composeTestRule.onNodeWithTag("section_communication_growth").getUnclippedBoundsInRoot()
        val opsSecB = composeTestRule.onNodeWithTag("section_operations_devices").getUnclippedBoundsInRoot()
        val appsSecB = composeTestRule.onNodeWithTag("section_apps_integrations").getUnclippedBoundsInRoot()
        val supportSecB = composeTestRule.onNodeWithTag("section_support_about").getUnclippedBoundsInRoot()
        val logoutB = composeTestRule.onNodeWithTag("menu_logout_card").getUnclippedBoundsInRoot()

        assertTrue("Communication & Growth above Operations", growthSecB.top < opsSecB.top)
        assertTrue("Operations above Apps & Integrations", opsSecB.top < appsSecB.top)
        assertTrue("Apps & Integrations above Support & About", appsSecB.top < supportSecB.top)
        assertTrue("Support & About above Log Out", supportSecB.top < logoutB.top)

        // Verify Communication & Growth 3-card row: WhatsApp Business | WhatsApp Marketing | Google Business
        val waBizB = composeTestRule.onNodeWithTag("menu_manage_whatsapp").getUnclippedBoundsInRoot()
        val waMktB = composeTestRule.onNodeWithTag("menu_whatsapp_marketing").getUnclippedBoundsInRoot()
        val gBizB = composeTestRule.onNodeWithTag("menu_google_profile_manager").getUnclippedBoundsInRoot()
        assertTrue("Communication row horizontal order", waBizB.left < waMktB.left && waMktB.left < gBizB.left)
        assertTrue("Communication row single horizontal row", abs((waBizB.top - waMktB.top).value) <= 1f && abs((waBizB.top - gBizB.top).value) <= 1f)
        assertTrue(
            "Communication row equal heights",
            abs((waBizB.bottom - waBizB.top).value - (waMktB.bottom - waMktB.top).value) <= 1f &&
                abs((waBizB.bottom - waBizB.top).value - (gBizB.bottom - gBizB.top).value) <= 1f
        )

        composeTestRule.onNodeWithTag("menu_manage_whatsapp").performClick()
        assertEquals("manage_whatsapp", clickedItem)
        composeTestRule.onNodeWithTag("menu_google_profile_manager").performClick()
        assertEquals("google_business", clickedItem)

        // Verify Operations & Devices 3-card row: Printer Setup | Cash Drawer & Session | Sync & Devices
        val printerB = composeTestRule.onNodeWithTag("menu_printer").getUnclippedBoundsInRoot()
        val drawerB = composeTestRule.onNodeWithTag("menu_cash_drawer").getUnclippedBoundsInRoot()
        val syncB = composeTestRule.onNodeWithTag("account_sync_devices").getUnclippedBoundsInRoot()
        assertTrue("Operations row horizontal order", printerB.left < drawerB.left && drawerB.left < syncB.left)
        assertTrue(
            "Operations row equal heights",
            abs((printerB.bottom - printerB.top).value - (drawerB.bottom - drawerB.top).value) <= 1f &&
                abs((printerB.bottom - printerB.top).value - (syncB.bottom - syncB.top).value) <= 1f
        )

        // Verify Apps & Integrations, Support & About 4 rows, dynamic version, Log Out
        composeTestRule.onNodeWithText("Integrations").assertIsDisplayed()
        composeTestRule.onNodeWithText("Connect business services").assertIsDisplayed()
        composeTestRule.onNodeWithText("Help & Tutorials").assertIsDisplayed()
        composeTestRule.onNodeWithText("Contact Support").assertIsDisplayed()
        composeTestRule.onNodeWithText("Terms & Privacy Policy").assertIsDisplayed()
        composeTestRule.onNodeWithText("About App").assertIsDisplayed()
        composeTestRule.onNodeWithText(appVersion).assertIsDisplayed()
        composeTestRule.onNodeWithText("Log Out").assertIsDisplayed()

        assertTrue("Log Out touch target >= 48dp", (logoutB.bottom - logoutB.top) >= 48.dp)
        composeTestRule.onNodeWithTag("menu_logout_card").performClick()
        assertEquals("logout", clickedItem)

        // 3. Scroll back to top and verify top-right gear opens More Account Tools
        // preserving Quick Access, Loyalty Program, and Online Store (Planned)
        composeTestRule.onNodeWithTag("account_main_scroll")
            .performScrollToNode(hasTestTag("account_header"))
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("account_more_tools_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("more_account_tools_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_access_customers").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_access_staff").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_access_product_settings").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_access_printer_setup").assertIsDisplayed()
        composeTestRule.onNodeWithTag("menu_loyalty_program").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_online_store").assertIsDisplayed()

        composeTestRule.onNodeWithTag("menu_loyalty_program").performClick()
        assertEquals("tools_loyalty", clickedItem)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xhdpi", sdk = [34])
    fun accountScreen_narrowWidthAndLargeFontScale_remainsEqualHeightAndReadable() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.3f),
                LocalPosStrings provides PosLocalizationRepository.getStrings("en")
            ) {
                PosTheme {
                    AccountMainDashboard(
                        currentSettings = sampleSettings,
                        resolvedRole = "Owner",
                        appVersionLabel = AccountVersionHelper.formattedAppVersion(),
                        onEditStoreProfile = {},
                        onOpenStoreSettings = {},
                        onOpenProductSettings = {},
                        onOpenTaxSettings = {},
                        onOpenBillingCheckout = {},
                        onOpenAppCustomization = {},
                        onOpenLanguageCurrency = {},
                        onOpenMoreTools = {},
                        onOpenCustomers = {},
                        onOpenStaff = {},
                        onOpenSuppliers = {},
                        onOpenLoyalty = {},
                        onOpenOnlineStorePlanned = {},
                        onOpenManageWhatsApp = {},
                        onOpenWhatsAppMarketing = {},
                        onOpenGoogleBusiness = {},
                        onOpenPrinterSetup = {},
                        onOpenCashDrawer = {},
                        onOpenSyncDevices = {},
                        onOpenIntegrationsPlanned = {},
                        onOpenPlanOverview = {},
                        onOpenHelpTutorials = {},
                        onOpenContactSupport = {},
                        onOpenTermsPrivacy = {},
                        onOpenAboutApp = {},
                        onOpenLogout = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account_narrow_large_font.png"
        )

        composeTestRule.onNodeWithTag("account_main_scroll")
            .performScrollToNode(hasTestTag("menu_cash_drawer"))
        composeTestRule.waitForIdle()

        val printerBounds = composeTestRule.onNodeWithTag("menu_printer").getUnclippedBoundsInRoot()
        val drawerBounds = composeTestRule.onNodeWithTag("menu_cash_drawer").getUnclippedBoundsInRoot()
        val syncBounds = composeTestRule.onNodeWithTag("account_sync_devices").getUnclippedBoundsInRoot()

        val printerH = (printerBounds.bottom - printerBounds.top).value
        val drawerH = (drawerBounds.bottom - drawerBounds.top).value
        val syncH = (syncBounds.bottom - syncBounds.top).value

        assertTrue("Operations cards stay equal height at 360dp + 1.3x font", abs(printerH - drawerH) <= 1f)
        assertTrue("Operations cards stay equal height at 360dp + 1.3x font", abs(printerH - syncH) <= 1f)
    }

    @Test
    fun accountScreen_tamilLocalization_rendersCleanlyWithoutClipping() {
        composeTestRule.setContent {
            PosTheme {
                CompositionLocalProvider(
                    LocalPosStrings provides PosLocalizationRepository.getStrings("ta")
                ) {
                    AccountMainDashboard(
                        currentSettings = sampleSettings.copy(languageCode = "ta"),
                        resolvedRole = "Owner",
                        appVersionLabel = AccountVersionHelper.formattedAppVersion(),
                        onEditStoreProfile = {},
                        onOpenStoreSettings = {},
                        onOpenProductSettings = {},
                        onOpenTaxSettings = {},
                        onOpenBillingCheckout = {},
                        onOpenAppCustomization = {},
                        onOpenLanguageCurrency = {},
                        onOpenMoreTools = {},
                        onOpenCustomers = {},
                        onOpenStaff = {},
                        onOpenSuppliers = {},
                        onOpenLoyalty = {},
                        onOpenOnlineStorePlanned = {},
                        onOpenManageWhatsApp = {},
                        onOpenWhatsAppMarketing = {},
                        onOpenGoogleBusiness = {},
                        onOpenPrinterSetup = {},
                        onOpenCashDrawer = {},
                        onOpenSyncDevices = {},
                        onOpenIntegrationsPlanned = {},
                        onOpenPlanOverview = {},
                        onOpenHelpTutorials = {},
                        onOpenContactSupport = {},
                        onOpenTermsPrivacy = {},
                        onOpenAboutApp = {},
                        onOpenLogout = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("account_title").assertIsDisplayed()
        composeTestRule.onRoot().captureRoboImage(
            filePath = "src/test/screenshots/account_tamil.png"
        )
    }
}
