package com.feederadicator.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.SupportedApp
import com.feederadicator.rules.SupportedApps
import com.feederadicator.rules.model.BlockTarget
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Per-app block-target granularity for display in [SettingsScreen].
 *
 * @param app            Metadata for the supported social app.
 * @param isAppEnabled   Whether the user has the app's per-app toggle on (from [AppPreferencesStore.enabledPackages]).
 * @param enabledTargets The [BlockTarget]s the user wants blocked for this app.
 *                       Only [AppPreferences.GRANULAR_TARGETS] entries appear in the UI; [BlockTarget.ALL] is a schema sentinel.
 * @param hasRuleFile    Whether a JSON rule asset exists for this app. Apps without a rule file
 *                       show a "Rule coming in M9" note instead of target toggles.
 */
data class AppGranularity(
    val app: SupportedApp,
    val isAppEnabled: Boolean,
    val enabledTargets: Set<BlockTarget>,
    val hasRuleFile: Boolean,
)

/**
 * UI state for the granularity section of [SettingsScreen].
 *
 * @param appGranularities One entry per supported app, ordered by [SupportedApps.ALL].
 * @param expandedPkg      The package name whose card is currently expanded, or `null` if none.
 */
data class GranularityUiState(
    val appGranularities: List<AppGranularity> = emptyList(),
    val expandedPkg: String? = null,
)

/**
 * ViewModel for the per-app block-target granularity section.
 *
 * Combines [AppPreferencesStore.enabledPackages] and [AppPreferencesStore.enabledTargetsPerApp]
 * into [GranularityUiState]. Writes are delegated back to the store.
 */
@HiltViewModel
class GranularityViewModel @Inject constructor(
    private val appPreferences: AppPreferencesStore,
) : ViewModel() {

    /** Apps that already have a bundled rule JSON (expanded in M9). */
    private val appsWithRules: Set<String> = setOf(
        "com.facebook.katana",
        "com.instagram.android",
    )

    val uiState: StateFlow<GranularityUiState> = combine(
        appPreferences.enabledPackages,
        appPreferences.enabledTargetsPerApp,
    ) { enabledPkgs, targetsPerApp ->
        val granularities = SupportedApps.ALL.map { app ->
            AppGranularity(
                app = app,
                isAppEnabled = app.appPackage in enabledPkgs,
                enabledTargets = targetsPerApp[app.appPackage]
                    ?: AppPreferences.GRANULAR_TARGETS.toSet(),
                hasRuleFile = app.appPackage in appsWithRules,
            )
        }
        GranularityUiState(appGranularities = granularities, expandedPkg = null)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GranularityUiState(),
    )

    // -------------------------------------------------------------------------
    // Actions
    // -------------------------------------------------------------------------

    /**
     * Toggles a specific [BlockTarget] for [appPackage].
     *
     * No-op if [target] is [BlockTarget.ALL] (schema sentinel, not a UI item).
     */
    fun toggleTarget(appPackage: String, target: BlockTarget, enabled: Boolean) {
        if (target == BlockTarget.ALL) return
        viewModelScope.launch {
            appPreferences.setTargetEnabled(appPackage, target, enabled)
        }
    }

    /**
     * Expands the card for [appPackage], or collapses it if it is already expanded.
     *
     * We manage expanded state in the ViewModel so it survives recomposition but is
     * reset on process death (intentional — it's transient UI state).
     */
    fun setExpandedApp(appPackage: String?) {
        // Collapse if tapping the already-expanded card; otherwise expand new one.
        val current = uiState.value.expandedPkg
        // We can't directly mutate StateFlow from combine; instead expose a separate
        // expanded-pkg flow that the UI observes alongside uiState.
        _expandedPkg.value = if (current == appPackage) null else appPackage
    }

    /** Mutable backing for the expanded-card state, separate from the combine flow. */
    internal val _expandedPkg = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    /** Exposed read-only flow for the currently-expanded package. */
    val expandedPkg: StateFlow<String?> = _expandedPkg

    companion object {
        /** Human-readable label for each [BlockTarget] in the UI. */
        fun labelFor(target: BlockTarget): String = when (target) {
            BlockTarget.HOME_FEED   -> "Home feed"
            BlockTarget.SHORT_VIDEO -> "Short videos"
            BlockTarget.EXPLORE     -> "Explore"
            BlockTarget.ALL         -> "Everything"
        }
    }
}
