package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.StaffAttendanceEntity
import com.example.data.model.StaffEntity
import com.example.data.model.StaffPayrollEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface StaffDao {
    // Staff Members
    @Query("SELECT * FROM staff ORDER BY name ASC")
    fun getAllStaffFlow(): Flow<List<StaffEntity>>

    @Query("SELECT * FROM staff ORDER BY name ASC")
    suspend fun getAllStaff(): List<StaffEntity>

    @Query("SELECT * FROM staff WHERE id = :id LIMIT 1")
    suspend fun getStaffById(id: String): StaffEntity?

    @Query("SELECT * FROM staff WHERE phone = :phone LIMIT 1")
    suspend fun getStaffByPhone(phone: String): StaffEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaff(staff: StaffEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertStaffList(staffList: List<StaffEntity>)

    @Update
    suspend fun updateStaff(staff: StaffEntity)

    @Query("UPDATE staff SET status = :status WHERE id = :id")
    suspend fun updateStaffStatus(id: String, status: String)

    @Query("DELETE FROM staff WHERE id = :id")
    suspend fun deleteStaff(id: String)

    // Attendance
    @Query("SELECT * FROM staff_attendance ORDER BY checkInTime DESC")
    fun getAllAttendanceFlow(): Flow<List<StaffAttendanceEntity>>

    @Query("SELECT * FROM staff_attendance WHERE date = :date ORDER BY checkInTime ASC")
    fun getAttendanceForDateFlow(date: String): Flow<List<StaffAttendanceEntity>>

    @Query("SELECT * FROM staff_attendance WHERE staffId = :staffId AND checkOutTime IS NULL ORDER BY checkInTime DESC LIMIT 1")
    suspend fun getActiveShift(staffId: String): StaffAttendanceEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAttendance(attendance: StaffAttendanceEntity): Long

    @Update
    suspend fun updateAttendance(attendance: StaffAttendanceEntity)

    // Payroll
    @Query("SELECT * FROM staff_payroll ORDER BY updatedAt DESC")
    fun getAllPayrollFlow(): Flow<List<StaffPayrollEntity>>

    @Query("SELECT * FROM staff_payroll WHERE month = :month ORDER BY staffName ASC")
    fun getPayrollForMonthFlow(month: String): Flow<List<StaffPayrollEntity>>

    @Query("SELECT * FROM staff_attendance ORDER BY checkInTime DESC")
    suspend fun getAllAttendanceSync(): List<StaffAttendanceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayroll(payroll: StaffPayrollEntity): Long

    @Update
    suspend fun updatePayroll(payroll: StaffPayrollEntity)

    @Query("SELECT * FROM staff_payroll ORDER BY updatedAt DESC")
    suspend fun getAllPayrollSync(): List<StaffPayrollEntity>
}
