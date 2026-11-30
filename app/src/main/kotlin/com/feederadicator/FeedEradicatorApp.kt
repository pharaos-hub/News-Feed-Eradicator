package com.feederadicator

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.feederadicator.data.worker.ScheduleCheckWorker
import dagger.hilt.android.HiltAndroidApp
import java.util.concurrent.TimeUnit
import javax.inject.Inject

/**
 * Application entry point. Hilt dependency graph root.
 *
 * Also bootstraps WorkManager with Hilt's worker factory (required for [HiltWorker]-annotated
 * workers) and enqueues the periodic [ScheduleCheckWorker].
 */
@HiltAndroidApp
class FeedEradicatorApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        enqueueScheduleChecker()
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
}
