package com.feederadicator.data.remote

/**
 * Abstraction over local storage for remotely fetched rule JSON files.
 *
 * Keeping this as an interface enables pure-JVM unit tests for [RuleManifestFetcher]
 * without Android filesystem dependencies.
 */
interface RuleCacheStore {

    /** Returns the cached rule JSON string for [appId], or `null` if not cached. */
    fun getCachedRuleJson(appId: String): String?

    /** Persists verified rule [json] for [appId]. */
    fun cacheRule(appId: String, json: String)

    /**
     * Returns the schema `version` of the cached rule for [appId], or `0` if missing
     * or unreadable.
     */
    fun getCachedRuleVersion(appId: String): Int
}
