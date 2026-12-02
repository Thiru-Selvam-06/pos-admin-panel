package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.MarkOsPermission
import com.example.data.model.ProductEntity
import com.example.ui.screens.catalog.AddProductScreen
import com.example.ui.screens.catalog.EditProductScreen
import com.example.ui.screens.catalog.ProductDetailsScreen
import com.example.ui.screens.catalog.ProductListScreen
import com.example.ui.viewmodel.CatalogScreenState
import com.example.ui.viewmodel.PosViewModel

/**
 * Main Product Catalog Orchestrator Screen handling List, Add, Edit, and Details screens.
 */
@Composable
fun ProductsScreen(
    viewModel: PosViewModel,
    onNavigateToBill: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val catalogState by viewModel.catalogScreenState.collectAsStateWithLifecycle()
    val selectedProduct by viewModel.selectedProduct.collectAsStateWithLifecycle()
    val effectivePermissions by viewModel.effectivePermissions.collectAsStateWithLifecycle()

    val canViewProducts = MarkOsPermission.VIEW_PRODUCTS.key in effectivePermissions
    val canAddProducts = MarkOsPermission.ADD_PRODUCTS.key in effectivePermissions
    val canEditProducts = MarkOsPermission.EDIT_PRODUCTS.key in effectivePermissions

    if (!canViewProducts) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp)
                .testTag("products_access_restricted_view"),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Products Access Restricted",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    Text(
                        text = "Your account does not currently have permission to view or manage the product catalogue. Contact the business owner to update access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF64748B),
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
        return
    }

    AnimatedContent(
        targetState = catalogState,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "CatalogScreenTransition",
        modifier = modifier.fillMaxSize()
    ) { state ->
        when (state) {
            CatalogScreenState.LIST -> {
                ProductListScreen(
                    viewModel = viewModel,
                    onNavigateToAddProduct = {
                        if (canAddProducts) {
                            viewModel.navigateToAddProduct()
                        } else {
                            viewModel.showCustomSnackbar("Access restricted: Add Products permission is disabled")
                        }
                    },
                    onNavigateToProductDetails = { product -> viewModel.navigateToProductDetails(product) },
                    onNavigateToEditProduct = { product ->
                        if (canEditProducts) {
                            viewModel.navigateToEditProduct(product)
                        } else {
                            viewModel.showCustomSnackbar("Access restricted: Edit Products permission is disabled")
                        }
                    }
                )
            }
            CatalogScreenState.ADD -> {
                if (!canAddProducts) {
                    viewModel.navigateToCatalogList()
                } else {
                    AddProductScreen(
                        viewModel = viewModel,
                        onNavigateBack = { viewModel.navigateToCatalogList() }
                    )
                }
            }
            CatalogScreenState.EDIT -> {
                if (!canEditProducts) {
                    viewModel.navigateToCatalogList()
                } else {
                    val product = selectedProduct ?: ProductEntity(name = "", sku = "", category = "General", sellingPrice = 0.0)
                    EditProductScreen(
                        product = product,
                        viewModel = viewModel,
                        onNavigateBack = { viewModel.navigateToCatalogList() }
                    )
                }
            }
            CatalogScreenState.DETAILS -> {
                val product = selectedProduct ?: ProductEntity(name = "", sku = "", category = "General", sellingPrice = 0.0)
                ProductDetailsScreen(
                    product = product,
                    viewModel = viewModel,
                    onNavigateBack = { viewModel.navigateToCatalogList() },
                    onNavigateToEdit = { prod ->
                        if (canEditProducts) {
                            viewModel.navigateToEditProduct(prod)
                        } else {
                            viewModel.showCustomSnackbar("Access restricted: Edit Products permission is disabled")
                        }
                    },
                    onNavigateToBill = onNavigateToBill
                )
            }
        }
    }
}
