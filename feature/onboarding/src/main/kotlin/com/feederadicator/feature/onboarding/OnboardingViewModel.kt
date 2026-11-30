package com.feederadicator.feature.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.data.util.PermissionChecker
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel backing [OnboardingScreen].
 *
 * Polls [PermissionChecker] for current permission states and reacts to Settings navigation
 * via the [PermissionChecker.accessibilityEnabledFlow] ContentObserver-backed Flow.
 * The overlay ("draw over apps") permission is polled because there is no system callback for it.
 */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val permissionChecker: PermissionChecker,
    private val appPreferences: AppPreferencesStore,
) : ViewModel() {

    data class OnboardingUiState(
        val isAccessibilityGranted: Boolean = false,
        val isOverlayGranted: Boolean = false,
        val isOnboardingCompleted: Boolean = false,
    )

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    init {
        // Observe accessibility state reactively (ContentObserver-backed)
        viewModelScope.launch {
            permissionChecker.accessibilityEnabledFlow().collect { granted ->
                _uiState.update { it.copy(isAccessibilityGranted = granted) }
            }
        }
        // Poll overlay permission every 2 s — no reactive API exists for it
        viewModelScope.launch {
            while (true) {
                _uiState.update { it.copy(isOverlayGranted = permissionChecker.canDrawOverlays()) }
                delay(OVERLAY_POLL_MS)
            }
        }
        // Initial snapshot
        _uiState.update {
            it.copy(
                isAccessibilityGranted = permissionChecker.isAccessibilityServiceEnabled(),
                isOverlayGranted = permissionChecker.canDrawOverlays(),
            )
        }
    }

    /** Persists onboarding completion so the user is not shown this screen again. */
    fun markOnboardingCompleted() {
        viewModelScope.launch { appPreferences.markOnboardingCompleted() }
    }

    companion object {
        private const val OVERLAY_POLL_MS = 2_000L
    }
}
