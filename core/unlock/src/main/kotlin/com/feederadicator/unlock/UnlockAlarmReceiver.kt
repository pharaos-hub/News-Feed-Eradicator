package com.feederadicator.unlock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * [BroadcastReceiver] that fires when an unlock's [AlarmManager] alarm expires.
 *
 * Calls [UnlockManager.onUnlockExpired] to clear the `unlockExpiresAt` flag in DataStore,
 * which causes [com.feederadicator.data.repository.RuleRepository.unlockGate] to reopen
 * → blocking resumes → the overlay reappears.
 *
 * Uses `goAsync()` to keep the receiver alive long enough for the coroutine to complete.
 * The [CoroutineScope] is cancelled when the pending result finishes.
 */
@AndroidEntryPoint
class UnlockAlarmReceiver : BroadcastReceiver() {

    @Inject lateinit var unlockManager: UnlockManager

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Unlock alarm fired — expiring unlock")
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                unlockManager.onUnlockExpired()
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "UnlockAlarmReceiver"
    }
}
