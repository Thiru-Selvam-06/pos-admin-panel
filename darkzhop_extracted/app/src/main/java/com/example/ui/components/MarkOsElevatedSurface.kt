package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Shared elevation and surface depth tokens for Mark OS screens.
 *
 * Uses native Jetpack Compose two-layer shadow elevation with cool navy-slate shadow colors
 * (#1D2A44) so cards appear gently lifted above the #F5F6FA page surface with soft, diffused
 * depth and subtle bottom separation, matching the approved Mark OS visual specification.
 */
object MarkOsElevationTokens {
    val FlatElevation: Dp = 0.dp
    val SubtleActionElevation: Dp = 2.dp
    val LowLiftElevation: Dp = 2.5.dp
    val InfoCardElevation: Dp = 2.5.dp
    val StandardCardElevation: Dp = 3.dp
    val HeroCardElevation: Dp = 3.dp
    val InteractiveGridElevation: Dp = 3.5.dp
    val ProminentSummaryElevation: Dp = 4.5.dp
    val ContactShadowElevation: Dp = 1.dp
    val DialogElevation: Dp = 8.dp

    val StandardCornerRadius: Dp = 14.dp
    val HeroCornerRadius: Dp = 14.dp
    val CompactCornerRadius: Dp = 13.dp

    // Diffused cool navy-slate shadow tokens (#1D2A44) calibrated for #F5F6FA canvas
    val AmbientShadowColor: Color = Color(0xFF1D2A44).copy(alpha = 0.28f)
    val SpotShadowColor: Color = Color(0xFF1D2A44).copy(alpha = 0.48f)
    val ContactAmbientColor: Color = Color(0xFF1D2A44).copy(alpha = 0.14f)
    val ContactSpotColor: Color = Color(0xFF1D2A44).copy(alpha = 0.24f)

    val SubtleTileHighlightBorder: BorderStroke = BorderStroke(
        width = 0.75.dp,
        color = Color.White.copy(alpha = 0.68f)
    )
}

/**
 * Reusable softly elevated container for Mark OS cards.
 *
 * Applies a two-layer unclipped native [Modifier.shadow] stack (soft diffused depth layer plus
 * a tight contact-shadow layer) around an inner Material 3 [Surface] so shadows diffuse naturally
 * into surrounding gutters while Material ripples remain clipped cleanly to [shape].
 */
@Composable
fun MarkOsElevatedCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(MarkOsElevationTokens.StandardCornerRadius),
    containerColor: Color = Color.White,
    elevation: Dp = MarkOsElevationTokens.StandardCardElevation,
    border: BorderStroke? = null,
    ambientColor: Color = MarkOsElevationTokens.AmbientShadowColor,
    spotColor: Color = MarkOsElevationTokens.SpotShadowColor,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shadowModifier = modifier
        .shadow(
            elevation = elevation,
            shape = shape,
            clip = false,
            ambientColor = ambientColor,
            spotColor = spotColor
        )
        .shadow(
            elevation = MarkOsElevationTokens.ContactShadowElevation,
            shape = shape,
            clip = false,
            ambientColor = MarkOsElevationTokens.ContactAmbientColor,
            spotColor = MarkOsElevationTokens.ContactSpotColor
        )

    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = shadowModifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Box(content = content)
        }
    } else {
        Surface(
            modifier = shadowModifier,
            shape = shape,
            color = containerColor,
            border = border,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Box(content = content)
        }
    }
}
