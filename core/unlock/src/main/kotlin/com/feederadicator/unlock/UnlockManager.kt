package com.feederadicator.unlock

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.UnlockEvaluator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Central coordinator for the temporary-unlock feature.
 *
 * Responsibilities:
 * 1. Validate a requested unlock against the daily cap.
 * 2. Reset the daily counter if the date has rolled over.
 * 3. Write `unlockExpiresAt` to [AppPreferencesStore] (gates [RuleRepository.unlockGate]).
 * 4. Schedule an exact [AlarmManager] alarm that fires [UnlockAlarmReceiver] when the unlock
 *    expires, which clears `unlockExpiresAt` → overlay re-appears.
 *
 * All public methods are `suspend` and must be called from a coroutine.
 */
@Singleton
class UnlockManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferencesStore,
) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val dateFormatter = DateTimeFormatter.ISO_LOCAL_DATE

    // ── Public API ────────────────────────────────────────────────────────────

    /**
     * Attempts to grant a temporary unlock of [durationMinutes] minutes.
     *
     * @return [UnlockResult] describing the outcome.
     */
    suspend fun requestUnlock(durationMinutes: Int): UnlockResult {
        require(durationMinutes in ALLOWED_DURATIONS) {
            "durationMinutes must be one of $ALLOWED_DURATIONS"
        }

        maybeResetDailyCounter()

        val cap      = appPreferences.dailyCapMinutes.first()
        val used     = appPreferences.dailyUnlockMinutesUsed.first()
        val newUsed  = UnlockEvaluator.computeNewUsed(used, durationMinutes, cap)
            ?: return UnlockResult.DeniedCapReached(capMinutes = cap, usedMinutes = used)

        val expiresAt = System.currentTimeMillis() + durationMinutes * 60_000L
        appPreferences.setUnlockExpiresAt(expiresAt)
        appPreferences.setDailyUnlockMinutesUsed(newUsed)

        scheduleExpiryAlarm(expiresAt)
        Log.i(TAG, "Unlock granted: ${durationMinutes}m, expires at $expiresAt, used today: ${newUsed}m")
        return UnlockResult.Granted(durationMinutes = durationMinutes, expiresAtMs = expiresAt)
    }

    /**
     * Cancels any active unlock immediately (e.g. user changes their mind).
     */
    suspend fun cancelUnlock() {
        appPreferences.setUnlockExpiresAt(null)
        cancelExpiryAlarm()
        Log.i(TAG, "Unlock cancelled")
    }

    /**
     * Called by [UnlockAlarmReceiver] when the alarm fires. Clears the expiry flag so
     * [com.feederadicator.data.repository.RuleRepository.unlockGate] reopens and the overlay reappears.
     */
    suspend fun onUnlockExpired() {
        appPreferences.setUnlockExpiresAt(null)
        Log.i(TAG, "Unlock expired — blocking resumed")
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private suspend fun maybeResetDailyCounter() {
        val today = LocalDate.now().format(dateFormatter)
        val lastReset = appPreferences.lastUnlockResetDate.first()
        if (lastReset != today) {
            appPreferences.setDailyUnlockMinutesUsed(0)
            appPreferences.setLastUnlockResetDate(today)
            Log.d(TAG, "Daily unlock counter reset for $today")
        }
    }

    private fun scheduleExpiryAlarm(expiresAtMs: Long) {
        val intent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            Intent(context, UnlockAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && alarmManager.canScheduleExactAlarms()) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, expiresAtMs, intent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, expiresAtMs, intent)
        }
    }

    private fun cancelExpiryAlarm() {
        val intent = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            Intent(context, UnlockAlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(intent)
    }

    companion object {
        private const val TAG = "UnlockManager"
        private const val ALARM_REQUEST_CODE = 0x556E6C6B
        val ALLOWED_DURATIONS = listOf(5, 10, 15)
    }
}

/** Sealed result type for [UnlockManager.requestUnlock]. */
sealed interface UnlockResult {
    data class Granted(val durationMinutes: Int, val expiresAtMs: Long) : UnlockResult
    data class DeniedCapReached(val capMinutes: Int, val usedMinutes: Int) : UnlockResult
}
