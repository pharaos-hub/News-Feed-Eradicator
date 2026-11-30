package com.feederadicator.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class UnlockSettingsUiState(
    val isTypedPhraseRequired: Boolean = false,
    val dailyCapMinutes: Int = AppPreferences.DEFAULT_DAILY_CAP_MINUTES,
    val usedTodayMinutes: Int = 0,
)

@HiltViewModel
class UnlockSettingsViewModel @Inject constructor(
    private val appPreferences: AppPreferencesStore,
) : ViewModel() {

    val uiState: StateFlow<UnlockSettingsUiState> = combine(
        appPreferences.isTypedPhraseRequired,
        appPreferences.dailyCapMinutes,
        appPreferences.dailyUnlockMinutesUsed,
    ) { typedPhrase, cap, used ->
        UnlockSettingsUiState(
            isTypedPhraseRequired = typedPhrase,
            dailyCapMinutes       = cap,
            usedTodayMinutes      = used,
        )
    }.stateIn(
        scope         = viewModelScope,
        started       = SharingStarted.WhileSubscribed(5_000),
        initialValue  = UnlockSettingsUiState(),
    )

    fun setTypedPhraseRequired(required: Boolean) {
        viewModelScope.launch { appPreferences.setTypedPhraseRequired(required) }
    }

    fun setDailyCapMinutes(minutes: Int) {
        // Snap to nearest 15 (slider steps)
        val snapped = if (minutes == 0) 0 else ((minutes + 7) / 15) * 15
        viewModelScope.launch { appPreferences.setDailyCapMinutes(snapped) }
    }
}
