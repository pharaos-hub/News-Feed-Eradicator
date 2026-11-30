package com.feederadicator.rules

import com.feederadicator.rules.fixtures.FixtureParser
import com.feederadicator.rules.model.BlockTarget
import com.feederadicator.rules.model.DetectionResult
import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [RuleEngine] using synthetic UIAutomator fixture XML files.
 *
 * No Android device or emulator is required — all tests run on the JVM.
 *
 * ⚠️  These tests use SYNTHETIC fixtures (placeholder view hierarchies).
 *     Once real `uiautomator dump` XML files are captured and committed,
 *     replace the fixture files and re-run to validate real selectors.
 *
 * Capture instructions (run per app, per screen):
 *   1. Open the target app screen on a physical device or emulator.
 *   2. Run: adb shell uiautomator dump /sdcard/dump.xml
 *   3. Run: adb pull /sdcard/dump.xml core/rules/src/test/resources/fixtures/<app>_<screen>.xml
 *   4. Re-run this test suite (`./gradlew :core:rules:test`) to validate.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class RuleEngineTest {

    private lateinit var engine: RuleEngine

    @BeforeAll
    fun setUp() {
        val facebookJson = loadResource("/rules/facebook.json")
        val instagramJson = loadResource("/rules/instagram.json")
        val rules = listOf(
            RuleLoader.loadRule(facebookJson),
            RuleLoader.loadRule(instagramJson),
        )
        engine = RuleEngine(rules)
    }

    // =========================================================================
    // Facebook tests
    // =========================================================================

    @Nested
    inner class FacebookTests {

        @Test
        fun `home feed fixture triggers HOME_FEED block`() {
            val root = fixture("facebook_home_feed.xml")
            val result = engine.classify("com.facebook.katana", root)

            assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
            val match = result as DetectionResult.Match
            assertThat(match.target).isEqualTo(BlockTarget.HOME_FEED)
            assertThat(match.appPackage).isEqualTo("com.facebook.katana")
        }

        @Test
        fun `messenger screen does not trigger any block`() {
            val root = fixture("facebook_messenger_screen.xml")
            val result = engine.classify("com.facebook.katana", root)

            // Exclusion fires on content-desc "Messenger" — no match expected
            assertThat(result).isEqualTo(DetectionResult.NoMatch)
        }

        @Test
        fun `unknown package returns NoMatch`() {
            val root = fixture("facebook_home_feed.xml")
            val result = engine.classify("com.unknown.app", root)

            assertThat(result).isEqualTo(DetectionResult.NoMatch)
        }
    }

    // =========================================================================
    // Instagram tests
    // =========================================================================

    @Nested
    inner class InstagramTests {

        @Test
        fun `home feed fixture triggers HOME_FEED block`() {
            val root = fixture("instagram_home_feed.xml")
            val result = engine.classify("com.instagram.android", root)

            assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
            val match = result as DetectionResult.Match
            assertThat(match.target).isEqualTo(BlockTarget.HOME_FEED)
        }

        @Test
        fun `reels screen triggers SHORT_VIDEO block`() {
            val root = fixture("instagram_reels_feed.xml")
            val result = engine.classify("com.instagram.android", root)

            assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
            val match = result as DetectionResult.Match
            assertThat(match.target).isEqualTo(BlockTarget.SHORT_VIDEO)
        }

        @Test
        fun `direct messages screen does not trigger any block`() {
            val root = fixture("instagram_direct_messages.xml")
            val result = engine.classify("com.instagram.android", root)

            // Exclusion fires on content-desc "Direct" — no match expected
            assertThat(result).isEqualTo(DetectionResult.NoMatch)
        }

        @Test
        fun `SHORT_VIDEO is skipped when target not in enabledTargets`() {
            val restrictedEngine = RuleEngine(
                rules = listOf(RuleLoader.loadRule(loadResource("/rules/instagram.json"))),
                enabledTargets = setOf(BlockTarget.HOME_FEED, BlockTarget.EXPLORE),
            )
            val root = fixture("instagram_reels_feed.xml")
            val result = restrictedEngine.classify("com.instagram.android", root)

            assertThat(result).isEqualTo(DetectionResult.NoMatch)
        }

        @Test
        fun `disabled rule never matches`() {
            val disabledRuleJson = loadResource("/rules/instagram.json")
                .replace("\"enabled\": true", "\"enabled\": false")
            val disabledEngine = RuleEngine(rules = listOf(RuleLoader.loadRule(disabledRuleJson)))
            val root = fixture("instagram_home_feed.xml")

            assertThat(disabledEngine.classify("com.instagram.android", root))
                .isEqualTo(DetectionResult.NoMatch)
        }
    }

    // =========================================================================
    // RuleEngine edge-case tests
    // =========================================================================

    @Nested
    inner class RuleEngineEdgeCases {

        @Test
        fun `empty rule list always returns NoMatch`() {
            val emptyEngine = RuleEngine(rules = emptyList())
            val root = fixture("facebook_home_feed.xml")

            assertThat(emptyEngine.classify("com.facebook.katana", root))
                .isEqualTo(DetectionResult.NoMatch)
        }

        @Test
        fun `Match result carries correct appPackage and matchedRule format`() {
            val root = fixture("facebook_home_feed.xml")
            val match = engine.classify("com.facebook.katana", root) as DetectionResult.Match

            assertThat(match.appPackage).isEqualTo("com.facebook.katana")
            assertThat(match.matchedRule).isEqualTo("facebook/HOME_FEED")
        }
    }

    // =========================================================================
    // M4: Repository-level granularity filtering (engine receives pre-filtered rules)
    // =========================================================================

    /**
     * Verifies the M4 architecture decision: [RuleRepository] strips disabled [BlockTarget]
     * entries from an [AppRule] *before* passing it to [RuleEngine]. The engine therefore
     * never sees the disabled target and returns [DetectionResult.NoMatch].
     *
     * This mirrors what [RuleRepository.enabledRules] does when the user disables SHORT_VIDEO
     * for Instagram: the Reels `blockTargets` entry is removed from the rule; only HOME_FEED
     * and EXPLORE entries remain. The engine should not match the Reels fixture.
     */
    @Nested
    inner class M4GranularityFiltering {

        @Test
        fun `engine with SHORT_VIDEO stripped from instagram rule returns NoMatch for Reels fixture`() {
            // Simulate what RuleRepository does when SHORT_VIDEO is disabled for Instagram:
            // load the rule and filter out the SHORT_VIDEO blockTarget entry.
            val fullRule = RuleLoader.loadRule(loadResource("/rules/instagram.json"))
            val filteredRule = fullRule.copy(
                blockTargets = fullRule.blockTargets.filter { it.target != BlockTarget.SHORT_VIDEO }
            )
            val filteredEngine = RuleEngine(rules = listOf(filteredRule))

            val root = fixture("instagram_reels_feed.xml")
            val result = filteredEngine.classify("com.instagram.android", root)

            assertThat(result).isEqualTo(DetectionResult.NoMatch)
        }

        @Test
        fun `engine with SHORT_VIDEO stripped still matches HOME_FEED for instagram home feed fixture`() {
            val fullRule = RuleLoader.loadRule(loadResource("/rules/instagram.json"))
            val filteredRule = fullRule.copy(
                blockTargets = fullRule.blockTargets.filter { it.target != BlockTarget.SHORT_VIDEO }
            )
            val filteredEngine = RuleEngine(rules = listOf(filteredRule))

            val root = fixture("instagram_home_feed.xml")
            val result = filteredEngine.classify("com.instagram.android", root)

            assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
            assertThat((result as DetectionResult.Match).target).isEqualTo(BlockTarget.HOME_FEED)
        }

        @Test
        fun `engine with all blockTargets stripped returns NoMatch regardless of fixture`() {
            val fullRule = RuleLoader.loadRule(loadResource("/rules/instagram.json"))
            val emptyRule = fullRule.copy(blockTargets = emptyList())
            val emptyEngine = RuleEngine(rules = listOf(emptyRule))

            // Even the home feed fixture should not match
            val root = fixture("instagram_home_feed.xml")
            assertThat(emptyEngine.classify("com.instagram.android", root))
                .isEqualTo(DetectionResult.NoMatch)
        }

        @Test
        fun `BlockTarget ALL sentinel in rule is always kept by engine regardless of enabledTargets`() {
            // Rules using BlockTarget.ALL should not be filtered by the enabledTargets guard
            // in the engine — the guard explicitly skips ALL from filtering.
            // Build a minimal rule using ALL as the target.
            val allTargetJson = """
                {
                  "appId": "testapp",
                  "appPackage": "com.test.app",
                  "version": 1,
                  "blockTargets": [
                    {
                      "target": "ALL",
                      "detectors": [
                        {"type": "PACKAGE_EVENT", "value": "com.test.app", "matchMode": "EXACT", "scope": "ANY_NODE"}
                      ],
                      "exclusions": []
                    }
                  ]
                }
            """.trimIndent()
            // Engine with only HOME_FEED enabled — ALL should still fire
            val engineHomeOnly = RuleEngine(
                rules = listOf(RuleLoader.loadRule(allTargetJson)),
                enabledTargets = setOf(BlockTarget.HOME_FEED),
            )
            // Build a minimal node tree that satisfies the PACKAGE_EVENT detector
            val rootNode = com.feederadicator.rules.model.NodeInfo(
                viewIdResourceName = null,
                contentDescription = null,
                text = null,
                className = null,
                packageName = "com.test.app",
                children = emptyList(),
            )
            val result = engineHomeOnly.classify("com.test.app", rootNode)
            assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
        }
    }

    // =========================================================================
    // RuleLoader tests
    // =========================================================================

    @Nested
    inner class RuleLoaderTests {

        @Test
        fun `loadRule parses facebook json without error`() {
            val json = loadResource("/rules/facebook.json")
            val rule = RuleLoader.loadRule(json)
            assertThat(rule.appId).isEqualTo("facebook")
            assertThat(rule.appPackage).isEqualTo("com.facebook.katana")
            assertThat(rule.blockTargets).isNotEmpty()
        }

        @Test
        fun `loadRule parses instagram json without error`() {
            val json = loadResource("/rules/instagram.json")
            val rule = RuleLoader.loadRule(json)
            assertThat(rule.appId).isEqualTo("instagram")
            assertThat(rule.appPackage).isEqualTo("com.instagram.android")
            assertThat(rule.blockTargets).hasSize(3)
        }

        @Test
        fun `loadRule ignores unknown fields (forward compatibility)`() {
            val json = """
                {
                  "appId": "testapp",
                  "appPackage": "com.test.app",
                  "version": 1,
                  "futureField": "should be ignored",
                  "blockTargets": []
                }
            """.trimIndent()
            val rule = RuleLoader.loadRule(json)
            assertThat(rule.appId).isEqualTo("testapp")
        }

        @Test
        fun `loadRule defaults enabled to true when field absent`() {
            val json = """
                {
                  "appId": "testapp",
                  "appPackage": "com.test.app",
                  "version": 1,
                  "blockTargets": []
                }
            """.trimIndent()
            val rule = RuleLoader.loadRule(json)
            assertThat(rule.enabled).isTrue()
        }
    }

    // =========================================================================
    // Helpers
    // =========================================================================

    /**
     * Loads a fixture XML from test resources and parses it into a [NodeInfo] tree.
     *
     * If the fixture file is missing, the error message tells you exactly which
     * `adb` commands to run to capture it.
     */
    private fun fixture(name: String) =
        FixtureParser.parse(
            checkNotNull(javaClass.getResourceAsStream("/fixtures/$name")) {
                "Fixture not found: /fixtures/$name\n" +
                "Run the following to capture it:\n" +
                "  adb shell uiautomator dump /sdcard/dump.xml\n" +
                "  adb pull /sdcard/dump.xml core/rules/src/test/resources/fixtures/$name"
            }
        )

    /** Loads a text resource from the test classpath. */
    private fun loadResource(path: String): String =
        checkNotNull(javaClass.getResourceAsStream(path)) {
            "Test resource not found: $path"
        }.bufferedReader().readText()
}
