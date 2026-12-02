package com.example

import com.example.data.model.CustomerEntity
import com.example.data.model.LoyaltySettingsEntity
import com.example.data.model.StaffAttendanceEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StaffPayrollEntity
import com.example.data.repository.LoyaltyCalculationEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffAndLoyaltyUnitTest {

    @Test
    fun testLoyaltyPointsCalculationStandard() {
        val settings = LoyaltySettingsEntity(
            isEnabled = true,
            spendAmountForPoint = 100.0,
            pointsAwardedPerThreshold = 1,
            minEligibleBillAmount = 100.0,
            redemptionValuePerPoint = 10.0,
            eligiblePaymentStatus = "Fully settled only"
        )

        // Bill of ₹494 should earn floor(494 / 100) * 1 = 4 points
        val pointsEarned = LoyaltyCalculationEngine.calculateEarnedPoints(billTotal = 494.0, settings = settings)
        assertEquals(4, pointsEarned)

        // Bill below minEligibleBillAmount (e.g. ₹80) earns 0 points
        val pointsBelowMin = LoyaltyCalculationEngine.calculateEarnedPoints(billTotal = 80.0, settings = settings)
        assertEquals(0, pointsBelowMin)

        // Bill of exactly ₹1,000 earns 10 points
        val pointsExact = LoyaltyCalculationEngine.calculateEarnedPoints(billTotal = 1000.0, settings = settings)
        assertEquals(10, pointsExact)
    }

    @Test
    fun testLoyaltyPointsDisabled() {
        val settings = LoyaltySettingsEntity(
            isEnabled = false,
            spendAmountForPoint = 100.0,
            pointsAwardedPerThreshold = 1
        )
        val points = LoyaltyCalculationEngine.calculateEarnedPoints(billTotal = 500.0, settings = settings)
        assertEquals(0, points)
    }

    @Test
    fun testLoyaltyPointsCustomMultiplier() {
        // 10 points per ₹100 spend (yielding 40 points on a ₹470-₹494 bill as depicted on Board L Screen 6)
        val settings = LoyaltySettingsEntity(
            isEnabled = true,
            spendAmountForPoint = 100.0,
            pointsAwardedPerThreshold = 10,
            minEligibleBillAmount = 100.0
        )
        val pointsEarned = LoyaltyCalculationEngine.calculateEarnedPoints(billTotal = 494.0, settings = settings)
        assertEquals(40, pointsEarned)
    }

    @Test
    fun testLoyaltyRedemptionDiscountCalculation() {
        val settings = LoyaltySettingsEntity(
            isEnabled = true,
            redemptionValuePerPoint = 10.0
        )

        // 16 points should convert to 16 * 10 = ₹160 discount
        val discount = LoyaltyCalculationEngine.calculateDiscountForPoints(16, settings)
        assertEquals(160.0, discount, 0.001)

        // Validate whether 16 points can be redeemed on ₹200 bill
        val canRedeem = LoyaltyCalculationEngine.canRedeemPoints(
            availablePoints = 50,
            pointsToRedeem = 16,
            billTotal = 200.0,
            settings = settings
        )
        assertTrue(canRedeem)

        // Exceeding available points returns false
        val cannotRedeem = LoyaltyCalculationEngine.canRedeemPoints(
            availablePoints = 10,
            pointsToRedeem = 16,
            billTotal = 200.0,
            settings = settings
        )
        assertFalse(cannotRedeem)
    }

    @Test
    fun testStaffEntitiesModel() {
        val owner = StaffEntity(
            id = "STAFF-001",
            name = "Vikram Sharma",
            phone = "+91 98450 12345",
            role = "Owner",
            status = "Active",
            monthlySalary = 35000.0
        )
        assertEquals("STAFF-001", owner.id)
        assertEquals("Owner", owner.role)
        assertEquals("Active", owner.status)

        val cashier = StaffEntity(
            id = "STAFF-003",
            name = "Rohan Gupta",
            phone = "+91 99887 76655",
            role = "Cashier",
            status = "On Break",
            monthlySalary = 20000.0
        )
        assertEquals("Cashier", cashier.role)
        assertEquals("On Break", cashier.status)
    }

    @Test
    fun testStaffAttendanceStatus() {
        val attendance = StaffAttendanceEntity(
            id = 1L,
            staffId = "STAFF-001",
            staffName = "Vikram Sharma",
            role = "Owner",
            date = "11 Nov 2026",
            checkInTime = System.currentTimeMillis() - 3600000,
            status = "PRESENT"
        )
        assertEquals("PRESENT", attendance.status)
        assertEquals("Owner", attendance.role)
        assertEquals("11 Nov 2026", attendance.date)
    }

    @Test
    fun testStaffPayrollCalculation() {
        val payroll = StaffPayrollEntity(
            id = 1L,
            staffId = "STAFF-001",
            staffName = "Vikram Sharma",
            month = "November 2026",
            baseSalary = 35000.0,
            paidSalary = 30000.0,
            pendingSalary = 5000.0,
            advanceAmount = 2000.0,
            incentiveAmount = 1500.0,
            deductionAmount = 500.0
        )
        assertEquals(35000.0, payroll.baseSalary, 0.001)
        assertEquals(30000.0, payroll.paidSalary, 0.001)
        assertEquals(5000.0, payroll.pendingSalary, 0.001)
        val totalNet = payroll.paidSalary + payroll.pendingSalary + payroll.incentiveAmount - payroll.deductionAmount
        assertEquals(36000.0, totalNet, 0.001)
    }

    @Test
    fun testCustomerLoyaltyAccountState() {
        val customer = CustomerEntity(
            id = "CUST-001",
            name = "Priya Sharma",
            phone = "+91 9823456789",
            loyaltyEnrolled = true,
            availablePoints = 160,
            redeemedPoints = 0,
            totalVisits = 18,
            totalSpend = 14520.0
        )
        assertTrue(customer.loyaltyEnrolled)
        assertEquals(160, customer.availablePoints)
        assertEquals(18, customer.totalVisits)
        assertEquals(14520.0, customer.totalSpend, 0.001)
    }
}
