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
import kotlinx.coroutines.flow.first
import java.util.Calendar
import java.util.concurrent.TimeUnit

class DailyAutomationWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as MrYouTubeAutoApp).container
        val prefs = container.preferences
        val settings = prefs.settingsFlow.first()

        // Process any due scheduled Auto Clips from clip_queue
        runCatching { container.autoClipsEngine.processDueScheduledClips() }

        // Execute Random Niche Viral Clipper if enabled
        if (settings.randomAutoPilotEnabled) {
            runCatching { container.autoClipsEngine.runRandomViralClipCycle() }
        }

        // Enforce campaign duration limit automatically when user set N days
        if (settings.isCampaignComplete()) {
            if (!settings.randomAutoPilotEnabled) {
                cancelDaily(applicationContext)
                prefs.setAutomationEnabled(false, 0L)
            }
            PipelineNotifier.showResult(
                applicationContext,
                "Campaign Complete (${settings.campaignDays}/${settings.campaignDays} days)",
                "Your scheduled auto-upload campaign finished cleanly!",
            )
            return Result.success()
        }

        val isManualTrigger = inputData.getBoolean(KEY_MANUAL_TRIGGER, false)
        if (!isManualTrigger && !settings.automationEnabled) {
            return Result.success()
        }
        if (!settings.nicheConfigured) {
            return Result.success()
        }

        val resumeCheckpoint = inputData.getBoolean(KEY_RESUME_CHECKPOINT, false)
        val result = container.orchestrator.runFullPipeline(resumeFromCheckpoint = resumeCheckpoint)
        return when (result) {
            is OrchestratorResult.Success -> {
                val doneCount = prefs.incrementCampaignRunsCompleted()
                if (settings.campaignDays > 0 && doneCount >= settings.campaignDays) {
                    if (!settings.randomAutoPilotEnabled) {
                        cancelDaily(applicationContext)
                        prefs.setAutomationEnabled(false, 0L)
                    }
                    PipelineNotifier.showResult(
                        applicationContext,
                        "Campaign Complete!",
                        "Finished all ${settings.campaignDays} scheduled daily uploads (${result.title}).",
                    )
                }
                Result.success()
            }
            is OrchestratorResult.Cancelled -> Result.success()
            is OrchestratorResult.NicheNotConfigured -> Result.success()
            is OrchestratorResult.BridgeOffline -> Result.retry()
            is OrchestratorResult.Failure -> Result.retry()
        }
    }

    companion object {
        private const val DAILY_WORK_NAME = "mr_youtube_auto_daily_pipeline"
        private const val MANUAL_WORK_NAME = "mr_youtube_auto_manual_pipeline"
        private const val KEY_RESUME_CHECKPOINT = "resume_checkpoint"
        private const val KEY_MANUAL_TRIGGER = "manual_trigger"

        fun scheduleDaily(
            context: Context,
            hour: Int,
            minute: Int,
            startDateMillis: Long = 0L,
        ): Long {
            val nextMillis = computeNextRunMillis(hour, minute, startDateMillis)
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
                .setInputData(
                    workDataOf(
                        KEY_RESUME_CHECKPOINT to resumeCheckpoint,
                        KEY_MANUAL_TRIGGER to true,
                    ),
                )
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                MANUAL_WORK_NAME,
                ExistingWorkPolicy.REPLACE,
                request,
            )
        }

        fun computeNextRunMillis(
            hour: Int,
            minute: Int,
            startDateMillis: Long = 0L,
            nowMillis: Long = System.currentTimeMillis(),
        ): Long {
            val now = Calendar.getInstance().apply { timeInMillis = nowMillis }
            val target = Calendar.getInstance().apply {
                timeInMillis = if (startDateMillis > 0L) startDateMillis else nowMillis
                set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
                set(Calendar.MINUTE, minute.coerceIn(0, 59))
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
                while (!after(now)) {
                    add(Calendar.DAY_OF_YEAR, 1)
                }
            }
            return target.timeInMillis
        }
    }
}
