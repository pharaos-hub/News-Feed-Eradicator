package com.feederadicator.rules

/**
 * Pure-JVM evaluator that decides whether a temporary unlock is currently active.
 *
 * "Active" means: the user granted themselves a timed break and it has not yet expired.
 * While an unlock is active, [com.feederadicator.data.repository.RuleRepository] emits
 * an empty rules list → [com.feederadicator.accessibility.FeedEradicatorService] hides
 * the overlay automatically.
 *
 * This object has zero Android SDK dependencies, enabling fast JVM unit tests.
 */
object UnlockEvaluator {

    /**
     * Returns `true` if blocking should be **suppressed** right now because an unlock is active.
     *
     * @param unlockExpiresAtMs Epoch millisecond at which the unlock expires, or `null` if
     *                          no unlock is active.
     * @param nowMs             Current epoch millisecond (injected for testability).
     */
    fun isUnlockActive(unlockExpiresAtMs: Long?, nowMs: Long): Boolean {
        if (unlockExpiresAtMs == null) return false
        return nowMs < unlockExpiresAtMs
    }

    /**
     * Returns how many milliseconds remain in the current unlock, or `0` if none is active.
     *
     * @param unlockExpiresAtMs Epoch millisecond at which the unlock expires, or `null`.
     * @param nowMs             Current epoch millisecond.
     */
    fun remainingMs(unlockExpiresAtMs: Long?, nowMs: Long): Long {
        if (unlockExpiresAtMs == null) return 0L
        return maxOf(0L, unlockExpiresAtMs - nowMs)
    }

    /**
     * Returns the new daily-minutes-used total after granting a [durationMinutes] unlock,
     * capped at [capMinutes]. Returns `null` if the cap would be exceeded (unlock denied).
     *
     * @param currentUsedMinutes Minutes already consumed today.
     * @param durationMinutes    Requested unlock duration.
     * @param capMinutes         User's daily cap (0 means no cap enforced by evaluator — caller
     *                           should check before calling).
     */
    fun computeNewUsed(
        currentUsedMinutes: Int,
        durationMinutes: Int,
        capMinutes: Int,
    ): Int? {
        require(durationMinutes > 0) { "durationMinutes must be positive" }
        require(capMinutes >= 0)     { "capMinutes must be non-negative" }
        if (capMinutes == 0) return currentUsedMinutes + durationMinutes // 0 = unlimited
        val newUsed = currentUsedMinutes + durationMinutes
        return if (newUsed > capMinutes) null else newUsed
    }
}
