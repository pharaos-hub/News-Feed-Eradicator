package com.feederadicator.data.repository

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * Pure-JVM unit tests for cache-first + bundled-asset fallback logic in [RuleRepository.resolveRule].
 */
class RuleRepositoryFallbackTest {

    private val cachedYoutubeV2 = """
        {"appId":"youtube","appPackage":"com.google.android.youtube","version":2,"enabled":true,"blockTargets":[]}
    """.trimIndent()

    private val bundledYoutubeV1 = """
        {"appId":"youtube","appPackage":"com.google.android.youtube","version":1,"enabled":true,"blockTargets":[]}
    """.trimIndent()

    private val mismatchedAppRule = """
        {"appId":"reddit","appPackage":"com.reddit.frontpage","version":3,"enabled":true,"blockTargets":[]}
    """.trimIndent()

    @Test
    fun `prefers valid cached rule over bundled asset`() {
        val resolved = RuleRepository.resolveRule(
            appId = "youtube",
            cachedJson = cachedYoutubeV2,
            assetJsonProvider = { bundledYoutubeV1 },
        )

        assertThat(resolved).isNotNull()
        assertThat(resolved!!.version).isEqualTo(2)
    }

    @Test
    fun `falls back to bundled asset when cache is absent`() {
        val resolved = RuleRepository.resolveRule(
            appId = "youtube",
            cachedJson = null,
            assetJsonProvider = { bundledYoutubeV1 },
        )

        assertThat(resolved).isNotNull()
        assertThat(resolved!!.version).isEqualTo(1)
    }

    @Test
    fun `falls back to bundled asset when cached JSON is corrupted`() {
        val resolved = RuleRepository.resolveRule(
            appId = "youtube",
            cachedJson = "{corrupted_json",
            assetJsonProvider = { bundledYoutubeV1 },
        )

        assertThat(resolved).isNotNull()
        assertThat(resolved!!.version).isEqualTo(1)
    }

    @Test
    fun `falls back to bundled asset when cached rule appId mismatches`() {
        val resolved = RuleRepository.resolveRule(
            appId = "youtube",
            cachedJson = mismatchedAppRule,
            assetJsonProvider = { bundledYoutubeV1 },
        )

        assertThat(resolved).isNotNull()
        assertThat(resolved!!.appId).isEqualTo("youtube")
        assertThat(resolved.version).isEqualTo(1)
    }

    @Test
    fun `returns null when neither cache nor bundled asset is available`() {
        val resolved = RuleRepository.resolveRule(
            appId = "unknown",
            cachedJson = null,
            assetJsonProvider = { null },
        )

        assertThat(resolved).isNull()
    }
}
