package com.feederadicator.feature.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.feederadicator.data.db.BlockEventRepository
import com.feederadicator.rules.DayBarData
import com.feederadicator.rules.StatsCalculator
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

data class StatsUiState(
    val totalTimeSaved: String = "0 min",
    val streakDays: Int = 0,
    val weeklyBars: List<DayBarData> = emptyList(),
    val isLoading: Boolean = true,
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    private val repository: BlockEventRepository,
) : ViewModel() {

    private val nowMs   get() = System.currentTimeMillis()
    private val day7Ms  get() = nowMs - 7L  * StatsCalculator.MS_PER_DAY
    private val day30Ms get() = nowMs - 30L * StatsCalculator.MS_PER_DAY

    val uiState: StateFlow<StatsUiState> = combine(
        repository.getTotalBlockedMs(day30Ms),
        repository.getActiveDaysSince(day30Ms),
        repository.getEventsSince(day7Ms),
    ) { totalMs, activeDays, recentEvents ->
        val todayMs = (nowMs / StatsCalculator.MS_PER_DAY) * StatsCalculator.MS_PER_DAY
        val eventPairs = recentEvents.map { it.startMs to it.endMs }

        StatsUiState(
            totalTimeSaved = StatsCalculator.formatTimeSaved(totalMs ?: 0L),
            streakDays     = StatsCalculator.computeStreak(activeDays, todayMs),
            weeklyBars     = StatsCalculator.computeWeeklyBars(eventPairs, todayMs),
            isLoading      = false,
        )
    }.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatsUiState(isLoading = true),
    )
}
