package com.feederadicator.rules

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [StrictModeEvaluator].
 *
 * Pure JVM — no Android SDK required.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class StrictModeEvaluatorTest {

    // ── GenerateSalt ──────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class GenerateSalt {

        @Test
        fun `generateSalt returns non-blank string`() {
            assertThat(StrictModeEvaluator.generateSalt()).isNotEmpty()
        }

        @Test
        fun `generateSalt produces unique values each call`() {
            val s1 = StrictModeEvaluator.generateSalt()
            val s2 = StrictModeEvaluator.generateSalt()
            assertThat(s1).isNotEqualTo(s2)
        }
    }

    // ── HashPin ───────────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class HashPin {

        private val salt = "fixed-test-salt"

        @Test
        fun `hashPin is deterministic for same inputs`() {
            val h1 = StrictModeEvaluator.hashPin("1234", salt)
            val h2 = StrictModeEvaluator.hashPin("1234", salt)
            assertThat(h1).isEqualTo(h2)
        }

        @Test
        fun `hashPin returns 64-char hex string (SHA-256)`() {
            val hash = StrictModeEvaluator.hashPin("1234", salt)
            assertThat(hash).hasLength(64)
            assertThat(hash).matches("[0-9a-f]+")
        }

        @Test
        fun `hashPin differs for different PINs`() {
            val h1 = StrictModeEvaluator.hashPin("1234", salt)
            val h2 = StrictModeEvaluator.hashPin("5678", salt)
            assertThat(h1).isNotEqualTo(h2)
        }

        @Test
        fun `hashPin differs for different salts`() {
            val h1 = StrictModeEvaluator.hashPin("1234", "salt-a")
            val h2 = StrictModeEvaluator.hashPin("1234", "salt-b")
            assertThat(h1).isNotEqualTo(h2)
        }
    }

    // ── CheckPin ──────────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class CheckPin {

        private val salt = "test-salt-abc"
        private val correctPin = "9876"
        private val correctHash = StrictModeEvaluator.hashPin(correctPin, salt)

        @Test
        fun `checkPin returns true for correct PIN`() {
            assertThat(StrictModeEvaluator.checkPin(correctPin, salt, correctHash)).isTrue()
        }

        @Test
        fun `checkPin returns false for wrong PIN`() {
            assertThat(StrictModeEvaluator.checkPin("0000", salt, correctHash)).isFalse()
        }

        @Test
        fun `checkPin returns false when salt is blank`() {
            assertThat(StrictModeEvaluator.checkPin(correctPin, "", correctHash)).isFalse()
        }

        @Test
        fun `checkPin returns false when storedHash is blank`() {
            assertThat(StrictModeEvaluator.checkPin(correctPin, salt, "")).isFalse()
        }
    }

    // ── IsDelayExpired ────────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class IsDelayExpired {

        private val requestedAt = 1_000_000L  // ms

        @Test
        fun `returns false when no request pending (requestedAtMs == 0)`() {
            assertThat(StrictModeEvaluator.isDelayExpired(0L, 20, requestedAt + 999_999L)).isFalse()
        }

        @Test
        fun `returns false before delay elapses`() {
            val nowMs = requestedAt + 10 * 60_000L - 1  // 1ms before 10-min mark
            assertThat(StrictModeEvaluator.isDelayExpired(requestedAt, 10, nowMs)).isFalse()
        }

        @Test
        fun `returns true exactly at expiry`() {
            val nowMs = requestedAt + 10 * 60_000L
            assertThat(StrictModeEvaluator.isDelayExpired(requestedAt, 10, nowMs)).isTrue()
        }

        @Test
        fun `returns true after delay elapses`() {
            val nowMs = requestedAt + 10 * 60_000L + 500L
            assertThat(StrictModeEvaluator.isDelayExpired(requestedAt, 10, nowMs)).isTrue()
        }

        @Test
        fun `instant disable (delay=0) returns true immediately when requested`() {
            assertThat(StrictModeEvaluator.isDelayExpired(requestedAt, 0, requestedAt)).isTrue()
        }
    }

    // ── RemainingDelayMs ──────────────────────────────────────────────────────

    @Nested
    @TestInstance(TestInstance.Lifecycle.PER_CLASS)
    inner class RemainingDelayMs {

        private val requestedAt = 2_000_000L

        @Test
        fun `returns 0 when no request pending`() {
            assertThat(StrictModeEvaluator.remainingDelayMs(0L, 20, requestedAt + 1000L)).isEqualTo(0L)
        }

        @Test
        fun `returns correct remaining when mid-countdown`() {
            val nowMs = requestedAt + 5 * 60_000L  // halfway through 10-min delay
            val remaining = StrictModeEvaluator.remainingDelayMs(requestedAt, 10, nowMs)
            assertThat(remaining).isEqualTo(5 * 60_000L)
        }

        @Test
        fun `returns 0 after expiry`() {
            val nowMs = requestedAt + 20 * 60_000L + 1000L
            assertThat(StrictModeEvaluator.remainingDelayMs(requestedAt, 20, nowMs)).isEqualTo(0L)
        }

        @Test
        fun `returns full delay at the moment of request`() {
            val remaining = StrictModeEvaluator.remainingDelayMs(requestedAt, 20, requestedAt)
            assertThat(remaining).isEqualTo(20 * 60_000L)
        }
    }
}
