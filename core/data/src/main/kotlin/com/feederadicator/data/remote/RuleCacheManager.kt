package com.feederadicator.data.remote

import android.content.Context
import android.util.Log
import com.feederadicator.rules.RuleLoader
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reads and writes verified rule JSON files in the app's internal storage
 * (`filesDir/feed_eradicator_rules/{appId}.json`).
 *
 * Cached rules take priority over bundled assets in
 * [com.feederadicator.data.repository.RuleRepository], falling back to bundled assets
 * whenever no valid cached rule exists.
 */
@Singleton
class RuleCacheManager @Inject constructor(
    @ApplicationContext private val context: Context,
) : RuleCacheStore {

    private val cacheDir: File
        get() = File(context.filesDir, RULES_DIR).also { it.mkdirs() }

    override fun getCachedRuleJson(appId: String): String? {
        if (!isValidAppId(appId)) return null
        return runCatching {
            cacheFile(appId).takeIf { it.exists() }?.readText()
        }.getOrElse { e ->
            Log.w(TAG, "Failed to read cached rule for '$appId': ${e.message}")
            null
        }
    }

    override fun cacheRule(appId: String, json: String) {
        if (!isValidAppId(appId)) {
            Log.w(TAG, "Rejected unsafe appId '$appId'")
            return
        }
        try {
            cacheFile(appId).writeText(json)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to cache rule for '$appId': ${e.message}")
        }
    }

    override fun getCachedRuleVersion(appId: String): Int = runCatching {
        getCachedRuleJson(appId)?.let { RuleLoader.loadRule(it).version } ?: 0
    }.getOrElse { e ->
        Log.w(TAG, "Failed to parse cached rule version for '$appId': ${e.message}")
        0
    }

    private fun isValidAppId(appId: String): Boolean =
        appId.isNotBlank() && APP_ID_PATTERN.matches(appId)

    private fun cacheFile(appId: String): File = File(cacheDir, "$appId.json")

    companion object {
        private const val RULES_DIR = "feed_eradicator_rules"
        private const val TAG = "RuleCacheManager"
        private val APP_ID_PATTERN = Regex("^[a-z0-9_-]+$")
    }
}
