package com.example.ui.screens.reports.credit

import androidx.compose.ui.graphics.Color

/**
 * Navigation state for the 9-Screen Credit Report Flow.
 */
enum class CreditReportFlowScreen {
    CUSTOMER_LIST,            // Screen 1: Credit Report (Customer List)
    CUSTOMER_OVERVIEW,        // Screen 2: Customer Overview (Tabs: 2=Outstanding Bills, 6=Payments, 7=Activity)
    BILL_DETAILS,             // Screen 3: Credit Bill Details
    RECEIVE_PAYMENT,          // Screen 4: Receive Payment
    PAYMENT_SUCCESS,          // Screen 5: Payment Success
    PAYMENT_DETAILS,          // Screen 8: Payment Details
    SPECIFIC_BILL_ALLOCATION  // Screen 9: Allocate to Specific Bills
}

object CreditTheme {
    val ScreenBg = Color(0xFFF8FAFC)
    val CardBg = Color(0xFFFFFFFF)
    val CardBorder = Color(0xFFE2E8F0)
    val TextDark = Color(0xFF0F172A)
    val TextMuted = Color(0xFF64748B)
    val PrimaryIndigo = Color(0xFF4F46E5)
    val PrimaryIndigoLight = Color(0xFFEEF2FF)
    val AmountGreen = Color(0xFF16A34A)
    val GreenBg = Color(0xFFDCFCE7)
    val AmountRed = Color(0xFFDC2626)
    val RedBg = Color(0xFFFEE2E2)
    val AmberWarn = Color(0xFFD97706)
    val AmberBg = Color(0xFFFEF3C7)
    val BlueBg = Color(0xFFDBEAFE)
    val PurpleBg = Color(0xFFEDE9FE)
    val CyanBg = Color(0xFFE0F2FE)
}
