package com.example.ui.screens.reports.expenses

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ExpenseCategoryBreakdownItem
import com.example.data.model.ExpensePaymentMethod
import com.example.data.model.ExpensePaymentStatus
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.model.ExpenseRecordUiModel
import java.text.NumberFormat
import java.util.Locale

object PosExpenseColors {
    val IndigoPrimary = Color(0xFF4338CA)
    val IndigoAccent = Color(0xFF4F46E5)
    val IndigoSoftBg = Color(0xFFEEF2FF)
    val IndigoBorder = Color(0xFFC7D2FE)

    val PageBackground = Color(0xFFF8FAFC)
    val CardBackground = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFE2E8F0)
    val SubtleSurface = Color(0xFFF1F5F9)

    val TextPrimary = Color(0xFF0F172A)
    val TextSecondary = Color(0xFF475569)
    val TextMuted = Color(0xFF64748B)

    val PaidGreen = Color(0xFF16A34A)
    val PaidGreenBg = Color(0xFFDCFCE7)
    val PaidGreenBorder = Color(0xFFBBF7D0)

    val PartialAmber = Color(0xFFD97706)
    val PartialAmberBg = Color(0xFFFEF3C7)
    val PartialAmberBorder = Color(0xFFFDE68A)

    val DueRed = Color(0xFFDC2626)
    val DueRedBg = Color(0xFFFEE2E2)
    val DueRedBorder = Color(0xFFFECACA)

    val CategoryShop = Color(0xFF4F46E5)
    val CategoryShopBg = Color(0xFFEEF2FF)

    val CategoryPurchase = Color(0xFFF59E0B)
    val CategoryPurchaseBg = Color(0xFFFEF3C7)

    val CategoryStaff = Color(0xFF10B981)
    val CategoryStaffBg = Color(0xFFD1FAE5)

    val CategoryOther = Color(0xFF8B5CF6)
    val CategoryOtherBg = Color(0xFFEDE9FE)
}

typealias PvosExpenseColors = PosExpenseColors

fun ExpensePrimaryCategory.accentColor(): Color = when (this) {
    ExpensePrimaryCategory.SHOP_EXPENSE -> PvosExpenseColors.CategoryShop
    ExpensePrimaryCategory.PURCHASE_INVOICE -> PvosExpenseColors.CategoryPurchase
    ExpensePrimaryCategory.STAFF_PAYMENT -> PvosExpenseColors.CategoryStaff
    ExpensePrimaryCategory.OTHER_EXPENSE -> PvosExpenseColors.CategoryOther
}

fun ExpensePrimaryCategory.softBgColor(): Color = when (this) {
    ExpensePrimaryCategory.SHOP_EXPENSE -> PvosExpenseColors.CategoryShopBg
    ExpensePrimaryCategory.PURCHASE_INVOICE -> PvosExpenseColors.CategoryPurchaseBg
    ExpensePrimaryCategory.STAFF_PAYMENT -> PvosExpenseColors.CategoryStaffBg
    ExpensePrimaryCategory.OTHER_EXPENSE -> PvosExpenseColors.CategoryOtherBg
}

fun ExpensePrimaryCategory.iconVector(): ImageVector = when (this) {
    ExpensePrimaryCategory.SHOP_EXPENSE -> Icons.Default.Storefront
    ExpensePrimaryCategory.PURCHASE_INVOICE -> Icons.Default.ShoppingCart
    ExpensePrimaryCategory.STAFF_PAYMENT -> Icons.Default.Groups
    ExpensePrimaryCategory.OTHER_EXPENSE -> Icons.Default.MoreHoriz
}

fun ExpensePaymentMethod.iconVector(): ImageVector = when (this) {
    ExpensePaymentMethod.CASH -> Icons.Default.Payments
    ExpensePaymentMethod.UPI -> Icons.Default.Smartphone
    ExpensePaymentMethod.CARD -> Icons.Default.CreditCard
    ExpensePaymentMethod.BANK -> Icons.Default.AccountBalance
}

fun formatIndianCurrency(
    amount: Double,
    currencySymbol: String = "₹",
    includeDecimals: Boolean = true
): String {
    val formatter = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        if (includeDecimals) {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        } else {
            minimumFractionDigits = 0
            maximumFractionDigits = 0
        }
    }
    return "$currencySymbol${formatter.format(amount)}"
}

@Composable
fun ExpenseCategoryIconBox(
    category: ExpensePrimaryCategory,
    size: Dp = 42.dp,
    iconSize: Dp = 22.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(category.softBgColor()),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = category.iconVector(),
            contentDescription = category.displayName,
            tint = category.accentColor(),
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun ExpenseStatusBadge(
    status: ExpensePaymentStatus,
    useCompactPartialLabel: Boolean = false,
    modifier: Modifier = Modifier
) {
    val (bgColor, textColor, icon) = when (status) {
        ExpensePaymentStatus.PAID -> Triple(
            PvosExpenseColors.PaidGreenBg,
            PvosExpenseColors.PaidGreen,
            Icons.Default.CheckCircle
        )
        ExpensePaymentStatus.PARTIALLY_PAID -> Triple(
            PvosExpenseColors.PartialAmberBg,
            PvosExpenseColors.PartialAmber,
            Icons.Default.CheckCircle
        )
        ExpensePaymentStatus.DUE, ExpensePaymentStatus.VOIDED -> Triple(
            PvosExpenseColors.DueRedBg,
            PvosExpenseColors.DueRed,
            Icons.Default.Schedule
        )
    }

    val labelText = if (status == ExpensePaymentStatus.PARTIALLY_PAID && useCompactPartialLabel) {
        status.compactLabel
    } else {
        status.displayLabel
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = labelText,
                tint = textColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = labelText,
                color = textColor,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun ExpensesDonutChartCard(
    totalExpenses: Double,
    categoryBreakdown: List<ExpenseCategoryBreakdownItem>,
    currencySymbol: String = "₹",
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag("expenses_donut_chart_card"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Donut Chart with Center Total
            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val strokeWidth = 18.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
                    val arcSize = Size(diameter, diameter)

                    if (totalExpenses <= 0.005) {
                        drawArc(
                            color = PvosExpenseColors.SubtleSurface,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    } else {
                        var currentStartAngle = -90f
                        val nonZeroItems = categoryBreakdown.filter { it.amount > 0.005 }
                        nonZeroItems.forEach { item ->
                            val sweep = ((item.amount / totalExpenses) * 360.0).toFloat()
                            drawArc(
                                color = item.category.accentColor(),
                                startAngle = currentStartAngle,
                                sweepAngle = sweep.coerceAtLeast(2f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                            )
                            currentStartAngle += sweep
                        }
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = formatIndianCurrency(totalExpenses, currencySymbol, includeDecimals = false),
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Total",
                        color = PvosExpenseColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Right-side Legend
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categoryBreakdown.forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(item.category.accentColor())
                            )
                            Text(
                                text = String.format(
                                    Locale.US,
                                    "%s (%.1f%%)",
                                    item.category.shortLabel,
                                    item.percentage
                                ),
                                color = PvosExpenseColors.TextSecondary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = formatIndianCurrency(item.amount, currencySymbol, includeDecimals = false),
                            color = PvosExpenseColors.TextPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseListItemCard(
    record: ExpenseRecordUiModel,
    currencySymbol: String = "₹",
    isDueTabActive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("expense_item_card_${record.purchase.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PvosExpenseColors.CardBackground),
        border = BorderStroke(1.dp, PvosExpenseColors.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top
            ) {
                ExpenseCategoryIconBox(category = record.primaryCategory)

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.formattedDate,
                        color = PvosExpenseColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = record.primaryCategory.displayName,
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${record.vendorName} • ${record.subcategoryLabel}",
                        color = PvosExpenseColors.TextSecondary,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ExpenseStatusBadge(status = record.paymentStatus)
                    Text(
                        text = formatIndianCurrency(record.totalAmount, currencySymbol, includeDecimals = true),
                        color = PvosExpenseColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (isDueTabActive && record.remainingAmount > 0.005) {
                        Text(
                            text = "Remaining ${formatIndianCurrency(record.remainingAmount, currencySymbol, includeDecimals = true)}",
                            color = PvosExpenseColors.DueRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Payment Progress Bar & Percentage / Caption
            val progressColor = when (record.paymentStatus) {
                ExpensePaymentStatus.PAID -> PvosExpenseColors.PaidGreen
                ExpensePaymentStatus.PARTIALLY_PAID -> PvosExpenseColors.IndigoAccent
                ExpensePaymentStatus.DUE, ExpensePaymentStatus.VOIDED -> Color(0xFFCBD5E1)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFFE2E8F0))
                ) {
                    if (record.paymentProgress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(record.paymentProgress.coerceIn(0.04f, 1f))
                                .height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(progressColor)
                        )
                    }
                }

                Text(
                    text = "${record.paymentProgressPercent}%",
                    color = if (record.paymentStatus == ExpensePaymentStatus.PAID) {
                        PvosExpenseColors.PaidGreen
                    } else {
                        PvosExpenseColors.TextSecondary
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (record.paymentStatus == ExpensePaymentStatus.PARTIALLY_PAID ||
                (isDueTabActive && record.remainingAmount > 0.005)
            ) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatIndianCurrency(record.paidAmount, currencySymbol)} / ${formatIndianCurrency(record.totalAmount, currencySymbol)} (${record.paymentProgressPercent}%)",
                        color = PvosExpenseColors.TextMuted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                    if (!isDueTabActive && record.remainingAmount > 0.005) {
                        Text(
                            text = "Due: ${formatIndianCurrency(record.remainingAmount, currencySymbol)}",
                            color = PvosExpenseColors.DueRed,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}
