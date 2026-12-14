package com.feederadicator.data.repository

import android.content.Context
import android.util.Log
import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.remote.RuleCacheStore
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
 * Rules are derived by combining preference flows:
 * 1. [AppPreferencesStore.isGlobalBlockingEnabled] — master on/off.
 * 2. [AppPreferencesStore.enabledPackages] — per-app on/off.
 * 3. [AppPreferencesStore.enabledTargetsPerApp] — per-app block-target granularity (M4).
 * 4. Schedule gate — `!schedEnabled || schedActive` (M5).
 * 5. Unlock gate — `unlockExpiresAtMs == null || now >= unlockExpiresAt` (M6).
 * 6. Strict-force flow — when strict mode is enabled and no delayed-disable is pending (M7).
 *
 * Rule loading (M10): cache-first strategy with bundled asset fallback.
 */
@Singleton
class RuleRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val appPreferences: AppPreferencesStore,
    private val cacheStore: RuleCacheStore,
) {

    /** `true` when blocking should run per schedule config (M5). */
    private val scheduleGate: Flow<Boolean> = combine(
        appPreferences.isScheduleEnabled,
        appPreferences.isScheduleCurrentlyActive,
    ) { schedEnabled, schedActive -> !schedEnabled || schedActive }

    /** `true` when blocking should run (no active temporary unlock) (M6). */
    private val unlockGate: Flow<Boolean> = appPreferences.unlockExpiresAtMs.map { expiresAtMs ->
        expiresAtMs == null || System.currentTimeMillis() >= expiresAtMs
    }

    /** `true` when strict mode is forcing blocking on (M7). */
    private val strictForcing: Flow<Boolean> = combine(
        appPreferences.isStrictModeEnabled,
        appPreferences.strictDisableRequestedAtMs,
    ) { strictEnabled, requestedAt ->
        strictEnabled && requestedAt == 0L
    }

    /**
     * Hot [Flow] of currently-active [AppRule]s.
     *
     * Emits `emptyList()` when blocking is off.
     */
    val enabledRules: Flow<List<AppRule>> = combine(
        appPreferences.isGlobalBlockingEnabled,
        appPreferences.enabledPackages,
        appPreferences.enabledTargetsPerApp,
        combine(scheduleGate, unlockGate) { s, u -> s && u },
        strictForcing,
    ) { globalEnabled, enabledPkgs, targetsPerApp, gatesOpen, strictOn ->
        val shouldBlock = (globalEnabled || strictOn) && gatesOpen
        if (!shouldBlock) return@combine emptyList()

        SupportedApps.ALL
            .filter { it.appPackage in enabledPkgs }
            .mapNotNull { app ->
                val enabledTargets: Set<BlockTarget> =
                    targetsPerApp[app.appPackage] ?: AppPreferences.GRANULAR_TARGETS.toSet()

                loadRule(app.appId)?.let { rule ->
                    rule.copy(
                        blockTargets = rule.blockTargets.filter { btr ->
                            btr.target == BlockTarget.ALL || btr.target in enabledTargets
                        }
                    )
                }?.takeIf { it.blockTargets.isNotEmpty() }
            }
    }

    // ── Internal helpers ──────────────────────────────────────────────────────

    private fun loadRule(appId: String): AppRule? =
        resolveRule(
            appId = appId,
            cachedJson = cacheStore.getCachedRuleJson(appId),
            assetJsonProvider = { readAssetJson(appId) },
        )

    private fun readAssetJson(appId: String): String? = runCatching {
        context.assets.open("rules/$appId.json")
            .bufferedReader()
            .use { it.readText() }
    }.getOrElse { e ->
        if (e is java.io.FileNotFoundException) {
            Log.v(TAG, "No rule asset for '$appId' yet — skipping")
        } else {
            Log.w(TAG, "Failed to read rule asset for '$appId': ${e.message}")
        }
        null
    }

    companion object {
        private const val TAG = "RuleRepository"

        /**
         * Resolves a rule with cache-first priority and bundled-asset fallback.
         *
         * If [cachedJson] is present and parses cleanly (and matches [appId]), it wins;
         * otherwise falls back to [assetJsonProvider]. Extracted for pure-JVM testing.
         */
        internal fun resolveRule(
            appId: String,
            cachedJson: String?,
            assetJsonProvider: () -> String?,
        ): AppRule? {
            if (cachedJson != null) {
                val cached = runCatching { RuleLoader.loadRule(cachedJson) }
                    .getOrNull()
                    ?.takeIf { it.appId == appId }
                if (cached != null) return cached
            }
            val bundledJson = assetJsonProvider() ?: return null
            return runCatching { RuleLoader.loadRule(bundledJson) }.getOrNull()
        }
    }
}
