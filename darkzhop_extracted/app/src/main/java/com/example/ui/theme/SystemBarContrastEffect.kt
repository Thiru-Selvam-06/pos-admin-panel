package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

/**
 * Single source of truth for Android system bar icon contrast across Mark OS.
 *
 * Uses AndroidX [WindowCompat.getInsetsController] so light backgrounds always receive
 * dark status/navigation bar icons (`isAppearanceLightStatusBars = true`), and dark
 * branded headers/splash screens receive white icons (`isAppearanceLightStatusBars = false`).
 *
 * Centralized at the activity root to eliminate AnimatedContent transition race conditions
 * where an exiting screen's `onDispose` overwrote the entering screen's bar appearance.
 */
@Composable
fun SystemBarContrastEffect(
    useDarkStatusBarIcons: Boolean,
    useDarkNavigationBarIcons: Boolean
) {
    val view = LocalView.current
    if (view.isInEditMode) return

    val lifecycleOwner = LocalLifecycleOwner.current

    fun applyContrast() {
        val window = view.context.findActivity()?.window ?: return
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = useDarkStatusBarIcons
        controller.isAppearanceLightNavigationBars = useDarkNavigationBarIcons
    }

    SideEffect {
        applyContrast()
    }

    DisposableEffect(lifecycleOwner, useDarkStatusBarIcons, useDarkNavigationBarIcons) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                applyContrast()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
