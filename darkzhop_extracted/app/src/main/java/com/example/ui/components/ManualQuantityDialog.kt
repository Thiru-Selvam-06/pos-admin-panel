package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlin.math.abs
import kotlin.math.round

/**
 * Pure validation helper for manual cart quantity entry (POS-007).
 */
sealed class QuantityValidationResult {
    data class Valid(val quantity: Int, val isRemoval: Boolean = false) : QuantityValidationResult()
    data class Invalid(val errorMessage: String) : QuantityValidationResult()
}

object QuantityInputValidator {
    const val MAX_QUANTITY = 9999

    /**
     * Validates a cashier's manual quantity string against unit rules, non-negative bounds,
     * and available stock.
     *
     * Note: Cart items currently store integer unit quantities; fractional strings on discrete
     * units (pcs, bottle, packet, etc.) are explicitly rejected with a clear message.
     */
    fun validate(
        rawInput: String,
        unit: String,
        availableStock: Int
    ): QuantityValidationResult {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            return QuantityValidationResult.Invalid("Enter a quantity")
        }
        if (trimmed.startsWith("-")) {
            return QuantityValidationResult.Invalid("Quantity cannot be negative")
        }
        if (trimmed.contains(".")) {
            return QuantityValidationResult.Invalid("Whole numbers only for ${unit.ifBlank { "pcs" }}")
        }
        val parsed = trimmed.toIntOrNull()
            ?: return QuantityValidationResult.Invalid("Enter a valid whole number")

        if (parsed < 0) {
            return QuantityValidationResult.Invalid("Quantity cannot be negative")
        }
        if (parsed == 0) {
            return QuantityValidationResult.Valid(quantity = 0, isRemoval = true)
        }
        if (parsed > MAX_QUANTITY) {
            return QuantityValidationResult.Invalid("Maximum allowed quantity is $MAX_QUANTITY")
        }
        if (availableStock in 0 until parsed) {
            return QuantityValidationResult.Invalid("Only $availableStock ${unit.ifBlank { "units" }} available in stock")
        }
        return QuantityValidationResult.Valid(quantity = parsed, isRemoval = false)
    }
}

/**
 * Pure cash tendered & change due calculation engine (POS-009).
 * Prevents underpaid cash settlements from falsely showing "Change Due: ₹0.00"
 * and guarantees revenue/cash drawer records the net sale amount, never over-tendered cash.
 */
data class CashTenderComputation(
    val amountDue: Double,
    val amountTendered: Double,
    val changeDue: Double,
    val shortfall: Double,
    val isExact: Boolean,
    val isUnderpaid: Boolean,
    val isOverpaid: Boolean,
    val netRevenueRecorded: Double
)

object CashTenderCalculator {
    private const val EPSILON = 0.005

    fun calculate(amountDue: Double, amountTendered: Double): CashTenderComputation {
        val cleanDue = roundToPaise(amountDue.coerceAtLeast(0.0))
        val cleanTendered = roundToPaise(amountTendered.coerceAtLeast(0.0))
        val diff = roundToPaise(cleanTendered - cleanDue)

        return when {
            abs(diff) < EPSILON -> CashTenderComputation(
                amountDue = cleanDue,
                amountTendered = cleanTendered,
                changeDue = 0.0,
                shortfall = 0.0,
                isExact = true,
                isUnderpaid = false,
                isOverpaid = false,
                netRevenueRecorded = cleanDue
            )
            diff > 0.0 -> CashTenderComputation(
                amountDue = cleanDue,
                amountTendered = cleanTendered,
                changeDue = diff,
                shortfall = 0.0,
                isExact = false,
                isUnderpaid = false,
                isOverpaid = true,
                netRevenueRecorded = cleanDue
            )
            else -> CashTenderComputation(
                amountDue = cleanDue,
                amountTendered = cleanTendered,
                changeDue = 0.0,
                shortfall = roundToPaise(cleanDue - cleanTendered),
                isExact = false,
                isUnderpaid = true,
                isOverpaid = false,
                netRevenueRecorded = cleanDue
            )
        }
    }

    private fun roundToPaise(value: Double): Double = round(value * 100.0) / 100.0
}

/**
 * Fast, cashier-friendly numeric entry dialog triggered by tapping the displayed quantity
 * inside existing cart +/- controls (POS-007).
 */
@Composable
fun ManualQuantityDialog(
    productName: String,
    currentQuantity: Int,
    unit: String,
    availableStock: Int,
    unitPrice: Double,
    currencySymbol: String,
    onConfirmQuantity: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var inputText by remember(productName, currentQuantity) {
        mutableStateOf(currentQuantity.toString())
    }
    var isFirstKeystroke by remember { mutableStateOf(true) }

    val validation = remember(inputText, unit, availableStock) {
        QuantityInputValidator.validate(inputText, unit, availableStock)
    }

    val previewQty = (validation as? QuantityValidationResult.Valid)?.quantity ?: 0
    val previewTotal = previewQty * unitPrice

    fun appendDigit(digit: String) {
        val next = if (isFirstKeystroke) {
            isFirstKeystroke = false
            digit
        } else {
            val candidate = if (inputText == "0") digit else inputText + digit
            if (candidate.length <= 4) candidate else inputText
        }
        inputText = next
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .testTag("manual_quantity_dialog"),
            shape = RoundedCornerShape(20.dp),
            color = Color.White,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enter Quantity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "$productName • Stock: $availableStock ${unit.ifBlank { "pcs" }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF64748B),
                            maxLines = 1
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF64748B))
                    }
                }

                // Numeric display box
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(
                        1.5.dp,
                        if (validation is QuantityValidationResult.Invalid) Color(0xFFDC2626) else Color(0xFF4338CA)
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = inputText.ifEmpty { "0" },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A),
                            modifier = Modifier.testTag("manual_quantity_value")
                        )
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = unit.ifBlank { "pcs" },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF64748B),
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "$currencySymbol${"%.2f".format(java.util.Locale.US, previewTotal)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color(0xFF4338CA),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Error or removal info banner
                when (validation) {
                    is QuantityValidationResult.Invalid -> {
                        Text(
                            text = validation.errorMessage,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFDC2626),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.testTag("manual_quantity_error")
                        )
                    }
                    is QuantityValidationResult.Valid -> {
                        if (validation.isRemoval) {
                            Text(
                                text = "Quantity 0 will remove this item from the cart.",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFFB45309),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                // Quick quantity chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(1, 2, 5, 10, 20).forEach { preset ->
                        val enabled = preset <= availableStock
                        OutlinedButton(
                            onClick = {
                                inputText = preset.toString()
                                isFirstKeystroke = false
                            },
                            enabled = enabled,
                            modifier = Modifier
                                .weight(1f)
                                .height(36.dp),
                            contentPadding = PaddingValues(0.dp),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("$preset", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // 3x4 Numeric Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("C", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowKeys.forEach { key ->
                                Surface(
                                    onClick = {
                                        when (key) {
                                            "C" -> {
                                                inputText = ""
                                                isFirstKeystroke = false
                                            }
                                            "DEL" -> {
                                                isFirstKeystroke = false
                                                inputText = inputText.dropLast(1)
                                            }
                                            else -> appendDigit(key)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("qty_key_$key"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (key == "C" || key == "DEL") Color(0xFFF1F5F9) else Color(0xFFF8FAFC),
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        if (key == "DEL") {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                contentDescription = "Backspace",
                                                tint = Color(0xFF334155),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        } else {
                                            Text(
                                                text = key,
                                                fontSize = 18.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (key == "C") Color(0xFFDC2626) else Color(0xFF0F172A),
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("btn_manual_qty_cancel"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Cancel", fontWeight = FontWeight.Bold)
                    }

                    Button(
                        onClick = {
                            if (validation is QuantityValidationResult.Valid) {
                                onConfirmQuantity(validation.quantity)
                                onDismiss()
                            }
                        },
                        enabled = validation is QuantityValidationResult.Valid,
                        modifier = Modifier
                            .weight(1.3f)
                            .height(48.dp)
                            .testTag("btn_manual_qty_confirm"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if ((validation as? QuantityValidationResult.Valid)?.isRemoval == true)
                                Color(0xFFDC2626) else Color(0xFF4338CA)
                        )
                    ) {
                        if ((validation as? QuantityValidationResult.Valid)?.isRemoval == true) {
                            Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Remove Item", fontWeight = FontWeight.Bold, color = Color.White)
                        } else {
                            Text("Update Qty", fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }
        }
    }
}
