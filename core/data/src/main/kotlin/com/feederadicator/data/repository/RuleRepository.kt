package com.feederadicator.data.repository

import android.content.Context
import android.util.Log
import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.RuleLoader
import com.feederadicator.rules.SupportedApps
import com.feederadicator.rules.model.AppRule
import com.feederadicator.rules.model.BlockTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Provides the list of [AppRule]s that should be active at any given moment.
 *
 * Rules are derived by combining **seven** preference flows:
 * 1. [AppPreferencesStore.isGlobalBlockingEnabled] -- master on/off.
 * 2. [AppPreferencesStore.enabledPackages] -- per-app on/off.
 * 3. [AppPreferencesStore.enabledTargetsPerApp] -- per-app block-target granularity (M4).
 * 4. Schedule gate -- `!schedEnabled || schedActive` (M5).
 * 5. Unlock gate -- `unlockExpiresAtMs == null || now >= unlockExpiresAt` (M6). When a
 *    temporary unlock is active, this gate is `false` and an empty list is emitted so the
 *    overlay hides automatically.
 * 6. Strict-force flow -- when strict mode is enabled and no delayed-disable is pending,
 *    blocking is forced **on** even if [isGlobalBlockingEnabled] is `false` (M7).
 *
 * The unlock gate is evaluated each time [AppPreferencesStore.unlockExpiresAtMs] changes.
 * The strict-force gate is evaluated when [AppPreferencesStore.isStrictModeEnabled] or
 * [AppPreferencesStore.strictDisableRequestedAtMs] changes.
 */
@Singleton
class RuleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferencesStore,
) {

    /** `true` when blocking should run per schedule config (M5). */
    private val scheduleGate: Flow<Boolean> = combine(
        appPreferences.isScheduleEnabled,
        appPreferences.isScheduleCurrentlyActive,
    ) { schedEnabled, schedActive -> !schedEnabled || schedActive }

    /**
     * `true` when blocking should run (no active temporary unlock) (M6).
     *
     * Re-evaluates only when [AppPreferencesStore.unlockExpiresAtMs] changes.
     * Blocking resumes when [com.feederadicator.unlock.UnlockAlarmReceiver] fires and
     * clears the expiry via [AppPreferencesStore.setUnlockExpiresAt](null).
     */
    private val unlockGate: Flow<Boolean> = appPreferences.unlockExpiresAtMs.map { expiresAtMs ->
        // No active unlock -> gate open (blocking runs)
        // Active unlock   -> gate closed (empty rules -> overlay hides)
        expiresAtMs == null || System.currentTimeMillis() >= expiresAtMs
    }

    /**
     * `true` when strict mode is forcing blocking on (M7).
     *
     * Strict-force is active when:
     *   - strict mode is enabled, AND
     *   - no delayed-disable is pending (requestedAt == 0L)
     *
     * Once a delayed-disable is requested (correct PIN entered), [strictForcing] becomes
     * `false`, allowing [isGlobalBlockingEnabled] to govern the overlay again. The
     * [com.feederadicator.strict.StrictDisableAlarmReceiver] clears both the request and
     * disables strict mode when the delay expires.
     */
    private val strictForcing: Flow<Boolean> = combine(
        appPreferences.isStrictModeEnabled,
        appPreferences.strictDisableRequestedAtMs,
    ) { strictEnabled, requestedAt ->
        strictEnabled && requestedAt == 0L
    }

    /**
     * Hot [Flow] of currently-active [AppRule]s.
     *
     * Emits `emptyList()` when blocking is off:
     * - Global disabled (and strict mode not forcing), schedule inactive, or unlock active.
     */
    val enabledRules: Flow<List<AppRule>> = combine(
        appPreferences.isGlobalBlockingEnabled,
        appPreferences.enabledPackages,
        appPreferences.enabledTargetsPerApp,
        combine(scheduleGate, unlockGate) { s, u -> s && u },   // both gates must be open
        strictForcing,
    ) { globalEnabled, enabledPkgs, targetsPerApp, gatesOpen, strictOn ->
        // Blocking is active if: (global on OR strict forcing) AND schedule+unlock gates open
        val shouldBlock = (globalEnabled || strictOn) && gatesOpen
        if (!shouldBlock) return@combine emptyList()

        SupportedApps.ALL
            .filter { it.appPackage in enabledPkgs }
            .mapNotNull { app ->
                val enabledTargets: Set<BlockTarget> =
                    targetsPerApp[app.appPackage] ?: AppPreferences.GRANULAR_TARGETS.toSet()

                loadRuleAsset(app.appId)?.let { rule ->
                    rule.copy(
                        blockTargets = rule.blockTargets.filter { btr ->
                            btr.target == BlockTarget.ALL || btr.target in enabledTargets
                        }
                    )
                }?.takeIf { it.blockTargets.isNotEmpty() }
            }
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private fun loadRuleAsset(appId: String): AppRule? = runCatching {
        context.assets.open("rules/$appId.json")
            .bufferedReader()
            .use { it.readText() }
            .let { json -> RuleLoader.loadRule(json) }
    }.getOrElse { e ->
        if (e is java.io.FileNotFoundException) {
            Log.v(TAG, "No rule asset for '$appId' yet -- skipping")
        } else {
            Log.w(TAG, "Failed to load rule for '$appId': ${e.message}")
        }
        null
    }

    companion object {
        private const val TAG = "RuleRepository"
    }
}
