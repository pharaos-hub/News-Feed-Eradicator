package com.feederadicator.data.di

import androidx.hilt.work.HiltWorkerFactory
import androidx.work.WorkerFactory
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * Hilt module that provides [HiltWorkerFactory] to satisfy WorkManager's worker-factory binding.
 *
 * Without this, [androidx.hilt.work.HiltWorker]-annotated workers cannot receive injected
 * constructor arguments.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class WorkerModule {

    @Binds
    abstract fun bindWorkerFactory(factory: HiltWorkerFactory): WorkerFactory
}
