package com.example.data.rules

/**
 * GSTR-1 Reporting Rules with Return-Period-Based Versioning.
 *
 * Statutory GST Rules:
 * - Up to July 2024:
 *     Inter-state B2C supplies to unregistered persons where total invoice value > ₹2,50,000 (₹2.5 Lakh)
 *     are reported invoice-wise in GSTR-1 Table 5 (B2C Large).
 * - From August 2024 onward:
 *     The threshold for inter-state B2C supplies to unregistered persons was lowered to invoice value > ₹1,00,000 (₹1 Lakh)
 *     reported in GSTR-1 Table 5 (B2C Large).
 * - All intra-state B2C supplies, and inter-state B2C supplies below or equal to the applicable threshold,
 *     are reported under GSTR-1 Table 7 (B2C Others / Small).
 *
 * Rules are selected strictly by return period (start/end timestamp or period string),
 * ensuring historical returns NEVER change their rules when viewed in the future,
 * and current/future returns correctly apply the active statutory rule.
 */
data class Gstr1ReportingRules(
    val version: String,
    val description: String,
    val b2cLargeThreshold: Double,
    val effectiveFromMillis: Long?,
    val effectiveToMillis: Long?
) {
    companion object {
        // Cutoff: 1st August 2024 00:00:00 UTC (1722470400000L)
        // Milliseconds for 2024-08-01 00:00:00 UTC
        const val AUG_2024_EPOCH_MILLIS: Long = 1722470400000L

        val HISTORICAL_PRE_AUG_2024 = Gstr1ReportingRules(
            version = "GSTR1_V1_HISTORICAL_PRE_AUG_2024",
            description = "Statutory rule up to July 2024: Inter-state B2C Large invoice threshold > ₹2.5 Lakh",
            b2cLargeThreshold = 250000.0,
            effectiveFromMillis = null,
            effectiveToMillis = AUG_2024_EPOCH_MILLIS - 1L
        )

        val CURRENT_FROM_AUG_2024 = Gstr1ReportingRules(
            version = "GSTR1_V2_AUG_2024_ONWARD",
            description = "Statutory rule from August 2024 onward: Inter-state B2C Large invoice threshold > ₹1 Lakh",
            b2cLargeThreshold = 100000.0,
            effectiveFromMillis = AUG_2024_EPOCH_MILLIS,
            effectiveToMillis = null
        )

        /**
         * Resolves the appropriate GSTR-1 reporting rules based on the return period bounds or label.
         *
         * @param startTime Start timestamp of reporting period in epoch millis.
         * @param endTime End timestamp of reporting period in epoch millis.
         * @param periodLabel Optional text label for the period (e.g. "July 2024", "Jul 2024", "August 2024").
         */
        fun forPeriod(
            startTime: Long,
            endTime: Long,
            periodLabel: String = ""
        ): Gstr1ReportingRules {
            // Check explicit period label if it denotes a specific historical month
            val labelNormalized = periodLabel.lowercase()
            if (labelNormalized.contains("jul") && labelNormalized.contains("2024") ||
                labelNormalized.contains("june") && labelNormalized.contains("2024") ||
                labelNormalized.contains("may") && labelNormalized.contains("2024") ||
                labelNormalized.contains("apr") && labelNormalized.contains("2024") ||
                labelNormalized.contains("q1") && labelNormalized.contains("2024") ||
                labelNormalized.contains("2023") ||
                labelNormalized.contains("2022") ||
                labelNormalized.contains("2021") ||
                labelNormalized.contains("2020")
            ) {
                return HISTORICAL_PRE_AUG_2024
            }

            // If the reporting period ends strictly before 1st August 2024 (e.g. July 2024 or earlier),
            // use historical threshold > ₹2,50,000.
            if (endTime < AUG_2024_EPOCH_MILLIS) {
                return HISTORICAL_PRE_AUG_2024
            }

            // For August 2024 onward (including all 2025, 2026, 2027 periods):
            return CURRENT_FROM_AUG_2024
        }
    }
}
