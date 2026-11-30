package com.feederadicator.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Represents one "blocked session" — the interval during which the feed-blocker overlay was
 * shown for a specific app / target combination.
 *
 * Written by [BlockEventRecorder] when the overlay shows ([startMs]) and when it hides
 * ([endMs]). An event with `endMs == 0` is "open" (session in progress).
 */
@Entity(tableName = "block_events")
data class BlockEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    /** Package name of the blocked app (e.g. `com.instagram.android`). */
    val appPackage: String,
    /** Name of the [com.feederadicator.rules.model.BlockTarget] enum constant. */
    val targetType: String,
    /** Epoch ms when blocking started. */
    val startMs: Long,
    /** Epoch ms when blocking ended. `0` = session still open. */
    val endMs: Long = 0L,
)
