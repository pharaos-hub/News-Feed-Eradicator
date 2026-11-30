package com.feederadicator.data.db

import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Repository that exposes [BlockEventDao] queries as reactive [Flow]s for the stats
 * screen ViewModel.
 *
 * All time windows use epoch milliseconds (UTC).
 */
@Singleton
class BlockEventRepository @Inject constructor(
    private val dao: BlockEventDao,
) {
    /**
     * All block events whose [BlockEventEntity.startMs] >= [fromMs], newest first.
     * Pass `System.currentTimeMillis() - 7 * 86_400_000L` for a 7-day window.
     */
    fun getEventsSince(fromMs: Long): Flow<List<BlockEventEntity>> =
        dao.getEventsSince(fromMs)

    /**
     * Total blocked milliseconds (completed sessions only) since [fromMs].
     * Null when no completed sessions exist.
     */
    fun getTotalBlockedMs(fromMs: Long): Flow<Long?> =
        dao.getTotalBlockedMs(fromMs)

    /**
     * UTC day-start epoch ms for each calendar day that has at least one completed block
     * event since [fromMs]. Used by [com.feederadicator.rules.StatsCalculator.computeStreak].
     */
    fun getActiveDaysSince(fromMs: Long): Flow<List<Long>> =
        dao.getActiveDaysSince(fromMs)
}
