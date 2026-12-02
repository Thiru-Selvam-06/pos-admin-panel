package com.example.ui.screens.reports.ordertype

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.SaleWithItems
import com.example.data.model.resolveOrderType
import com.example.data.util.CurrencyFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun OrderTypeProductDetailScreen(
    product: OrderTypeProductItem,
    orderTypeName: String,
    allSalesWithItems: List<SaleWithItems>,
    timeframe: OrderTypeTimeframe,
    dateRangeText: String,
    currencySymbol: String,
    onBack: () -> Unit,
    onSelectBill: (SaleWithItems) -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        onBack()
    }

    // Filter sales belonging to this Order Type AND containing this Product
    val relatedBills = remember(allSalesWithItems, product.productId, orderTypeName) {
        val list = mutableListOf<ProductRelatedBillItem>()
        for (saleWithItems in allSalesWithItems) {
            val s = saleWithItems.sale
            if (OrderTypeCalculationEngine.isEligibleSale(s) &&
                s.resolveOrderType().equals(orderTypeName, ignoreCase = true)
            ) {
                val matchingLines = saleWithItems.items.filter { it.productId == product.productId }
                if (matchingLines.isNotEmpty()) {
                    val qty = matchingLines.sumOf { it.quantity }
                    val lineSales = matchingLines.sumOf { it.totalPrice }
                    list.add(
                        ProductRelatedBillItem(
                            saleWithItems = saleWithItems,
                            billNumber = s.receiptNumber,
                            timestamp = s.timestamp,
                            customerName = s.customerName.ifBlank { "Walk-in" },
                            productQty = qty,
                            productSales = lineSales,
                            billStatus = s.status
                        )
                    )
                }
            }
        }
        list.sortedByDescending { it.timestamp }
    }

    var selectedTooltipIndex by remember { mutableStateOf<Int?>(null) }

    // Chart bars: hourly if TODAY, else daily
    val chartBars = remember(relatedBills, timeframe) {
        val bars = mutableListOf<OrderTypeChartBar>()
        if (timeframe == OrderTypeTimeframe.TODAY) {
            val labels = listOf("8 AM", "10 AM", "12 PM", "2 PM", "4 PM", "6 PM", "8 PM", "10 PM")
            val buckets = Array(8) { 0.0 }
            val counts = Array(8) { 0 }
            val cal = java.util.Calendar.getInstance()
            for (rb in relatedBills) {
                cal.timeInMillis = rb.timestamp
                val h = cal.get(java.util.Calendar.HOUR_OF_DAY)
                val idx = ((h - 8) / 2).coerceIn(0, 7)
                buckets[idx] += rb.productSales
                counts[idx] += rb.productQty
            }
            labels.forEachIndexed { i, l ->
                bars.add(
                    OrderTypeChartBar(
                        label = l,
                        sales = buckets[i],
                        orders = counts[i],
                        fullTimeRangeLabel = l
                    )
                )
            }
        } else {
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            val fullFmt = SimpleDateFormat("dd MMM", Locale.US)
            val cal = java.util.Calendar.getInstance()
            for (i in 6 downTo 0) {
                cal.timeInMillis = System.currentTimeMillis() - i * 86400000L
                val start = cal.apply { set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0) }.timeInMillis
                val end = cal.apply { set(java.util.Calendar.HOUR_OF_DAY, 23); set(java.util.Calendar.MINUTE, 59) }.timeInMillis
                val matching = relatedBills.filter { it.timestamp in start..end }
                bars.add(
                    OrderTypeChartBar(
                        label = dayFmt.format(Date(start)),
                        sales = matching.sumOf { it.productSales },
                        orders = matching.sumOf { it.productQty },
                        fullTimeRangeLabel = fullFmt.format(Date(start))
                    )
                )
            }
        }
        bars
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(OrderTypeTheme.ScreenBg)
            .navigationBarsPadding()
    ) {
        // =====================================================================
        // HEADER: Back Arrow, Product Name, Subtitle "Under [OrderType]", Timeframe
        // =====================================================================
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("btn_product_detail_back")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = OrderTypeTheme.TextDark
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0xFFFEF3C7)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = product.productName.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = Color(0xFFD97706)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.productName,
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontSize = 17.5.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = OrderTypeTheme.TextDark
                )
                Text(
                    text = "Under $orderTypeName",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                    color = OrderTypeTheme.TextMuted
                )
            }

            // Timeframe badge
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.White,
                border = BorderStroke(1.dp, OrderTypeTheme.CardBorder)
            ) {
                Text(
                    text = "${timeframe.label} ▾",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = OrderTypeTheme.PrimaryIndigo,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // =================================================================
            // 3 KPI CARDS ROW: Qty Sold | Total Sales | Avg Price
            // =================================================================
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ProductKpiCard(
                        value = "${product.qtySold}",
                        label = "Qty Sold",
                        modifier = Modifier.weight(1f)
                    )
                    ProductKpiCard(
                        value = CurrencyFormatter.formatInr(product.totalSales, currencySymbol),
                        label = "Total Sales",
                        valueColor = OrderTypeTheme.PrimaryIndigo,
                        modifier = Modifier.weight(1.2f)
                    )
                    ProductKpiCard(
                        value = CurrencyFormatter.formatInr(product.avgSellingPrice, currencySymbol),
                        label = "Avg Price",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // =================================================================
            // PERFORMANCE CHART
            // =================================================================
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
                    border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Sales Trend (${timeframe.label})",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = OrderTypeTheme.TextDark
                        )

                        // Bar visualization
                        val maxSale = (chartBars.maxOfOrNull { it.sales } ?: 100.0).coerceAtLeast(10.0)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            chartBars.forEachIndexed { idx, bar ->
                                val heightFrac = (bar.sales / maxSale).toFloat().coerceIn(0.06f, 1f)
                                val isSelected = selectedTooltipIndex == idx

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            selectedTooltipIndex = if (isSelected) null else idx
                                        },
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Bottom
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(0.6f)
                                            .height((100 * heightFrac).dp)
                                            .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                            .background(if (isSelected) Color(0xFF1E1B4B) else OrderTypeTheme.PrimaryIndigo)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = bar.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = if (isSelected) OrderTypeTheme.PrimaryIndigo else OrderTypeTheme.TextMuted,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        // Selected Tooltip Display
                        selectedTooltipIndex?.let { selIdx ->
                            val b = chartBars.getOrNull(selIdx)
                            if (b != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFF1E293B),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(b.fullTimeRangeLabel, color = Color.White, style = MaterialTheme.typography.bodySmall)
                                        Text("${b.orders} pcs • ${CurrencyFormatter.formatInr(b.sales, currencySymbol)}", color = Color(0xFF38BDF8), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // =================================================================
            // ORDERS WITH THIS PRODUCT
            // =================================================================
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Orders with this Product (${relatedBills.size})",
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = OrderTypeTheme.TextDark
                    )
                }
            }

            if (relatedBills.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(24.dp), contentAlignment = Alignment.Center) {
                            Text(
                                text = "No orders found for this product in this period",
                                style = MaterialTheme.typography.bodySmall,
                                color = OrderTypeTheme.TextMuted
                            )
                        }
                    }
                }
            } else {
                items(relatedBills) { relatedBill ->
                    RelatedBillCard(
                        bill = relatedBill,
                        currencySymbol = currencySymbol,
                        onClick = { onSelectBill(relatedBill.saleWithItems) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ProductKpiCard(
    value: String,
    label: String,
    valueColor: Color = OrderTypeTheme.TextDark,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = valueColor,
                textAlign = TextAlign.Center
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                color = OrderTypeTheme.TextMuted,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun RelatedBillCard(
    bill: ProductRelatedBillItem,
    currencySymbol: String,
    onClick: () -> Unit
) {
    val dateFmt = remember(bill.timestamp) {
        val fmt = SimpleDateFormat("dd MMM, hh:mm a", Locale.US)
        fmt.format(Date(bill.timestamp))
    }

    val isPaid = bill.billStatus.equals("COMPLETED", ignoreCase = true) || bill.billStatus.equals("PAID", ignoreCase = true)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .testTag("related_bill_${bill.billNumber}"),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = OrderTypeTheme.CardBg),
        border = BorderStroke(1.dp, OrderTypeTheme.CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFFF1F5F9)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "🧾",
                        fontSize = 18.sp
                    )
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column {
                    Text(
                        text = "Bill #${bill.billNumber}",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = OrderTypeTheme.TextDark
                    )
                    Text(
                        text = "$dateFmt • ${bill.customerName}",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = OrderTypeTheme.TextMuted
                    )
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isPaid) OrderTypeTheme.PositiveGreenBg else OrderTypeTheme.WarningAmberBg
                    ) {
                        Text(
                            text = if (isPaid) "PAID" else bill.billStatus,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = if (isPaid) OrderTypeTheme.PositiveGreen else OrderTypeTheme.WarningAmber,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "${bill.productQty} pcs • ${CurrencyFormatter.formatInr(bill.productSales, currencySymbol)}",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = OrderTypeTheme.TextDark
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                Icon(
                    imageVector = Icons.Default.KeyboardArrowRight,
                    contentDescription = null,
                    tint = OrderTypeTheme.TextMuted,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
