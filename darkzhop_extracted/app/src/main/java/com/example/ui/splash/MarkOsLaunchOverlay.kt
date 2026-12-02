package com.example.ui.splash

import android.content.Context
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.viewmodel.StartupReadinessState

private const val SETTLED_MARK_WIDTH_DP = 72f
private const val MARK_VERTICAL_ANCHOR_OFFSET_DP = -24f
private const val TRACE_BOX_SIZE_DP = 116f
private const val TRACE_CORNER_RADIUS_DP = 28f
private const val TRACE_STROKE_WIDTH_DP = 1.6f

/**
 * Checks whether Android system animator duration scale is disabled (reduced motion).
 */
fun isSystemReducedMotionEnabled(context: Context): Boolean {
    return try {
        val scale = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1.0f
        )
        scale == 0f
    } catch (_: Exception) {
        false
    }
}

/**
 * Native Jetpack Compose implementation of Mark OS Confidence Reveal V3.
 *
 * Designed as a single seamless visual continuation of Theme.MarkOS.Splash:
 * - Solid Deep Indigo (#3730A3) full-bleed background matching windowSplashScreenBackground.
 * - Complete geometric M artwork starts at 0.0 opacity and fades smoothly 0.0 -> 1.0 over 0..600ms
 *   with subtle scale 0.93 -> 1.00 (no separate outline stroke on M, no double logo flash).
 * - Single thin luminous rounded-square protective trace (#C8C6FF) drawn via PathMeasure around the mark,
 *   expanding slightly and disappearing completely (no persistent border).
 * - "Mark OS" wordmark and "Clarity. Control. Confidence." tagline settling gently below.
 * - Holds calmly if initialization takes longer, never loops, and provides error recovery on failure.
 */
@Composable
fun MarkOsLaunchRevealOverlay(
    readinessState: StartupReadinessState,
    onRevealComplete: () -> Unit,
    onRetryInitialization: () -> Unit,
    onContinueOffline: () -> Unit,
    modifier: Modifier = Modifier,
    reducedMotionOverride: Boolean? = null,
    replayNonce: Int = 0
) {
    val context = LocalContext.current
    val reducedMotion = remember(context, reducedMotionOverride) {
        reducedMotionOverride ?: isSystemReducedMotionEnabled(context)
    }

    val isAppReady = readinessState is StartupReadinessState.Ready
    val startupError = (readinessState as? StartupReadinessState.Error)?.message

    var progressState by remember(reducedMotion, replayNonce) {
        mutableStateOf(
            if (reducedMotion) {
                TimelineProgressState(revealElapsedMs = ConfidenceRevealTimeline.SETTLED_HOLD_END_MS)
            } else {
                TimelineProgressState()
            }
        )
    }

    // Frame-driven motion loop (automatically stops when finished or on error).
    LaunchedEffect(isAppReady, startupError, reducedMotion, replayNonce) {
        if (startupError != null) return@LaunchedEffect

        if (reducedMotion) {
            if (isAppReady) {
                progressState = ConfidenceRevealTimeline.advanceStep(
                    state = progressState,
                    deltaMs = 0L,
                    isAppReady = true,
                    reducedMotion = true
                )
                onRevealComplete()
            }
            return@LaunchedEffect
        }

        var lastFrameNanos = 0L
        while (!progressState.isFinished) {
            withFrameNanos { frameNanos ->
                val deltaMs = if (lastFrameNanos == 0L) {
                    16L
                } else {
                    ((frameNanos - lastFrameNanos) / 1_000_000L).coerceIn(1L, 64L)
                }
                lastFrameNanos = frameNanos
                progressState = ConfidenceRevealTimeline.advanceStep(
                    state = progressState,
                    deltaMs = deltaMs,
                    isAppReady = isAppReady,
                    reducedMotion = false
                )
            }
        }
        onRevealComplete()
    }

    val frame = remember(progressState, reducedMotion, startupError) {
        val exitProgress = (
            progressState.exitFadeElapsedMs.toFloat() /
                ConfidenceRevealTimeline.EXIT_FADE_DURATION_MS.toFloat()
            ).coerceIn(0f, 1f)
        if (reducedMotion || startupError != null) {
            ConfidenceRevealTimeline.settledStaticFrame(exitFadeProgress = if (startupError != null) 0f else exitProgress)
        } else {
            ConfidenceRevealTimeline.evaluateFrame(
                revealMs = progressState.revealElapsedMs,
                exitFadeProgress = exitProgress
            )
        }
    }

    val logoBodyPath = remember {
        PathParser().parsePathString(MarkOsLogoPaths.BODY_PATH_DATA).toPath()
    }
    val logoNotchPath = remember {
        PathParser().parsePathString(MarkOsLogoPaths.NOTCH_PATH_DATA).toPath()
    }
    val traceFullPath = remember { Path() }
    val traceSegmentPath = remember { Path() }
    val tracePathMeasure = remember { PathMeasure() }

    val logoDescription = stringResource(R.string.brand_logo_content_description)
    val brandName = stringResource(R.string.brand_name)
    val brandTagline = stringResource(R.string.brand_tagline)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .graphicsLayer { alpha = frame.overlayAlpha }
            .background(MarkOsBrandColors.SplashBackground)
            .pointerInput(frame.overlayAlpha > 0.05f) {
                if (frame.overlayAlpha > 0.05f) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent()
                        }
                    }
                }
            }
            .testTag("markos_launch_overlay")
    ) {
        val isCompactHeight = maxHeight < 480.dp
        val verticalAnchorOffsetDp = if (isCompactHeight) -16f else MARK_VERTICAL_ANCHOR_OFFSET_DP

        // Geometric M mark + single luminous rounded-square protective trace
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = logoDescription }
                .testTag("markos_launch_logo")
        ) {
            val anchorX = size.width / 2f
            val anchorY = size.height / 2f + verticalAnchorOffsetDp.dp.toPx()

            // 1. Single thin luminous rounded-square trace (100..970 ms, disappears cleanly)
            if (frame.traceAlpha > 0.005f && frame.traceProgress > 0.005f) {
                val traceSizePx = TRACE_BOX_SIZE_DP.dp.toPx() * frame.traceScale
                val traceCornerPx = TRACE_CORNER_RADIUS_DP.dp.toPx() * frame.traceScale
                buildClockwiseRoundedSquarePath(
                    target = traceFullPath,
                    centerX = anchorX,
                    centerY = anchorY,
                    boxSize = traceSizePx,
                    cornerRadius = traceCornerPx
                )
                tracePathMeasure.setPath(traceFullPath, forceClosed = false)
                traceSegmentPath.reset()
                tracePathMeasure.getSegment(
                    startDistance = 0f,
                    stopDistance = tracePathMeasure.length * frame.traceProgress.coerceIn(0f, 1f),
                    destination = traceSegmentPath,
                    startWithMoveTo = true
                )
                drawPath(
                    path = traceSegmentPath,
                    color = MarkOsBrandColors.TraceOutline.copy(alpha = frame.traceAlpha),
                    style = Stroke(
                        width = TRACE_STROKE_WIDTH_DP.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            // 2. Approved geometric M mark (fades cleanly 0.0 -> 1.0 as one complete artwork)
            drawMarkOsGeometricLogo(
                bodyPath = logoBodyPath,
                notchPath = logoNotchPath,
                centerX = anchorX,
                centerY = anchorY,
                targetWidthPx = SETTLED_MARK_WIDTH_DP.dp.toPx() * frame.markScale,
                fillAlpha = frame.markFillAlpha
            )
        }

        // Wordmark + Tagline anchored below the trace so the M mark never jumps or shifts
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = (verticalAnchorOffsetDp + 108f).dp)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = brandName,
                color = MarkOsBrandColors.LogoWhite,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Bold,
                fontSize = 30.sp,
                lineHeight = 36.sp,
                letterSpacing = (-0.4).sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = frame.wordmarkAlpha
                        translationY = frame.wordmarkOffsetYDp.dp.toPx()
                    }
                    .testTag("markos_launch_wordmark")
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = brandTagline,
                color = MarkOsBrandColors.Tagline,
                fontFamily = FontFamily.SansSerif,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                letterSpacing = 0.2.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .graphicsLayer {
                        alpha = frame.taglineAlpha
                        translationY = frame.taglineOffsetYDp.dp.toPx()
                    }
                    .testTag("markos_launch_tagline")
            )
        }

        // Startup initialization error recovery — guarantees no indefinite splash screen
        if (startupError != null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .statusBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 28.dp)
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .testTag("startup_error_card"),
                shape = RoundedCornerShape(16.dp),
                color = MarkOsBrandColors.Midnight.copy(alpha = 0.92f)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Store initialization delayed",
                        color = MarkOsBrandColors.LogoWhite,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = startupError,
                        color = MarkOsBrandColors.Tagline,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onContinueOffline,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("startup_continue_button"),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MarkOsBrandColors.LogoWhite
                            )
                        ) {
                            Text("Continue")
                        }
                        Button(
                            onClick = onRetryInitialization,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("startup_retry_button"),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MarkOsBrandColors.PrimaryIndigo,
                                contentColor = MarkOsBrandColors.LogoWhite
                            )
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawMarkOsGeometricLogo(
    bodyPath: Path,
    notchPath: Path,
    centerX: Float,
    centerY: Float,
    targetWidthPx: Float,
    fillAlpha: Float
) {
    if (fillAlpha <= 0.002f) return
    val scale = targetWidthPx / MarkOsLogoPaths.VIEWBOX_WIDTH
    val scaledWidth = MarkOsLogoPaths.VIEWBOX_WIDTH * scale
    val scaledHeight = MarkOsLogoPaths.VIEWBOX_HEIGHT * scale
    val left = centerX - scaledWidth / 2f
    val top = centerY - scaledHeight / 2f

    withTransform({
        translate(left = left, top = top)
        scale(scaleX = scale, scaleY = scale, pivot = androidx.compose.ui.geometry.Offset.Zero)
    }) {
        val fillColor = MarkOsBrandColors.LogoWhite.copy(alpha = fillAlpha.coerceIn(0f, 1f))
        drawPath(path = bodyPath, color = fillColor)
        drawPath(path = notchPath, color = fillColor)
    }
}

/**
 * Builds a single continuous rounded-square path starting at top-center and sweeping clockwise
 * so PathMeasure traces smoothly around the geometric M mark just like the V3 reference.
 */
private fun buildClockwiseRoundedSquarePath(
    target: Path,
    centerX: Float,
    centerY: Float,
    boxSize: Float,
    cornerRadius: Float
) {
    val half = boxSize / 2f
    val r = cornerRadius.coerceAtMost(half)
    val left = centerX - half
    val top = centerY - half
    val right = centerX + half
    val bottom = centerY + half
    val d = r * 2f

    target.reset()
    target.moveTo(centerX, top)
    target.lineTo(right - r, top)
    target.arcTo(
        rect = Rect(right - d, top, right, top + d),
        startAngleDegrees = -90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    target.lineTo(right, bottom - r)
    target.arcTo(
        rect = Rect(right - d, bottom - d, right, bottom),
        startAngleDegrees = 0f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    target.lineTo(left + r, bottom)
    target.arcTo(
        rect = Rect(left, bottom - d, left + d, bottom),
        startAngleDegrees = 90f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    target.lineTo(left, top + r)
    target.arcTo(
        rect = Rect(left, top, left + d, top + d),
        startAngleDegrees = 180f,
        sweepAngleDegrees = 90f,
        forceMoveTo = false
    )
    target.lineTo(centerX, top)
}
