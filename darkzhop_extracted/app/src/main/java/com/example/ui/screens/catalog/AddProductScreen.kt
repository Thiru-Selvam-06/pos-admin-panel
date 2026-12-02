package com.example.ui.screens.catalog

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProductEntity
import com.example.ui.theme.LocalPosStrings
import com.example.ui.viewmodel.PosViewModel

/**
 * Canonical Add Product screen using the continuous scroll-based ProductFormContent.
 * Uses a compact top bar without a nested Scaffold so system insets already handled by
 * PosMainContainer are never duplicated.
 */
@Composable
fun AddProductScreen(
    viewModel: PosViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    initialPrefillName: String = "",
    stayInCurrentScreen: Boolean = false,
    onProductCreated: ((ProductEntity) -> Unit)? = null
) {
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val allCategories by viewModel.categoryEntities.collectAsStateWithLifecycle()
    val allCustomers by viewModel.allCustomers.collectAsStateWithLifecycle()
    val rawMaterials by viewModel.rawMaterials.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val strings = LocalPosStrings.current

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(ModernSurfaceBg)
            .testTag("add_product_screen")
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
                    modifier = Modifier.testTag("add_product_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                        tint = DarkText,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Text(
                    text = strings.addProduct,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = DarkText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.size(48.dp))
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
                initialProduct = null,
                categoriesList = categories,
                currencySymbol = settings.currencySymbol,
                settings = settings,
                allCategories = allCategories,
                allCustomers = allCustomers,
                rawMaterials = rawMaterials,
                initialPrefillName = initialPrefillName,
                onCreateCategory = { name, cb -> viewModel.createCategory(name, cb) },
                onCreateSubcategory = { parentId, name, cb -> viewModel.createSubcategory(parentId, name, cb) },
                onSave = { newProduct ->
                    viewModel.saveProductWithExtensions(
                        product = newProduct,
                        stayInCurrentScreen = stayInCurrentScreen
                    ) { res ->
                        res.onSuccess { saved ->
                            onProductCreated?.invoke(saved)
                            onNavigateBack()
                        }
                    }
                },
                onSaveWithAllExtensions = { newProduct, variants, tiers, promotions, callback ->
                    viewModel.saveProductWithExtensions(
                        product = newProduct,
                        variants = variants,
                        wholesaleTiers = tiers,
                        promotions = promotions,
                        stayInCurrentScreen = stayInCurrentScreen
                    ) { res ->
                        callback(res)
                        res.onSuccess { saved ->
                            onProductCreated?.invoke(saved)
                            onNavigateBack()
                        }
                    }
                },
                onCancel = onNavigateBack
            )
        }
    }
}
