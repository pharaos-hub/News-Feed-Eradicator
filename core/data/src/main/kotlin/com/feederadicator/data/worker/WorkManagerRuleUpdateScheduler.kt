package com.feederadicator.data.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.feederadicator.data.remote.RuleUpdateScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WorkManager-backed implementation of [RuleUpdateScheduler].
 */
@Singleton
class WorkManagerRuleUpdateScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : RuleUpdateScheduler {

    override fun triggerImmediateUpdate() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val input = Data.Builder()
            .putBoolean(RuleUpdateWorker.KEY_MANUAL_TRIGGER, true)
            .build()

        val request = OneTimeWorkRequestBuilder<RuleUpdateWorker>()
            .setConstraints(constraints)
            .setInputData(input)
            .addTag(RuleUpdateWorker.WORK_NAME)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "${RuleUpdateWorker.WORK_NAME}_manual",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    override fun syncPeriodicSchedule(enabled: Boolean) {
        val workManager = WorkManager.getInstance(context)
        if (!enabled) {
            workManager.cancelUniqueWork(RuleUpdateWorker.WORK_NAME)
            return
        }

        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = PeriodicWorkRequestBuilder<RuleUpdateWorker>(
            repeatInterval = 1,
            repeatIntervalTimeUnit = TimeUnit.DAYS,
        )
            .setConstraints(constraints)
            .addTag(RuleUpdateWorker.WORK_NAME)
            .build()

        workManager.enqueueUniquePeriodicWork(
            RuleUpdateWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }
}
