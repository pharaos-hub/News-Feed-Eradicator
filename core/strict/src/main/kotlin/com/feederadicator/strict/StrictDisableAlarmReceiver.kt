package com.feederadicator.strict

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Receives the AlarmManager broadcast when the strict-mode delayed-disable timer expires.
 *
 * Uses [goAsync] to keep the receiver alive while the coroutine runs and then calls
 * [StrictModeManager.onDisableAlarmFired] which clears DataStore state.
 */
@AndroidEntryPoint
class StrictDisableAlarmReceiver : BroadcastReceiver() {

    @Inject
    lateinit var strictModeManager: StrictModeManager

    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO + SupervisorJob()).launch {
            try {
                strictModeManager.onDisableAlarmFired()
            } finally {
                pendingResult.finish()
            }
        }
    }
}
