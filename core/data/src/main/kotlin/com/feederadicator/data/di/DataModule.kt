package com.feederadicator.data.di

import com.feederadicator.data.prefs.AppPreferences
import com.feederadicator.data.prefs.AppPreferencesStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt module for `:core:data`.
 * Binds the [AppPreferencesStore] interface to the [AppPreferences] DataStore implementation.
 * [RuleRepository] and [PermissionChecker] are auto-provided via their @Inject constructors.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DataModule {

    @Binds
    @Singleton
    abstract fun bindAppPreferencesStore(impl: AppPreferences): AppPreferencesStore
}
