package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CashDrawerMovementEntity
import com.example.data.model.CashSessionEntity
import com.example.data.model.FeedbackEntity
import com.example.data.model.PrintJobEntity
import com.example.data.model.ProblemReportEntity
import com.example.data.model.TutorialProgressEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MasterUpdateDao {
    // --- Cash Drawer Sessions & Movements ---
    @Query("SELECT * FROM cash_sessions ORDER BY openedAt DESC")
    fun getAllCashSessions(): Flow<List<CashSessionEntity>>

    @Query("SELECT * FROM cash_sessions WHERE status = 'OPEN' ORDER BY openedAt DESC LIMIT 1")
    fun getActiveCashSessionFlow(): Flow<CashSessionEntity?>

    @Query("SELECT * FROM cash_sessions WHERE status = 'OPEN' ORDER BY openedAt DESC LIMIT 1")
    suspend fun getActiveCashSessionSync(): CashSessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashSession(session: CashSessionEntity): Long

    @Update
    suspend fun updateCashSession(session: CashSessionEntity)

    @Query("SELECT * FROM cash_sessions ORDER BY openedAt DESC")
    suspend fun getAllCashSessionsSync(): List<CashSessionEntity>

    @Query("SELECT * FROM cash_sessions WHERE id = :id LIMIT 1")
    suspend fun getCashSessionById(id: Long): CashSessionEntity?

    @Query("SELECT * FROM cash_drawer_movements WHERE sessionId = :sessionId ORDER BY timestamp DESC")
    fun getMovementsForSession(sessionId: Long): Flow<List<CashDrawerMovementEntity>>

    @Query("SELECT * FROM cash_drawer_movements WHERE sessionId = :sessionId ORDER BY timestamp ASC, id ASC")
    suspend fun getMovementsForSessionSync(sessionId: Long): List<CashDrawerMovementEntity>

    @Query("SELECT * FROM cash_drawer_movements ORDER BY timestamp DESC")
    fun getAllCashMovements(): Flow<List<CashDrawerMovementEntity>>

    @Query("SELECT * FROM cash_drawer_movements ORDER BY timestamp DESC")
    suspend fun getAllCashMovementsSync(): List<CashDrawerMovementEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashMovement(movement: CashDrawerMovementEntity): Long

    // --- Guided Tutorials ---
    @Query("SELECT * FROM tutorial_progress")
    fun getAllTutorialProgress(): Flow<List<TutorialProgressEntity>>

    @Query("SELECT * FROM tutorial_progress WHERE tutorialId = :tutorialId LIMIT 1")
    suspend fun getTutorialProgressSync(tutorialId: String): TutorialProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTutorialProgress(progress: TutorialProgressEntity)

    @Query("DELETE FROM tutorial_progress")
    suspend fun resetAllTutorials()

    // --- Feedback & Problem Reports ---
    @Query("SELECT * FROM support_feedback ORDER BY timestamp DESC")
    fun getAllFeedback(): Flow<List<FeedbackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFeedback(feedback: FeedbackEntity): Long

    @Update
    suspend fun updateFeedback(feedback: FeedbackEntity)

    @Query("SELECT * FROM problem_reports ORDER BY timestamp DESC")
    fun getAllProblemReports(): Flow<List<ProblemReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProblemReport(report: ProblemReportEntity): Long

    @Update
    suspend fun updateProblemReport(report: ProblemReportEntity)

    // --- Print Jobs ---
    @Query("SELECT * FROM print_jobs ORDER BY timestamp DESC LIMIT 50")
    fun getRecentPrintJobs(): Flow<List<PrintJobEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPrintJob(job: PrintJobEntity): Long

    @Update
    suspend fun updatePrintJob(job: PrintJobEntity)
}
