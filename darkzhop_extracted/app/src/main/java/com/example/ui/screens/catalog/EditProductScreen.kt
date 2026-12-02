package com.example.ui.screens.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProductEntity
import com.example.ui.theme.LocalPosStrings
import com.example.ui.viewmodel.PosViewModel

/**
 * Screen for editing an existing product using the continuous scroll-based ProductFormContent.
 * Uses a compact top bar without a nested Scaffold so system insets already handled by
 * PosMainContainer are never duplicated.
 */
@Composable
fun EditProductScreen(
    product: ProductEntity,
    viewModel: PosViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val allCategories by viewModel.categoryEntities.collectAsStateWithLifecycle()
    val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val rawMaterials by viewModel.rawMaterials.collectAsStateWithLifecycle()
    val allVariants by viewModel.productVariants.collectAsStateWithLifecycle()
    val allTiers by viewModel.wholesaleTiers.collectAsStateWithLifecycle()
    val allPromotions by viewModel.productPromotions.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val strings = LocalPosStrings.current

    val initialVariants = remember(product.id, allVariants) {
        allVariants.filter { it.productId == product.id }
    }
    val initialTiers = remember(product.id, allTiers) {
        allTiers.filter { it.productId == product.id }
    }
    val initialPromotions = remember(product.id, allPromotions) {
        allPromotions.filter { it.productId == product.id }
    }

    var showDeleteConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ModernSurfaceBg)
            .testTag("edit_product_screen")
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color.White,
            shadowElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onNavigateBack,
                    modifier = Modifier.testTag("edit_product_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = strings.editProduct,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { showDeleteConfirmDialog = true },
                    modifier = Modifier.testTag("delete_product_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Delete product",
                        tint = RedDangerText,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
        HorizontalDivider(color = ModernBorder, thickness = 0.8.dp)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(ModernSurfaceBg)
        ) {
            ProductFormContent(
                initialProduct = product,
                categoriesList = categories,
                currencySymbol = settings.currencySymbol,
                settings = settings,
                allCategories = allCategories,
                allCustomers = allCustomers,
                rawMaterials = rawMaterials,
                initialVariants = initialVariants,
                initialWholesaleTiers = initialTiers,
                initialPromotions = initialPromotions,
                onCreateCategory = { name, cb -> viewModel.createCategory(name, cb) },
                onCreateSubcategory = { parentId, name, cb -> viewModel.createSubcategory(parentId, name, cb) },
                onSave = { updatedProduct ->
                    viewModel.saveProductWithExtensions(updatedProduct) { res ->
                        if (res.isSuccess) onNavigateBack()
                    }
                },
                onSaveWithAllExtensions = { updatedProduct, variants, tiers, promotions, callback ->
                    viewModel.saveProductWithExtensions(
                        product = updatedProduct,
                        variants = variants,
                        wholesaleTiers = tiers,
                        promotions = promotions
                    ) { res ->
                        callback(res)
                        if (res.isSuccess) onNavigateBack()
                    }
                },
                onCancel = onNavigateBack
            )
        }
    }

    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete Product", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to remove '${product.name}' from the catalogue?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.deleteProduct(product.id, product.name)
                        showDeleteConfirmDialog = false
                        onNavigateBack()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = RedDangerText)
                ) {
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
