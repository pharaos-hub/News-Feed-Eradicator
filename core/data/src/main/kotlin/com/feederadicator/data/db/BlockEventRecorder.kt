package com.feederadicator.data.db

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Records block-session start and end events into the Room database.
 *
 * Called by [com.feederadicator.accessibility.OverlayCoordinator]:
 * - [startBlock] when the overlay **shows** (feed detected).
 * - [endBlock] when the overlay **hides** (user navigated away).
 *
 * Keeps track of the currently-open event ID so [endBlock] closes the right row.
 * Not thread-safe beyond the coroutine dispatcher that [OverlayCoordinator] uses
 * (single `Dispatchers.Main` scope).
 */
@Singleton
class BlockEventRecorder @Inject constructor(
    private val dao: BlockEventDao,
) {
    /** Row ID of the event currently in progress, or `null` if none. */
    private var openEventId: Long? = null

    /**
     * Records the start of a blocking session.
     *
     * If a previous session is still open (e.g. app switch without a hide call), it is
     * closed with [System.currentTimeMillis] before the new one is opened.
     */
    suspend fun startBlock(appPackage: String, targetType: String) {
        val nowMs = System.currentTimeMillis()
        // Close stale open event if any
        openEventId?.let { dao.closeEvent(it, nowMs) }
        openEventId = dao.insert(
            BlockEventEntity(
                appPackage = appPackage,
                targetType  = targetType,
                startMs     = nowMs,
                endMs       = 0L,
            )
        )
    }

    /**
     * Records the end of the current blocking session.
     * No-op if no session is open.
     */
    suspend fun endBlock() {
        val id = openEventId ?: return
        dao.closeEvent(id, System.currentTimeMillis())
        openEventId = null
    }
}
