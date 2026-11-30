package com.feederadicator.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.prefs.AppPreferencesStore
import com.feederadicator.rules.model.ScheduleWindow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

/**
 * UI state for the schedule section of [SettingsScreen].
 *
 * @param isScheduleEnabled      Whether the schedule feature is on.
 * @param windows                The user's configured schedule windows, ordered by start time.
 * @param isCurrentlyActive      Whether blocking is active right now per the schedule.
 *                               Shown as a status chip (e.g. "Active now" / "Inactive").
 */
data class ScheduleUiState(
    val isScheduleEnabled: Boolean = false,
    val windows: List<ScheduleWindow> = emptyList(),
    val isCurrentlyActive: Boolean = true,
)

/**
 * ViewModel for the schedule section.
 *
 * Combines [AppPreferencesStore.isScheduleEnabled], [AppPreferencesStore.scheduleWindows], and
 * [AppPreferencesStore.isScheduleCurrentlyActive] into [ScheduleUiState].
 *
 * Window mutations (add/remove/update) are delegated to the store; WorkManager re-evaluates
 * within 15 minutes of any change.
 */
@HiltViewModel
class ScheduleViewModel @Inject constructor(
    private val appPreferences: AppPreferencesStore,
) : ViewModel() {

    val uiState: StateFlow<ScheduleUiState> = combine(
        appPreferences.isScheduleEnabled,
        appPreferences.scheduleWindows,
        appPreferences.isScheduleCurrentlyActive,
    ) { enabled, windows, active ->
        ScheduleUiState(
            isScheduleEnabled = enabled,
            windows = windows.sortedWith(compareBy({ it.startHour }, { it.startMinute })),
            isCurrentlyActive = active,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ScheduleUiState(),
    )

    // -------------------------------------------------------------------------
    // Actions
    // -------------------------------------------------------------------------

    fun setScheduleEnabled(enabled: Boolean) {
        viewModelScope.launch { appPreferences.setScheduleEnabled(enabled) }
    }

    /**
     * Adds a new schedule window with a freshly generated UUID.
     * The returned UUID can be used to identify the window in subsequent [removeWindow] calls.
     */
    fun addWindow(
        activeDays: Set<Int>,
        startHour: Int,
        startMinute: Int,
        endHour: Int,
        endMinute: Int,
    ): String {
        val id = UUID.randomUUID().toString()
        val window = ScheduleWindow(
            id = id,
            activeDays = activeDays,
            startHour = startHour,
            startMinute = startMinute,
            endHour = endHour,
            endMinute = endMinute,
        )
        viewModelScope.launch { appPreferences.addScheduleWindow(window) }
        return id
    }

    fun removeWindow(id: String) {
        viewModelScope.launch { appPreferences.removeScheduleWindow(id) }
    }

    fun updateWindow(window: ScheduleWindow) {
        viewModelScope.launch { appPreferences.updateScheduleWindow(window) }
    }

    companion object {
        /** Formats a time as "HH:MM" for display in the UI. */
        fun formatTime(hour: Int, minute: Int): String =
            "%02d:%02d".format(hour, minute)

        /**
         * Returns a human-readable summary of [window]'s active days.
         * E.g. "Mon–Fri", "Every day", "Mon, Wed, Fri".
         */
        fun formatDays(activeDays: Set<Int>): String {
            if (activeDays == ScheduleWindow.EVERY_DAY) return "Every day"
            if (activeDays == ScheduleWindow.WEEKDAYS) return "Weekdays"
            if (activeDays == setOf(6, 7)) return "Weekends"
            val names = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
            return activeDays.sorted().joinToString(", ") { names[it - 1] }
        }
    }
}
