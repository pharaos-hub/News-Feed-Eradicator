package com.feederadicator.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * Single Room database for FeedEradicator.
 *
 * Version history:
 * - v1 (M8): `block_events` table added.
 *
 * `exportSchema = false` keeps the generated schema JSON out of the repo for now;
 * set to `true` and add a schema location in [build.gradle.kts] before shipping to
 * enable migration testing.
 */
@Database(
    entities = [BlockEventEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class FeedEradicatorDatabase : RoomDatabase() {
    abstract fun blockEventDao(): BlockEventDao
}
