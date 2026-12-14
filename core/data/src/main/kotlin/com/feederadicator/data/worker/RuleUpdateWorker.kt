package com.feederadicator.data.worker

import android.content.Context
import android.util.Log
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.remote.RuleManifestFetcher
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.flow.first

/**
 * WorkManager worker that fetches the remote rule manifest and updates the local cache
 * for any stale rules.
 *
 * Scheduled periodic runs respect the opt-in [AppPreferencesStore.isRemoteRuleUpdatesEnabled]
 * preference; manual checks triggered from Settings pass [KEY_MANUAL_TRIGGER] = `true`.
 */
@HiltWorker
class RuleUpdateWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val fetcher: RuleManifestFetcher,
    private val prefs: AppPreferencesStore,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val isManual = inputData.getBoolean(KEY_MANUAL_TRIGGER, false)
        val isOptedIn = prefs.isRemoteRuleUpdatesEnabled.first()
        if (!isManual && !isOptedIn) {
            Log.d(TAG, "Remote rule updates opted out — skipping background fetch")
            return Result.success()
        }

        Log.d(TAG, "Starting remote rule update check")
        return when (val result = fetcher.fetchAndCache()) {
            is RuleManifestFetcher.FetchResult.Success -> {
                prefs.setRulesLastUpdatedMs(System.currentTimeMillis())
                Log.i(TAG, "Rule update complete — ${result.updatedCount} rule(s) refreshed")
                Result.success()
            }
            is RuleManifestFetcher.FetchResult.Failure -> {
                Log.w(TAG, "Rule update failed: ${result.reason}")
                if (result.reason.startsWith("Network")) Result.retry()
                else Result.failure()
            }
        }
    }

    companion object {
        const val WORK_NAME = "feed_eradicator_rule_update"
        const val KEY_MANUAL_TRIGGER = "manual_trigger"
        private const val TAG = "RuleUpdateWorker"
    }
}
