package com.feederadicator.strict

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.StrictModeEvaluator
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Business-logic entry point for strict mode (M7).
 *
 * Responsibilities:
 *  - Enable strict mode: validate the new PIN and store salt+hash.
 *  - Disable strict mode: verify PIN, schedule a delayed-disable alarm (if delay > 0),
 *    or disable immediately (if delay == 0).
 *  - Cancel pending delayed-disable: cancel alarm and clear requestedAt.
 *  - On alarm fires: disable strict mode and clear DataStore state.
 *
 * All DataStore writes happen on the caller's coroutine context (suspend fns).
 */
@Singleton
class StrictModeManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferencesStore,
) {

    // ── Enable ────────────────────────────────────────────────────────────────

    /**
     * Enables strict mode with [pin] as the gate PIN.
     *
     * @param pin 4-8 digit PIN string (UI should validate length).
     * @return [StrictModeResult.Enabled] on success; [StrictModeResult.WeakPin] if
     *   the PIN is blank or fewer than 4 characters.
     */
    suspend fun enableStrictMode(pin: String): StrictModeResult {
        if (pin.length < 4) return StrictModeResult.WeakPin
        val salt = StrictModeEvaluator.generateSalt()
        val hash = StrictModeEvaluator.hashPin(pin, salt)
        appPreferences.setStrictPin(salt, hash)
        appPreferences.setStrictModeEnabled(true)
        return StrictModeResult.Enabled
    }

    // ── Disable (with optional delay) ─────────────────────────────────────────

    /**
     * Initiates a request to disable strict mode after verifying [pin].
     *
     * - If the PIN is wrong: returns [StrictModeResult.WrongPin].
     * - If delay == 0: disables strict mode immediately; returns [StrictModeResult.Disabled].
     * - If delay > 0: records `requestedAtMs`, schedules an exact alarm, returns
     *   [StrictModeResult.DelayStarted] with the remaining milliseconds.
     */
    suspend fun requestDisable(pin: String): StrictModeResult {
        val salt = appPreferences.strictPinSalt.first()
        val hash = appPreferences.strictPinHash.first()
        if (!StrictModeEvaluator.checkPin(pin, salt, hash)) return StrictModeResult.WrongPin

        val delayMin = appPreferences.strictDisableDelayMinutes.first()
        return if (delayMin == 0) {
            disableNow()
            StrictModeResult.Disabled
        } else {
            val nowMs = System.currentTimeMillis()
            appPreferences.setStrictDisableRequestedAt(nowMs)
            scheduleDisableAlarm(nowMs + delayMin * 60_000L)
            StrictModeResult.DelayStarted(remainingMs = delayMin * 60_000L)
        }
    }

    /**
     * Cancels a pending delayed-disable. Only valid if a delay is in progress.
     * Requires the user to re-enter their PIN to initiate again.
     */
    suspend fun cancelDelayedDisable() {
        cancelDisableAlarm()
        appPreferences.setStrictDisableRequestedAt(0L)
    }

    /**
     * Called by [StrictDisableAlarmReceiver] when the delay has fully elapsed.
     * Disables strict mode, clears PIN, and clears the pending request.
     */
    suspend fun onDisableAlarmFired() {
        disableNow()
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private suspend fun disableNow() {
        appPreferences.setStrictModeEnabled(false)
        appPreferences.clearStrictPin()
        appPreferences.setStrictDisableRequestedAt(0L)
        cancelDisableAlarm()
    }

    private fun scheduleDisableAlarm(triggerAtMs: Long) {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_STRICT,
            Intent(context, StrictDisableAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, intent)
            } else {
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMs, intent)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, intent)
        }
    }

    private fun cancelDisableAlarm() {
        val alarmManager = context.getSystemService(AlarmManager::class.java) ?: return
        val intent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_STRICT,
            Intent(context, StrictDisableAlarmReceiver::class.java),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(intent)
        intent.cancel()
    }

    companion object {
        private const val REQUEST_CODE_STRICT = 2001
    }
}

/** Sealed result type for [StrictModeManager] operations. */
sealed interface StrictModeResult {
    /** Strict mode was successfully enabled. */
    data object Enabled : StrictModeResult

    /** Strict mode was disabled (immediately, delay=0 or alarm fired). */
    data object Disabled : StrictModeResult

    /**
     * Delayed-disable countdown has started.
     * @param remainingMs Milliseconds remaining until blocking turns off.
     */
    data class DelayStarted(val remainingMs: Long) : StrictModeResult

    /** Entered PIN did not match the stored hash. */
    data object WrongPin : StrictModeResult

    /** PIN was blank or fewer than 4 digits. */
    data object WeakPin : StrictModeResult
}
