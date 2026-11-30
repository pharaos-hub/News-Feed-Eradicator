package com.feederadicator.rules

import com.google.common.truth.Truth.assertThat
import org.junit.jupiter.api.Nested
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance

/**
 * Unit tests for [UnlockEvaluator]. No Android SDK or device required.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class UnlockEvaluatorTest {

    private val NOW = 1_700_000_000_000L  // arbitrary fixed "now" epoch ms

    // =========================================================================
    // isUnlockActive
    // =========================================================================

    @Nested
    inner class IsUnlockActive {

        @Test
        fun `null expiresAt returns false (no unlock)`() {
            assertThat(UnlockEvaluator.isUnlockActive(null, NOW)).isFalse()
        }

        @Test
        fun `expiresAt in future returns true (unlock active)`() {
            assertThat(UnlockEvaluator.isUnlockActive(NOW + 60_000, NOW)).isTrue()
        }

        @Test
        fun `expiresAt exactly now returns false (exclusive boundary)`() {
            assertThat(UnlockEvaluator.isUnlockActive(NOW, NOW)).isFalse()
        }

        @Test
        fun `expiresAt in past returns false (unlock expired)`() {
            assertThat(UnlockEvaluator.isUnlockActive(NOW - 1, NOW)).isFalse()
        }

        @Test
        fun `5 minute unlock is active 4 minutes in`() {
            val expiresAt = NOW + 5 * 60_000L
            assertThat(UnlockEvaluator.isUnlockActive(expiresAt, NOW + 4 * 60_000L)).isTrue()
        }

        @Test
        fun `5 minute unlock is expired 5 minutes in`() {
            val expiresAt = NOW + 5 * 60_000L
            assertThat(UnlockEvaluator.isUnlockActive(expiresAt, NOW + 5 * 60_000L)).isFalse()
        }
    }

    // =========================================================================
    // remainingMs
    // =========================================================================

    @Nested
    inner class RemainingMs {

        @Test
        fun `null expiresAt returns 0`() {
            assertThat(UnlockEvaluator.remainingMs(null, NOW)).isEqualTo(0L)
        }

        @Test
        fun `returns ms until expiry when active`() {
            assertThat(UnlockEvaluator.remainingMs(NOW + 300_000L, NOW)).isEqualTo(300_000L)
        }

        @Test
        fun `returns 0 when expired (not negative)`() {
            assertThat(UnlockEvaluator.remainingMs(NOW - 1_000L, NOW)).isEqualTo(0L)
        }

        @Test
        fun `returns exactly 0 at boundary`() {
            assertThat(UnlockEvaluator.remainingMs(NOW, NOW)).isEqualTo(0L)
        }
    }

    // =========================================================================
    // computeNewUsed
    // =========================================================================

    @Nested
    inner class ComputeNewUsed {

        @Test
        fun `under cap returns new total`() {
            assertThat(UnlockEvaluator.computeNewUsed(10, 5, 60)).isEqualTo(15)
        }

        @Test
        fun `exactly reaching cap returns new total`() {
            assertThat(UnlockEvaluator.computeNewUsed(55, 5, 60)).isEqualTo(60)
        }

        @Test
        fun `exceeding cap returns null (unlock denied)`() {
            assertThat(UnlockEvaluator.computeNewUsed(58, 5, 60)).isNull()
        }

        @Test
        fun `zero used + full cap request at cap limit is allowed`() {
            assertThat(UnlockEvaluator.computeNewUsed(0, 60, 60)).isEqualTo(60)
        }

        @Test
        fun `cap 0 means unlimited - returns accumulated total`() {
            assertThat(UnlockEvaluator.computeNewUsed(999, 15, 0)).isEqualTo(1014)
        }

        @Test
        fun `already at cap returns null`() {
            assertThat(UnlockEvaluator.computeNewUsed(60, 5, 60)).isNull()
        }
    }
}
