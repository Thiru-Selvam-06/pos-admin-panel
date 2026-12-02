package com.example.ui.screens.account

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Authoritative custom outline icons matching the approved Mark OS Account visual specification
 * (24x24 viewport, ~1.8 stroke weight, rounded caps & joins) for domain icons not matched cleanly
 * by generic Material icons.
 */
object AccountReferenceIcons {

    /** Isometric cube outline matching Product Settings in the approved reference. */
    val ProductCube: ImageVector by lazy {
        ImageVector.Builder(
            name = "MarkOsProductCube",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Outer hexagon
                moveTo(12f, 3f)
                lineTo(20.5f, 7.8f)
                lineTo(20.5f, 16.2f)
                lineTo(12f, 21f)
                lineTo(3.5f, 16.2f)
                lineTo(3.5f, 7.8f)
                close()
                // Inner Y seams
                moveTo(3.5f, 7.8f)
                lineTo(12f, 12.6f)
                lineTo(20.5f, 7.8f)
                moveTo(12f, 12.6f)
                lineTo(12f, 21f)
                // Top lid tape accent
                moveTo(7.8f, 5.4f)
                lineTo(16.2f, 10.2f)
            }
        }.build()
    }

    /** Recognizable POS cash drawer outline matching Cash Drawer & Session in the reference. */
    val CashDrawer: ImageVector by lazy {
        ImageVector.Builder(
            name = "MarkOsCashDrawer",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Sloped register top
                moveTo(4.5f, 10.5f)
                lineTo(6.5f, 5f)
                lineTo(17.5f, 5f)
                lineTo(19.5f, 10.5f)
                // Main drawer body
                moveTo(3.5f, 10.5f)
                lineTo(20.5f, 10.5f)
                lineTo(20.5f, 19.5f)
                lineTo(3.5f, 19.5f)
                close()
                // Horizontal drawer split line
                moveTo(3.5f, 14.2f)
                lineTo(20.5f, 14.2f)
                // Center drawer pull handle
                moveTo(10f, 16.8f)
                lineTo(14f, 16.8f)
                // Top keypad/display bar
                moveTo(8.5f, 7.8f)
                lineTo(15.5f, 7.8f)
            }
        }.build()
    }

    /** Recognizable WhatsApp speech bubble + handset outline matching the reference. */
    val WhatsAppBusiness: ImageVector by lazy {
        ImageVector.Builder(
            name = "MarkOsWhatsAppBusiness",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Circular chat bubble with bottom-left tail
                moveTo(20.2f, 11.8f)
                arcTo(8.4f, 8.4f, 0f, isMoreThanHalf = true, isPositiveArc = false, 6.2f, 18.0f)
                lineTo(3.6f, 20.6f)
                lineTo(4.6f, 16.6f)
                arcTo(8.4f, 8.4f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20.2f, 11.8f)
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.75f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Phone handset inside bubble
                moveTo(9.2f, 8.1f)
                curveTo(8.1f, 9.0f, 9.2f, 12.1f, 11.1f, 13.8f)
                curveTo(13.0f, 15.5f, 15.6f, 16.2f, 16.3f, 14.9f)
                lineTo(14.3f, 13.4f)
                lineTo(13.3f, 14.1f)
                curveTo(12.2f, 13.4f, 11.1f, 12.3f, 10.5f, 11.2f)
                lineTo(11.3f, 10.2f)
                close()
            }
        }.build()
    }

    /** Tax percent badge outline matching the reference Tax Settings tile. */
    val TaxPercentBadge: ImageVector by lazy {
        ImageVector.Builder(
            name = "MarkOsTaxPercentBadge",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                // Rounded coupon/tax card outline
                moveTo(5.5f, 4.5f)
                lineTo(18.5f, 4.5f)
                arcTo(2f, 2f, 0f, false, true, 20.5f, 6.5f)
                lineTo(20.5f, 17.5f)
                arcTo(2f, 2f, 0f, false, true, 18.5f, 19.5f)
                lineTo(5.5f, 19.5f)
                arcTo(2f, 2f, 0f, false, true, 3.5f, 17.5f)
                lineTo(3.5f, 6.5f)
                arcTo(2f, 2f, 0f, false, true, 5.5f, 4.5f)
                close()
                // Diagonal slash
                moveTo(8.8f, 15.2f)
                lineTo(15.2f, 8.8f)
                // Upper-left dot circle
                moveTo(10.1f, 9.2f)
                arcTo(1.1f, 1.1f, 0f, true, true, 7.9f, 9.2f)
                arcTo(1.1f, 1.1f, 0f, true, true, 10.1f, 9.2f)
                // Lower-right dot circle
                moveTo(16.1f, 14.8f)
                arcTo(1.1f, 1.1f, 0f, true, true, 13.9f, 14.8f)
                arcTo(1.1f, 1.1f, 0f, true, true, 16.1f, 14.8f)
            }
        }.build()
    }

    /** Crown icon matching the Subscription Plan card in the approved reference. */
    val PlanCrown: ImageVector by lazy {
        ImageVector.Builder(
            name = "MarkOsPlanCrown",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = SolidColor(Color.Black),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(3.5f, 7.5f)
                lineTo(8.2f, 11.8f)
                lineTo(12f, 5.5f)
                lineTo(15.8f, 11.8f)
                lineTo(20.5f, 7.5f)
                lineTo(18.6f, 17.5f)
                lineTo(5.4f, 17.5f)
                close()
            }
            path(
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.8f,
                strokeLineCap = StrokeCap.Round
            ) {
                moveTo(6f, 20f)
                lineTo(18f, 20f)
            }
        }.build()
    }
}

/**
 * Clean, scalable multi-color Google "G" mark matching the approved reference image for the
 * Google Business tile. Uses Canvas drawing with zero external bitmap dependencies.
 */
@Composable
fun GoogleBusinessGIcon(
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp
) {
    val semanticModifier = if (contentDescription != null) {
        modifier.semantics {
            this.contentDescription = contentDescription
            this.role = Role.Image
        }
    } else {
        modifier
    }

    Canvas(modifier = semanticModifier.size(size)) {
        val strokeWidth = this.size.minDimension * 0.19f
        val inset = strokeWidth / 2f + this.size.minDimension * 0.08f
        val arcSize = Size(
            width = this.size.width - inset * 2f,
            height = this.size.height - inset * 2f
        )
        val topLeft = Offset(inset, inset)
        val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Butt)

        // Red upper arc
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -142f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Yellow left arc
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 142f,
            sweepAngle = 78f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Green bottom arc
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 44f,
            sweepAngle = 102f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Blue right-lower arc
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -4f,
            sweepAngle = 52f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = stroke
        )
        // Blue horizontal crossbar of G meeting outer arc cleanly
        val centerY = this.size.height / 2f
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(this.size.width * 0.51f, centerY),
            end = Offset(this.size.width - inset + strokeWidth * 0.48f, centerY),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}
