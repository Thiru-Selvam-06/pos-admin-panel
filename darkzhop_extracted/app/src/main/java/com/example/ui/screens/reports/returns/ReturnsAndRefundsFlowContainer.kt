package com.example.ui.screens.reports.returns

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.repository.PosRepository
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.screens.reports.sales.SalesReportInvoiceScreen
import com.example.ui.viewmodel.PosViewModel

private sealed class ReturnsFlowDestination {
    data object LIST : ReturnsFlowDestination()
    data class RETURN_DETAIL(val returnId: Long) : ReturnsFlowDestination()
    data class REFUND_DETAIL(val refundId: Long) : ReturnsFlowDestination()
    data class ORIGINAL_INVOICE(val saleId: Long) : ReturnsFlowDestination()
    data class PROCESS_RETURN(val saleId: Long) : ReturnsFlowDestination()
    data class RETURN_SUCCESS(val outcome: PosRepository.ProcessReturnOutcome) : ReturnsFlowDestination()
}

/**
 * Self-contained navigation container for the combined Returns & Refunds workflow.
 * Supports Journeys 1, 2, 3, 4, and 5 seamlessly with full BackHandler stack management.
 */
@Composable
fun ReturnsAndRefundsFlowContainer(
    viewModel: PosViewModel,
    currencySymbol: String,
    initialTab: Int = 0, // 0 = Returns (default), 1 = Refunds
    onBackToReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val salesReturns by viewModel.salesReturns.collectAsStateWithLifecycle()
    val refundRecords by viewModel.refundRecords.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()

    var activeTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    val backStack = remember { mutableStateListOf<ReturnsFlowDestination>(ReturnsFlowDestination.LIST) }
    val current = backStack.lastOrNull() ?: ReturnsFlowDestination.LIST

    var standaloneRefundSaleId by remember { mutableStateOf<Long?>(null) }

    fun push(dest: ReturnsFlowDestination) {
        backStack.add(dest)
    }

    fun pop() {
        if (backStack.size > 1) {
            backStack.removeAt(backStack.lastIndex)
        } else {
            onBackToReports()
        }
    }

    BackHandler {
        pop()
    }

    Box(modifier = modifier.fillMaxSize()) {
        when (val dest = current) {
            is ReturnsFlowDestination.LIST -> {
                ReturnsAndRefundsScreen(
                    salesReturns = salesReturns,
                    refundRecords = refundRecords,
                    currencySymbol = currencySymbol,
                    activeTab = activeTab,
                    onSelectTab = { activeTab = it },
                    onOpenReturnDetail = { retId -> push(ReturnsFlowDestination.RETURN_DETAIL(retId)) },
                    onOpenRefundDetail = { refId -> push(ReturnsFlowDestination.REFUND_DETAIL(refId)) },
                    onBack = onBackToReports
                )
            }

            is ReturnsFlowDestination.RETURN_DETAIL -> {
                val returnItem = salesReturns.firstOrNull { it.salesReturn.id == dest.returnId }
                if (returnItem != null) {
                    val linkedRefunds = refundRecords.filter { it.returnId == returnItem.salesReturn.id }
                    ReturnDetailScreen(
                        returnWithItems = returnItem,
                        linkedRefunds = linkedRefunds,
                        currencySymbol = currencySymbol,
                        onOpenOriginalInvoice = { saleId -> push(ReturnsFlowDestination.ORIGINAL_INVOICE(saleId)) },
                        onOpenRefundDetail = { refId -> push(ReturnsFlowDestination.REFUND_DETAIL(refId)) },
                        onApproveInspection = { itemId, restock ->
                            viewModel.approveInspectionDisposition(itemId, restock)
                        },
                        onBack = { pop() }
                    )
                } else {
                    pop()
                }
            }

            is ReturnsFlowDestination.REFUND_DETAIL -> {
                val refundItem = refundRecords.firstOrNull { it.id == dest.refundId }
                if (refundItem != null) {
                    val linkedReturn = refundItem.returnId?.let { rid ->
                        salesReturns.firstOrNull { it.salesReturn.id == rid }
                    }
                    RefundDetailScreen(
                        refund = refundItem,
                        linkedReturn = linkedReturn,
                        currencySymbol = currencySymbol,
                        onOpenLinkedReturn = { retId -> push(ReturnsFlowDestination.RETURN_DETAIL(retId)) },
                        onOpenOriginalInvoice = { saleId -> push(ReturnsFlowDestination.ORIGINAL_INVOICE(saleId)) },
                        onSettleRefund = { amount, method, ref, notes ->
                            viewModel.settlePendingRefund(
                                refundId = refundItem.id,
                                amountToPay = amount,
                                method = method,
                                paymentReference = ref,
                                notes = notes
                            )
                        },
                        onBack = { pop() }
                    )
                } else {
                    pop()
                }
            }

            is ReturnsFlowDestination.ORIGINAL_INVOICE -> {
                val saleWithItems = sales.firstOrNull { it.sale.id == dest.saleId }
                if (saleWithItems != null) {
                    val saleReturns = salesReturns.filter { it.salesReturn.saleId == dest.saleId }
                    val saleRefunds = refundRecords.filter { it.saleId == dest.saleId }
                    val summary = remember(saleWithItems, saleReturns, saleRefunds) {
                        ReturnsRefundsEngine.buildInvoiceReturnSummary(saleWithItems, saleReturns, saleRefunds)
                    }
                    SalesReportInvoiceScreen(
                        saleWithItems = saleWithItems,
                        customerPayments = customerPayments,
                        currencySymbol = currencySymbol,
                        onBack = { pop() },
                        onPrint = { viewModel.openReceiptDialog(it) },
                        invoiceReturnSummary = summary,
                        onReturnItems = { push(ReturnsFlowDestination.PROCESS_RETURN(dest.saleId)) },
                        onRefundPayment = { standaloneRefundSaleId = dest.saleId },
                        onVoidBill = { reason -> viewModel.voidSale(dest.saleId, reason) },
                        onOpenReturnDetail = { retId -> push(ReturnsFlowDestination.RETURN_DETAIL(retId)) },
                        onOpenRefundDetail = { refId -> push(ReturnsFlowDestination.REFUND_DETAIL(refId)) }
                    )
                } else {
                    pop()
                }
            }

            is ReturnsFlowDestination.PROCESS_RETURN -> {
                val saleWithItems = sales.firstOrNull { it.sale.id == dest.saleId }
                if (saleWithItems != null) {
                    val priorReturns = salesReturns.filter { it.salesReturn.saleId == dest.saleId }
                    ProcessReturnScreen(
                        saleWithItems = saleWithItems,
                        priorReturns = priorReturns,
                        customerPayments = customerPayments,
                        products = products,
                        currencySymbol = currencySymbol,
                        onSubmitReturn = { reqs, resType, method, ref, notes, opKey, onDone ->
                            viewModel.processItemReturn(
                                saleId = dest.saleId,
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
                            if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
                            push(ReturnsFlowDestination.RETURN_SUCCESS(outcome))
                        },
                        onBack = { pop() }
                    )
                } else {
                    pop()
                }
            }

            is ReturnsFlowDestination.RETURN_SUCCESS -> {
                ReturnSuccessScreen(
                    outcome = dest.outcome,
                    currencySymbol = currencySymbol,
                    onViewReturnDetails = { retId ->
                        if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
                        push(ReturnsFlowDestination.RETURN_DETAIL(retId))
                    },
                    onDone = { pop() }
                )
            }
        }
    }

    val refundSale = standaloneRefundSaleId?.let { id -> sales.firstOrNull { it.sale.id == id } }
    if (refundSale != null) {
        val saleReturns = salesReturns.filter { it.salesReturn.saleId == refundSale.sale.id }
        val saleRefunds = refundRecords.filter { it.saleId == refundSale.sale.id }
        val summary = ReturnsRefundsEngine.buildInvoiceReturnSummary(refundSale, saleReturns, saleRefunds)
        StandaloneRefundDialog(
            saleWithItems = refundSale,
            remainingRefundable = summary.remainingRefundableAmount,
            currencySymbol = currencySymbol,
            onDismiss = { standaloneRefundSaleId = null },
            onConfirm = { amount, method, reason, payNow, ref, isRev, notes, opKey ->
                standaloneRefundSaleId = null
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
