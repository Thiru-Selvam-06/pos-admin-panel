package com.example.data.util

import java.util.Locale

object CurrencyFormatter {

    /**
     * Formats an amount using Indian currency grouping:
     * Examples:
     * 0.0 -> "₹0.00"
     * 50.0 -> "₹50.00"
     * 760.0 -> "₹760.00"
     * 1000.0 -> "₹1,000.00"
     * 3850.0 -> "₹3,850.00"
     * 44000.0 -> "₹44,000.00"
     * 144000.0 -> "₹1,44,000.00"
     */
    fun formatInr(amount: Double, symbol: String = "₹"): String {
        val isNegative = amount < -0.001
        val absVal = Math.abs(amount)
        val formatted = formatInrNumber(absVal)
        return if (isNegative) "-$symbol$formatted" else "$symbol$formatted"
    }

    fun formatInrNumber(amount: Double): String {
        val rounded = Math.round(amount * 100.0) / 100.0
        val longPart = rounded.toLong()
        val paise = Math.round((rounded - longPart) * 100.0).toInt()
        val s = longPart.toString()
        val len = s.length

        val formattedLong = if (len <= 3) {
            s
        } else {
            val lastThree = s.substring(len - 3)
            val rest = s.substring(0, len - 3)
            val restFormatted = StringBuilder()
            var count = 0
            for (i in rest.length - 1 downTo 0) {
                restFormatted.insert(0, rest[i])
                count++
                if (count % 2 == 0 && i > 0) {
                    restFormatted.insert(0, ',')
                }
            }
            "$restFormatted,$lastThree"
        }
        val paiseStr = String.format(Locale.US, "%02d", Math.abs(paise))
        return "$formattedLong.$paiseStr"
    }
}
