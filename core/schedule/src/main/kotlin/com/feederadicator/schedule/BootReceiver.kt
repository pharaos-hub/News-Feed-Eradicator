package com.feederadicator.schedule

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * Restores WorkManager schedules after device reboot.
 * Fully implemented in Milestone 5.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Log.i("BootReceiver", "Boot completed — schedule restore (TODO: Milestone 5)")
            // TODO(Milestone 5): re-enqueue ScheduleWorker jobs via WorkManager
        }
    }
}
