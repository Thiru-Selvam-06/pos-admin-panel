package com.example.ui.screens.catalog

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Checkroom
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalPizza
import androidx.compose.material.icons.filled.Mouse
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Power
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.SettingsInputHdmi
import androidx.compose.material.icons.filled.SoupKitchen
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.ProductEntity

val BrandIndigo = Color(0xFF4F46E5)
val BrandIndigoDark = Color(0xFF4338CA)
val BrandIndigoLight = Color(0xFFEEF2FF)
val CardBorderColor = Color(0xFFE2E8F0)
val GrayText = Color(0xFF64748B)
val DarkText = Color(0xFF0F172A)
val MintGreenBg = Color(0xFFDCFCE7)
val MintGreenText = Color(0xFF15803D)
val AmberWarningBg = Color(0xFFFEF3C7)
val AmberWarningText = Color(0xFFB45309)
val RedDangerBg = Color(0xFFFEE2E2)
val RedDangerText = Color(0xFFDC2626)
val OrangeWarningBg = Color(0xFFFFF7ED)
val OrangeWarningText = Color(0xFFEA580C)

/**
 * Step Progress Indicator for 3-step Add/Edit Product Flow
 */
@Composable
fun StepProgressIndicator(
    currentStep: Int, // 1, 2, 3
    modifier: Modifier = Modifier
) {
    val steps = listOf("Basic Info", "Pricing", "Other Details")

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        steps.forEachIndexed { index, stepName ->
            val stepNumber = index + 1
            val isCompleted = stepNumber < currentStep
            val isActive = stepNumber == currentStep

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Circle Number
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isActive -> BrandIndigo
                                isCompleted -> BrandIndigo
                                else -> Color(0xFFF1F5F9)
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (isCompleted) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    } else {
                        Text(
                            text = "$stepNumber",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isActive) Color.White else GrayText
                        )
                    }
                }

                // Step Label
                Text(
                    text = stepName,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                    color = if (isActive) DarkText else GrayText
                )
            }

            if (index < steps.size - 1) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 8.dp)
                        .height(2.dp)
                        .background(if (stepNumber < currentStep) BrandIndigo else Color(0xFFE2E8F0))
                )
            }
        }
    }
}

/**
 * High-quality Graphic Box representing product categories & items
 */
@Composable
fun ProductGraphicBox(
    product: ProductEntity,
    modifier: Modifier = Modifier,
    size: Dp = 60.dp
) {
    val (icon, gradient) = remember(product.name, product.category, product.iconName) {
        val lowerName = product.name.lowercase()
        when {
            lowerName.contains("soup") -> {
                Icons.Default.SoupKitchen to Brush.linearGradient(listOf(Color(0xFFFEF3C7), Color(0xFFFDE68A)))
            }
            lowerName.contains("pizza") -> {
                Icons.Default.LocalPizza to Brush.linearGradient(listOf(Color(0xFFFEE2E2), Color(0xFFFECACA)))
            }
            lowerName.contains("burger") -> {
                Icons.Default.Fastfood to Brush.linearGradient(listOf(Color(0xFFFED7AA), Color(0xFFFDBA74)))
            }
            lowerName.contains("chicken") || lowerName.contains("tikka") || lowerName.contains("pasta") -> {
                Icons.Default.Restaurant to Brush.linearGradient(listOf(Color(0xFFFFEDD5), Color(0xFFFED7AA)))
            }
            lowerName.contains("bread") || lowerName.contains("brownie") || lowerName.contains("croissant") -> {
                Icons.Default.Fastfood to Brush.linearGradient(listOf(Color(0xFFFEF9C3), Color(0xFFFEF08A)))
            }
            lowerName.contains("coke") || lowerName.contains("soda") || lowerName.contains("lemonade") || lowerName.contains("coffee") || lowerName.contains("tea") -> {
                Icons.Default.LocalCafe to Brush.linearGradient(listOf(Color(0xFFE0E7FF), Color(0xFFC7D2FE)))
            }
            lowerName.contains("ice cream") || lowerName.contains("sundae") || lowerName.contains("dessert") -> {
                Icons.Default.Restaurant to Brush.linearGradient(listOf(Color(0xFFFCE7F3), Color(0xFFFBCFE8)))
            }
            lowerName.contains("charger") || lowerName.contains("usb") -> {
                Icons.Default.Power to Brush.linearGradient(listOf(Color(0xFFF1F5F9), Color(0xFFE2E8F0)))
            }
            lowerName.contains("mouse") -> {
                Icons.Default.Mouse to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFEDE9FE)))
            }
            lowerName.contains("headphone") -> {
                Icons.Default.Headphones to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFE0E7FF)))
            }
            lowerName.contains("cable") || lowerName.contains("hdmi") -> {
                Icons.Default.SettingsInputHdmi to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFFEF3C7)))
            }
            lowerName.contains("power bank") || lowerName.contains("battery") -> {
                Icons.Default.BatteryChargingFull to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFDCFCE7)))
            }
            lowerName.contains("lamp") || lowerName.contains("light") -> {
                Icons.Default.Lightbulb to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFFEF9C3)))
            }
            lowerName.contains("stand") || lowerName.contains("phone") -> {
                Icons.Default.PhoneAndroid to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFE0F2FE)))
            }
            product.category.equals("Apparel", ignoreCase = true) -> {
                Icons.Default.Checkroom to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFFCE7F3)))
            }
            product.category.equals("Bakery", ignoreCase = true) || product.category.equals("Beverages", ignoreCase = true) -> {
                Icons.Default.Coffee to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFFED7AA)))
            }
            else -> {
                Icons.Default.Devices to Brush.linearGradient(listOf(Color(0xFFF8FAFC), Color(0xFFF1F5F9)))
            }
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(gradient),
        contentAlignment = Alignment.Center
    ) {
        if (product.imageUrl.isNotBlank()) {
            val imageModel: Any = remember(product.imageUrl) {
                val file = java.io.File(product.imageUrl)
                if (file.exists()) file else product.imageUrl
            }
            AsyncImage(
                model = imageModel,
                contentDescription = product.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(12.dp))
            )
        } else {
            Icon(
                imageVector = icon,
                contentDescription = product.name,
                tint = Color(0xFF334155),
                modifier = Modifier.size(size * 0.52f)
            )
        }
    }
}

/**
 * Reusable Low-stock and Stock Level Badge for Retail POS.
 */
@Composable
fun StockStatusBadge(
    stockQuantity: Int,
    minimumStock: Int,
    unit: String = "pcs",
    modifier: Modifier = Modifier
) {
    val isCriticalRed = stockQuantity < 5
    val isLowOrange = stockQuantity in 5..19

    when {
        stockQuantity <= 0 -> {
            Surface(
                modifier = modifier.testTag("stock_badge_out"),
                shape = RoundedCornerShape(6.dp),
                color = RedDangerBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = RedDangerText,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = if (stockQuantity < 0) "Negative Stock ($stockQuantity)" else "Out of Stock",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = RedDangerText,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        isCriticalRed -> {
            Surface(
                modifier = modifier.testTag("stock_badge_critical"),
                shape = RoundedCornerShape(6.dp),
                color = RedDangerBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Error,
                        contentDescription = null,
                        tint = RedDangerText,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Critical Low: $stockQuantity $unit",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = RedDangerText,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        isLowOrange -> {
            Surface(
                modifier = modifier.testTag("stock_badge_low"),
                shape = RoundedCornerShape(6.dp),
                color = OrangeWarningBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = OrangeWarningText,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Low Stock: $stockQuantity $unit",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = OrangeWarningText,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        stockQuantity <= minimumStock -> {
            Surface(
                modifier = modifier.testTag("stock_badge_low"),
                shape = RoundedCornerShape(6.dp),
                color = AmberWarningBg
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = AmberWarningText,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = "Low Stock: $stockQuantity / Min $minimumStock",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                        color = AmberWarningText,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
        else -> {
            // "In Stock" badge removed as requested
        }
    }
}

/**
 * Active / Inactive Status Pill
 */
@Composable
fun ActiveStatusPill(
    isActive: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (isActive) MintGreenBg else Color(0xFFF1F5F9)
    val fg = if (isActive) MintGreenText else Color(0xFF64748B)
    val text = if (isActive) "Active" else "Inactive"

    Surface(
        modifier = modifier.testTag("active_status_pill"),
        shape = RoundedCornerShape(100.dp),
        color = bg
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(fg)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

/**
 * Product Card Media: Upper visual section of product card in Catalogue.
 * Clean product visual presentation without billing or favorite controls.
 */
@Composable
fun ProductCardMedia(
    product: ProductEntity,
    modifier: Modifier = Modifier,
    imageHeight: Dp = 122.dp,
    topCornerRadius: Dp = 14.dp
) {
    val (primaryColor, secColor, icon) = remember(product.name, product.category, product.iconName) {
        val lower = product.name.lowercase()
        when {
            lower.contains("salad") || lower.contains("fruit") -> {
                Triple(Color(0xFFE8F5E9), Color(0xFFC8E6C9), Icons.Default.Restaurant)
            }
            lower.contains("soup") -> {
                Triple(Color(0xFFFFF3E0), Color(0xFFFFE0B2), Icons.Default.SoupKitchen)
            }
            lower.contains("manchurian") || lower.contains("chilli") || lower.contains("paneer") -> {
                Triple(Color(0xFFFBE9E7), Color(0xFFFFCCBC), Icons.Default.Restaurant)
            }
            lower.contains("tikka") || lower.contains("kebab") -> {
                Triple(Color(0xFFFFF8E1), Color(0xFFFFECB3), Icons.Default.Fastfood)
            }
            lower.contains("fry") || lower.contains("fries") || lower.contains("corn") -> {
                Triple(Color(0xFFFFFDE7), Color(0xFFFFF59D), Icons.Default.Fastfood)
            }
            lower.contains("pakoda") || lower.contains("balls") || lower.contains("roll") || lower.contains("papad") -> {
                Triple(Color(0xFFFFF3E0), Color(0xFFFFE0B2), Icons.Default.Fastfood)
            }
            lower.contains("bread") || lower.contains("toast") || lower.contains("garlic") -> {
                Triple(Color(0xFFEFEBE9), Color(0xFFD7CCC8), Icons.Default.Fastfood)
            }
            lower.contains("pizza") -> {
                Triple(Color(0xFFFFEBEE), Color(0xFFFFCDD2), Icons.Default.LocalPizza)
            }
            lower.contains("burger") -> {
                Triple(Color(0xFFFFF3E0), Color(0xFFFFE0B2), Icons.Default.Fastfood)
            }
            lower.contains("coffee") || lower.contains("tea") || lower.contains("coke") || lower.contains("drink") || lower.contains("beverage") -> {
                Triple(Color(0xFFEDE7F6), Color(0xFFD1C4E9), Icons.Default.LocalCafe)
            }
            product.category.equals("Apparel", ignoreCase = true) -> {
                Triple(Color(0xFFFCE4EC), Color(0xFFF8BBD0), Icons.Default.Checkroom)
            }
            else -> {
                Triple(Color(0xFFF1F5F9), Color(0xFFE2E8F0), Icons.Default.Devices)
            }
        }
    }

    val plateOuterSize = if (imageHeight < 100.dp) 64.dp else 86.dp
    val plateInnerSize = if (imageHeight < 100.dp) 52.dp else 72.dp
    val iconSize = if (imageHeight < 100.dp) 26.dp else 38.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(imageHeight)
            .clip(RoundedCornerShape(topStart = topCornerRadius, topEnd = topCornerRadius))
            .background(primaryColor)
    ) {
        if (product.imageUrl.isNotBlank()) {
            AsyncImage(
                model = product.imageUrl,
                contentDescription = product.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Elegant Food/Dish plate visual
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.8f), secColor),
                            radius = 260f
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                // Circular plate shadow
                Box(
                    modifier = Modifier
                        .size(plateOuterSize)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(plateInnerSize)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(primaryColor, secColor)
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = product.name,
                            tint = Color(0xFF334155),
                            modifier = Modifier.size(iconSize)
                        )
                    }
                }
            }
        }
    }
}

private data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

/**
 * Retail Inventory Metrics Summary Bar – Clean 3-section row for mobile Catalogue:
 * - Active (green)
 * - Low Stock (amber/orange)
 * - Out of Stock (red)
 */
@Composable
fun InventorySummaryHeader(
    products: List<ProductEntity>,
    currencySymbol: String = "₹",
    modifier: Modifier = Modifier
) {
    val lowStockCount = products.count { it.isLowStock }
    val outOfStockCount = products.count { it.isOutOfStock }
    val activeCount = products.count { it.isActive }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("inventory_summary_card"),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 1. Active (Green)
            InventoryMetricSection(
                count = activeCount,
                label = "Active",
                numberColor = Color(0xFF16A34A),
                accentBg = Color(0xFFF0FDF4),
                modifier = Modifier.weight(1f)
            )

            // Divider 1
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(30.dp)
                    .background(Color(0xFFE2E8F0))
            )

            // 2. Low Stock (Amber / Orange)
            InventoryMetricSection(
                count = lowStockCount,
                label = "Low Stock",
                numberColor = Color(0xFFD97706),
                accentBg = Color(0xFFFFFBEB),
                modifier = Modifier.weight(1f)
            )

            // Divider 2
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(30.dp)
                    .background(Color(0xFFE2E8F0))
            )

            // 3. Out of Stock (Red)
            InventoryMetricSection(
                count = outOfStockCount,
                label = "Out of Stock",
                numberColor = Color(0xFFDC2626),
                accentBg = Color(0xFFFEF2F2),
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun InventoryMetricSection(
    count: Int,
    label: String,
    numberColor: Color,
    accentBg: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = accentBg,
            modifier = Modifier.padding(bottom = 3.dp)
        ) {
            Text(
                text = "$count",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = numberColor,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = Color(0xFF64748B),
            maxLines = 1
        )
    }
}

/**
 * Visual Retail Barcode Display View
 */
@Composable
fun BarcodeDisplayView(
    barcode: String,
    sku: String,
    modifier: Modifier = Modifier
) {
    val displayCode = barcode.ifBlank { sku }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Simulated 1D Barcode Line Art
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(38.dp)
                    .background(Color.White)
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pattern = listOf(2, 1, 3, 1, 2, 4, 1, 3, 2, 1, 4, 2, 1, 3, 1, 2, 3, 1, 2, 4, 2, 1, 3, 1)
                pattern.forEachIndexed { idx, barWidth ->
                    Box(
                        modifier = Modifier
                            .width((barWidth * 1.5).dp)
                            .height(36.dp)
                            .background(if (idx % 2 == 0) Color.Black else Color.Transparent)
                    )
                }
            }

            Text(
                text = displayCode,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    letterSpacing = 2.sp,
                    color = Color.Black
                ),
                fontWeight = FontWeight.Bold
            )
        }
    }
}
