package com.feederadicator.rules

import java.security.MessageDigest
import java.util.UUID

/**
 * Pure-JVM (no Android SDK) helper for strict-mode PIN hashing and delay evaluation.
 *
 * This object is intentionally side-effect-free and stateless so it can be tested without
 * an Android device or emulator.
 *
 * **PIN storage**: the PIN is never stored in plain text. Only the salted SHA-256 hash is
 * persisted in DataStore. The salt is a random UUID generated once during setup.
 */
object StrictModeEvaluator {

    // ── PIN helpers ───────────────────────────────────────────────────────────

    /**
     * Generates a fresh random salt string (UUID v4).
     * Call once during PIN setup; persist alongside the hash.
     */
    fun generateSalt(): String = UUID.randomUUID().toString()

    /**
     * Returns the hex-encoded SHA-256 digest of `"$salt:$pin"`.
     *
     * The salt is prepended before the PIN to prevent rainbow-table attacks.
     */
    fun hashPin(pin: String, salt: String): String {
        val bytes = MessageDigest.getInstance("SHA-256")
            .digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    /**
     * Returns `true` if [pin] hashes to [storedHash] using [salt].
     *
     * Uses a constant-time-ish comparison (String equality on hex; sufficient for local
     * stored hashes since there is no network timing channel).
     */
    fun checkPin(pin: String, salt: String, storedHash: String): Boolean {
        if (salt.isBlank() || storedHash.isBlank()) return false
        return hashPin(pin, salt) == storedHash
    }

    // ── Delayed-disable helpers ───────────────────────────────────────────────

    /**
     * Returns `true` when the delayed-disable countdown has fully elapsed.
     *
     * - If [requestedAtMs] is `0` → no request pending → returns `false`.
     * - If [delayMinutes] is `0` → instant disable → always returns `true` (when requested).
     */
    fun isDelayExpired(requestedAtMs: Long, delayMinutes: Int, nowMs: Long): Boolean {
        if (requestedAtMs == 0L) return false
        val expiresAtMs = requestedAtMs + delayMinutes * 60_000L
        return nowMs >= expiresAtMs
    }

    /**
     * Returns how many milliseconds remain until the delayed disable fires.
     *
     * Returns `0L` when already expired or when no request is pending.
     */
    fun remainingDelayMs(requestedAtMs: Long, delayMinutes: Int, nowMs: Long): Long {
        if (requestedAtMs == 0L) return 0L
        val expiresAtMs = requestedAtMs + delayMinutes * 60_000L
        return maxOf(0L, expiresAtMs - nowMs)
    }

    // ── Allowed delay options (shown in settings slider) ─────────────────────

    /** Discrete delay values (minutes) the user can choose. 0 = instant. */
    val ALLOWED_DELAYS = listOf(0, 5, 10, 20, 30, 60)

    /** Default delay minutes if the user hasn't configured strict mode yet. */
    const val DEFAULT_DISABLE_DELAY_MINUTES = 20
}
