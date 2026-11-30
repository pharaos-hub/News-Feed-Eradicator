package com.feederadicator.rules

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Test

/**
 * M9 rule engine tests for YouTube, Reddit, X, TikTok, LinkedIn, Threads.
 *
 * All fixtures are SYNTHETIC — view IDs / content-descs are approximate.
 * Verify against a real device before shipping.
 */
class RuleEngineM9Test {

    private val engine = RuleEngine()

    private fun loadRule(appId: String): AppRule {
        val stream = javaClass.getResourceAsStream("/rules/$appId.json")
            ?: error("Missing test resource: /rules/$appId.json")
        return AppRuleParser.parse(stream.reader().readText())
    }

    private fun loadFixture(name: String): String {
        val stream = javaClass.getResourceAsStream("/fixtures/$name.xml")
            ?: error("Missing test resource: /fixtures/$name.xml")
        return stream.reader().readText()
    }

    // ─────────────────────── YouTube ───────────────────────

    @Test
    fun `youtube home feed is blocked`() {
        val rule    = loadRule("youtube")
        val fixture = loadFixture("youtube_home_feed")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
        assertThat((result as DetectionResult.Match).target).isEqualTo("HOME_FEED")
    }

    @Test
    fun `youtube subscriptions tab is not blocked`() {
        val rule    = loadRule("youtube")
        val fixture = loadFixture("youtube_subscriptions")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.NoMatch::class.java)
    }

    // ─────────────────────── Reddit ────────────────────────

    @Test
    fun `reddit home feed is blocked`() {
        val rule    = loadRule("reddit")
        val fixture = loadFixture("reddit_home_feed")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
        assertThat((result as DetectionResult.Match).target).isEqualTo("HOME_FEED")
    }

    @Test
    fun `reddit inbox is not blocked`() {
        val rule    = loadRule("reddit")
        val fixture = loadFixture("reddit_inbox")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.NoMatch::class.java)
    }

    // ─────────────────────── X (Twitter) ───────────────────

    @Test
    fun `x home feed is blocked`() {
        val rule    = loadRule("x")
        val fixture = loadFixture("x_home_feed")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
        assertThat((result as DetectionResult.Match).target).isEqualTo("HOME_FEED")
    }

    @Test
    fun `x messages is not blocked`() {
        val rule    = loadRule("x")
        val fixture = loadFixture("x_messages")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.NoMatch::class.java)
    }

    // ─────────────────────── TikTok ────────────────────────

    @Test
    fun `tiktok home feed is blocked`() {
        val rule    = loadRule("tiktok")
        val fixture = loadFixture("tiktok_home_feed")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
        assertThat((result as DetectionResult.Match).target).isEqualTo("HOME_FEED")
    }

    @Test
    fun `tiktok inbox is not blocked`() {
        val rule    = loadRule("tiktok")
        val fixture = loadFixture("tiktok_inbox")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.NoMatch::class.java)
    }

    // ─────────────────────── LinkedIn ──────────────────────

    @Test
    fun `linkedin home feed is blocked`() {
        val rule    = loadRule("linkedin")
        val fixture = loadFixture("linkedin_home_feed")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
        assertThat((result as DetectionResult.Match).target).isEqualTo("HOME_FEED")
    }

    @Test
    fun `linkedin messaging is not blocked`() {
        val rule    = loadRule("linkedin")
        val fixture = loadFixture("linkedin_messaging")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.NoMatch::class.java)
    }

    // ─────────────────────── Threads ───────────────────────

    @Test
    fun `threads home feed is blocked`() {
        val rule    = loadRule("threads")
        val fixture = loadFixture("threads_home_feed")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
        assertThat((result as DetectionResult.Match).target).isEqualTo("HOME_FEED")
    }

    @Test
    fun `threads search is not blocked`() {
        val rule    = loadRule("threads")
        val fixture = loadFixture("threads_search")
        val result  = engine.evaluate(rule, fixture)
        assertThat(result).isInstanceOf(DetectionResult.NoMatch::class.java)
    }
}
