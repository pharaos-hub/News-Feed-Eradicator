package com.feederadicator.data.prefs

import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.ScheduleWindow
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over the app's persistent preferences store.
 *
 * Keeping this as an interface allows feature-module ViewModels to be tested with a simple
 * in-memory fake without touching Android APIs.
 */
interface AppPreferencesStore {

    /** Whether the global feed-blocking switch is on. Default: `true`. */
    val isGlobalBlockingEnabled: Flow<Boolean>

    /**
     * Set of package names the user has explicitly enabled for blocking.
     * Defaults to [com.feederadicator.rules.SupportedApps.DEFAULT_ENABLED_PACKAGES].
     */
    val enabledPackages: Flow<Set<String>>

    /**
     * Optional user-supplied custom message. When non-null, replaces the rotating
     * quote list on the overlay screen. Default: `null`.
     */
    val customMessage: Flow<String?>

    /** Whether the user has completed the onboarding flow. Default: `false`. */
    val isOnboardingCompleted: Flow<Boolean>

    /**
     * Per-app enabled [BlockTarget]s. Key: package name. Value: enabled targets.
     * Default for any app: all [BlockTarget] values except [BlockTarget.ALL].
     */
    val enabledTargetsPerApp: Flow<Map<String, Set<BlockTarget>>>

    // ── Schedule (M5) ────────────────────────────────────────────────────────

    /** Whether the schedule feature is enabled. Default: `false`. */
    val isScheduleEnabled: Flow<Boolean>

    /** The user's configured schedule windows. Default: `[]`. */
    val scheduleWindows: Flow<List<ScheduleWindow>>

    /**
     * Computed by [com.feederadicator.data.worker.ScheduleCheckWorker]. `true` when inside
     * a window. Default: `true`.
     */
    val isScheduleCurrentlyActive: Flow<Boolean>

    // ── Temporary unlock (M6) ────────────────────────────────────────────────

    /**
     * Epoch millisecond at which the current temporary unlock expires, or `null` if no unlock
     * is active. Written by [com.feederadicator.unlock.UnlockManager]. Default: `null`.
     */
    val unlockExpiresAtMs: Flow<Long?>

    /**
     * Total unlock minutes consumed today. Reset at midnight by [com.feederadicator.unlock.UnlockManager].
     * Default: `0`.
     */
    val dailyUnlockMinutesUsed: Flow<Int>

    /**
     * User's daily unlock cap in minutes. `0` means unlimited. Default: `60`.
     */
    val dailyCapMinutes: Flow<Int>

    /**
     * ISO date string (yyyy-MM-dd) of the last day the daily counter was reset.
     * Used to detect day roll-over. Default: `""`.
     */
    val lastUnlockResetDate: Flow<String>

    /**
     * Whether strict friction mode is enabled for unlocks.
     * `false` = countdown (3-sec delay); `true` = typed phrase. Default: `false`.
     */
    val isTypedPhraseRequired: Flow<Boolean>

    // ── Writes ────────────────────────────────────────────────────────────────

    suspend fun setGlobalBlockingEnabled(enabled: Boolean)
    suspend fun setAppEnabled(packageName: String, enabled: Boolean)
    suspend fun setCustomMessage(message: String?)
    suspend fun markOnboardingCompleted()
    suspend fun setTargetEnabled(appPackage: String, target: BlockTarget, enabled: Boolean)

    // Schedule writes
    suspend fun setScheduleEnabled(enabled: Boolean)
    suspend fun addScheduleWindow(window: ScheduleWindow)
    suspend fun removeScheduleWindow(id: String)
    suspend fun updateScheduleWindow(window: ScheduleWindow)
    suspend fun setScheduleCurrentlyActive(active: Boolean)

    // Unlock writes (M6)
    suspend fun setUnlockExpiresAt(expiresAtMs: Long?)
    suspend fun setDailyUnlockMinutesUsed(minutes: Int)
    suspend fun setDailyCapMinutes(minutes: Int)
    suspend fun setLastUnlockResetDate(date: String)
    suspend fun setTypedPhraseRequired(required: Boolean)

    // ── Strict mode (M7) ────────────────────────────────────────────────────

    /**
     * Whether strict mode is active. When `true`, the global-block toggle and settings
     * require PIN verification before taking effect. Default: `false`.
     */
    val isStrictModeEnabled: Flow<Boolean>

    /**
     * Salt for the strict-mode PIN (UUID string). Empty when no PIN has been set.
     * Default: `""`.
     */
    val strictPinSalt: Flow<String>

    /**
     * SHA-256 hash of `"$salt:$pin"`. Empty when no PIN has been set. Default: `""`.
     */
    val strictPinHash: Flow<String>

    /**
     * Minutes to wait after PIN entry before blocking actually turns off. 0 = instant.
     * Default: [com.feederadicator.rules.StrictModeEvaluator.DEFAULT_DISABLE_DELAY_MINUTES].
     */
    val strictDisableDelayMinutes: Flow<Int>

    /**
     * Epoch ms at which a delayed-disable was requested (after correct PIN entry).
     * `0L` means no request is pending. Default: `0L`.
     */
    val strictDisableRequestedAtMs: Flow<Long>

    // Strict mode writes (M7)
    suspend fun setStrictModeEnabled(enabled: Boolean)
    suspend fun setStrictPin(salt: String, hash: String)
    suspend fun clearStrictPin()
    suspend fun setStrictDisableDelayMinutes(minutes: Int)
    suspend fun setStrictDisableRequestedAt(requestedAtMs: Long)

    // ── Remote rule updates (M10) ────────────────────────────────────────────

    /**
     * Whether daily background remote rule updates are opted in.
     * Default: `false` (no network requests unless explicitly enabled or manually triggered).
     */
    val isRemoteRuleUpdatesEnabled: Flow<Boolean>

    /**
     * Epoch millisecond of the last successful remote rule update check, or `0L` if
     * rules have never been updated remotely. Default: `0L`.
     */
    val rulesLastUpdatedMs: Flow<Long>

    // Remote rule update writes (M10)
    suspend fun setRemoteRuleUpdatesEnabled(enabled: Boolean)
    suspend fun setRulesLastUpdatedMs(ms: Long)
}
