package com.feederadicator.data.remote

import android.util.Log
import com.feederadicator.rules.RuleLoader
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Downloads the remote rule manifest and updates [RuleCacheStore] for any rules whose
 * remote version is newer than the currently cached version.
 *
 * **Security and validation:**
 * 1. Only HTTPS rule URLs are accepted.
 * 2. Every downloaded rule JSON is verified against its declared SHA-256 hex digest.
 * 3. Every downloaded rule JSON is parsed with [RuleLoader.loadRule] and checked to ensure
 *    its `appId` matches the manifest entry before caching.
 *
 * Any rule failing network, hash, or schema checks is discarded while preserving any existing
 * cached or bundled rules.
 *
 * **Privacy:** No user data, device IDs, or analytics are sent.
 */
@Singleton
class RuleManifestFetcher @Inject constructor(
    private val httpClient: HttpClient,
    private val cacheStore: RuleCacheStore,
) {

    /**
     * Fetches the remote manifest and caches any newer valid rule files.
     */
    suspend fun fetchAndCache(): FetchResult {
        val manifestJson = try {
            httpClient.get(MANIFEST_URL)
        } catch (e: Exception) {
            Log.w(TAG, "Manifest fetch failed: ${e.message}")
            return FetchResult.Failure("Network error: ${e.message}")
        }

        val manifest = try {
            manifestParser.decodeFromString<RuleManifest>(manifestJson)
        } catch (e: Exception) {
            Log.w(TAG, "Manifest parse failed: ${e.message}")
            return FetchResult.Failure("Manifest parse error: ${e.message}")
        }

        if (manifest.version != SUPPORTED_MANIFEST_VERSION) {
            return FetchResult.Failure("Unsupported manifest version: ${manifest.version}")
        }

        var updatedCount = 0
        for (entry in manifest.rules) {
            val cachedVersion = cacheStore.getCachedRuleVersion(entry.appId)
            if (entry.version <= cachedVersion) {
                continue
            }

            if (!entry.url.startsWith("https://")) {
                Log.w(TAG, "Rejected non-HTTPS URL for '${entry.appId}'")
                continue
            }

            val ruleJson = try {
                httpClient.get(entry.url)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to fetch rule '${entry.appId}': ${e.message}")
                continue
            }

            if (!verifySha256(ruleJson, entry.sha256)) {
                Log.e(TAG, "SHA-256 mismatch for '${entry.appId}' — discarding download")
                continue
            }

            val parsedRule = runCatching { RuleLoader.loadRule(ruleJson) }.getOrNull()
            if (parsedRule == null || parsedRule.appId != entry.appId) {
                Log.e(TAG, "Schema validation failed for '${entry.appId}' — discarding download")
                continue
            }

            cacheStore.cacheRule(entry.appId, ruleJson)
            updatedCount++
        }

        return FetchResult.Success(updatedCount)
    }

    sealed interface FetchResult {
        data class Success(val updatedCount: Int) : FetchResult
        data class Failure(val reason: String) : FetchResult
    }

    companion object {
        const val SUPPORTED_MANIFEST_VERSION = 1

        /**
         * Replace with the production HTTPS manifest endpoint before shipping.
         */
        const val MANIFEST_URL = "https://feederadicator.example.com/rules/manifest.json"

        private const val TAG = "RuleManifestFetcher"
        private val manifestParser = Json { ignoreUnknownKeys = true }

        /** Computes the lowercase hex SHA-256 digest of [content] in UTF-8. */
        fun sha256Hex(content: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(content.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        /** Constant-time-friendly digest comparison against lowercase hex. */
        fun verifySha256(content: String, expectedHex: String): Boolean =
            sha256Hex(content) == expectedHex.trim().lowercase()
    }
}
