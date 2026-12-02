package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.ClearAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TriStateCheckbox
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
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.MarkOsPermission
import com.example.data.model.MarkOsPermissionModule
import com.example.data.model.MarkOsPermissionRegistry

/**
 * Reusable Owner-Controlled Granular Access Permissions Editor used across:
 * - Invite Cloud Staff dialog (`CloudTeamAccessComponents.kt`)
 * - Edit Cloud Member Access dialog (`CloudTeamAccessComponents.kt`)
 * - Add Local POS Staff & Edit Staff Permissions dialogs (`StaffManagementComponents.kt`)
 *
 * Features:
 * - Role template chips with confirmation prompt before overwriting customized permissions
 * - Live search across module titles, permission titles, and descriptions
 * - Select All, Clear Optional, and Reset to Role Template actions
 * - Collapsible module sections with enabled/total counter badges and module-level tri-state checkbox
 * - Automatic prerequisite dependency resolution with inline helper explanation
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccessPermissionsEditor(
    selectedRoleLabel: String,
    roleTemplateOptions: List<String>,
    selectedPermissions: Set<String>,
    onRoleTemplateSelected: (roleLabel: String, replacePermissions: Boolean) -> Unit,
    onPermissionsChanged: (Set<String>) -> Unit,
    modifier: Modifier = Modifier,
    readOnly: Boolean = false
) {
    var searchQuery by remember { mutableStateOf("") }
    var expandedModules by remember {
        mutableStateOf(setOf(MarkOsPermissionModule.BILLING_CHECKOUT.id, MarkOsPermissionModule.PRODUCTS_CATALOGUE.id))
    }
    var pendingRoleSwitch by remember { mutableStateOf<String?>(null) }

    val templateDefaults = remember(selectedRoleLabel) {
        MarkOsPermissionRegistry.defaultPermissionsForRoleName(selectedRoleLabel)
    }
    val isCustomized = remember(selectedPermissions, templateDefaults) {
        MarkOsPermissionRegistry.resolveWithDependencies(selectedPermissions) != templateDefaults
    }

    val normalizedQuery = searchQuery.trim().lowercase()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("access_permissions_editor"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Section Header with total count & customized badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Security,
                    contentDescription = null,
                    tint = Color(0xFF4F46E5),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Access Permissions",
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCustomized) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color(0xFFFEF3C7)
                    ) {
                        Text(
                            text = "Custom",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF92400E),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFEEF2FF)
                ) {
                    Text(
                        text = "${selectedPermissions.size}/${MarkOsPermission.entries.size}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4338CA),
                        modifier = Modifier
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("permissions_total_badge")
                    )
                }
            }
        }

        // Role Template Selector Chips
        if (roleTemplateOptions.isNotEmpty()) {
            Text(
                text = "Role Template (starting permissions — customize any feature below)",
                fontSize = 11.5.sp,
                color = Color(0xFF64748B)
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                roleTemplateOptions.forEach { roleLabel ->
                    val selected = selectedRoleLabel.equals(roleLabel, ignoreCase = true)
                    Surface(
                        shape = RoundedCornerShape(9.dp),
                        color = if (selected) Color(0xFF4F46E5) else Color(0xFFF1F5F9),
                        border = BorderStroke(
                            1.dp,
                            if (selected) Color(0xFF4F46E5) else Color(0xFFCBD5E1)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .clickable(enabled = !readOnly && !selected) {
                                if (isCustomized) {
                                    pendingRoleSwitch = roleLabel
                                } else {
                                    onRoleTemplateSelected(roleLabel, true)
                                }
                            }
                            .testTag("perm_role_chip_${roleLabel.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = roleLabel,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) Color.White else Color(0xFF334155)
                            )
                        }
                    }
                }
            }
        }

        // Search input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search features, reports, cost price, refunds...", fontSize = 12.sp) },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Search permissions",
                    tint = Color(0xFF64748B),
                    modifier = Modifier.size(17.dp)
                )
            },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Color(0xFF4F46E5),
                unfocusedBorderColor = Color(0xFFCBD5E1),
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("input_search_permissions")
        )

        // Bulk Action Row: Select All / Clear Optional / Reset to Template
        if (!readOnly) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PermissionQuickActionChip(
                    label = "Select All",
                    icon = Icons.Default.SelectAll,
                    tag = "btn_perm_select_all",
                    onClick = { onPermissionsChanged(MarkOsPermission.ALL_KEYS) }
                )
                PermissionQuickActionChip(
                    label = "Clear Optional",
                    icon = Icons.Default.ClearAll,
                    tag = "btn_perm_clear_optional",
                    onClick = { onPermissionsChanged(setOf(MarkOsPermission.VIEW_DASHBOARD.key)) }
                )
                PermissionQuickActionChip(
                    label = "Reset to $selectedRoleLabel",
                    icon = Icons.Default.Refresh,
                    tag = "btn_perm_reset_template",
                    onClick = {
                        onPermissionsChanged(
                            MarkOsPermissionRegistry.defaultPermissionsForRoleName(selectedRoleLabel)
                        )
                    }
                )
            }
        }

        // Collapsible Module Cards
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            MarkOsPermissionModule.entries.forEach { module ->
                val modulePerms = remember(module) { MarkOsPermission.byModule(module) }
                val filteredPerms = remember(modulePerms, normalizedQuery) {
                    if (normalizedQuery.isEmpty()) {
                        modulePerms
                    } else if (
                        module.title.lowercase().contains(normalizedQuery) ||
                        module.subtitle.lowercase().contains(normalizedQuery)
                    ) {
                        modulePerms
                    } else {
                        modulePerms.filter { perm ->
                            perm.title.lowercase().contains(normalizedQuery) ||
                                perm.description.lowercase().contains(normalizedQuery) ||
                                perm.key.lowercase().contains(normalizedQuery)
                        }
                    }
                }

                if (filteredPerms.isNotEmpty()) {
                    val enabledInModule = modulePerms.count { it.key in selectedPermissions }
                    val isExpanded = normalizedQuery.isNotEmpty() || module.id in expandedModules
                    val toggleState = when (enabledInModule) {
                        0 -> ToggleableState.Off
                        modulePerms.size -> ToggleableState.On
                        else -> ToggleableState.Indeterminate
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White,
                        border = BorderStroke(
                            1.dp,
                            if (enabledInModule > 0) Color(0xFFCBD5E1) else Color(0xFFE2E8F0)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("perm_module_${module.id.lowercase()}")
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            // Module Header Row
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        expandedModules = if (module.id in expandedModules) {
                                            expandedModules - module.id
                                        } else {
                                            expandedModules + module.id
                                        }
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                TriStateCheckbox(
                                    state = toggleState,
                                    enabled = !readOnly,
                                    onClick = {
                                        if (readOnly) return@TriStateCheckbox
                                        val updated = if (enabledInModule == modulePerms.size) {
                                            var cur = selectedPermissions
                                            modulePerms.filterNot { it.isMandatoryBase }.forEach { perm ->
                                                cur = MarkOsPermissionRegistry.removeWithDependents(cur, perm.key)
                                            }
                                            cur
                                        } else {
                                            MarkOsPermissionRegistry.resolveWithDependencies(
                                                selectedPermissions + modulePerms.map { it.key }
                                            )
                                        }
                                        onPermissionsChanged(updated)
                                    },
                                    colors = CheckboxDefaults.colors(checkedColor = Color(0xFF4F46E5)),
                                    modifier = Modifier.testTag("perm_module_toggle_${module.id.lowercase()}")
                                )
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(horizontal = 4.dp)
                                ) {
                                    Text(
                                        text = module.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF0F172A)
                                    )
                                    Text(
                                        text = module.subtitle,
                                        fontSize = 11.sp,
                                        color = Color(0xFF64748B),
                                        lineHeight = 14.sp
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (enabledInModule > 0) Color(0xFFDCFCE7) else Color(0xFFF1F5F9)
                                ) {
                                    Text(
                                        text = "$enabledInModule/${modulePerms.size}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (enabledInModule > 0) Color(0xFF166534) else Color(0xFF64748B),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (isExpanded) "Collapse ${module.title}" else "Expand ${module.title}",
                                    tint = Color(0xFF64748B),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            AnimatedVisibility(visible = isExpanded) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF8FAFC))
                                ) {
                                    HorizontalDivider(color = Color(0xFFE2E8F0))
                                    filteredPerms.forEachIndexed { idx, perm ->
                                        val isChecked = perm.key in selectedPermissions
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable(enabled = !readOnly && !perm.isMandatoryBase) {
                                                    val next = if (isChecked) {
                                                        MarkOsPermissionRegistry.removeWithDependents(selectedPermissions, perm.key)
                                                    } else {
                                                        MarkOsPermissionRegistry.resolveWithDependencies(selectedPermissions + perm.key)
                                                    }
                                                    onPermissionsChanged(next)
                                                }
                                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                                .testTag("perm_row_${perm.key.lowercase()}"),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Checkbox(
                                                checked = isChecked,
                                                enabled = !readOnly && !perm.isMandatoryBase,
                                                onCheckedChange = { checked ->
                                                    val next = if (checked) {
                                                        MarkOsPermissionRegistry.resolveWithDependencies(selectedPermissions + perm.key)
                                                    } else {
                                                        MarkOsPermissionRegistry.removeWithDependents(selectedPermissions, perm.key)
                                                    }
                                                    onPermissionsChanged(next)
                                                },
                                                colors = CheckboxDefaults.colors(checkedColor = Color(0xFF4F46E5)),
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .testTag("perm_checkbox_${perm.key.lowercase()}")
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .padding(start = 4.dp, top = 4.dp)
                                            ) {
                                                Text(
                                                    text = perm.title,
                                                    fontSize = 12.5.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFF0F172A)
                                                )
                                                Text(
                                                    text = perm.description,
                                                    fontSize = 11.sp,
                                                    color = Color(0xFF64748B),
                                                    lineHeight = 14.sp
                                                )
                                                if (perm.prerequisites.isNotEmpty() && !perm.isMandatoryBase) {
                                                    val reqLabels = perm.prerequisites.mapNotNull {
                                                        MarkOsPermission.fromKeyOrNull(it)?.title
                                                    }
                                                    if (reqLabels.isNotEmpty()) {
                                                        Text(
                                                            text = "Includes: ${reqLabels.joinToString(", ")}",
                                                            fontSize = 10.sp,
                                                            color = Color(0xFF4F46E5),
                                                            lineHeight = 13.sp
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        if (idx < filteredPerms.lastIndex) {
                                            HorizontalDivider(
                                                color = Color(0xFFE2E8F0),
                                                modifier = Modifier.padding(start = 48.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Confirmation dialog before overwriting custom permissions when changing Role Template
    pendingRoleSwitch?.let { nextRole ->
        AlertDialog(
            onDismissRequest = { pendingRoleSwitch = null },
            title = {
                Text(
                    text = "Switch role template to $nextRole?",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Text(
                    text = "You have customized individual permissions. Would you like to replace them with the default $nextRole template, or keep your custom checkboxes?",
                    fontSize = 13.sp,
                    color = Color(0xFF475569)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRoleTemplateSelected(nextRole, true)
                        pendingRoleSwitch = null
                    }
                ) {
                    Text("Apply $nextRole Template", fontWeight = FontWeight.Bold, color = Color(0xFF4F46E5))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        onRoleTemplateSelected(nextRole, false)
                        pendingRoleSwitch = null
                    }
                ) {
                    Text("Keep Custom Permissions")
                }
            }
        )
    }
}

@Composable
private fun PermissionQuickActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = Color(0xFFF1F5F9),
        border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = Color(0xFF334155),
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFF334155)
            )
        }
    }
}
