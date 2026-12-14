package com.feederadicator.data.di

import com.feederadicator.data.remote.DefaultHttpClient
import com.feederadicator.data.remote.HttpClient
import com.feederadicator.data.remote.RuleCacheManager
import com.feederadicator.data.remote.RuleCacheStore
import com.feederadicator.data.remote.RuleUpdateScheduler
import com.feederadicator.data.worker.WorkManagerRuleUpdateScheduler
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Hilt bindings for Milestone 10 remote rule updates.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class RemoteModule {

    @Binds
    @Singleton
    abstract fun bindHttpClient(impl: DefaultHttpClient): HttpClient

    @Binds
    @Singleton
    abstract fun bindRuleCacheStore(impl: RuleCacheManager): RuleCacheStore

    @Binds
    @Singleton
    abstract fun bindRuleUpdateScheduler(impl: WorkManagerRuleUpdateScheduler): RuleUpdateScheduler
}
