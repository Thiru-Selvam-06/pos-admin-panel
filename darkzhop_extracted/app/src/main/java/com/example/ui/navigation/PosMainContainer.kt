package com.example.ui.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.PosCheckoutScreen
import com.example.ui.screens.ProductsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.viewmodel.PosViewModel

import androidx.compose.runtime.CompositionLocalProvider
import com.example.ui.components.GuidedTutorialOverlay
import com.example.ui.components.WelcomeOnboardingContent
import com.example.ui.viewmodel.StartupReadinessState
import com.example.ui.screens.reports.StaffReportScreen
import com.example.ui.screens.reports.StaffReportViewTab
import com.example.ui.screens.reports.customer.CustomerDataReportScreen
import com.example.ui.screens.reports.expenses.ExpensesFlowContainer
import com.example.ui.screens.reports.purchaseexpense.PurchaseExpenseReportScreen
import com.example.ui.screens.reports.returns.InvoiceWithReturnsHost
import com.example.ui.screens.reports.returns.ReturnsAndRefundsFlowContainer
import com.example.ui.theme.LocalPosStrings
import com.example.ui.theme.PosLocalizationRepository

enum class HomeQuickDestination {
    PURCHASE,
    EXPENSE,
    ATTENDANCE,
    CUSTOMERS,
    RETURNS_HISTORY
}

private val NavActiveColor = Color(0xFF4F46E5)
private val NavInactiveColor = Color(0xFF64748B)
private val NavSurfaceBg = Color(0xFFFFFFFF)
private val NavBorderColor = Color(0xFFE8ECF4)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosMainContainer(
    viewModel: PosViewModel,
    modifier: Modifier = Modifier,
    cloudViewModel: com.example.ui.viewmodel.CloudConnectionViewModel? = null,
    onDarkStatusBarSurfaceChanged: (Boolean) -> Unit = {},
    onReplayLaunchAnimation: (() -> Unit)? = null
) {
    var currentScreen by remember { mutableStateOf(PosScreen.DASHBOARD) }
    var activeHomeQuickDestination by remember { mutableStateOf<HomeQuickDestination?>(null) }
    var openCloudSyncOnSettings by remember { mutableStateOf(false) }

    val handleConfirmLogout: () -> Unit = {
        val resetLocalWorkspace: () -> Unit = {
            activeHomeQuickDestination = null
            openCloudSyncOnSettings = false
            currentScreen = PosScreen.DASHBOARD
            viewModel.resetActiveSessionForLogout()
        }
        if (cloudViewModel != null) {
            cloudViewModel.performFullLogout(onWorkspaceReset = resetLocalWorkspace)
        } else {
            resetLocalWorkspace()
        }
    }
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val startupReadinessState by viewModel.startupReadinessState.collectAsStateWithLifecycle()
    val activeTutorialStep by viewModel.activeTutorialStep.collectAsStateWithLifecycle()
    val checkoutState by viewModel.checkoutState.collectAsStateWithLifecycle()
    val selectedSaleDetail by viewModel.selectedSaleDetail.collectAsStateWithLifecycle()
    val selectedSaleOverlayMode by viewModel.selectedSaleOverlayMode.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val cartItemCount = remember(cart) { cart.sumOf { it.quantity } }
    val localizedStrings = remember(settings.languageCode) {
        PosLocalizationRepository.getStrings(settings.languageCode)
    }

    val isWelcomeOnboardingVisible =
        startupReadinessState is StartupReadinessState.Ready && !settings.onboardingCompleted
    val isDarkStatusBarSurface = !isWelcomeOnboardingVisible &&
        selectedSaleDetail == null &&
        currentScreen == PosScreen.DASHBOARD &&
        activeHomeQuickDestination == null

    LaunchedEffect(isDarkStatusBarSurface) {
        onDarkStatusBarSurfaceChanged(isDarkStatusBarSurface)
    }

    LaunchedEffect(snackbarMessage) {
        snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissSnackbar()
        }
    }

    CompositionLocalProvider(LocalPosStrings provides localizedStrings) {
        BoxWithConstraints(modifier = modifier.fillMaxSize()) {
            val isWideScreen = maxWidth > 600.dp

            val backgroundSemanticsModifier = if (selectedSaleDetail != null) {
                Modifier.clearAndSetSemantics {}
            } else {
                Modifier
            }

            if (isWideScreen) {
                // Tablet / Desktop layout with NavigationRail
                Row(modifier = Modifier.fillMaxSize().then(backgroundSemanticsModifier)) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = NavSurfaceBg,
                        contentColor = NavInactiveColor
                    ) {
                        PosScreen.entries.forEach { screen ->
                            val isSelected = currentScreen == screen
                            val localizedLabel = when (screen) {
                                PosScreen.DASHBOARD -> localizedStrings.navHome
                                PosScreen.PRODUCTS -> localizedStrings.navProducts
                                PosScreen.POS -> localizedStrings.navBillShort
                                PosScreen.REPORTS -> localizedStrings.navReports
                                PosScreen.SETTINGS -> localizedStrings.navAccount
                                else -> screen.title
                            }
                            NavigationRailItem(
                                selected = isSelected,
                                onClick = {
                                    activeHomeQuickDestination = null
                                    if (screen == PosScreen.REPORTS && currentScreen == PosScreen.REPORTS) {
                                        viewModel.resetReportsToOverview()
                                    } else {
                                        currentScreen = screen
                                    }
                                },
                                icon = {
                                    if (screen == PosScreen.POS && cartItemCount > 0) {
                                        BadgedBox(badge = {
                                            Badge(containerColor = MaterialTheme.colorScheme.error) {
                                                Text("$cartItemCount", color = Color.White)
                                            }
                                        }) {
                                            Icon(
                                                imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                                                contentDescription = localizedLabel
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (isSelected) screen.selectedIcon else screen.unselectedIcon,
                                            contentDescription = localizedLabel
                                        )
                                    }
                                },
                                label = { Text(localizedLabel, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                modifier = Modifier.testTag(screen.testTag)
                            )
                        }
                    }

                    Scaffold(
                        topBar = {
                            // Custom headers handled directly within DASHBOARD, REPORTS, PRODUCTS, POS (Bill), and SETTINGS (Profile)
                            if (currentScreen != PosScreen.DASHBOARD && currentScreen != PosScreen.REPORTS && currentScreen != PosScreen.PRODUCTS && currentScreen != PosScreen.POS && currentScreen != PosScreen.SETTINGS) {
                                TopAppBar(
                                    title = {
                                        Text(
                                            text = currentScreen.title,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(
                                        containerColor = NavSurfaceBg,
                                        titleContentColor = MaterialTheme.colorScheme.onSurface
                                    )
                                )
                            }
                        },
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        modifier = Modifier.weight(1f)
                    ) { innerPadding ->
                        val layoutDirection = LocalLayoutDirection.current
                        val isRootDashboard = currentScreen == PosScreen.DASHBOARD && activeHomeQuickDestination == null
                        val contentPadding = if (isRootDashboard) {
                            PaddingValues(
                                start = innerPadding.calculateStartPadding(layoutDirection),
                                end = innerPadding.calculateEndPadding(layoutDirection),
                                bottom = innerPadding.calculateBottomPadding()
                            )
                        } else {
                            innerPadding
                        }
                        ScreenContent(
                            currentScreen = currentScreen,
                            activeHomeQuickDestination = activeHomeQuickDestination,
                            currencySymbol = settings.currencySymbol.ifBlank { "₹" },
                            viewModel = viewModel,
                            cloudViewModel = cloudViewModel,
                            onNavigateTo = {
                                activeHomeQuickDestination = null
                                currentScreen = it
                            },
                            onOpenHomeQuickDestination = { activeHomeQuickDestination = it },
                            onCloseHomeQuickDestination = { activeHomeQuickDestination = null },
                            onReplayLaunchAnimation = onReplayLaunchAnimation,
                            openCloudSyncOnSettings = openCloudSyncOnSettings,
                            onConsumedDirectCloudSync = { openCloudSyncOnSettings = false },
                            onOpenCloudWorkspaceSwitcher = {
                                activeHomeQuickDestination = null
                                openCloudSyncOnSettings = true
                                currentScreen = PosScreen.SETTINGS
                            },
                            onConfirmLogout = handleConfirmLogout,
                            modifier = Modifier.padding(contentPadding)
                        )
                    }
                }
            } else {
                // Mobile layout with custom elevated Bottom Navigation Bar matching reference image
                Scaffold(
                    modifier = backgroundSemanticsModifier,
                    topBar = {
                        // Custom headers handled directly within DASHBOARD, REPORTS, PRODUCTS, POS (Bill), and SETTINGS (Profile)
                        if (currentScreen != PosScreen.DASHBOARD && currentScreen != PosScreen.REPORTS && currentScreen != PosScreen.PRODUCTS && currentScreen != PosScreen.POS && currentScreen != PosScreen.SETTINGS) {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primaryContainer),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = currentScreen.selectedIcon,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                        Text(
                                            text = currentScreen.title,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = NavSurfaceBg,
                                    titleContentColor = MaterialTheme.colorScheme.onSurface
                                )
                            )
                        }
                    },
                    bottomBar = {
                        PosBottomNavigationBar(
                            currentScreen = currentScreen,
                            cartItemCount = cartItemCount,
                            onNavigate = {
                                activeHomeQuickDestination = null
                                currentScreen = it
                            },
                            onReportsReselected = { viewModel.resetReportsToOverview() }
                        )
                    },
                    snackbarHost = { SnackbarHost(snackbarHostState) }
                ) { innerPadding ->
                    val layoutDirection = LocalLayoutDirection.current
                    val isRootDashboard = currentScreen == PosScreen.DASHBOARD && activeHomeQuickDestination == null
                    val contentPadding = if (isRootDashboard) {
                        PaddingValues(
                            start = innerPadding.calculateStartPadding(layoutDirection),
                            end = innerPadding.calculateEndPadding(layoutDirection),
                            bottom = innerPadding.calculateBottomPadding()
                        )
                    } else {
                        innerPadding
                    }
                    ScreenContent(
                        currentScreen = currentScreen,
                        activeHomeQuickDestination = activeHomeQuickDestination,
                        currencySymbol = settings.currencySymbol.ifBlank { "₹" },
                        viewModel = viewModel,
                        cloudViewModel = cloudViewModel,
                        onNavigateTo = {
                            activeHomeQuickDestination = null
                            currentScreen = it
                        },
                        onOpenHomeQuickDestination = { activeHomeQuickDestination = it },
                        onCloseHomeQuickDestination = { activeHomeQuickDestination = null },
                        onReplayLaunchAnimation = onReplayLaunchAnimation,
                        openCloudSyncOnSettings = openCloudSyncOnSettings,
                        onConsumedDirectCloudSync = { openCloudSyncOnSettings = false },
                        onOpenCloudWorkspaceSwitcher = {
                            activeHomeQuickDestination = null
                            openCloudSyncOnSettings = true
                            currentScreen = PosScreen.SETTINGS
                        },
                        onConfirmLogout = handleConfirmLogout,
                        modifier = Modifier.padding(contentPadding)
                    )
                }
            }

            // Full-Screen Canonical Invoice + Returns & Refunds Flow Overlay
            // Handles Home -> Today's Bills, Sales History (View All), Order Types,
            // Customer Ledger, Balance Sheet, Profit & Loss, and Staff Report bills.
            selectedSaleDetail?.let { activeSale ->
                InvoiceWithReturnsHost(
                    initialSale = activeSale,
                    viewModel = viewModel,
                    initialMode = selectedSaleOverlayMode,
                    onClose = { viewModel.selectSaleDetail(null) },
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Guided Tutorial Coach-Mark Overlay (POS-011: non-intrusive, Back/Next/Skip, zero fake bills)
            GuidedTutorialOverlay(
                visible = activeTutorialStep != null && !checkoutState.isCheckingOut,
                currentStep = activeTutorialStep ?: 1,
                languageCode = settings.languageCode,
                onPreviousStep = {
                    val prev = ((activeTutorialStep ?: 1) - 1).coerceAtLeast(1)
                    when (prev) {
                        1 -> currentScreen = PosScreen.DASHBOARD
                        2 -> currentScreen = PosScreen.POS
                        3 -> currentScreen = PosScreen.PRODUCTS
                        4 -> currentScreen = PosScreen.REPORTS
                    }
                    viewModel.startGuidedTutorial(prev)
                },
                onNextStep = {
                    val stepNow = activeTutorialStep ?: 1
                    when (stepNow) {
                        1 -> currentScreen = PosScreen.POS
                        2 -> currentScreen = PosScreen.PRODUCTS
                        3 -> currentScreen = PosScreen.REPORTS
                        4 -> currentScreen = PosScreen.SETTINGS
                    }
                    viewModel.nextTutorialStep()
                },
                onSkipTutorial = {
                    viewModel.skipGuidedTutorial()
                },
                onAddFirstProductRequested = {
                    viewModel.skipGuidedTutorial()
                    currentScreen = PosScreen.PRODUCTS
                    viewModel.navigateToAddProduct()
                }
            )
            // First-Install Welcome & 6-Language Selection Screen (routed only after startup readiness resolves)
            if (startupReadinessState is StartupReadinessState.Ready && !settings.onboardingCompleted) {
                WelcomeOnboardingContent(
                    selectedLanguageCode = settings.languageCode,
                    onSelectLanguage = { code -> viewModel.updateStoreLanguage(code) },
                    onStartTutorial = {
                        currentScreen = PosScreen.DASHBOARD
                        viewModel.completeWelcomeOnboarding(
                            startTutorial = true,
                            selectedLanguageCode = settings.languageCode
                        )
                    },
                    onSkipAndAddFirstProduct = {
                        viewModel.completeWelcomeOnboarding(
                            startTutorial = false,
                            selectedLanguageCode = settings.languageCode
                        )
                        currentScreen = PosScreen.PRODUCTS
                        viewModel.navigateToAddProduct()
                    },
                    onSignInExistingMerchant = {
                        viewModel.completeWelcomeOnboarding(
                            startTutorial = false,
                            selectedLanguageCode = settings.languageCode
                        )
                        if (cloudViewModel != null && !cloudViewModel.uiState.value.isSignedIn) {
                            cloudViewModel.openAuthEntryFromLocalMode(
                                com.example.data.cloud.AuthEntryDestination.PHONE_LOGIN
                            )
                        } else {
                            openCloudSyncOnSettings = true
                            currentScreen = PosScreen.SETTINGS
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

// =========================================================================
// Custom Elevated Bottom Navigation Bar (Home, Catalogue, Bill [+], Report, Profile)
// =========================================================================
@Composable
fun PosBottomNavigationBar(
    currentScreen: PosScreen,
    cartItemCount: Int,
    onNavigate: (PosScreen) -> Unit,
    modifier: Modifier = Modifier,
    onReportsReselected: (() -> Unit)? = null
) {
    val strings = LocalPosStrings.current
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(elevation = 12.dp, spotColor = Color(0x1F000000))
            .testTag("main_navigation_bar"),
        color = NavSurfaceBg,
        border = androidx.compose.foundation.BorderStroke(1.dp, NavBorderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Home
            NavTabItem(
                label = strings.navHome,
                icon = if (currentScreen == PosScreen.DASHBOARD) Icons.Filled.Home else Icons.Outlined.Home,
                isSelected = currentScreen == PosScreen.DASHBOARD,
                testTag = PosScreen.DASHBOARD.testTag,
                onClick = { onNavigate(PosScreen.DASHBOARD) },
                modifier = Modifier.weight(1f)
            )

            // 2. Catalogue
            NavTabItem(
                label = strings.navProducts,
                icon = if (currentScreen == PosScreen.PRODUCTS) Icons.Filled.Inventory2 else Icons.Outlined.Inventory2,
                isSelected = currentScreen == PosScreen.PRODUCTS,
                testTag = PosScreen.PRODUCTS.testTag,
                onClick = { onNavigate(PosScreen.PRODUCTS) },
                modifier = Modifier.weight(1f)
            )

            // 3. Bill (Center Elevated Button)
            Box(
                modifier = Modifier
                    .weight(1.1f)
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onNavigate(PosScreen.POS) }
                    )
                    .testTag(PosScreen.POS.testTag),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .shadow(4.dp, CircleShape, spotColor = NavActiveColor)
                                .clip(CircleShape)
                                .background(NavActiveColor),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = strings.navBillShort,
                                tint = Color.White,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        if (cartItemCount > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-2).dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.error)
                                    .padding(horizontal = 5.dp, vertical = 2.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$cartItemCount",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Text(
                        text = strings.navBillShort,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontWeight = if (currentScreen == PosScreen.POS) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (currentScreen == PosScreen.POS) NavActiveColor else NavInactiveColor,
                        maxLines = 1
                    )
                }
            }

            // 4. Reports
            NavTabItem(
                label = strings.navReports,
                icon = if (currentScreen == PosScreen.REPORTS) Icons.Filled.Analytics else Icons.Outlined.Analytics,
                isSelected = currentScreen == PosScreen.REPORTS,
                testTag = PosScreen.REPORTS.testTag,
                onClick = {
                    if (currentScreen == PosScreen.REPORTS) {
                        onReportsReselected?.invoke()
                    } else {
                        onNavigate(PosScreen.REPORTS)
                    }
                },
                modifier = Modifier.weight(1f)
            )

            // 5. Account
            NavTabItem(
                label = strings.navAccount,
                icon = if (currentScreen == PosScreen.SETTINGS) Icons.Filled.Person else Icons.Outlined.Person,
                isSelected = currentScreen == PosScreen.SETTINGS,
                testTag = PosScreen.SETTINGS.testTag,
                onClick = { onNavigate(PosScreen.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun NavTabItem(
    label: String,
    icon: ImageVector,
    isSelected: Boolean,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 1.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            if (isSelected) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEEF2FF),
                    modifier = Modifier.padding(horizontal = 2.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = NavActiveColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = NavInactiveColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 11.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                ),
                color = if (isSelected) NavActiveColor else NavInactiveColor,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ScreenContent(
    currentScreen: PosScreen,
    viewModel: PosViewModel,
    onNavigateTo: (PosScreen) -> Unit,
    modifier: Modifier = Modifier,
    cloudViewModel: com.example.ui.viewmodel.CloudConnectionViewModel? = null,
    activeHomeQuickDestination: HomeQuickDestination? = null,
    currencySymbol: String = "₹",
    onOpenHomeQuickDestination: (HomeQuickDestination) -> Unit = {},
    onCloseHomeQuickDestination: () -> Unit = {},
    onReplayLaunchAnimation: (() -> Unit)? = null,
    openCloudSyncOnSettings: Boolean = false,
    onConsumedDirectCloudSync: () -> Unit = {},
    onOpenCloudWorkspaceSwitcher: () -> Unit = {},
    onConfirmLogout: (() -> Unit)? = null
) {
    val cloudUiStateState = cloudViewModel?.uiState?.collectAsStateWithLifecycle()
    val cloudUiState = cloudUiStateState?.value

    AnimatedContent(
        targetState = currentScreen to activeHomeQuickDestination,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "ScreenTransition",
        modifier = modifier
    ) { (screen, quickDest) ->
        when {
            screen == PosScreen.DASHBOARD && quickDest != null -> {
                when (quickDest) {
                    HomeQuickDestination.PURCHASE -> PurchaseExpenseReportScreen(
                        viewModel = viewModel,
                        onBack = onCloseHomeQuickDestination
                    )
                    HomeQuickDestination.EXPENSE -> ExpensesFlowContainer(
                        viewModel = viewModel,
                        initialCategoryFilter = null,
                        onBack = onCloseHomeQuickDestination
                    )
                    HomeQuickDestination.ATTENDANCE -> StaffReportScreen(
                        viewModel = viewModel,
                        onBack = onCloseHomeQuickDestination,
                        initialTab = StaffReportViewTab.ATTENDANCE
                    )
                    HomeQuickDestination.CUSTOMERS -> CustomerDataReportScreen(
                        viewModel = viewModel,
                        currency = currencySymbol,
                        onBack = onCloseHomeQuickDestination
                    )
                    HomeQuickDestination.RETURNS_HISTORY -> ReturnsAndRefundsFlowContainer(
                        viewModel = viewModel,
                        currencySymbol = currencySymbol,
                        initialTab = 0,
                        onBackToReports = onCloseHomeQuickDestination
                    )
                }
            }
            screen == PosScreen.DASHBOARD -> DashboardScreen(
                viewModel = viewModel,
                onNavigateTo = onNavigateTo,
                onOpenQuickDestination = onOpenHomeQuickDestination,
                cloudUiState = cloudUiState,
                onSwitchWorkspaceClick = onOpenCloudWorkspaceSwitcher
            )
            screen == PosScreen.POS -> PosCheckoutScreen(
                viewModel = viewModel
            )
            screen == PosScreen.PRODUCTS -> ProductsScreen(
                viewModel = viewModel,
                onNavigateToBill = { onNavigateTo(PosScreen.POS) }
            )
            screen == PosScreen.SALES -> SalesScreen(
                viewModel = viewModel
            )
            screen == PosScreen.REPORTS -> ReportsScreen(
                viewModel = viewModel
            )
            screen == PosScreen.SETTINGS -> SettingsScreen(
                viewModel = viewModel,
                cloudViewModel = cloudViewModel,
                onBack = { onNavigateTo(PosScreen.DASHBOARD) },
                onReplayLaunchAnimation = onReplayLaunchAnimation,
                openSyncAndDevicesDirectly = openCloudSyncOnSettings,
                onConsumedDirectSyncNavigation = onConsumedDirectCloudSync,
                onConfirmLogout = onConfirmLogout
            )
        }
    }
}
