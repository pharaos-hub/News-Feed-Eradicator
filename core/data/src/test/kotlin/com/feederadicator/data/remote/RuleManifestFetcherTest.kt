package com.feederadicator.data.remote

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.io.IOException

/**
 * Pure-JVM unit tests for [RuleManifestFetcher] using fake [HttpClient] and [RuleCacheStore].
 */
class RuleManifestFetcherTest {

    private val responses = mutableMapOf<String, Result<String>>()
    private val cachedRules = mutableMapOf<String, String>()
    private val cachedVersions = mutableMapOf<String, Int>()

    private val fakeHttp = object : HttpClient {
        override suspend fun get(url: String): String {
            val result = responses[url] ?: throw IOException("No stubbed response for $url")
            return result.getOrThrow()
        }
    }

    private val fakeCache = object : RuleCacheStore {
        override fun getCachedRuleJson(appId: String): String? = cachedRules[appId]
        override fun cacheRule(appId: String, json: String) {
            cachedRules[appId] = json
        }
        override fun getCachedRuleVersion(appId: String): Int = cachedVersions[appId] ?: 0
    }

    private val fetcher = RuleManifestFetcher(fakeHttp, fakeCache)

    private val youtubeRuleV2 = """
        {"appId":"youtube","appPackage":"com.google.android.youtube","version":2,"enabled":true,"blockTargets":[]}
    """.trimIndent()

    private val redditRuleV2 = """
        {"appId":"reddit","appPackage":"com.reddit.frontpage","version":2,"enabled":true,"blockTargets":[]}
    """.trimIndent()

    private fun manifestJson(entries: List<RemoteRuleEntry>, version: Int = 1): String =
        Json.encodeToString(
            RuleManifest(version = version, updatedAt = "2026-12-14T00:00:00Z", rules = entries)
        )

    @BeforeEach
    fun setUp() {
        responses.clear()
        cachedRules.clear()
        cachedVersions.clear()
    }

    @Test
    fun `fetches, validates, and caches newer rule`() = runTest {
        val url = "https://cdn.example.com/rules/youtube.json"
        val entry = RemoteRuleEntry(
            appId = "youtube",
            url = url,
            sha256 = RuleManifestFetcher.sha256Hex(youtubeRuleV2),
            version = 2,
        )
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(listOf(entry)))
        responses[url] = Result.success(youtubeRuleV2)

        val result = fetcher.fetchAndCache()

        assertThat(result).isEqualTo(RuleManifestFetcher.FetchResult.Success(updatedCount = 1))
        assertThat(cachedRules["youtube"]).isEqualTo(youtubeRuleV2)
    }

    @Test
    fun `skips rule when cached version is already current or newer`() = runTest {
        val url = "https://cdn.example.com/rules/youtube.json"
        val entry = RemoteRuleEntry(
            appId = "youtube",
            url = url,
            sha256 = RuleManifestFetcher.sha256Hex(youtubeRuleV2),
            version = 2,
        )
        cachedVersions["youtube"] = 2
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(listOf(entry)))
        // Notice no response stubbed for `url` — verifies network is not called

        val result = fetcher.fetchAndCache()

        assertThat(result).isEqualTo(RuleManifestFetcher.FetchResult.Success(updatedCount = 0))
        assertThat(cachedRules).doesNotContainKey("youtube")
    }

    @Test
    fun `rejects non-HTTPS rule URL`() = runTest {
        val insecureUrl = "http://cdn.example.com/rules/youtube.json"
        val entry = RemoteRuleEntry(
            appId = "youtube",
            url = insecureUrl,
            sha256 = RuleManifestFetcher.sha256Hex(youtubeRuleV2),
            version = 2,
        )
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(listOf(entry)))
        responses[insecureUrl] = Result.success(youtubeRuleV2)

        val result = fetcher.fetchAndCache()

        assertThat(result).isEqualTo(RuleManifestFetcher.FetchResult.Success(updatedCount = 0))
        assertThat(cachedRules).doesNotContainKey("youtube")
    }

    @Test
    fun `rejects rule with mismatched SHA-256 digest`() = runTest {
        val url = "https://cdn.example.com/rules/youtube.json"
        val entry = RemoteRuleEntry(
            appId = "youtube",
            url = url,
            sha256 = "0".repeat(64),
            version = 2,
        )
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(listOf(entry)))
        responses[url] = Result.success(youtubeRuleV2)

        val result = fetcher.fetchAndCache()

        assertThat(result).isEqualTo(RuleManifestFetcher.FetchResult.Success(updatedCount = 0))
        assertThat(cachedRules).doesNotContainKey("youtube")
    }

    @Test
    fun `rejects rule failing AppRule schema validation`() = runTest {
        val url = "https://cdn.example.com/rules/youtube.json"
        val malformedJson = """{"not_a_rule": true}"""
        val entry = RemoteRuleEntry(
            appId = "youtube",
            url = url,
            sha256 = RuleManifestFetcher.sha256Hex(malformedJson),
            version = 2,
        )
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(listOf(entry)))
        responses[url] = Result.success(malformedJson)

        val result = fetcher.fetchAndCache()

        assertThat(result).isEqualTo(RuleManifestFetcher.FetchResult.Success(updatedCount = 0))
        assertThat(cachedRules).doesNotContainKey("youtube")
    }

    @Test
    fun `rejects rule whose internal appId mismatches manifest entry`() = runTest {
        val url = "https://cdn.example.com/rules/youtube.json"
        val entry = RemoteRuleEntry(
            appId = "youtube",
            url = url,
            sha256 = RuleManifestFetcher.sha256Hex(redditRuleV2),
            version = 2,
        )
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(listOf(entry)))
        responses[url] = Result.success(redditRuleV2)

        val result = fetcher.fetchAndCache()

        assertThat(result).isEqualTo(RuleManifestFetcher.FetchResult.Success(updatedCount = 0))
        assertThat(cachedRules).doesNotContainKey("youtube")
    }

    @Test
    fun `returns network failure when manifest download throws`() = runTest {
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.failure(IOException("timeout"))

        val result = fetcher.fetchAndCache()

        assertThat(result).isInstanceOf(RuleManifestFetcher.FetchResult.Failure::class.java)
        assertThat((result as RuleManifestFetcher.FetchResult.Failure).reason).contains("Network error")
    }

    @Test
    fun `returns parse failure on invalid manifest JSON`() = runTest {
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success("{invalid")

        val result = fetcher.fetchAndCache()

        assertThat(result).isInstanceOf(RuleManifestFetcher.FetchResult.Failure::class.java)
        assertThat((result as RuleManifestFetcher.FetchResult.Failure).reason).contains("parse error")
    }

    @Test
    fun `returns failure on unsupported manifest schema version`() = runTest {
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(emptyList(), version = 99))

        val result = fetcher.fetchAndCache()

        assertThat(result).isInstanceOf(RuleManifestFetcher.FetchResult.Failure::class.java)
        assertThat((result as RuleManifestFetcher.FetchResult.Failure).reason).contains("Unsupported manifest version")
    }

    @Test
    fun `continues processing remaining rules when one download fails`() = runTest {
        val ytUrl = "https://cdn.example.com/rules/youtube.json"
        val rdUrl = "https://cdn.example.com/rules/reddit.json"
        val entries = listOf(
            RemoteRuleEntry("youtube", ytUrl, RuleManifestFetcher.sha256Hex(youtubeRuleV2), 2),
            RemoteRuleEntry("reddit", rdUrl, RuleManifestFetcher.sha256Hex(redditRuleV2), 2),
        )
        responses[RuleManifestFetcher.MANIFEST_URL] = Result.success(manifestJson(entries))
        responses[ytUrl] = Result.failure(IOException("connection reset"))
        responses[rdUrl] = Result.success(redditRuleV2)

        val result = fetcher.fetchAndCache()

        assertThat(result).isEqualTo(RuleManifestFetcher.FetchResult.Success(updatedCount = 1))
        assertThat(cachedRules).doesNotContainKey("youtube")
        assertThat(cachedRules["reddit"]).isEqualTo(redditRuleV2)
    }
}
