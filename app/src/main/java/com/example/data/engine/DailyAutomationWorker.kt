package com.example.data.engine

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MrYouTubeAutoApp
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DailyAutomationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as MrYouTubeAutoApp).container
        val resumeCheckpoint = inputData.getBoolean(KEY_RESUME_CHECKPOINT, false)
        val result = container.orchestrator.runFullPipeline(resumeFromCheckpoint = resumeCheckpoint)
        return when (result) {
            is OrchestratorResult.Success -> Result.success()
            is OrchestratorResult.Cancelled -> Result.success()
            is OrchestratorResult.NicheNotConfigured -> Result.failure()
            is OrchestratorResult.BridgeOffline -> Result.retry()
            is OrchestratorResult.Failure -> Result.retry()
        }
    }

    companion object {
        private const val DAILY_WORK_NAME = "mr_youtube_auto_daily_pipeline"
        private const val MANUAL_WORK_NAME = "mr_youtube_auto_manual_pipeline"
        private const val KEY_RESUME_CHECKPOINT = "resume_checkpoint"

        fun scheduleDaily(context: Context, hour: Int, minute: Int): Long {
            val nextMillis = computeNextRunMillis(hour, minute)
            val delayMillis = (nextMillis - System.currentTimeMillis()).coerceAtLeast(60_000L)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresStorageNotLow(true)
                .build()

            val request = PeriodicWorkRequestBuilder<DailyAutomationWorker>(24, TimeUnit.HOURS)
                .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
                .setConstraints(constraints)
                .build()

            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                DAILY_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request,
            )
            return nextMillis
        }

        fun cancelDaily(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(DAILY_WORK_NAME)
        }

        fun triggerImmediateRun(context: Context, resumeCheckpoint: Boolean = false) {
            val request = OneTimeWorkRequestBuilder<DailyAutomationWorker>()
                .setInputData(workDataOf(KEY_RESUME_CHECKPOINT to resumeCheckpoint))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                MANUAL_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun computeNextRunMillis(hour: Int, minute: Int): Long {
            val now = Calendar.getInstance()
            val target = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, hour)
                set(Calendar.MINUTE, minute)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                if (!after(now)) add(Calendar.DAY_OF_YEAR, 1)
            }
            return target.timeInMillis
        }
    }
}
