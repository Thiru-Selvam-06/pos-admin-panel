package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

internal val ModernCharcoal = Color(0xFF18181B)
internal val ModernSurfaceBg = Color(0xFFF5F6F8)
internal val ModernFieldBg = Color(0xFFF3F4F6)
internal val ModernBorder = Color(0xFFE4E7EC)
internal val ModernFieldBorder = Color(0xFFD1D5DB)
internal val ModernTitle = Color(0xFF171C26)
internal val ModernMuted = Color(0xFF64748B)
internal val ModernGreen = Color(0xFF16A34A)
internal val ModernGreenTrack = Color(0xFF22C55E)
internal val ModernGreenSoft = Color(0xFFDCFCE7)
internal val ModernAmberBg = Color(0xFFFEF3C7)
internal val ModernAmberText = Color(0xFFB45309)
internal val ModernDanger = Color(0xFFDC2626)

enum class ProductFormTab(
    val index: Int,
    val label: String,
    val icon: ImageVector
) {
    BASIC_INFO(0, "Basic Info", Icons.Outlined.Inventory2),
    PRICING(1, "Pricing", Icons.Outlined.LocalOffer),
    STOCK_RECIPE(2, "Stock & Recipe", Icons.Outlined.Layers),
    ADVANCED(3, "Advanced", Icons.Outlined.Settings)
}

/**
 * Compact 4-section shortcut bar that tracks and jumps inside ONE continuous
 * vertically scrollable product form. Uses responsive 2-line wrap / compact typography
 * so "Stock & Recipe" never truncates on standard mobile widths.
 */
@Composable
fun ProductFormTabBar(
    selectedTab: ProductFormTab,
    onSelectTab: (ProductFormTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Color.White,
        shadowElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ProductFormTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("section_chip_${tab.index}"),
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) ModernCharcoal else ModernFieldBg,
                    border = if (isSelected) null else BorderStroke(1.dp, ModernBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = tab.label,
                            tint = if (isSelected) Color.White else ModernTitle,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tab.label,
                            color = if (isSelected) Color.White else ModernTitle,
                            fontSize = 10.5.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 2,
                            softWrap = true,
                            overflow = TextOverflow.Clip,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Clean white rounded section card with icon tile, title, optional concise subtitle,
 * optional status badge, and trailing control.
 */
@Composable
fun ModernSectionCard(
    title: String,
    subtitle: String = "",
    icon: ImageVector,
    modifier: Modifier = Modifier,
    iconBgColor: Color = ModernFieldBg,
    iconTint: Color = ModernTitle,
    badgeText: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {}
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, ModernBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(iconBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = ModernTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!badgeText.isNullOrBlank()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = ModernAmberBg
                            ) {
                                Text(
                                    text = badgeText,
                                    color = ModernAmberText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                            color = ModernMuted,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (trailing != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailing()
                }
            }
            content()
        }
    }
}

@Composable
fun ModernGreenSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Color.White,
            checkedTrackColor = ModernGreenTrack,
            uncheckedThumbColor = Color.White,
            uncheckedTrackColor = Color(0xFFD1D5DB),
            uncheckedBorderColor = Color.Transparent
        )
    )
}

/**
 * Compact labeled input field.
 */
@Composable
fun ModernLabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    required: Boolean = false,
    optionalHint: Boolean = false,
    isError: Boolean = false,
    errorText: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 4,
    readOnly: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    testTag: String? = null
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = ModernTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (required) {
                Text(
                    text = " *",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = ModernDanger
                )
            } else if (optionalHint) {
                Text(
                    text = " (Optional)",
                    fontSize = 11.sp,
                    color = ModernMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = {
                Text(
                    text = placeholder,
                    fontSize = 13.sp,
                    color = Color(0xFF9CA3AF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            isError = isError,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            readOnly = readOnly,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            leadingIcon = leadingIcon,
            trailingIcon = trailingIcon,
            shape = RoundedCornerShape(10.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, color = ModernTitle),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = ModernFieldBg,
                focusedBorderColor = ModernCharcoal,
                unfocusedBorderColor = ModernBorder,
                errorBorderColor = ModernDanger,
                cursorColor = ModernCharcoal
            ),
            modifier = Modifier
                .fillMaxWidth()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
        if (!errorText.isNullOrBlank()) {
            Text(
                text = errorText,
                fontSize = 11.5.sp,
                color = ModernDanger
            )
        }
    }
}

/**
 * Compact dropdown selector used for duration units (Days/Months, Months/Years) or short picks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompactOptionDropdown(
    selectedValue: String,
    options: List<Pair<String, String>>,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.first == selectedValue }?.second ?: selectedValue

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(10.dp),
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, color = ModernTitle),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = ModernFieldBg,
                focusedBorderColor = ModernCharcoal,
                unfocusedBorderColor = ModernBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor()
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = {
                        onSelect(value)
                        expanded = false
                    }
                )
            }
        }
    }
}

/**
 * Full-width pill segmented control (2 or 3 segments).
 */
@Composable
fun <T> ModernSegmentedControl(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    testTagPrefix: String? = null
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ModernFieldBg,
        border = BorderStroke(1.dp, ModernBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            options.forEachIndexed { idx, (value, label) ->
                val isSelected = value == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 38.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) ModernCharcoal else Color.Transparent)
                        .clickable { onSelect(value) }
                        .then(if (testTagPrefix != null) Modifier.testTag("${testTagPrefix}_$idx") else Modifier)
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.White else ModernMuted,
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * 2- or 3-column rounded soft-gray live summary strip.
 */
@Composable
fun ModernMetricSummaryStrip(
    items: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
    highlightIndex: Int = -1
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = ModernFieldBg,
        border = BorderStroke(1.dp, ModernBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 11.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { idx, (label, value) ->
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        color = ModernMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = value,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (idx == highlightIndex) ModernGreen else ModernTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
                if (idx < items.lastIndex) {
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(ModernBorder)
                    )
                }
            }
        }
    }
}

/**
 * Interactive Date Picker field backed by Material 3 DatePickerDialog.
 * Stores canonical ISO date (YYYY-MM-DD) while rendering human-friendly text.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModernDatePickerField(
    label: String,
    isoDate: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Select date",
    testTag: String? = null
) {
    var showDialog by remember { mutableStateOf(false) }

    val displayText = remember(isoDate) {
        if (isoDate.isBlank()) ""
        else formatIsoToFriendlyDate(isoDate)
    }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = ModernTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(10.dp))
                .clickable { showDialog = true }
                .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
            shape = RoundedCornerShape(10.dp),
            color = ModernFieldBg,
            border = BorderStroke(1.dp, ModernBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.CalendarToday,
                    contentDescription = label,
                    tint = ModernMuted,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = displayText.ifBlank { placeholder },
                    fontSize = 13.sp,
                    color = if (displayText.isNotBlank()) ModernTitle else Color(0xFF9CA3AF),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isoDate.isNotBlank()) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Clear date",
                        tint = ModernMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { onDateSelected("") }
                    )
                }
            }
        }
    }

    if (showDialog) {
        val initialMillis = remember(isoDate) {
            parseIsoDateToMillis(isoDate) ?: System.currentTimeMillis()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onDateSelected(formatMillisToIsoDate(millis))
                        }
                        showDialog = false
                    }
                ) {
                    Text("OK", fontWeight = FontWeight.Bold, color = ModernCharcoal)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text("Cancel", color = ModernMuted)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun formatMillisToIsoDate(millis: Long): String {
    val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return sdf.format(Date(millis))
}

private fun parseIsoDateToMillis(iso: String): Long? {
    if (iso.isBlank()) return null
    return try {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        sdf.parse(iso.trim())?.time
    } catch (_: Exception) {
        null
    }
}

internal fun formatIsoToFriendlyDate(iso: String): String {
    return try {
        val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val outFmt = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val parsed = inFmt.parse(iso.trim()) ?: return iso
        outFmt.format(parsed)
    } catch (_: Exception) {
        iso
    }
}
