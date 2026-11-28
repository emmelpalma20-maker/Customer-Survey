package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SurveyDao {
    @Query(
        "SELECT * FROM survey_records WHERE branch = :branch AND transactionDate = :transactionDate AND shift = :shift LIMIT 1"
    )
    fun observeRecord(
        branch: String,
        transactionDate: String,
        shift: String
    ): Flow<SurveyEntity?>

    @Query("SELECT * FROM survey_records WHERE id = :id LIMIT 1")
    suspend fun getRecordById(id: String): SurveyEntity?

    @Query(
        "SELECT * FROM survey_records WHERE branch = :branch AND transactionDate = :transactionDate"
    )
    fun observeRecordsForBranchAndDate(
        branch: String,
        transactionDate: String
    ): Flow<List<SurveyEntity>>

    @Query("SELECT * FROM survey_records ORDER BY lastModifiedAt DESC")
    fun observeAllRecords(): Flow<List<SurveyEntity>>

    @Query("SELECT * FROM survey_records WHERE isSynced = 0 ORDER BY lastModifiedAt ASC")
    suspend fun getUnsyncedRecords(): List<SurveyEntity>

    @Query("SELECT COUNT(*) FROM survey_records WHERE isSynced = 0")
    fun observeUnsyncedCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecord(record: SurveyEntity)

    @Query(
        "UPDATE survey_records SET isSynced = 1, lastSyncedAt = :syncedAt, lastSyncError = NULL WHERE id = :id"
    )
    suspend fun markSynced(id: String, syncedAt: Long)

    @Query(
        "UPDATE survey_records SET isSynced = 0, lastSyncError = :error WHERE id = :id"
    )
    suspend fun markSyncError(id: String, error: String?)

    @Query("DELETE FROM survey_records WHERE id = :id")
    suspend fun deleteRecordById(id: String)
}
