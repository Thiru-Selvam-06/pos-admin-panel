package com.example.ui.screens.reports.expenses

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ExpensePrimaryCategory
import com.example.data.repository.ExpensesCalculationEngine
import com.example.ui.viewmodel.PosViewModel

private sealed interface ExpensesSubRoute {
    data object Overview : ExpensesSubRoute
    data class AddExpense(val category: ExpensePrimaryCategory) : ExpensesSubRoute
    data class ExpenseDetail(val expenseId: Long) : ExpensesSubRoute
    data class EditExpense(val expenseId: Long) : ExpensesSubRoute
}

@Composable
fun ExpensesFlowContainer(
    viewModel: PosViewModel,
    initialCategoryFilter: ExpensePrimaryCategory? = null,
    onBack: () -> Unit
) {
    val overviewData by viewModel.expensesOverviewData.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val expensePayments by viewModel.expensePayments.collectAsStateWithLifecycle()
    val vendors by viewModel.expenseVendors.collectAsStateWithLifecycle()
    val subcategories by viewModel.expenseSubcategories.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()

    LaunchedEffect(initialCategoryFilter) {
        if (initialCategoryFilter != null) {
            viewModel.updateExpenseFilterState { it.copy(selectedCategory = initialCategoryFilter) }
        }
    }

    var currentRoute by remember { mutableStateOf<ExpensesSubRoute>(ExpensesSubRoute.Overview) }

    when (val route = currentRoute) {
        is ExpensesSubRoute.Overview -> {
            ExpensesOverviewScreen(
                overviewData = overviewData,
                vendors = vendors,
                storeName = settings.storeName,
                currencySymbol = settings.currencySymbol,
                onBack = onBack,
                onUpdateFilter = { transform -> viewModel.updateExpenseFilterState(transform) },
                onResetFilters = { viewModel.resetExpenseFilters() },
                onStartAddExpenseWithCategory = { category ->
                    currentRoute = ExpensesSubRoute.AddExpense(category)
                },
                onOpenExpenseDetail = { id ->
                    currentRoute = ExpensesSubRoute.ExpenseDetail(id)
                },
                onShowSnackbar = { msg -> viewModel.showCustomSnackbar(msg) }
            )
        }

        is ExpensesSubRoute.AddExpense -> {
            AddEditExpenseScreen(
                existingRecord = null,
                initialCategory = route.category,
                vendors = vendors,
                subcategories = subcategories,
                currencySymbol = settings.currencySymbol,
                onBack = { currentRoute = ExpensesSubRoute.Overview },
                onAddVendor = { name, cat, callback ->
                    viewModel.addExpenseVendor(name = name, defaultCategory = cat) { _, vendor, _ ->
                        callback(vendor)
                    }
                },
                onAddSubcategory = { primaryCat, subName, callback ->
                    viewModel.addExpenseSubcategory(primaryCategory = primaryCat, subcategoryName = subName) { _, sub, _ ->
                        callback(sub)
                    }
                },
                onSaveNewExpense = { dateMillis, category, subcat, vendorName, desc, method, total, paidNow, notes, attUri, attName, attSize ->
                    viewModel.createExpenseWithInitialPayment(
                        dateMillis = dateMillis,
                        primaryCategory = category,
                        subcategory = subcat,
                        vendorName = vendorName,
                        description = desc,
                        paymentMethod = method,
                        totalAmount = total,
                        paidNow = paidNow,
                        notes = notes,
                        attachmentUri = attUri,
                        attachmentName = attName,
                        attachmentSize = attSize
                    ) { success, createdId, _ ->
                        if (success && createdId != null) {
                            currentRoute = ExpensesSubRoute.ExpenseDetail(createdId)
                        }
                    }
                },
                onSaveEditedExpense = { _, _, _, _, _, _, _, _, _, _, _, _ -> }
            )
        }

        is ExpensesSubRoute.ExpenseDetail -> {
            val targetPurchase = purchases.firstOrNull { it.id == route.expenseId }
            if (targetPurchase == null || targetPurchase.status.equals("CANCELLED", ignoreCase = true)) {
                LaunchedEffect(route.expenseId, targetPurchase) {
                    currentRoute = ExpensesSubRoute.Overview
                }
            } else {
                val paymentsForTarget = expensePayments.filter { it.expenseId == targetPurchase.id }
                val uiRecord = remember(targetPurchase, paymentsForTarget) {
                    ExpensesCalculationEngine.buildExpenseRecordUiModel(targetPurchase, paymentsForTarget)
                }

                ExpenseDetailScreen(
                    record = uiRecord,
                    storeName = settings.storeName,
                    currencySymbol = settings.currencySymbol,
                    onBack = { currentRoute = ExpensesSubRoute.Overview },
                    onEditExpense = {
                        currentRoute = ExpensesSubRoute.EditExpense(route.expenseId)
                    },
                    onRecordPayment = { amount, method, dateMillis, notes ->
                        viewModel.recordExpensePayment(
                            expenseId = route.expenseId,
                            amountPaidNow = amount,
                            paymentMethod = method,
                            paymentDateMillis = dateMillis,
                            notes = notes
                        )
                    },
                    onReversePayment = { paymentId, reason ->
                        viewModel.reverseExpensePayment(paymentId = paymentId, reason = reason)
                    },
                    onDeleteExpense = {
                        viewModel.deleteOrVoidExpense(route.expenseId) { success, _ ->
                            if (success) {
                                currentRoute = ExpensesSubRoute.Overview
                            }
                        }
                    },
                    onShowSnackbar = { msg -> viewModel.showCustomSnackbar(msg) }
                )
            }
        }

        is ExpensesSubRoute.EditExpense -> {
            val targetPurchase = purchases.firstOrNull { it.id == route.expenseId }
            if (targetPurchase == null) {
                LaunchedEffect(route.expenseId) {
                    currentRoute = ExpensesSubRoute.Overview
                }
            } else {
                val paymentsForTarget = expensePayments.filter { it.expenseId == targetPurchase.id }
                val uiRecord = remember(targetPurchase, paymentsForTarget) {
                    ExpensesCalculationEngine.buildExpenseRecordUiModel(targetPurchase, paymentsForTarget)
                }

                AddEditExpenseScreen(
                    existingRecord = uiRecord,
                    initialCategory = uiRecord.primaryCategory,
                    vendors = vendors,
                    subcategories = subcategories,
                    currencySymbol = settings.currencySymbol,
                    onBack = { currentRoute = ExpensesSubRoute.ExpenseDetail(route.expenseId) },
                    onAddVendor = { name, cat, callback ->
                        viewModel.addExpenseVendor(name = name, defaultCategory = cat) { _, vendor, _ ->
                            callback(vendor)
                        }
                    },
                    onAddSubcategory = { primaryCat, subName, callback ->
                        viewModel.addExpenseSubcategory(primaryCategory = primaryCat, subcategoryName = subName) { _, sub, _ ->
                            callback(sub)
                        }
                    },
                    onSaveNewExpense = { _, _, _, _, _, _, _, _, _, _, _, _ -> },
                    onSaveEditedExpense = { expenseId, dateMillis, category, subcat, vendorName, desc, total, method, notes, attUri, attName, attSize ->
                        viewModel.updateExpense(
                            expenseId = expenseId,
                            dateMillis = dateMillis,
                            primaryCategory = category,
                            subcategory = subcat,
                            vendorName = vendorName,
                            description = desc,
                            totalAmount = total,
                            paymentMethod = method,
                            notes = notes,
                            attachmentUri = attUri,
                            attachmentName = attName,
                            attachmentSize = attSize
                        ) { success, _ ->
                            if (success) {
                                currentRoute = ExpensesSubRoute.ExpenseDetail(expenseId)
                            }
                        }
                    }
                )
            }
        }
    }
}
