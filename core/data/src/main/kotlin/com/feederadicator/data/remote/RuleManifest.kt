package com.feederadicator.data.remote

import kotlinx.serialization.Serializable

/**
 * Top-level manifest downloaded from the remote rules server.
 *
 * Example URL (configure via [RuleManifestFetcher.MANIFEST_URL]):
 *   https://feederadicator.example.com/rules/manifest.json
 */
@Serializable
data class RuleManifest(
    /** Manifest schema version. Currently always 1. */
    val version: Int,
    /** ISO-8601 timestamp when this manifest was generated. */
    val updatedAt: String,
    val rules: List<RemoteRuleEntry>,
)

/**
 * One entry in the remote manifest, describing where to fetch a single app's
 * rule JSON and how to verify it.
 */
@Serializable
data class RemoteRuleEntry(
    /** Must match the `appId` field inside the rule JSON (e.g. "instagram"). */
    val appId: String,
    /** HTTPS URL of the rule JSON file. */
    val url: String,
    /** Lowercase hex SHA-256 digest of the rule JSON content. */
    val sha256: String,
    /** Monotonically increasing version number. Only download when remote > cached. */
    val version: Int,
)
