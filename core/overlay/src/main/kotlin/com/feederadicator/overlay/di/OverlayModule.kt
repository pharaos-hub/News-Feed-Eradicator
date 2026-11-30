package com.feederadicator.overlay.di

import com.feederadicator.overlay.QuoteRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for the `:core:overlay` module.
 *
 * [QuoteRepository] is provided as a singleton because the shuffled quote list should be
 * stable for the lifetime of the app process. [OverlayManager] is provided automatically by
 * Hilt via its [@Inject constructor][com.feederadicator.overlay.OverlayManager].
 */
@Module
@InstallIn(SingletonComponent::class)
object OverlayModule {

    @Provides
    @Singleton
    fun provideQuoteRepository(): QuoteRepository = QuoteRepository()
}
