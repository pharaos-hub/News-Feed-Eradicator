package com.feederadicator.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.feederadicator.rules.ScheduleEvaluator
import com.feederadicator.data.prefs.AppPreferencesStore
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime

/**
 * Periodic WorkManager job that evaluates whether the current time falls within any of the
 * user's configured schedule windows, then writes the result to [AppPreferencesStore].
 *
 * [com.feederadicator.data.repository.RuleRepository] reads
 * [AppPreferencesStore.isScheduleCurrentlyActive] via its `scheduleGate` flow — no need
 * for the accessibility service to call [ScheduleEvaluator] directly.
 *
 * **Schedule:** enqueued as a 15-minute periodic task from [com.feederadicator.FeedEradicatorApp].
 * WorkManager honours Doze/battery restrictions; a 15-minute interval means blocking may
 * lag by up to 15 minutes at window boundaries — acceptable for this use case.
 *
 * **Re-entrancy:** safe to run concurrently; the DataStore `edit` is atomic.
 */
@HiltWorker
class ScheduleCheckWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted params: WorkerParameters,
    private val appPreferences: AppPreferencesStore,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val scheduleEnabled = appPreferences.isScheduleEnabled.first()
        if (!scheduleEnabled) {
            // No schedule active — ensure the flag is set to true so rules are not gated.
            appPreferences.setScheduleCurrentlyActive(true)
            return Result.success()
        }

        val windows = appPreferences.scheduleWindows.first()
        val now = LocalDateTime.now()
        val active = ScheduleEvaluator.isBlockingActive(windows, now)
        appPreferences.setScheduleCurrentlyActive(active)
        return Result.success()
    }

    companion object {
        /** Unique WorkManager task tag — used to enqueue and cancel the periodic job. */
        const val WORK_NAME = "schedule_check_periodic"
    }
}
