package com.feederadicator

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.remote.RuleUpdateScheduler
import com.feederadicator.data.worker.ScheduleCheckWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Application entry point. Hilt dependency graph root.
 *
 * Bootstraps WorkManager with Hilt's worker factory, enqueues the periodic [ScheduleCheckWorker],
 * and synchronizes the opt-in remote rule update schedule (M10).
 */
@HiltAndroidApp
class FeedEradicatorApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var appPreferences: AppPreferencesStore
    @Inject lateinit var ruleUpdateScheduler: RuleUpdateScheduler

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        enqueueScheduleChecker()
        syncRuleUpdaterSchedule()
    }

    // -------------------------------------------------------------------------
    // WorkManager
    // -------------------------------------------------------------------------

    private fun enqueueScheduleChecker() {
        val request = PeriodicWorkRequestBuilder<ScheduleCheckWorker>(
            repeatInterval = 15,
            repeatIntervalTimeUnit = TimeUnit.MINUTES,
        ).addTag(ScheduleCheckWorker.WORK_NAME).build()

        WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            ScheduleCheckWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,  // Don't reset if already running
            request,
        )
    }

    private fun syncRuleUpdaterSchedule() {
        appScope.launch {
            val enabled = appPreferences.isRemoteRuleUpdatesEnabled.first()
            ruleUpdateScheduler.syncPeriodicSchedule(enabled)
        }
    }
}
