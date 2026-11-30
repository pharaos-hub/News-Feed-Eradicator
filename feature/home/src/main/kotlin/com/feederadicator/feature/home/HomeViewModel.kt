package com.feederadicator.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.util.PermissionChecker
import com.feederadicator.rules.SupportedApp
import com.feederadicator.rules.SupportedApps
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel backing [HomeScreen].
 *
 * Combines live preference flows into a single [HomeUiState] exposed as a [StateFlow].
 * All user actions are lightweight suspend functions that write to [AppPreferencesStore].
 */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val appPreferences: AppPreferencesStore,
    private val permissionChecker: PermissionChecker,
) : ViewModel() {

    // ─── UI State ─────────────────────────────────────────────────────────────

    data class AppToggleState(
        val app: SupportedApp,
        val isEnabled: Boolean,
        /** True if a rule asset exists for this app (false for M9 apps not yet added). */
        val hasRule: Boolean,
    )

    data class HomeUiState(
        val isServiceRunning: Boolean = false,
        val isGlobalBlockingEnabled: Boolean = true,
        val appStates: List<AppToggleState> = emptyList(),
        val customMessage: String? = null,
    )

    val uiState: StateFlow<HomeUiState> = combine(
        permissionChecker.accessibilityEnabledFlow(),
        appPreferences.isGlobalBlockingEnabled,
        appPreferences.enabledPackages,
        appPreferences.customMessage,
    ) { serviceRunning, globalEnabled, enabledPkgs, customMsg ->
        HomeUiState(
            isServiceRunning = serviceRunning,
            isGlobalBlockingEnabled = globalEnabled,
            appStates = SupportedApps.ALL.map { app ->
                AppToggleState(
                    app = app,
                    isEnabled = app.appPackage in enabledPkgs,
                    // M1+M2 apps have rules; M9 apps flagged until their JSON is committed
                    hasRule = app.appId in APPS_WITH_RULES,
                )
            },
            customMessage = customMsg,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    // ─── Actions ──────────────────────────────────────────────────────────────

    fun setGlobalBlocking(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setGlobalBlockingEnabled(enabled) }
    }

    fun setAppEnabled(packageName: String, enabled: Boolean) {
        viewModelScope.launch { appPreferences.setAppEnabled(packageName, enabled) }
    }

    fun setCustomMessage(message: String?) {
        viewModelScope.launch { appPreferences.setCustomMessage(message) }
    }

    companion object {
        /** Apps that already have a JSON rule asset bundled (grows with each milestone). */
        private val APPS_WITH_RULES = setOf("facebook", "instagram")
    }
}
