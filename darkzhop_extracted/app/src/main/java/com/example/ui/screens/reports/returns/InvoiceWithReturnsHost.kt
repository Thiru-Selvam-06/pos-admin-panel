package com.example.ui.screens.reports.returns

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SaleWithItems
import com.example.data.repository.PosRepository
import com.example.data.repository.ReturnsRefundsEngine
import com.example.ui.components.ThermalReceiptDialog
import com.example.ui.screens.reports.sales.SalesReportInvoiceScreen
import com.example.ui.screens.reports.sales.SalesReportTheme
import com.example.ui.viewmodel.InvoiceOverlayMode
import com.example.ui.viewmodel.PosViewModel

private sealed class InvoiceHostStep {
    data object INVOICE : InvoiceHostStep()
    data object PROCESS_RETURN : InvoiceHostStep()
    data class RETURN_SUCCESS(val outcome: PosRepository.ProcessReturnOutcome) : InvoiceHostStep()
    data class RETURN_DETAIL(val returnId: Long) : InvoiceHostStep()
    data class REFUND_DETAIL(val refundId: Long) : InvoiceHostStep()
}

/**
 * Single canonical full-screen host for viewing a saved Invoice and executing
 * the complete Returns & Refunds lifecycle (Invoice -> More -> Return Items ->
 * Return Products -> Review & Confirm -> Return Success -> Return/Refund Detail
 * -> Reopened Original Invoice with Return History).
 *
 * Shared across Home (Today's Bills), Bills History (View All), Order Types,
 * Customer Ledger, Profit & Loss, Balance Sheet, and Staff Report.
 */
@Composable
fun InvoiceWithReturnsHost(
    initialSale: SaleWithItems,
    viewModel: PosViewModel,
    initialMode: InvoiceOverlayMode = InvoiceOverlayMode.INVOICE,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val customerPayments by viewModel.customerPayments.collectAsStateWithLifecycle()
    val salesReturns by viewModel.salesReturns.collectAsStateWithLifecycle()
    val refundRecords by viewModel.refundRecords.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val checkoutState by viewModel.checkoutState.collectAsStateWithLifecycle()

    val currency = settings.currencySymbol.ifBlank { "₹" }
    val saleId = initialSale.sale.id
    val liveSale = remember(sales, initialSale, saleId) {
        sales.firstOrNull { it.sale.id == saleId } ?: initialSale
    }

    var currentStep by remember(saleId, initialMode) {
        mutableStateOf<InvoiceHostStep>(
            when (initialMode) {
                InvoiceOverlayMode.PROCESS_RETURN -> InvoiceHostStep.PROCESS_RETURN
                else -> InvoiceHostStep.INVOICE
            }
        )
    }
    var showStandaloneRefundDialog by remember(saleId, initialMode) {
        mutableStateOf(initialMode == InvoiceOverlayMode.STANDALONE_REFUND)
    }

    val priorReturns = remember(salesReturns, saleId) {
        salesReturns.filter { it.salesReturn.saleId == saleId }
    }
    val saleRefunds = remember(refundRecords, saleId) {
        refundRecords.filter { it.saleId == saleId }
    }
    val invoiceReturnSummary = remember(liveSale, priorReturns, saleRefunds) {
        ReturnsRefundsEngine.buildInvoiceReturnSummary(
            saleWithItems = liveSale,
            allReturnsForSale = priorReturns,
            allRefundsForSale = saleRefunds
        )
    }

    BackHandler {
        when (currentStep) {
            InvoiceHostStep.INVOICE -> onClose()
            else -> currentStep = InvoiceHostStep.INVOICE
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(SalesReportTheme.Background)
            .testTag("canonical_invoice_returns_host")
    ) {
        when (val step = currentStep) {
            InvoiceHostStep.INVOICE -> {
                SalesReportInvoiceScreen(
                    saleWithItems = liveSale,
                    customerPayments = customerPayments,
                    currencySymbol = currency,
                    onBack = onClose,
                    onPrint = { saleToPrint ->
                        viewModel.printSaleReceipt(saleToPrint)
                        viewModel.openReceiptDialog(saleToPrint)
                    },
                    invoiceReturnSummary = invoiceReturnSummary,
                    onReturnItems = { currentStep = InvoiceHostStep.PROCESS_RETURN },
                    onRefundPayment = { showStandaloneRefundDialog = true },
                    onVoidBill = { reason -> viewModel.voidSale(saleId, reason) },
                    onOpenReturnDetail = { retId -> currentStep = InvoiceHostStep.RETURN_DETAIL(retId) },
                    onOpenRefundDetail = { refId -> currentStep = InvoiceHostStep.REFUND_DETAIL(refId) },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                )
            }

            InvoiceHostStep.PROCESS_RETURN -> {
                ProcessReturnScreen(
                    saleWithItems = liveSale,
                    priorReturns = priorReturns,
                    customerPayments = customerPayments,
                    products = products,
                    currencySymbol = currency,
                    onSubmitReturn = { reqs, resType, method, ref, notes, opKey, onDone ->
                        viewModel.processItemReturn(
                            saleId = saleId,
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
                        currentStep = InvoiceHostStep.RETURN_SUCCESS(outcome)
                    },
                    onBack = { currentStep = InvoiceHostStep.INVOICE }
                )
            }

            is InvoiceHostStep.RETURN_SUCCESS -> {
                ReturnSuccessScreen(
                    outcome = step.outcome,
                    currencySymbol = currency,
                    onViewReturnDetails = { retId ->
                        currentStep = InvoiceHostStep.RETURN_DETAIL(retId)
                    },
                    onDone = { currentStep = InvoiceHostStep.INVOICE }
                )
            }

            is InvoiceHostStep.RETURN_DETAIL -> {
                val returnItem = salesReturns.firstOrNull { it.salesReturn.id == step.returnId }
                if (returnItem != null) {
                    val linkedRefunds = refundRecords.filter { it.returnId == returnItem.salesReturn.id }
                    ReturnDetailScreen(
                        returnWithItems = returnItem,
                        linkedRefunds = linkedRefunds,
                        currencySymbol = currency,
                        onOpenOriginalInvoice = { currentStep = InvoiceHostStep.INVOICE },
                        onOpenRefundDetail = { refId -> currentStep = InvoiceHostStep.REFUND_DETAIL(refId) },
                        onApproveInspection = { itemId, restock ->
                            viewModel.approveInspectionDisposition(itemId, restock)
                        },
                        onBack = { currentStep = InvoiceHostStep.INVOICE }
                    )
                } else {
                    currentStep = InvoiceHostStep.INVOICE
                }
            }

            is InvoiceHostStep.REFUND_DETAIL -> {
                val refundItem = refundRecords.firstOrNull { it.id == step.refundId }
                if (refundItem != null) {
                    val linkedReturn = refundItem.returnId?.let { rid ->
                        salesReturns.firstOrNull { it.salesReturn.id == rid }
                    }
                    RefundDetailScreen(
                        refund = refundItem,
                        linkedReturn = linkedReturn,
                        currencySymbol = currency,
                        onOpenLinkedReturn = { retId -> currentStep = InvoiceHostStep.RETURN_DETAIL(retId) },
                        onOpenOriginalInvoice = { currentStep = InvoiceHostStep.INVOICE },
                        onSettleRefund = { amount, method, ref, notes ->
                            viewModel.settlePendingRefund(
                                refundId = refundItem.id,
                                amountToPay = amount,
                                method = method,
                                paymentReference = ref,
                                notes = notes
                            )
                        },
                        onBack = { currentStep = InvoiceHostStep.INVOICE }
                    )
                } else {
                    currentStep = InvoiceHostStep.INVOICE
                }
            }
        }

        if (showStandaloneRefundDialog) {
            StandaloneRefundDialog(
                saleWithItems = liveSale,
                remainingRefundable = invoiceReturnSummary.remainingRefundableAmount,
                currencySymbol = currency,
                onDismiss = { showStandaloneRefundDialog = false },
                onConfirm = { amount, method, reason, payNow, ref, isReversal, notes, opKey ->
                    showStandaloneRefundDialog = false
                    viewModel.recordStandaloneRefund(
                        saleId = saleId,
                        amount = amount,
                        method = method,
                        reason = reason,
                        payImmediately = payNow,
                        paymentReference = ref,
                        isPaymentReversal = isReversal,
                        notes = notes,
                        operationKey = opKey
                    )
                }
            )
        }

        if (checkoutState.showReceiptDialog && checkoutState.completedSale != null) {
            ThermalReceiptDialog(
                saleWithItems = checkoutState.completedSale!!,
                settings = settings,
                onDismiss = { viewModel.dismissReceiptDialog() },
                onPrintOrShare = { viewModel.dismissReceiptDialog() }
            )
        }
    }
}
