package com.example.ui.screens.catalog

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.StoreSettingsEntity
import com.example.data.repository.PromotionCalculationEngine

/**
 * Section 4: Advanced —
 * 1. Promotions & Offers (only displays ACTIVE badge when promotion is enabled AND valid!)
 * 2. Expiry Tracking (compact duration dropdown Days/Months, Batch/Lot Number + Expiry Date)
 * 3. Warranty (compact duration dropdown Months/Years, Warranty Terms)
 * 4. Description / Notes
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProductAdvancedTab(
    settings: StoreSettingsEntity,
    currencySymbol: String,
    // Promotions & Offers state
    promoEnabled: Boolean,
    isPromoValidAndActive: Boolean,
    onPromoEnabledChange: (Boolean) -> Unit,
    promoType: String,
    onPromoTypeChange: (String) -> Unit,
    promoOfferName: String,
    onPromoOfferNameChange: (String) -> Unit,
    promoVoucherCode: String,
    onPromoVoucherCodeChange: (String) -> Unit,
    promoDiscountType: String,
    onPromoDiscountTypeChange: (String) -> Unit,
    promoDiscountValueText: String,
    onPromoDiscountValueChange: (String) -> Unit,
    promoBuyQtyText: String,
    onPromoBuyQtyChange: (String) -> Unit,
    promoGetQtyText: String,
    onPromoGetQtyChange: (String) -> Unit,
    promoMinQtyText: String,
    onPromoMinQtyChange: (String) -> Unit,
    promoStartDate: String,
    onPromoStartDateChange: (String) -> Unit,
    promoEndDate: String,
    onPromoEndDateChange: (String) -> Unit,
    promoAutoApply: Boolean,
    onPromoAutoApplyChange: (Boolean) -> Unit,
    promoError: String?,
    // Expiry Tracking state
    expiryTrackingEnabled: Boolean,
    onExpiryTrackingEnabledChange: (Boolean) -> Unit,
    shelfLifeValueText: String,
    onShelfLifeValueChange: (String) -> Unit,
    shelfLifeUnit: String,
    onShelfLifeUnitChange: (String) -> Unit,
    batchNo: String,
    onBatchNoChange: (String) -> Unit,
    expiryDate: String,
    onExpiryDateChange: (String) -> Unit,
    // Warranty state
    hasWarranty: Boolean,
    onHasWarrantyChange: (Boolean) -> Unit,
    warrantyPeriodText: String,
    onWarrantyPeriodChange: (String) -> Unit,
    warrantyUnit: String,
    onWarrantyUnitChange: (String) -> Unit,
    warrantyTerms: String,
    onWarrantyTermsChange: (String) -> Unit,
    // Description / Notes
    description: String,
    onDescriptionChange: (String) -> Unit
) {
    var discountTypeMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Promotions & Offers Card
        if (settings.enablePromotionsOffers) {
            ModernSectionCard(
                title = "Promotions & Offers",
                subtitle = "Discounts, free items and coupons",
                icon = Icons.Outlined.LocalOffer,
                iconBgColor = ModernAmberBg,
                iconTint = ModernAmberText,
                badgeText = if (isPromoValidAndActive) "ACTIVE" else null,
                trailing = {
                    ModernGreenSwitch(
                        checked = promoEnabled,
                        onCheckedChange = onPromoEnabledChange,
                        modifier = Modifier.testTag("switch_promotions_offers")
                    )
                }
            ) {
                if (promoEnabled) {
                    if (!promoError.isNullOrBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = Color(0xFFFEF2F2),
                            border = BorderStroke(1.dp, Color(0xFFFECACA))
                        ) {
                            Text(
                                text = promoError,
                                color = ModernDanger,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    ModernSegmentedControl(
                        options = listOf(
                            PromotionCalculationEngine.TYPE_BUY_X_GET_Y to "Buy X Get Y",
                            PromotionCalculationEngine.TYPE_DISCOUNT to "Discount",
                            PromotionCalculationEngine.TYPE_VOUCHER to "Voucher"
                        ),
                        selected = promoType,
                        onSelect = onPromoTypeChange,
                        testTagPrefix = "promo_type"
                    )

                    ModernLabeledField(
                        label = "Offer Name",
                        required = true,
                        value = promoOfferName,
                        onValueChange = onPromoOfferNameChange,
                        placeholder = when (promoType) {
                            PromotionCalculationEngine.TYPE_BUY_X_GET_Y -> "e.g., Buy 2 Get 1 Free"
                            PromotionCalculationEngine.TYPE_VOUCHER -> "e.g., Festive Voucher"
                            else -> "e.g., Weekend 10% Off"
                        },
                        testTag = "promo_offer_name_input"
                    )

                    when (promoType) {
                        PromotionCalculationEngine.TYPE_BUY_X_GET_Y -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ModernLabeledField(
                                    label = "Buy Qty",
                                    required = true,
                                    value = promoBuyQtyText,
                                    onValueChange = { onPromoBuyQtyChange(it.filter { ch -> ch.isDigit() }) },
                                    placeholder = "e.g., 2",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(1f),
                                    testTag = "promo_buy_qty_input"
                                )
                                ModernLabeledField(
                                    label = "Get Free Qty",
                                    required = true,
                                    value = promoGetQtyText,
                                    onValueChange = { onPromoGetQtyChange(it.filter { ch -> ch.isDigit() }) },
                                    placeholder = "e.g., 1",
                                    keyboardType = KeyboardType.Number,
                                    modifier = Modifier.weight(1f),
                                    testTag = "promo_get_qty_input"
                                )
                            }
                        }

                        PromotionCalculationEngine.TYPE_DISCOUNT -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                DiscountTypeDropdown(
                                    discountType = promoDiscountType,
                                    currencySymbol = currencySymbol,
                                    expanded = discountTypeMenuExpanded,
                                    onExpandedChange = { discountTypeMenuExpanded = it },
                                    onSelect = {
                                        onPromoDiscountTypeChange(it)
                                        discountTypeMenuExpanded = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                                ModernLabeledField(
                                    label = "Value",
                                    required = true,
                                    value = promoDiscountValueText,
                                    onValueChange = { onPromoDiscountValueChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
                                    placeholder = if (promoDiscountType == PromotionCalculationEngine.DISCOUNT_PERCENT) "e.g., 10" else "e.g., 25",
                                    keyboardType = KeyboardType.Decimal,
                                    modifier = Modifier.weight(1f),
                                    testTag = "promo_value_input"
                                )
                            }
                            ModernLabeledField(
                                label = "Minimum Quantity",
                                optionalHint = true,
                                value = promoMinQtyText,
                                onValueChange = { onPromoMinQtyChange(it.filter { ch -> ch.isDigit() }) },
                                placeholder = "1",
                                keyboardType = KeyboardType.Number
                            )
                        }

                        PromotionCalculationEngine.TYPE_VOUCHER -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ModernLabeledField(
                                    label = "Voucher Code",
                                    required = true,
                                    value = promoVoucherCode,
                                    onValueChange = { onPromoVoucherCodeChange(it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }) },
                                    placeholder = "e.g., SAVE15",
                                    modifier = Modifier.weight(1f),
                                    testTag = "promo_voucher_code_input"
                                )
                                DiscountTypeDropdown(
                                    discountType = promoDiscountType,
                                    currencySymbol = currencySymbol,
                                    expanded = discountTypeMenuExpanded,
                                    onExpandedChange = { discountTypeMenuExpanded = it },
                                    onSelect = {
                                        onPromoDiscountTypeChange(it)
                                        discountTypeMenuExpanded = false
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            ModernLabeledField(
                                label = if (promoDiscountType == PromotionCalculationEngine.DISCOUNT_PERCENT) "Value (%)" else "Value ($currencySymbol)",
                                required = true,
                                value = promoDiscountValueText,
                                onValueChange = { onPromoDiscountValueChange(it.filter { ch -> ch.isDigit() || ch == '.' }) },
                                placeholder = "e.g., 15",
                                keyboardType = KeyboardType.Decimal,
                                testTag = "promo_value_input"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModernDatePickerField(
                            label = "Start Date",
                            isoDate = promoStartDate,
                            onDateSelected = onPromoStartDateChange,
                            placeholder = "Optional",
                            modifier = Modifier.weight(1f),
                            testTag = "promo_start_date_picker"
                        )
                        ModernDatePickerField(
                            label = "End Date",
                            isoDate = promoEndDate,
                            onDateSelected = onPromoEndDateChange,
                            placeholder = "Optional",
                            modifier = Modifier.weight(1f),
                            testTag = "promo_end_date_picker"
                        )
                    }

                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = ModernFieldBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto Apply Offer",
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = ModernTitle
                                )
                                Text(
                                    text = if (promoType == PromotionCalculationEngine.TYPE_VOUCHER && !promoAutoApply) {
                                        "Cashier enters voucher code in Checkout to redeem"
                                    } else {
                                        "Automatically apply when conditions are met"
                                    },
                                    fontSize = 11.5.sp,
                                    color = ModernMuted
                                )
                            }
                            ModernGreenSwitch(
                                checked = promoAutoApply,
                                onCheckedChange = onPromoAutoApplyChange,
                                modifier = Modifier.testTag("switch_promo_auto_apply")
                            )
                        }
                    }
                }
            }
        }

        // 2. Expiry Tracking Card (compact duration dropdown Days/Months)
        if (settings.enableExpiryTracking) {
            ModernSectionCard(
                title = "Expiry Tracking",
                icon = Icons.Outlined.DateRange,
                trailing = {
                    ModernGreenSwitch(
                        checked = expiryTrackingEnabled,
                        onCheckedChange = onExpiryTrackingEnabledChange,
                        modifier = Modifier.testTag("switch_expiry_tracking")
                    )
                }
            ) {
                if (expiryTrackingEnabled) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Shelf Life",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ModernTitle
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = shelfLifeValueText,
                                onValueChange = { onShelfLifeValueChange(it.filter { ch -> ch.isDigit() }) },
                                placeholder = { Text("e.g., 5", fontSize = 13.sp, color = Color(0xFF9CA3AF)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, color = ModernTitle),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = ModernFieldBg,
                                    focusedBorderColor = ModernCharcoal,
                                    unfocusedBorderColor = ModernBorder
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            CompactOptionDropdown(
                                selectedValue = shelfLifeUnit,
                                options = listOf("DAYS" to "Days", "MONTHS" to "Months"),
                                onSelect = onShelfLifeUnitChange,
                                modifier = Modifier.weight(1f),
                                testTag = "shelf_life_unit_dropdown"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ModernLabeledField(
                            label = "Batch / Lot Number",
                            value = batchNo,
                            onValueChange = onBatchNoChange,
                            placeholder = "Optional",
                            modifier = Modifier.weight(1f)
                        )
                        ModernDatePickerField(
                            label = "Expiry Date",
                            isoDate = expiryDate,
                            onDateSelected = onExpiryDateChange,
                            placeholder = "Optional",
                            modifier = Modifier.weight(1f),
                            testTag = "product_expiry_date_picker"
                        )
                    }
                }
            }
        }

        // 3. Warranty Card (compact duration dropdown Months/Years)
        if (settings.enableWarranty) {
            ModernSectionCard(
                title = "Warranty",
                icon = Icons.Outlined.VerifiedUser,
                trailing = {
                    ModernGreenSwitch(
                        checked = hasWarranty,
                        onCheckedChange = onHasWarrantyChange,
                        modifier = Modifier.testTag("switch_warranty")
                    )
                }
            ) {
                if (hasWarranty) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Warranty Period",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = ModernTitle
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = warrantyPeriodText,
                                onValueChange = { onWarrantyPeriodChange(it.filter { ch -> ch.isDigit() }) },
                                placeholder = { Text("e.g., 12", fontSize = 13.sp, color = Color(0xFF9CA3AF)) },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.5.sp, color = ModernTitle),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color.White,
                                    unfocusedContainerColor = ModernFieldBg,
                                    focusedBorderColor = ModernCharcoal,
                                    unfocusedBorderColor = ModernBorder
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            CompactOptionDropdown(
                                selectedValue = warrantyUnit,
                                options = listOf("MONTHS" to "Months", "YEARS" to "Years"),
                                onSelect = onWarrantyUnitChange,
                                modifier = Modifier.weight(1f),
                                testTag = "warranty_unit_dropdown"
                            )
                        }
                    }

                    ModernLabeledField(
                        label = "Warranty Terms",
                        value = warrantyTerms,
                        onValueChange = onWarrantyTermsChange,
                        placeholder = "e.g., Manufacturer warranty covering defects.",
                        singleLine = false,
                        minLines = 2,
                        maxLines = 4
                    )
                }
            }
        }

        // 4. Description / Notes Card
        ModernSectionCard(
            title = "Description / Notes",
            icon = Icons.Outlined.Description
        ) {
            OutlinedTextField(
                value = description,
                onValueChange = onDescriptionChange,
                placeholder = {
                    Text(
                        text = "Add product notes or internal remarks...",
                        fontSize = 13.sp,
                        color = Color(0xFF9CA3AF)
                    )
                },
                minLines = 2,
                maxLines = 4,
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
                    .testTag("product_description_input")
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiscountTypeDropdown(
    discountType: String,
    currencySymbol: String,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = "Type",
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = ModernTitle
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = onExpandedChange
        ) {
            OutlinedTextField(
                value = if (discountType == PromotionCalculationEngine.DISCOUNT_PERCENT) "% Off" else "Flat ($currencySymbol)",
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
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { onExpandedChange(false) }
            ) {
                DropdownMenuItem(
                    text = { Text("% Off") },
                    onClick = { onSelect(PromotionCalculationEngine.DISCOUNT_PERCENT) }
                )
                DropdownMenuItem(
                    text = { Text("Flat Amount ($currencySymbol)") },
                    onClick = { onSelect(PromotionCalculationEngine.DISCOUNT_FLAT) }
                )
            }
        }
    }
}
