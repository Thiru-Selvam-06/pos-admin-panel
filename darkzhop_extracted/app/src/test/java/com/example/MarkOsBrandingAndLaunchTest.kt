package com.example

import android.content.Context
import android.graphics.Color as AndroidColor
import android.graphics.drawable.AdaptiveIconDrawable
import android.os.Build
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.content.ContextCompat
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.PosDatabase
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.PosRepository
import com.example.ui.navigation.PosMainContainer
import com.example.ui.splash.ConfidenceRevealTimeline
import com.example.ui.splash.MarkOsLaunchRevealOverlay
import com.example.ui.splash.MarkOsLaunchSessionState
import com.example.ui.splash.TimelineProgressState
import com.example.ui.theme.PosTheme
import com.example.ui.viewmodel.PosViewModel
import com.example.ui.viewmodel.StartupReadinessState
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h891dp")
class MarkOsBrandingAndLaunchTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private var db: PosDatabase? = null

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        MarkOsLaunchSessionState.resetForTest()
    }

    @After
    fun tearDown() {
        db?.close()
        db = null
        MarkOsLaunchSessionState.resetForTest()
    }

    @Test
    fun brandNameTaglineAndColorsMatchApprovedSpec() {
        assertEquals("Mark OS", context.getString(R.string.app_name))
        assertEquals("Mark OS", context.getString(R.string.brand_name))
        assertEquals("Clarity. Control. Confidence.", context.getString(R.string.brand_tagline))

        assertEquals(AndroidColor.parseColor("#4F46E5"), ContextCompat.getColor(context, R.color.markos_primary_indigo))
        assertEquals(AndroidColor.parseColor("#4F46E5"), ContextCompat.getColor(context, R.color.markos_launcher_background))
        assertEquals(AndroidColor.parseColor("#3730A3"), ContextCompat.getColor(context, R.color.markos_splash_background))
        assertEquals(AndroidColor.parseColor("#141827"), ContextCompat.getColor(context, R.color.markos_midnight))
        assertEquals(AndroidColor.parseColor("#FFFFFF"), ContextCompat.getColor(context, R.color.markos_logo_white))
        assertEquals(AndroidColor.parseColor("#E1E0FA"), ContextCompat.getColor(context, R.color.markos_tagline))
        assertEquals(AndroidColor.parseColor("#C8C6FF"), ContextCompat.getColor(context, R.color.markos_trace_outline))
    }

    @Test
    fun adaptiveLauncherRoundMonochromeAndSplashDrawablesResolve() {
        val launcher = ContextCompat.getDrawable(context, R.mipmap.ic_launcher)
        val roundLauncher = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
        val foreground = ContextCompat.getDrawable(context, R.drawable.markos_foreground)
        val monochrome = ContextCompat.getDrawable(context, R.drawable.markos_monochrome)
        val splashIcon = ContextCompat.getDrawable(context, R.drawable.markos_splash_icon)

        assertNotNull("ic_launcher must resolve", launcher)
        assertNotNull("ic_launcher_round must resolve", roundLauncher)
        assertNotNull("markos_foreground must resolve", foreground)
        assertNotNull("markos_monochrome must resolve", monochrome)
        assertNotNull("markos_splash_icon must resolve", splashIcon)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            assertTrue("ic_launcher should be AdaptiveIconDrawable on API 26+", launcher is AdaptiveIconDrawable)
            assertTrue("ic_launcher_round should be AdaptiveIconDrawable on API 26+", roundLauncher is AdaptiveIconDrawable)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                assertNotNull(
                    "Adaptive launcher must declare monochrome layer for themed icons",
                    (launcher as AdaptiveIconDrawable).monochrome
                )
            }
        }
    }

    @Test
    fun confidenceRevealTimelineMatchesApprovedMilestones() {
        // Welcome title uses Mark OS branding
        assertEquals("Welcome to\nMark OS", context.getString(R.string.welcome_title))

        // 0ms handoff baseline: clean #3730A3 background with M starting at 0.0 opacity
        val f0 = ConfidenceRevealTimeline.evaluateFrame(0L)
        assertEquals(0.93f, f0.markScale, 0.001f)
        assertEquals(0.0f, f0.markFillAlpha, 0.001f)
        assertEquals(0.0f, f0.markOutlineAlpha, 0.001f)
        assertEquals(0f, f0.traceAlpha, 0.001f)
        assertEquals(0f, f0.wordmarkAlpha, 0.001f)
        assertEquals(0f, f0.taglineAlpha, 0.001f)
        assertEquals(1f, f0.overlayAlpha, 0.001f)

        // 270ms (Storyboard Frame 1: smooth M fade-in + protective rounded-square trace in progress)
        val f270 = ConfidenceRevealTimeline.evaluateFrame(270L)
        assertTrue(f270.markScale in 0.93f..1.0f)
        assertTrue("M logo must gradually fade in from 0.0 (actual: ${f270.markFillAlpha})", f270.markFillAlpha in 0.30f..0.60f)
        assertEquals("No separate outline stroke should be drawn on M", 0f, f270.markOutlineAlpha, 0.001f)
        assertTrue("Protective trace should be actively drawing at 270ms", f270.traceProgress > 0.25f)
        assertTrue("Protective trace should be visible at 270ms", f270.traceAlpha > 0.35f)
        assertEquals("Wordmark should not appear before 430ms", 0f, f270.wordmarkAlpha, 0.001f)

        // 600ms (M settled at scale 1.0, full 1.0 white fill)
        val f600 = ConfidenceRevealTimeline.evaluateFrame(600L)
        assertEquals(1.0f, f600.markScale, 0.001f)
        assertEquals(1.0f, f600.markFillAlpha, 0.001f)
        assertEquals(0f, f600.markOutlineAlpha, 0.001f)

        // 730ms (Storyboard Frame 2: Brand reveal with wordmark, tagline, expanding fading trace)
        val f730 = ConfidenceRevealTimeline.evaluateFrame(730L)
        assertEquals(1.0f, f730.wordmarkAlpha, 0.001f)
        assertTrue(f730.taglineAlpha > 0.4f)
        assertEquals(1.0f, f730.traceProgress, 0.001f)
        assertTrue("Trace should expand slightly as it fades", f730.traceScale > 1.0f)
        assertTrue("Trace should be partially visible at 730ms", f730.traceAlpha > 0.1f)

        // 970ms (trace completely disappeared — no persistent border)
        val f970 = ConfidenceRevealTimeline.evaluateFrame(970L)
        assertEquals(0f, f970.traceAlpha, 0.001f)

        // 1200ms (Storyboard Frame 3: clean settled identity)
        val f1200 = ConfidenceRevealTimeline.evaluateFrame(1200L)
        assertEquals(1.0f, f1200.markScale, 0.001f)
        assertEquals(1.0f, f1200.markFillAlpha, 0.001f)
        assertEquals(0f, f1200.markOutlineAlpha, 0.001f)
        assertEquals(0f, f1200.traceAlpha, 0.001f)
        assertEquals(1.0f, f1200.wordmarkAlpha, 0.001f)
        assertEquals(1.0f, f1200.taglineAlpha, 0.001f)
        assertEquals(1.0f, f1200.overlayAlpha, 0.001f)

        // Exit fade progression
        val fExitMid = ConfidenceRevealTimeline.evaluateFrame(1370L, exitFadeProgress = 0.5f)
        val fExitEnd = ConfidenceRevealTimeline.evaluateFrame(1370L, exitFadeProgress = 1.0f)
        assertEquals(0.5f, fExitMid.overlayAlpha, 0.05f)
        assertEquals(0.0f, fExitEnd.overlayAlpha, 0.001f)
    }

    @Test
    fun coldLaunchPlaysFullApprovedSequenceWithoutPrematureTruncation() {
        var state = TimelineProgressState()
        var wallClockMs = 0L
        val stepMs = 16L

        // App becomes ready after 48ms (typical local Room cold launch)
        while (!state.isFinished && wallClockMs < 2200L) {
            val isReady = wallClockMs >= 48L
            state = ConfidenceRevealTimeline.advanceStep(
                state = state,
                deltaMs = stepMs,
                isAppReady = isReady,
                reducedMotion = false
            )
            wallClockMs += stepMs
        }

        assertTrue("Reveal must finish cleanly when ready", state.isFinished)
        assertTrue(
            "Cold-launch reveal must complete full ~1600ms sequence including 0..600ms fade-in and settled hold (actual: ${wallClockMs}ms)",
            wallClockMs in 1550L..1650L
        )
    }

    @Test
    fun slowInitializationHoldsCalmStaticStateWithoutLoopingThenExitsSmoothly() {
        var state = TimelineProgressState()

        // Simulate 2.5s of slow initialization
        repeat(156) {
            state = ConfidenceRevealTimeline.advanceStep(
                state = state,
                deltaMs = 16L,
                isAppReady = false,
                reducedMotion = false
            )
        }

        assertFalse("Should remain visible while still loading", state.isFinished)
        assertEquals(
            "Must settle calmly at 1370ms without looping",
            ConfidenceRevealTimeline.SETTLED_HOLD_END_MS,
            state.revealElapsedMs
        )

        // Once ready, should fade out in exactly ~230ms without replaying
        var exitClockMs = 0L
        while (!state.isFinished && exitClockMs < 500L) {
            state = ConfidenceRevealTimeline.advanceStep(
                state = state,
                deltaMs = 16L,
                isAppReady = true,
                reducedMotion = false
            )
            exitClockMs += 16L
        }

        assertTrue(state.isFinished)
        assertTrue("Post-load exit should complete in ~230ms (actual: ${exitClockMs}ms)", exitClockMs <= 260L)
    }

    @Test
    fun reducedMotionSkipsDecorationAndExitsImmediatelyWhenReady() {
        var state = TimelineProgressState()
        state = ConfidenceRevealTimeline.advanceStep(
            state = state,
            deltaMs = 16L,
            isAppReady = false,
            reducedMotion = true
        )
        assertFalse(state.isFinished)
        assertEquals(ConfidenceRevealTimeline.SETTLED_HOLD_END_MS, state.revealElapsedMs)

        state = ConfidenceRevealTimeline.advanceStep(
            state = state,
            deltaMs = 0L,
            isAppReady = true,
            reducedMotion = true
        )
        assertTrue("Reduced motion must exit immediately once ready", state.isFinished)
    }

    @Test
    fun launchSessionGuardPreventsWarmResumeReplay() {
        assertFalse(MarkOsLaunchSessionState.hasCompletedColdLaunch)
        MarkOsLaunchSessionState.markColdLaunchCompleted()
        assertTrue(MarkOsLaunchSessionState.hasCompletedColdLaunch)
    }

    @Test
    fun overlayDisplaysBrandElementsAndStartupErrorRecoveryActions() {
        var retryClicks = 0
        var continueClicks = 0

        composeTestRule.setContent {
            PosTheme {
                MarkOsLaunchRevealOverlay(
                    readinessState = StartupReadinessState.Error("Database locked"),
                    onRevealComplete = {},
                    onRetryInitialization = { retryClicks++ },
                    onContinueOffline = { continueClicks++ },
                    reducedMotionOverride = true
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("markos_launch_overlay").assertIsDisplayed()
        composeTestRule.onNodeWithTag("markos_launch_logo").assertIsDisplayed()
        composeTestRule.onNodeWithText("Mark OS").assertIsDisplayed()
        composeTestRule.onNodeWithText("Clarity. Control. Confidence.").assertIsDisplayed()
        composeTestRule.onNodeWithTag("startup_error_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("startup_retry_button").performClick()
        composeTestRule.onNodeWithTag("startup_continue_button").performClick()
        assertEquals(1, retryClicks)
        assertEquals(1, continueClicks)
    }

    @Test
    fun reducedMotionOverlayCompletesImmediatelyWhenReady() {
        var completed = false

        composeTestRule.setContent {
            PosTheme {
                MarkOsLaunchRevealOverlay(
                    readinessState = StartupReadinessState.Ready(onboardingCompleted = true),
                    onRevealComplete = { completed = true },
                    onRetryInitialization = {},
                    onContinueOffline = {},
                    reducedMotionOverride = true
                )
            }
        }
        composeTestRule.waitForIdle()
        assertTrue("Reduced-motion launch must complete immediately when ready", completed)
    }

    @Test
    fun offlineStartupRoutesFreshInstallToOnboardingAndReturningMerchantToDashboardPreservingStoreName() {
        val database = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db = database

        // Seed returning merchant store settings separately from Mark OS app brand
        runBlocking {
            database.settingsDao().insertOrUpdate(
                StoreSettingsEntity(
                    id = 1,
                    storeName = "Nila Bakery & Cafe",
                    currencySymbol = "₹",
                    onboardingCompleted = true,
                    tutorialSeen = true
                )
            )
        }

        val repository = PosRepository(
            productDao = database.productDao(),
            saleDao = database.saleDao(),
            settingsDao = database.settingsDao(),
            rawMaterialDao = database.rawMaterialDao(),
            inventoryMovementDao = database.inventoryMovementDao(),
            posDatabase = database,
            context = context
        )
        val viewModel = PosViewModel(repository)

        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            viewModel.startupReadinessState.value is StartupReadinessState.Ready
        }
        composeTestRule.waitForIdle()

        // Returning merchant goes directly to Dashboard and keeps their individual store name
        composeTestRule.onNodeWithTag("dashboard_screen").assertIsDisplayed()
        composeTestRule.onNodeWithText("Nila Bakery & Cafe").assertIsDisplayed()
        assertEquals("Mark OS", context.getString(R.string.app_name))
    }

    @Test
    fun offlineStartupRoutesFirstTimeInstallToWelcomeOnboarding() {
        val database = Room.inMemoryDatabaseBuilder(context, PosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        db = database

        val repository = PosRepository(
            productDao = database.productDao(),
            saleDao = database.saleDao(),
            settingsDao = database.settingsDao(),
            rawMaterialDao = database.rawMaterialDao(),
            inventoryMovementDao = database.inventoryMovementDao(),
            posDatabase = database,
            context = context
        )
        val viewModel = PosViewModel(repository)

        composeTestRule.setContent {
            PosTheme {
                PosMainContainer(viewModel = viewModel)
            }
        }
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper()
            viewModel.startupReadinessState.value is StartupReadinessState.Ready
        }
        composeTestRule.waitForIdle()

        // First-install merchant routes to onboarding rather than hardcoded Home
        composeTestRule.onNodeWithTag("welcome_onboarding_screen").assertIsDisplayed()
    }
}
