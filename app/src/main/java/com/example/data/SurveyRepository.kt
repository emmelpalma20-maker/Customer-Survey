package com.example.data

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.local.EndpointPreferences
import com.example.data.local.SurveyDao
import com.example.data.local.SurveyEntity
import com.example.data.remote.GoogleSheetsApiService
import com.example.data.remote.GoogleSheetsClient
import com.example.data.remote.toSyncPayload
import com.example.model.Branch
import com.example.model.Shift
import com.example.sync.SurveySyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.concurrent.TimeUnit

sealed interface SyncOutcome {
    data class Success(
        val syncedCount: Int,
        val message: String
    ) : SyncOutcome

    data class Failure(
        val errorMessage: String,
        val isRetryable: Boolean = true
    ) : SyncOutcome
}

class SurveyRepository(
    private val context: Context,
    private val surveyDao: SurveyDao,
    private val endpointPreferences: EndpointPreferences,
    private val apiService: GoogleSheetsApiService
) {
    val endpointUrlsFlow: Flow<Map<Branch, String>> = endpointPreferences.endpointUrlsFlow
    val allRecordsFlow: Flow<List<SurveyEntity>> = surveyDao.observeAllRecords()
    val unsyncedCountFlow: Flow<Int> = surveyDao.observeUnsyncedCount()

    fun observeRecord(branch: Branch, date: String, shift: Shift): Flow<SurveyEntity?> =
        surveyDao.observeRecord(branch.displayName, date, shift.label)

    fun observeRecordsForBranchAndDate(branch: Branch, date: String): Flow<List<SurveyEntity>> =
        surveyDao.observeRecordsForBranchAndDate(branch.displayName, date)

    suspend fun ensureRecordExists(branch: Branch, date: String, shift: Shift): SurveyEntity {
        val id = SurveyEntity.buildId(branch.displayName, date, shift.label)
        val existing = surveyDao.getRecordById(id)
        if (existing != null) return existing
        val created = SurveyEntity.createEmpty(branch, date, shift)
        surveyDao.upsertRecord(created)
        return created
    }

    suspend fun saveLocally(record: SurveyEntity, scheduleAutoSync: Boolean = true) {
        val updated = record.copy(
            isSynced = false,
            lastModifiedAt = System.currentTimeMillis(),
            lastSyncError = null
        )
        surveyDao.upsertRecord(updated)
        if (scheduleAutoSync) {
            enqueueBackgroundSync()
        }
    }

    suspend fun saveEndpointOverrides(overrides: Map<Branch, String>) {
        endpointPreferences.saveEndpoints(overrides)
    }

    suspend fun resetEndpointDefaults() {
        endpointPreferences.resetToDefaults()
    }

    suspend fun deleteRecord(recordId: String) {
        surveyDao.deleteRecordById(recordId)
    }

    fun enqueueBackgroundSync(specificRecordId: String? = null) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val requestBuilder = OneTimeWorkRequestBuilder<SurveySyncWorker>()
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                30,
                TimeUnit.SECONDS
            )

        if (!specificRecordId.isNullOrBlank()) {
            requestBuilder.setInputData(
                workDataOf(SurveySyncWorker.KEY_RECORD_ID to specificRecordId)
            )
        }

        WorkManager.getInstance(context).enqueueUniqueWork(
            SurveySyncWorker.UNIQUE_WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            requestBuilder.build()
        )
    }

    suspend fun syncSingleRecord(recordId: String): SyncOutcome = withContext(Dispatchers.IO) {
        val record = surveyDao.getRecordById(recordId)
            ?: return@withContext SyncOutcome.Failure("Record not found locally.", isRetryable = false)
        syncRecordInternal(record)
    }

    suspend fun syncAllUnsynced(): SyncOutcome = withContext(Dispatchers.IO) {
        val pending = surveyDao.getUnsyncedRecords()
        if (pending.isEmpty()) {
            return@withContext SyncOutcome.Success(0, "All records are already synced.")
        }

        var syncedCount = 0
        var lastError: String? = null
        var anyRetryable = false

        for (record in pending) {
            when (val result = syncRecordInternal(record)) {
                is SyncOutcome.Success -> syncedCount++
                is SyncOutcome.Failure -> {
                    lastError = result.errorMessage
                    if (result.isRetryable) anyRetryable = true
                }
            }
        }

        if (lastError == null) {
            SyncOutcome.Success(
                syncedCount = syncedCount,
                message = "Synced $syncedCount shift record${if (syncedCount == 1) "" else "s"} to Google Sheets."
            )
        } else if (syncedCount > 0) {
            SyncOutcome.Failure(
                errorMessage = "Synced $syncedCount of ${pending.size}. Last error: $lastError",
                isRetryable = anyRetryable
            )
        } else {
            SyncOutcome.Failure(errorMessage = lastError, isRetryable = anyRetryable)
        }
    }

    private suspend fun syncRecordInternal(record: SurveyEntity): SyncOutcome {
        val branch = Branch.fromDisplayName(record.branch)
        val endpointUrl = endpointPreferences.getEndpointUrl(branch)
        if (!EndpointPreferences.isValidEndpointUrl(endpointUrl)) {
            val msg = "Invalid Web App URL for ${branch.displayName}."
            surveyDao.markSyncError(record.id, msg)
            return SyncOutcome.Failure(msg, isRetryable = false)
        }

        return try {
            val response = apiService.postSurveyData(
                webAppUrl = endpointUrl,
                payload = record.toSyncPayload()
            )
            val rawBody = response.body()?.string() ?: response.errorBody()?.string().orEmpty()

            if (!response.isSuccessful) {
                val msg = "HTTP ${response.code()} while syncing ${branch.displayName}."
                surveyDao.markSyncError(record.id, msg)
                return SyncOutcome.Failure(msg, isRetryable = response.code() >= 500)
            }

            val trimmedBody = rawBody.trim()
            if (trimmedBody.startsWith("<!DOCTYPE", ignoreCase = true) ||
                trimmedBody.startsWith("<html", ignoreCase = true)
            ) {
                val msg = "Apps Script returned HTML instead of JSON. Check Web App access is set to 'Anyone'."
                surveyDao.markSyncError(record.id, msg)
                return SyncOutcome.Failure(msg, isRetryable = false)
            }

            val parsed = GoogleSheetsClient.parseResponse(trimmedBody)
            if (parsed != null && parsed.status.equals("error", ignoreCase = true)) {
                val msg = parsed.message ?: "Apps Script reported an error."
                surveyDao.markSyncError(record.id, msg)
                return SyncOutcome.Failure(msg, isRetryable = false)
            }

            surveyDao.markSynced(record.id, System.currentTimeMillis())
            val tabInfo = if (parsed?.createdNewTab == true) {
                "Created new tab '${parsed.sheetName ?: record.transactionDate}' & synced."
            } else {
                parsed?.message ?: "Synced ${record.shift} shift to '${record.transactionDate}'."
            }
            SyncOutcome.Success(1, tabInfo)
        } catch (io: IOException) {
            val msg = "Network unavailable: ${io.localizedMessage ?: "saved locally"}."
            surveyDao.markSyncError(record.id, msg)
            SyncOutcome.Failure(msg, isRetryable = true)
        } catch (ex: Exception) {
            val msg = ex.localizedMessage ?: "Unexpected sync error."
            surveyDao.markSyncError(record.id, msg)
            SyncOutcome.Failure(msg, isRetryable = true)
        }
    }
}
