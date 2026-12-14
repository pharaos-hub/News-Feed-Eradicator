package com.feederadicator.data.remote

/**
 * Abstraction for scheduling/triggering background remote rule updates.
 *
 * Allows `:feature:settings` to trigger immediate or periodic updates without depending
 * directly on Android's WorkManager APIs, keeping ViewModel unit tests pure JVM.
 */
interface RuleUpdateScheduler {

    /** Enqueues an immediate one-time remote rule update (requires network). */
    fun triggerImmediateUpdate()

    /** Enables or cancels the daily periodic remote rule update job. */
    fun syncPeriodicSchedule(enabled: Boolean)
}
