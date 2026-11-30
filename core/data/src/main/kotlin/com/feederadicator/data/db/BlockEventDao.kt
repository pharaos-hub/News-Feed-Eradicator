package com.feederadicator.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/**
 * Room DAO for [BlockEventEntity].
 *
 * All queries that drive the UI return [Flow] so the stats screen updates reactively.
 * Write operations are `suspend` for safe off-main-thread execution.
 */
@Dao
interface BlockEventDao {

    // ── Writes ────────────────────────────────────────────────────────────────

    /**
     * Inserts a new block event and returns its auto-generated row ID.
     * Used by [BlockEventRecorder] when the overlay shows.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: BlockEventEntity): Long

    /**
     * Closes an open event by writing its [endMs].
     * Used by [BlockEventRecorder] when the overlay hides.
     */
    @Query("UPDATE block_events SET endMs = :endMs WHERE id = :id")
    suspend fun closeEvent(id: Long, endMs: Long)

    // ── Reads ─────────────────────────────────────────────────────────────────

    /**
     * Returns all events whose [BlockEventEntity.startMs] >= [fromMs], newest first.
     * Used to populate the weekly bar chart (pass 7-day start).
     */
    @Query("SELECT * FROM block_events WHERE startMs >= :fromMs ORDER BY startMs DESC")
    fun getEventsSince(fromMs: Long): Flow<List<BlockEventEntity>>

    /**
     * Returns the sum of `(endMs - startMs)` for completed events since [fromMs].
     * Null when there are no completed events.
     */
    @Query(
        "SELECT SUM(endMs - startMs) FROM block_events " +
        "WHERE startMs >= :fromMs AND endMs > 0"
    )
    fun getTotalBlockedMs(fromMs: Long): Flow<Long?>

    /**
     * Returns distinct day-start epoch ms (UTC midnight) for each day that has at least
     * one **completed** block event since [fromMs].
     *
     * Each value = `(startMs / 86_400_000) * 86_400_000`.
     * Used by [com.feederadicator.rules.StatsCalculator.computeStreak].
     */
    @Query(
        "SELECT (startMs / 86400000) * 86400000 AS dayEpochMs " +
        "FROM block_events " +
        "WHERE startMs >= :fromMs AND endMs > 0 " +
        "GROUP BY dayEpochMs " +
        "ORDER BY dayEpochMs ASC"
    )
    fun getActiveDaysSince(fromMs: Long): Flow<List<Long>>
}
