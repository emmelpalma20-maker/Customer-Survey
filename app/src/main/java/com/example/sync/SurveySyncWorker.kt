package com.example.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.CustomerSurveyApplication
import com.example.data.SyncOutcome

class SurveySyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? CustomerSurveyApplication
            ?: return Result.failure()
        val repository = app.surveyRepository
        val recordId = inputData.getString(KEY_RECORD_ID)

        val outcome = if (!recordId.isNullOrBlank()) {
            repository.syncSingleRecord(recordId)
        } else {
            repository.syncAllUnsynced()
        }

        return when (outcome) {
            is SyncOutcome.Success -> Result.success()
            is SyncOutcome.Failure -> {
                if (outcome.isRetryable && runAttemptCount < MAX_RETRIES) {
                    Result.retry()
                } else {
                    Result.failure()
                }
            }
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "customer_survey_sheets_sync"
        const val KEY_RECORD_ID = "record_id"
        private const val MAX_RETRIES = 4
    }
}
