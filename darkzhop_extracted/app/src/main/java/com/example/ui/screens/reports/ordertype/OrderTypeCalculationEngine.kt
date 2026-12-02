package com.example.ui.screens.reports.ordertype

import com.example.data.model.SaleEntity
import com.example.data.model.SaleWithItems
import com.example.data.model.resolveOrderType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Pure domain calculation engine for Order Type analytics.
 * Reconciles Total Orders, Total Sales, Payment Mix, Products, and Time trends.
 */
object OrderTypeCalculationEngine {

    /**
     * Determines whether a sale is an eligible finalized transaction.
     * Excludes cancelled/voided transactions.
     */
    fun isEligibleSale(sale: SaleEntity): Boolean {
        val s = sale.status.trim().uppercase()
        return s != "CANCELLED" && s != "VOIDED" && s != "DRAFT"
    }

    /**
     * Calculates time bounds for a timeframe.
     */
    fun getTimeBounds(
        timeframe: OrderTypeTimeframe,
        customStart: Long?,
        customEnd: Long?,
        now: Long = System.currentTimeMillis()
    ): Pair<Long, Long> {
        val cal = Calendar.getInstance().apply { timeInMillis = now }

        return when (timeframe) {
            OrderTypeTimeframe.TODAY -> {
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                Pair(start, end)
            }
            OrderTypeTimeframe.DAYS_7 -> {
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, -6)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                Pair(start, end)
            }
            OrderTypeTimeframe.DAYS_30 -> {
                cal.set(Calendar.HOUR_OF_DAY, 23)
                cal.set(Calendar.MINUTE, 59)
                cal.set(Calendar.SECOND, 59)
                cal.set(Calendar.MILLISECOND, 999)
                val end = cal.timeInMillis
                cal.add(Calendar.DAY_OF_YEAR, -29)
                cal.set(Calendar.HOUR_OF_DAY, 0)
                cal.set(Calendar.MINUTE, 0)
                cal.set(Calendar.SECOND, 0)
                cal.set(Calendar.MILLISECOND, 0)
                val start = cal.timeInMillis
                Pair(start, end)
            }
            OrderTypeTimeframe.CUSTOM -> {
                val start = customStart ?: (now - 7 * 86400000L)
                val end = customEnd ?: now
                Pair(minOf(start, end), maxOf(start, end))
            }
        }
    }

    /**
     * Calculates previous time bounds of matching duration for comparison.
     */
    fun getPreviousTimeBounds(start: Long, end: Long): Pair<Long, Long> {
        val duration = end - start
        val prevEnd = start - 1
        val prevStart = prevEnd - duration
        return Pair(prevStart, prevEnd)
    }

    /**
     * Formats human-readable date range text.
     */
    fun formatDateRangeText(timeframe: OrderTypeTimeframe, start: Long, end: Long): String {
        val dayFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)

        return when (timeframe) {
            OrderTypeTimeframe.TODAY -> {
                "${dayFmt.format(Date(start))}, 12:00 AM – 11:59 PM"
            }
            OrderTypeTimeframe.DAYS_7, OrderTypeTimeframe.DAYS_30 -> {
                "${dayFmt.format(Date(start))} – ${dayFmt.format(Date(end))}"
            }
            OrderTypeTimeframe.CUSTOM -> {
                "${dayFmt.format(Date(start))} – ${dayFmt.format(Date(end))}"
            }
        }
    }

    /**
     * Calculates the Overall Report for Screen 1.
     */
    fun calculateOverallReport(
        allSalesWithItems: List<SaleWithItems>,
        timeframe: OrderTypeTimeframe,
        customStart: Long? = null,
        customEnd: Long? = null,
        now: Long = System.currentTimeMillis()
    ): OrderTypeOverallReport {
        val (currentStart, currentEnd) = getTimeBounds(timeframe, customStart, customEnd, now)
        val (prevStart, prevEnd) = getPreviousTimeBounds(currentStart, currentEnd)

        // Filter eligible current period sales
        val currentSales = allSalesWithItems.filter {
            isEligibleSale(it.sale) && it.sale.timestamp in currentStart..currentEnd
        }

        // Filter eligible previous period sales
        val prevSales = allSalesWithItems.filter {
            isEligibleSale(it.sale) && it.sale.timestamp in prevStart..prevEnd
        }

        val totalOrders = currentSales.size
        val prevTotalOrders = prevSales.size
        val growthOrdersPercent = calculateGrowthPercent(currentVal = totalOrders.toDouble(), prevVal = prevTotalOrders.toDouble())

        val totalSalesAmount = currentSales.sumOf { it.sale.totalAmount }
        val prevTotalSalesAmount = prevSales.sumOf { it.sale.totalAmount }
        val growthSalesPercent = calculateGrowthPercent(currentVal = totalSalesAmount, prevVal = prevTotalSalesAmount)

        val avgOrderValue = if (totalOrders > 0) totalSalesAmount / totalOrders else 0.0
        val prevAvgOrderValue = if (prevTotalOrders > 0) prevTotalSalesAmount / prevTotalOrders else 0.0
        val growthAovPercent = calculateGrowthPercent(currentVal = avgOrderValue, prevVal = prevAvgOrderValue)

        // Group by Order Type
        val currentByType = currentSales.groupBy { it.sale.resolveOrderType() }
        val prevByType = prevSales.groupBy { it.sale.resolveOrderType() }

        // Order types that had qualifying orders
        val activeOrderTypeNames = currentByType.keys.toMutableSet()

        val summaryItems = activeOrderTypeNames.map { typeName ->
            val salesForType = currentByType[typeName] ?: emptyList()
            val prevSalesForType = prevByType[typeName] ?: emptyList()

            val ordersCount = salesForType.size
            val prevOrdersCount = prevSalesForType.size
            val typeSales = salesForType.sumOf { it.sale.totalAmount }
            val prevTypeSales = prevSalesForType.sumOf { it.sale.totalAmount }

            val sharePercent = if (totalSalesAmount > 0.0) {
                ((typeSales / totalSalesAmount) * 1000.0).roundToInt() / 10.0
            } else 0.0

            val aov = if (ordersCount > 0) typeSales / ordersCount else 0.0

            OrderTypeSummaryItem(
                id = typeName.lowercase().replace(" ", "_"),
                name = typeName,
                orderCount = ordersCount,
                totalSales = typeSales,
                sharePercent = sharePercent,
                avgOrderValue = aov,
                colorHex = OrderTypeTheme.getColorHexForOrderType(typeName),
                iconType = getIconTypeForOrderType(typeName),
                prevOrderCount = prevOrdersCount,
                prevTotalSales = prevTypeSales,
                growthSalesPercent = calculateGrowthPercent(typeSales, prevTypeSales),
                growthOrdersPercent = calculateGrowthPercent(ordersCount.toDouble(), prevOrdersCount.toDouble())
            )
        }.sortedByDescending { it.totalSales }

        val orderTypesCount = summaryItems.size
        val prevOrderTypesCount = prevByType.keys.size
        val growthOrderTypesDiff = orderTypesCount - prevOrderTypesCount

        return OrderTypeOverallReport(
            totalOrders = totalOrders,
            prevTotalOrders = prevTotalOrders,
            growthOrdersPercent = growthOrdersPercent,
            totalSales = totalSalesAmount,
            prevTotalSales = prevTotalSalesAmount,
            growthSalesPercent = growthSalesPercent,
            orderTypesCount = orderTypesCount,
            prevOrderTypesCount = prevOrderTypesCount,
            growthOrderTypesDiff = growthOrderTypesDiff,
            avgOrderValue = avgOrderValue,
            prevAvgOrderValue = prevAvgOrderValue,
            growthAovPercent = growthAovPercent,
            orderTypes = summaryItems,
            timeframe = timeframe,
            dateRangeText = formatDateRangeText(timeframe, currentStart, currentEnd),
            startTimestamp = currentStart,
            endTimestamp = currentEnd
        )
    }

    /**
     * Calculates the Detailed Report for a selected Order Type (Screens 2, 3, 5).
     */
    fun calculateOrderTypeDetail(
        orderTypeName: String,
        allSalesWithItems: List<SaleWithItems>,
        timeframe: OrderTypeTimeframe,
        customStart: Long? = null,
        customEnd: Long? = null,
        now: Long = System.currentTimeMillis()
    ): OrderTypeDetailReport {
        val (currentStart, currentEnd) = getTimeBounds(timeframe, customStart, customEnd, now)
        val (prevStart, prevEnd) = getPreviousTimeBounds(currentStart, currentEnd)

        // Filter eligible sales matching this order type
        val currentSales = allSalesWithItems.filter {
            isEligibleSale(it.sale) &&
                    it.sale.timestamp in currentStart..currentEnd &&
                    it.sale.resolveOrderType().equals(orderTypeName, ignoreCase = true)
        }

        val prevSales = allSalesWithItems.filter {
            isEligibleSale(it.sale) &&
                    it.sale.timestamp in prevStart..prevEnd &&
                    it.sale.resolveOrderType().equals(orderTypeName, ignoreCase = true)
        }

        val totalOrders = currentSales.size
        val prevTotalOrders = prevSales.size
        val growthOrders = calculateGrowthPercent(totalOrders.toDouble(), prevTotalOrders.toDouble())

        val totalSales = currentSales.sumOf { it.sale.totalAmount }
        val prevTotalSales = prevSales.sumOf { it.sale.totalAmount }
        val growthSales = calculateGrowthPercent(totalSales, prevTotalSales)

        val avgOrderValue = if (totalOrders > 0) totalSales / totalOrders else 0.0
        val prevAvgOrderValue = if (prevTotalOrders > 0) prevTotalSales / prevTotalOrders else 0.0
        val growthAov = calculateGrowthPercent(avgOrderValue, prevAvgOrderValue)

        // 1. Automatic Performance Chart Bars
        val (chartTitle, performanceBars) = generatePerformanceChart(
            sales = currentSales,
            timeframe = timeframe,
            start = currentStart,
            end = currentEnd
        )

        // 2. Payment Mix (at bill finalization)
        val paymentMix = calculatePaymentMix(currentSales)

        // 3. Products aggregation
        val products = calculateProductsForOrderType(currentSales, totalSales)

        // 4. Highlights (replacing confusing quick insights)
        val highlights = calculateHighlights(currentSales, performanceBars, products, totalSales, totalOrders)

        // 5. Orders list
        val bills = currentSales.map { saleWithItems ->
            val s = saleWithItems.sale
            val splitAllocations = parseSplitAllocations(s)
            val paymentSummary = if (splitAllocations.size > 1) {
                "Split • ${splitAllocations.size} methods"
            } else {
                s.paymentMethod.replace("_", " ")
            }

            OrderTypeBillItem(
                saleWithItems = saleWithItems,
                billNumber = s.receiptNumber,
                timestamp = s.timestamp,
                customerName = s.customerName.ifBlank { "Walk-in" },
                customerPhone = s.customerPhone,
                paymentSummary = paymentSummary,
                splitAllocations = splitAllocations,
                billStatus = s.status,
                totalAmount = s.totalAmount,
                orderType = s.resolveOrderType(),
                attendee = s.attendeeName.ifBlank { s.cashierName },
                table = s.tableName
            )
        }.sortedByDescending { it.timestamp }

        return OrderTypeDetailReport(
            orderTypeName = orderTypeName,
            iconType = getIconTypeForOrderType(orderTypeName),
            colorHex = OrderTypeTheme.getColorHexForOrderType(orderTypeName),
            totalOrders = totalOrders,
            prevTotalOrders = prevTotalOrders,
            growthOrdersPercent = growthOrders,
            totalSales = totalSales,
            prevTotalSales = prevTotalSales,
            growthSalesPercent = growthSales,
            avgOrderValue = avgOrderValue,
            prevAvgOrderValue = prevAvgOrderValue,
            growthAovPercent = growthAov,
            performanceBars = performanceBars,
            chartTitle = chartTitle,
            paymentMix = paymentMix,
            highlights = highlights,
            products = products,
            bills = bills,
            timeframe = timeframe,
            dateRangeText = formatDateRangeText(timeframe, currentStart, currentEnd)
        )
    }

    /**
     * Generates performance chart bars based on timeframe.
     */
    private fun generatePerformanceChart(
        sales: List<SaleWithItems>,
        timeframe: OrderTypeTimeframe,
        start: Long,
        end: Long
    ): Pair<String, List<OrderTypeChartBar>> {
        val cal = Calendar.getInstance()

        return when (timeframe) {
            OrderTypeTimeframe.TODAY -> {
                val title = "Hourly Sales (Today)"
                // 12 two-hour intervals: 0-2, 2-4, 4-6, 6-8, 8-10, 10-12, 12-14, 14-16, 16-18, 18-20, 20-22, 22-24
                val labels = listOf("12 AM", "2 AM", "4 AM", "6 AM", "8 AM", "10 AM", "12 PM", "2 PM", "4 PM", "6 PM", "8 PM", "10 PM")
                val buckets = Array(12) { 0.0 }
                val counts = Array(12) { 0 }

                for (s in sales) {
                    cal.timeInMillis = s.sale.timestamp
                    val hour = cal.get(Calendar.HOUR_OF_DAY)
                    val bucketIndex = (hour / 2).coerceIn(0, 11)
                    buckets[bucketIndex] += s.sale.totalAmount
                    counts[bucketIndex] += 1
                }

                val bars = labels.mapIndexed { idx, label ->
                    val startH = idx * 2
                    val endH = startH + 2
                    val rangeText = formatHourRange(startH, endH)
                    OrderTypeChartBar(
                        label = label,
                        sales = buckets[idx],
                        orders = counts[idx],
                        fullTimeRangeLabel = rangeText
                    )
                }
                Pair(title, bars)
            }
            OrderTypeTimeframe.DAYS_7 -> {
                val title = "Sales Trend — Last 7 Days"
                val bars = mutableListOf<OrderTypeChartBar>()
                val dayFmt = SimpleDateFormat("EEE", Locale.US)
                val fullFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

                cal.timeInMillis = start
                for (i in 0 until 7) {
                    val dayStart = cal.timeInMillis
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    val dayEnd = cal.timeInMillis - 1

                    val daySales = sales.filter { it.sale.timestamp in dayStart..dayEnd }
                    val label = dayFmt.format(Date(dayStart))
                    val fullLabel = fullFmt.format(Date(dayStart))

                    bars.add(
                        OrderTypeChartBar(
                            label = label,
                            sales = daySales.sumOf { it.sale.totalAmount },
                            orders = daySales.size,
                            fullTimeRangeLabel = fullLabel
                        )
                    )
                }
                Pair(title, bars)
            }
            OrderTypeTimeframe.DAYS_30 -> {
                val title = "Daily Sales — Last 30 Days"
                val bars = mutableListOf<OrderTypeChartBar>()
                val dayFmt = SimpleDateFormat("d MMM", Locale.US)
                val fullFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

                cal.timeInMillis = start
                var dayCount = 0
                while (cal.timeInMillis <= end && dayCount < 31) {
                    val dayStart = cal.timeInMillis
                    cal.add(Calendar.DAY_OF_YEAR, 1)
                    val dayEnd = cal.timeInMillis - 1

                    val daySales = sales.filter { it.sale.timestamp in dayStart..dayEnd }
                    val label = if (dayCount % 5 == 0 || dayCount == 29) dayFmt.format(Date(dayStart)) else ""
                    val fullLabel = fullFmt.format(Date(dayStart))

                    bars.add(
                        OrderTypeChartBar(
                            label = label,
                            sales = daySales.sumOf { it.sale.totalAmount },
                            orders = daySales.size,
                            fullTimeRangeLabel = fullLabel
                        )
                    )
                    dayCount++
                }
                Pair(title, bars)
            }
            OrderTypeTimeframe.CUSTOM -> {
                val daysDiff = ((end - start) / 86400000L).toInt()
                if (daysDiff <= 31) {
                    val title = "Daily Sales — Custom Period"
                    val bars = mutableListOf<OrderTypeChartBar>()
                    val dayFmt = SimpleDateFormat("d MMM", Locale.US)
                    val fullFmt = SimpleDateFormat("dd MMM yyyy", Locale.US)

                    cal.timeInMillis = start
                    var idx = 0
                    while (cal.timeInMillis <= end && idx <= daysDiff) {
                        val dayStart = cal.timeInMillis
                        cal.add(Calendar.DAY_OF_YEAR, 1)
                        val dayEnd = cal.timeInMillis - 1

                        val daySales = sales.filter { it.sale.timestamp in dayStart..dayEnd }
                        val label = if (daysDiff <= 10 || idx % (daysDiff / 5 + 1) == 0) dayFmt.format(Date(dayStart)) else ""
                        val fullLabel = fullFmt.format(Date(dayStart))

                        bars.add(
                            OrderTypeChartBar(
                                label = label,
                                sales = daySales.sumOf { it.sale.totalAmount },
                                orders = daySales.size,
                                fullTimeRangeLabel = fullLabel
                            )
                        )
                        idx++
                    }
                    Pair(title, bars)
                } else {
                    val title = "Weekly Sales — Custom Period"
                    val bars = mutableListOf<OrderTypeChartBar>()
                    val weekFmt = SimpleDateFormat("d MMM", Locale.US)

                    cal.timeInMillis = start
                    var weekIdx = 1
                    while (cal.timeInMillis <= end) {
                        val wStart = cal.timeInMillis
                        cal.add(Calendar.WEEK_OF_YEAR, 1)
                        val wEnd = cal.timeInMillis - 1

                        val weekSales = sales.filter { it.sale.timestamp in wStart..wEnd }
                        bars.add(
                            OrderTypeChartBar(
                                label = "W$weekIdx",
                                sales = weekSales.sumOf { it.sale.totalAmount },
                                orders = weekSales.size,
                                fullTimeRangeLabel = "${weekFmt.format(Date(wStart))} – ${weekFmt.format(Date(wEnd))}"
                            )
                        )
                        weekIdx++
                    }
                    Pair(title, bars)
                }
            }
        }
    }

    /**
     * Calculates the Payment Mix at checkout/finalization.
     */
    private fun calculatePaymentMix(sales: List<SaleWithItems>): List<OrderTypePaymentMixItem> {
        var cashTotal = 0.0
        var upiTotal = 0.0
        var cardTotal = 0.0
        var creditTotal = 0.0

        for (item in sales) {
            val s = item.sale
            val splits = parseSplitAllocations(s)
            if (splits.isNotEmpty()) {
                for ((method, amt) in splits) {
                    when (method.uppercase()) {
                        "CASH" -> cashTotal += amt
                        "UPI", "QR_UPI" -> upiTotal += amt
                        "CARD" -> cardTotal += amt
                        "CREDIT" -> creditTotal += amt
                        else -> cashTotal += amt
                    }
                }
            } else {
                when (s.paymentMethod.uppercase()) {
                    "CASH" -> cashTotal += s.totalAmount
                    "UPI", "QR_UPI" -> upiTotal += s.totalAmount
                    "CARD" -> cardTotal += s.totalAmount
                    "CREDIT" -> creditTotal += s.totalAmount
                    else -> cashTotal += s.totalAmount
                }
            }
        }

        val totalAllocated = cashTotal + upiTotal + cardTotal + creditTotal

        val items = mutableListOf<OrderTypePaymentMixItem>()

        fun addMethod(name: String, amount: Double, colorHex: String) {
            val share = if (totalAllocated > 0.0) {
                ((amount / totalAllocated) * 1000.0).roundToInt() / 10.0
            } else 0.0
            items.add(
                OrderTypePaymentMixItem(
                    methodName = name,
                    amount = amount,
                    sharePercent = share,
                    colorHex = colorHex
                )
            )
        }

        addMethod("Cash", cashTotal, "#16A34A")   // Green
        addMethod("UPI", upiTotal, "#8B5CF6")     // Purple
        addMethod("Card", cardTotal, "#3B82F6")   // Blue
        addMethod("Credit", creditTotal, "#F59E0B") // Amber

        return items
    }

    /**
     * Calculates Products tab aggregation for this Order Type.
     */
    fun calculateProductsForOrderType(
        sales: List<SaleWithItems>,
        totalOrderTypeSales: Double
    ): List<OrderTypeProductItem> {
        val productMap = mutableMapOf<Long, MutableProductAccumulator>()

        for (sale in sales) {
            for (line in sale.items) {
                val acc = productMap.getOrPut(line.productId) {
                    MutableProductAccumulator(
                        productId = line.productId,
                        productName = line.productName,
                        category = line.category
                    )
                }
                acc.qty += line.quantity
                acc.sales += line.totalPrice
            }
        }

        return productMap.values.map { acc ->
            val share = if (totalOrderTypeSales > 0.0) {
                ((acc.sales / totalOrderTypeSales) * 1000.0).roundToInt() / 10.0
            } else 0.0
            val avgPrice = if (acc.qty > 0) acc.sales / acc.qty else 0.0

            OrderTypeProductItem(
                productId = acc.productId,
                productName = acc.productName,
                category = acc.category.ifBlank { "General" },
                qtySold = acc.qty,
                totalSales = acc.sales,
                shareOfOrderTypeSales = share,
                avgSellingPrice = avgPrice
            )
        }.sortedByDescending { it.qtySold }
    }

    /**
     * Calculates single Highlights card metrics.
     */
    private fun calculateHighlights(
        sales: List<SaleWithItems>,
        performanceBars: List<OrderTypeChartBar>,
        products: List<OrderTypeProductItem>,
        totalSales: Double,
        totalOrders: Int
    ): OrderTypeHighlights {
        // Peak Hour: bar with max sales
        val peakBar = performanceBars.maxByOrNull { it.sales }
        val peakHourTime = peakBar?.fullTimeRangeLabel ?: "12 PM – 2 PM"
        val peakHourSales = peakBar?.sales ?: 0.0
        val peakHourShare = if (totalSales > 0.0) {
            ((peakHourSales / totalSales) * 1000.0).roundToInt() / 10.0
        } else 0.0

        // Top product
        val topProduct = products.maxByOrNull { it.totalSales }
        val topProductName = topProduct?.productName ?: "None"
        val topProductSales = topProduct?.totalSales ?: 0.0

        // Avg items per order
        val totalItemsCount = sales.sumOf { s -> s.items.sumOf { it.quantity } }
        val avgItems = if (totalOrders > 0) {
            ((totalItemsCount.toDouble() / totalOrders) * 10.0).roundToInt() / 10.0
        } else 0.0

        return OrderTypeHighlights(
            peakHourTime = peakHourTime,
            peakHourSales = peakHourSales,
            peakHourSharePercent = peakHourShare,
            topProductName = topProductName,
            topProductSales = topProductSales,
            avgItemsPerOrder = avgItems
        )
    }

    /**
     * Parses split allocations from customerNote or payment fields if present.
     */
    private fun parseSplitAllocations(sale: SaleEntity): List<Pair<String, Double>> {
        val note = sale.customerNote
        if (note.contains("[Split:", ignoreCase = true)) {
            val start = note.indexOf("[Split:", ignoreCase = true) + 7
            val end = note.indexOf("]", startIndex = start)
            if (end > start) {
                val inner = note.substring(start, end)
                return inner.split(";").mapNotNull { part ->
                    val pieces = part.split("=")
                    if (pieces.size == 2) {
                        val method = pieces[0].trim()
                        val amt = pieces[1].toDoubleOrNull() ?: 0.0
                        Pair(method, amt)
                    } else null
                }
            }
        }
        return emptyList()
    }

    private fun calculateGrowthPercent(currentVal: Double, prevVal: Double): Double? {
        if (prevVal <= 0.001) return null
        return (((currentVal - prevVal) / prevVal) * 1000.0).roundToInt() / 10.0
    }

    private fun formatHourRange(startH: Int, endH: Int): String {
        fun fmt(h: Int): String {
            val hour12 = if (h % 12 == 0) 12 else h % 12
            val amPm = if (h < 12 || h == 24) "AM" else "PM"
            return "$hour12 $amPm"
        }
        return "${fmt(startH)} – ${fmt(endH)}"
    }

    fun getIconTypeForOrderType(name: String): String {
        return when (name.trim().lowercase()) {
            "dine-in", "dine in" -> "restaurant"
            "takeaway", "take away", "pickup" -> "shopping_bag"
            "delivery", "online delivery" -> "delivery"
            "sale", "direct sale" -> "shopping_cart"
            "retail", "retail & wholesale" -> "store"
            "walk-in", "walk in" -> "person"
            else -> "receipt"
        }
    }

    private class MutableProductAccumulator(
        val productId: Long,
        val productName: String,
        val category: String,
        var qty: Int = 0,
        var sales: Double = 0.0
    )
}
