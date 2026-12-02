package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CategoryEntity
import com.example.ui.screens.catalog.BrandIndigo
import com.example.ui.screens.catalog.CardBorderColor
import com.example.ui.screens.catalog.DarkText
import com.example.ui.screens.catalog.GrayText

/**
 * Bottom Sheet displaying contextual options when a business category is long-pressed.
 * Primary actions:
 * 1. Manage / Rename
 * 2. Reorder Categories
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryOptionsBottomSheet(
    category: CategoryEntity,
    onDismiss: () -> Unit,
    onRenameClick: (CategoryEntity) -> Unit,
    onReorderClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        modifier = modifier.testTag("category_options_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Row: Category Badge + Title & Subtitle + Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFEEF2FF)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = null,
                            tint = BrandIndigo,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Column {
                        Text(
                            text = category.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = DarkText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Category Options",
                            style = MaterialTheme.typography.bodySmall,
                            color = GrayText
                        )
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_category_options_btn")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = GrayText)
                }
            }

            HorizontalDivider(color = Color(0xFFE2E8F0))

            // Actions List
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Action 1: Manage / Rename
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onRenameClick(category)
                        }
                        .testTag("category_action_rename")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.Edit, contentDescription = null, tint = Color(0xFF3B82F6))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Manage / Rename", fontWeight = FontWeight.SemiBold, color = DarkText)
                            Text("Update category display name across all products", style = MaterialTheme.typography.bodySmall, color = GrayText)
                        }
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = GrayText, modifier = Modifier.size(16.dp))
                    }
                }

                // Action 2: Reorder Categories
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onDismiss()
                            onReorderClick()
                        }
                        .testTag("category_action_reorder")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(imageVector = Icons.Default.SwapVert, contentDescription = null, tint = BrandIndigo)
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Reorder Categories", fontWeight = FontWeight.SemiBold, color = DarkText)
                            Text("Arrange category display order in Catalogue & Billing", style = MaterialTheme.typography.bodySmall, color = GrayText)
                        }
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = GrayText, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

/**
 * Dialog for renaming an existing category.
 * Enforces:
 * - Trimming whitespace
 * - Non-empty validation
 * - Rejecting reserved names ("All", "Favorites")
 * - Checking against existing categories
 */
@Composable
fun RenameCategoryDialog(
    category: CategoryEntity,
    existingCategories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onConfirmRename: (newName: String) -> Unit
) {
    var textValue by remember { mutableStateOf(category.name) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Rename Category",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter a new name for '${category.name}'. All linked products and reports will immediately reflect this update.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GrayText
                )

                OutlinedTextField(
                    value = textValue,
                    onValueChange = {
                        textValue = it
                        errorMessage = null
                    },
                    label = { Text("Category Name") },
                    singleLine = true,
                    isError = errorMessage != null,
                    supportingText = {
                        if (errorMessage != null) {
                            Text(errorMessage!!, color = MaterialTheme.colorScheme.error)
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrandIndigo,
                        unfocusedBorderColor = CardBorderColor
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_category_text_field")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmed = textValue.trim()
                    when {
                        trimmed.isBlank() -> {
                            errorMessage = "Category name cannot be empty"
                        }
                        trimmed.equals("All", ignoreCase = true) || trimmed.equals("Favorites", ignoreCase = true) -> {
                            errorMessage = "Cannot use reserved name '$trimmed'"
                        }
                        existingCategories.any { it.id != category.id && it.name.trim().equals(trimmed, ignoreCase = true) } -> {
                            errorMessage = "Category '$trimmed' already exists"
                        }
                        else -> {
                            onConfirmRename(trimmed)
                            onDismiss()
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
                modifier = Modifier.testTag("confirm_rename_category_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_rename_category_btn")
            ) {
                Text("Cancel", color = GrayText)
            }
        }
    )
}

/**
 * Reorder Categories interface with interactive vertical reordering.
 * Uses immutable state snapshots to prevent concurrent modification or index out of bounds.
 * Persists order only once when Save is tapped.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReorderCategoriesModalSheet(
    categories: List<CategoryEntity>,
    onDismiss: () -> Unit,
    onSaveOrder: (orderedIds: List<String>) -> Unit,
    modifier: Modifier = Modifier
) {
    // Exclude system filters (All / Favorites) from reordering
    val businessCategories = remember(categories) {
        categories.filterNot {
            it.isSystem || it.name.equals("All", ignoreCase = true) || it.name.equals("Favorites", ignoreCase = true)
        }
    }

    var localList by remember(businessCategories) {
        mutableStateOf(businessCategories)
    }

    fun moveCategory(fromIndex: Int, toIndex: Int) {
        if (fromIndex in localList.indices && toIndex in localList.indices && fromIndex != toIndex) {
            val mutable = localList.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            localList = mutable.toList()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color.White,
        modifier = modifier.testTag("reorder_categories_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header: Title + Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Reorder Categories",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                    Text(
                        text = "Use the up/down controls to adjust category arrangement",
                        style = MaterialTheme.typography.bodySmall,
                        color = GrayText
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_reorder_categories_btn")
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close", tint = GrayText)
                }
            }

            HorizontalDivider(color = Color(0xFFE2E8F0))

            // Reorder List
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = localList,
                    key = { _, item -> item.id }
                ) { index, item ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                        shadowElevation = 0.5.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reorder_row_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFEEF2FF)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Category,
                                        contentDescription = null,
                                        tint = BrandIndigo,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DarkText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            // Reordering controls: Up, Down, Drag Handle
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = { moveCategory(index, index - 1) },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("move_up_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowUp,
                                        contentDescription = "Move Up",
                                        tint = if (index > 0) DarkText else Color(0xFFCBD5E1),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                IconButton(
                                    onClick = { moveCategory(index, index + 1) },
                                    enabled = index < localList.size - 1,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("move_down_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.KeyboardArrowDown,
                                        contentDescription = "Move Down",
                                        tint = if (index < localList.size - 1) DarkText else Color(0xFFCBD5E1),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Default.DragHandle,
                                    contentDescription = "Drag Handle",
                                    tint = GrayText,
                                    modifier = Modifier
                                        .padding(start = 4.dp, end = 4.dp)
                                        .size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFE2E8F0))

            // Action Buttons: Cancel & Save
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("cancel_reorder_btn")
                ) {
                    Text("Cancel", color = DarkText, fontWeight = FontWeight.SemiBold)
                }

                Button(
                    onClick = {
                        onSaveOrder(localList.map { it.id })
                        onDismiss()
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandIndigo),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("save_reorder_btn")
                ) {
                    Text("Save Order", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}
