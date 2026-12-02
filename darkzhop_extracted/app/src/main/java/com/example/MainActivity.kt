package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.PosDatabase
import com.example.data.repository.PosRepository
import com.example.service.LowStockBackgroundService
import com.example.service.LowStockJobScheduler
import com.example.service.LowStockNotificationHelper
import com.example.ui.navigation.PosMainContainer
import com.example.ui.screens.auth.MarkOsAuthFlowHost
import com.example.ui.splash.MarkOsLaunchRevealOverlay
import com.example.ui.splash.MarkOsLaunchSessionState
import com.example.ui.theme.PosTheme
import com.example.ui.theme.SystemBarContrastEffect
import com.example.ui.viewmodel.CloudConnectionViewModel
import com.example.ui.viewmodel.PosViewModel
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Install native AndroidX SplashScreen before super.onCreate for a single continuous launch
        val splashScreen = installSplashScreen()
        val isFirstComposeFrameReady = AtomicBoolean(false)
        splashScreen.setKeepOnScreenCondition { !isFirstComposeFrameReady.get() }
        // Remove the platform splash view immediately upon handoff to avoid double logos or dual fades
        splashScreen.setOnExitAnimationListener { splashScreenViewProvider ->
            splashScreenViewProvider.remove()
        }

        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                AndroidColor.TRANSPARENT,
                AndroidColor.TRANSPARENT
            )
        )

        // Play the full Confidence Reveal V3 only on a true cold launch; never replay on warm resume
        // or configuration-change activity recreation.
        val shouldPlayColdReveal = savedInstanceState == null && !MarkOsLaunchSessionState.hasCompletedColdLaunch

        // Initialize Phase 1 Cloud Foundation safely and non-blockingly (offline-first, never blocks POS startup)
        com.example.data.cloud.MarkOsCloudFoundation.initialize(applicationContext)

        // Initialize Low Stock Notification Channel & Periodic Background Service
        LowStockNotificationHelper.createNotificationChannel(applicationContext)
        LowStockJobScheduler.schedulePeriodicCheck(applicationContext)

        val hardwareManager = com.example.data.hardware.HardwareManager.getInstance(applicationContext)
        val cloudViewModelFactory = CloudConnectionViewModel.provideFactory(applicationContext)

        setContent {
            SideEffect {
                isFirstComposeFrameReady.set(true)
            }

            PosTheme {
                val cloudViewModel: CloudConnectionViewModel = viewModel(factory = cloudViewModelFactory)
                val cloudUiState by cloudViewModel.uiState.collectAsStateWithLifecycle()

                val workspaceScopeKey = PosDatabase.resolveWorkspaceScopeKey(
                    sessionMode = cloudUiState.sessionMode,
                    uid = cloudUiState.authenticatedAccount?.uid,
                    businessId = cloudUiState.activeBusinessId,
                    outletId = cloudUiState.activeOutletId
                )

                LaunchedEffect(workspaceScopeKey) {
                    PosDatabase.setActiveWorkspaceScope(applicationContext, workspaceScopeKey)
                    PosDatabase.closeInactiveDatabasesExcept(workspaceScopeKey)
                    if (workspaceScopeKey != PosDatabase.SCOPE_AUTH_GATE) {
                        LowStockBackgroundService.startService(applicationContext)
                    }
                }

                var showLaunchReveal by remember {
                    mutableStateOf(shouldPlayColdReveal && !MarkOsLaunchSessionState.hasCompletedColdLaunch)
                }
                var launchReplayNonce by remember { mutableIntStateOf(0) }
                var isDarkStatusBarSurface by remember { mutableStateOf(true) }

                // Centralized system bar contrast: white icons over indigo launch overlay, auth Welcome hero,
                // or dark Home header; dark icons over light screens.
                SystemBarContrastEffect(
                    useDarkStatusBarIcons = !showLaunchReveal && !isDarkStatusBarSurface,
                    useDarkNavigationBarIcons = !showLaunchReveal
                )

                val debugReplayLaunch: (() -> Unit)? = if (BuildConfig.DEBUG) {
                    {
                        launchReplayNonce += 1
                        showLaunchReveal = true
                    }
                } else {
                    null
                }

                key(workspaceScopeKey) {
                    val scopedDatabase = remember(workspaceScopeKey) {
                        PosDatabase.setActiveWorkspaceScope(applicationContext, workspaceScopeKey)
                    }
                    LaunchedEffect(workspaceScopeKey, scopedDatabase) {
                        cloudViewModel.bindWorkspaceSync(scopedDatabase, workspaceScopeKey)
                    }
                    val scopedRepository = remember(workspaceScopeKey, scopedDatabase) {
                        PosRepository(
                            productDao = scopedDatabase.productDao(),
                            saleDao = scopedDatabase.saleDao(),
                            settingsDao = scopedDatabase.settingsDao(),
                            rawMaterialDao = scopedDatabase.rawMaterialDao(),
                            inventoryMovementDao = scopedDatabase.inventoryMovementDao(),
                            posDatabase = scopedDatabase,
                            context = applicationContext
                        )
                    }
                    val scopedViewModelFactory = remember(workspaceScopeKey, scopedRepository) {
                        PosViewModel.provideFactory(scopedRepository, hardwareManager)
                    }
                    val posViewModel: PosViewModel = viewModel(
                        key = workspaceScopeKey,
                        factory = scopedViewModelFactory
                    )
                    LaunchedEffect(
                        cloudUiState.activeBusinessId,
                        cloudUiState.isOwnerOfActiveBusiness,
                        cloudUiState.effectivePermissions
                    ) {
                        posViewModel.syncCloudAccessPermissions(
                            isCloudWorkspace = cloudUiState.activeBusinessId != null,
                            isOwner = cloudUiState.isOwnerOfActiveBusiness,
                            effectivePermissions = cloudUiState.effectivePermissions
                        )
                    }
                    val startupReadinessState by posViewModel.startupReadinessState.collectAsStateWithLifecycle()
                    val storeSettings by posViewModel.settings.collectAsStateWithLifecycle()

                    val showAuthFlow = cloudUiState.shouldShowAuthGate || cloudUiState.shouldShowPostAuthSetup

                    Surface(modifier = Modifier.fillMaxSize()) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (showAuthFlow) {
                                MarkOsAuthFlowHost(
                                    cloudUiState = cloudUiState,
                                    cloudViewModel = cloudViewModel,
                                    storeSettings = storeSettings,
                                    onSelectLanguage = { code -> posViewModel.updateStoreLanguage(code) },
                                    onDarkStatusBarChanged = { isDark ->
                                        isDarkStatusBarSurface = isDark
                                    }
                                )
                            } else {
                                PosMainContainer(
                                    viewModel = posViewModel,
                                    cloudViewModel = cloudViewModel,
                                    onDarkStatusBarSurfaceChanged = { isDark ->
                                        isDarkStatusBarSurface = isDark
                                    },
                                    onReplayLaunchAnimation = debugReplayLaunch
                                )
                            }

                            if (showLaunchReveal) {
                                MarkOsLaunchRevealOverlay(
                                    readinessState = startupReadinessState,
                                    onRevealComplete = {
                                        MarkOsLaunchSessionState.markColdLaunchCompleted()
                                        showLaunchReveal = false
                                    },
                                    onRetryInitialization = {
                                        posViewModel.retryStartupInitialization()
                                    },
                                    onContinueOffline = {
                                        posViewModel.continuePastStartupError()
                                    },
                                    replayNonce = launchReplayNonce
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
