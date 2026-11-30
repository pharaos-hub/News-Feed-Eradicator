package com.feederadicator.data.di

import android.content.Context
import androidx.room.Room
import com.feederadicator.data.db.BlockEventDao
import com.feederadicator.data.db.FeedEradicatorDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module that provides the Room database and its DAOs as singletons.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): FeedEradicatorDatabase =
        Room.databaseBuilder(
            context,
            FeedEradicatorDatabase::class.java,
            "feed_eradicator.db",
        ).build()

    @Provides
    @Singleton
    fun provideBlockEventDao(database: FeedEradicatorDatabase): BlockEventDao =
        database.blockEventDao()
}
