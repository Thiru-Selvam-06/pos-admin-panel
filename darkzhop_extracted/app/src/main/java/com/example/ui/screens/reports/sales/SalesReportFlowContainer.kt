package com.example.ui.screens.reports.sales

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.PosRepository
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.screens.reports.returns.ProcessReturnScreen
import com.example.ui.screens.reports.returns.RefundDetailScreen
import com.example.ui.screens.reports.returns.ReturnDetailScreen
import com.example.ui.screens.reports.returns.ReturnSuccessScreen
import com.example.ui.screens.reports.returns.StandaloneRefundDialog
import com.example.ui.viewmodel.PosViewModel

private sealed class InvoiceReturnOverlay {
    data object NONE : InvoiceReturnOverlay()
    data class PROCESS_RETURN(val saleId: Long) : InvoiceReturnOverlay()
    data class RETURN_SUCCESS(val outcome: PosRepository.ProcessReturnOutcome) : InvoiceReturnOverlay()
    data class RETURN_DETAIL(val returnId: Long) : InvoiceReturnOverlay()
    data class REFUND_DETAIL(val refundId: Long) : InvoiceReturnOverlay()
}

@Composable
fun SalesReportFlowContainer(
    viewModel: PosViewModel,
    currencySymbol: String,
    onNavigateToAllReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val salesReturns by viewModel.salesReturns.collectAsStateWithLifecycle()
    val refundRecords by viewModel.refundRecords.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()

    var selectedDateRange by remember { mutableStateOf(SalesReportDateRange.TODAY) }
    var customStartDate by remember { mutableStateOf<Long?>(null) }
    var customEndDate by remember { mutableStateOf<Long?>(null) }
    var selectedBucketId by remember { mutableStateOf<String?>(null) }

    var currentDestination by remember {
        mutableStateOf<SalesReportScreenDestination>(SalesReportScreenDestination.OVERVIEW)
    }

    var previousDestinationBeforeInvoice by remember {
        mutableStateOf<SalesReportScreenDestination>(SalesReportScreenDestination.OVERVIEW)
    }

    var returnOverlay by remember { mutableStateOf<InvoiceReturnOverlay>(InvoiceReturnOverlay.NONE) }
    var showStandaloneRefundForSaleId by remember { mutableStateOf<Long?>(null) }

    val summaryMetrics = remember(
        sales,
        customerPayments,
        salesReturns,
        refundRecords,
        selectedDateRange,
        customStartDate,
        customEndDate
    ) {
        SalesReportCalculationEngine.computeSummaryMetrics(
            sales = sales,
            payments = customerPayments,
            dateRange = selectedDateRange,
            customStartDate = customStartDate,
            customEndDate = customEndDate,
            salesReturns = salesReturns,
            refundRecords = refundRecords
        )
    }

    val effectiveBucketId = remember(summaryMetrics.buckets, selectedBucketId) {
        if (selectedBucketId != null) selectedBucketId
        else {
            summaryMetrics.buckets.filter { it.totalSales > 0 }
                .maxByOrNull { it.totalSales }?.id
                ?: summaryMetrics.buckets.find { it.hourOfDay == 20 }?.id
                ?: summaryMetrics.buckets.firstOrNull()?.id
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (val overlay = returnOverlay) {
            is InvoiceReturnOverlay.PROCESS_RETURN -> {
                BackHandler { returnOverlay = InvoiceReturnOverlay.NONE }
                val liveSale = sales.firstOrNull { it.sale.id == overlay.saleId }
                if (liveSale != null) {
                    val priorReturns = salesReturns.filter { it.salesReturn.saleId == overlay.saleId }
                    ProcessReturnScreen(
                        saleWithItems = liveSale,
                        priorReturns = priorReturns,
                        customerPayments = customerPayments,
                        products = products,
                        currencySymbol = currencySymbol,
                        onSubmitReturn = { reqs, resType, method, ref, notes, opKey, onDone ->
                            viewModel.processItemReturn(
                                saleId = overlay.saleId,
                                lineRequests = reqs,
                                resolutionType = resType,
                                refundMethod = method,
                                paymentReference = ref,
                                notes = notes,
                                operationKey = opKey,
                                onResult = onDone
                            )
                        },
                        onReturnSuccess = { outcome ->
                            returnOverlay = InvoiceReturnOverlay.RETURN_SUCCESS(outcome)
                        },
                        onBack = { returnOverlay = InvoiceReturnOverlay.NONE }
                    )
                } else {
                    returnOverlay = InvoiceReturnOverlay.NONE
                }
            }

            is InvoiceReturnOverlay.RETURN_SUCCESS -> {
                BackHandler { returnOverlay = InvoiceReturnOverlay.NONE }
                ReturnSuccessScreen(
                    outcome = overlay.outcome,
                    currencySymbol = currencySymbol,
                    onViewReturnDetails = { retId ->
                        returnOverlay = InvoiceReturnOverlay.RETURN_DETAIL(retId)
                    },
                    onDone = { returnOverlay = InvoiceReturnOverlay.NONE }
                )
            }

            is InvoiceReturnOverlay.RETURN_DETAIL -> {
                BackHandler { returnOverlay = InvoiceReturnOverlay.NONE }
                val returnItem = salesReturns.firstOrNull { it.salesReturn.id == overlay.returnId }
                if (returnItem != null) {
                    val linkedRefunds = refundRecords.filter { it.returnId == returnItem.salesReturn.id }
                    ReturnDetailScreen(
                        returnWithItems = returnItem,
                        linkedRefunds = linkedRefunds,
                        currencySymbol = currencySymbol,
                        onOpenOriginalInvoice = { returnOverlay = InvoiceReturnOverlay.NONE },
                        onOpenRefundDetail = { refId -> returnOverlay = InvoiceReturnOverlay.REFUND_DETAIL(refId) },
                        onApproveInspection = { itemId, restock ->
                            viewModel.approveInspectionDisposition(itemId, restock)
                        },
                        onBack = { returnOverlay = InvoiceReturnOverlay.NONE }
                    )
                } else {
                    returnOverlay = InvoiceReturnOverlay.NONE
                }
            }

            is InvoiceReturnOverlay.REFUND_DETAIL -> {
                BackHandler { returnOverlay = InvoiceReturnOverlay.NONE }
                val refundItem = refundRecords.firstOrNull { it.id == overlay.refundId }
                if (refundItem != null) {
                    val linkedReturn = refundItem.returnId?.let { rid ->
                        salesReturns.firstOrNull { it.salesReturn.id == rid }
                    }
                    RefundDetailScreen(
                        refund = refundItem,
                        linkedReturn = linkedReturn,
                        currencySymbol = currencySymbol,
                        onOpenLinkedReturn = { retId -> returnOverlay = InvoiceReturnOverlay.RETURN_DETAIL(retId) },
                        onOpenOriginalInvoice = { returnOverlay = InvoiceReturnOverlay.NONE },
                        onSettleRefund = { amount, method, ref, notes ->
                            viewModel.settlePendingRefund(
                                refundId = refundItem.id,
                                amountToPay = amount,
                                method = method,
                                paymentReference = ref,
                                notes = notes
                            )
                        },
                        onBack = { returnOverlay = InvoiceReturnOverlay.NONE }
                    )
                } else {
                    returnOverlay = InvoiceReturnOverlay.NONE
                }
            }

            is InvoiceReturnOverlay.NONE -> {
                AnimatedContent(
                    targetState = currentDestination,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "SalesReportNavigation"
                ) { destination ->
                    when (destination) {
                        is SalesReportScreenDestination.OVERVIEW -> {
                            BackHandler {
                                onNavigateToAllReports()
                            }

                            SalesReportOverviewScreen(
                                summaryMetrics = summaryMetrics,
                                currencySymbol = currencySymbol,
                                selectedBucketId = effectiveBucketId,
                                onSelectBucket = { bucketId ->
                                    selectedBucketId = bucketId
                                },
                                onOpenTimeline = { bucketId ->
                                    selectedBucketId = bucketId
                                    currentDestination = SalesReportScreenDestination.TIMELINE(bucketId)
                                },
                                onSelectBill = { bill ->
                                    previousDestinationBeforeInvoice = SalesReportScreenDestination.OVERVIEW
                                    currentDestination = SalesReportScreenDestination.INVOICE_DETAIL(bill)
                                },
                                onSeeAllBills = {
                                    currentDestination = SalesReportScreenDestination.FILTERED_BILLS("")
                                },
                                onDateRangeSelected = { range, start, end ->
                                    selectedDateRange = range
                                    customStartDate = start
                                    customEndDate = end
                                    selectedBucketId = null
                                },
                                onBackOrAllReports = onNavigateToAllReports
                            )
                        }

                        is SalesReportScreenDestination.TIMELINE -> {
                            BackHandler {
                                currentDestination = SalesReportScreenDestination.OVERVIEW
                            }

                            SalesTimelineScreen(
                                summaryMetrics = summaryMetrics,
                                allSales = sales,
                                customerPayments = customerPayments,
                                currencySymbol = currencySymbol,
                                selectedBucketId = effectiveBucketId,
                                onSelectBucket = { bucketId ->
                                    selectedBucketId = bucketId
                                },
                                onViewBillsForBucket = { bucketId ->
                                    selectedBucketId = bucketId
                                    currentDestination = SalesReportScreenDestination.FILTERED_BILLS(bucketId)
                                },
                                onBack = {
                                    currentDestination = SalesReportScreenDestination.OVERVIEW
                                }
                            )
                        }

                        is SalesReportScreenDestination.FILTERED_BILLS -> {
                            BackHandler {
                                if (destination.bucketId.isNotBlank()) {
                                    currentDestination = SalesReportScreenDestination.TIMELINE(destination.bucketId)
                                } else {
                                    currentDestination = SalesReportScreenDestination.OVERVIEW
                                }
                            }

                            SalesReportBillsScreen(
                                summaryMetrics = summaryMetrics,
                                bucketId = destination.bucketId.ifBlank { null },
                                currencySymbol = currencySymbol,
                                onSelectBill = { bill ->
                                    previousDestinationBeforeInvoice = destination
                                    currentDestination = SalesReportScreenDestination.INVOICE_DETAIL(bill)
                                },
                                onClearTimeSelection = {
                                    currentDestination = SalesReportScreenDestination.FILTERED_BILLS("")
                                },
                                onBack = {
                                    if (destination.bucketId.isNotBlank()) {
                                        currentDestination = SalesReportScreenDestination.TIMELINE(destination.bucketId)
                                    } else {
                                        currentDestination = SalesReportScreenDestination.OVERVIEW
                                    }
                                }
                            )
                        }

                        is SalesReportScreenDestination.INVOICE_DETAIL -> {
                            BackHandler {
                                currentDestination = previousDestinationBeforeInvoice
                            }

                            val liveSale = sales.firstOrNull { it.sale.id == destination.saleWithItems.sale.id }
                                ?: destination.saleWithItems
                            val saleReturns = salesReturns.filter { it.salesReturn.saleId == liveSale.sale.id }
                            val saleRefunds = refundRecords.filter { it.saleId == liveSale.sale.id }
                            val returnSummary = remember(liveSale, saleReturns, saleRefunds) {
                                ReturnsRefundsEngine.buildInvoiceReturnSummary(liveSale, saleReturns, saleRefunds)
                            }

                            SalesReportInvoiceScreen(
                                saleWithItems = liveSale,
                                customerPayments = customerPayments,
                                currencySymbol = currencySymbol,
                                onBack = {
                                    currentDestination = previousDestinationBeforeInvoice
                                },
                                onPrint = { saleItem ->
                                    viewModel.openReceiptDialog(saleItem)
                                },
                                invoiceReturnSummary = returnSummary,
                                onReturnItems = {
                                    returnOverlay = InvoiceReturnOverlay.PROCESS_RETURN(liveSale.sale.id)
                                },
                                onRefundPayment = {
                                    showStandaloneRefundForSaleId = liveSale.sale.id
                                },
                                onVoidBill = { reason ->
                                    viewModel.voidSale(liveSale.sale.id, reason)
                                },
                                onOpenReturnDetail = { retId ->
                                    returnOverlay = InvoiceReturnOverlay.RETURN_DETAIL(retId)
                                },
                                onOpenRefundDetail = { refId ->
                                    returnOverlay = InvoiceReturnOverlay.REFUND_DETAIL(refId)
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    val refundSale = showStandaloneRefundForSaleId?.let { id -> sales.firstOrNull { it.sale.id == id } }
    if (refundSale != null) {
        val saleReturns = salesReturns.filter { it.salesReturn.saleId == refundSale.sale.id }
        val saleRefunds = refundRecords.filter { it.saleId == refundSale.sale.id }
        val summary = ReturnsRefundsEngine.buildInvoiceReturnSummary(refundSale, saleReturns, saleRefunds)
        StandaloneRefundDialog(
            saleWithItems = refundSale,
            remainingRefundable = summary.remainingRefundableAmount,
            currencySymbol = currencySymbol,
            onDismiss = { showStandaloneRefundForSaleId = null },
            onConfirm = { amount, method, reason, payNow, ref, isRev, notes, opKey ->
                showStandaloneRefundForSaleId = null
                viewModel.recordStandaloneRefund(
                    saleId = refundSale.sale.id,
                    amount = amount,
                    method = method,
                    reason = reason,
                    payImmediately = payNow,
                    paymentReference = ref,
                    isPaymentReversal = isRev,
                    notes = notes,
                    operationKey = opKey
                )
            }
        )
    }
}

