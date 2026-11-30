package com.feederadicator.rules

import com.feederadicator.rules.model.AppRule
import kotlinx.serialization.json.Json

/**
 * Deserializes [AppRule] instances from JSON strings.
 *
 * JSON is produced either from bundled assets (`app/src/main/assets/rules/*.json`)
 * or from the remote rule CDN (Milestone 10).
 *
 * Lenient parsing is enabled so that future schema additions (new fields) don't break
 * older app versions reading older rule files.
 */
object RuleLoader {

    private val json = Json {
        ignoreUnknownKeys = true   // forward-compatibility: new fields in newer rule schema
        isLenient = true
        coerceInputValues = true   // handle missing enum values gracefully
    }

    /**
     * Parses a single [AppRule] from a JSON string.
     *
     * @param jsonContent The raw JSON string content of a `*.json` rule file.
     * @return The parsed [AppRule].
     * @throws kotlinx.serialization.SerializationException on malformed JSON.
     */
    fun loadRule(jsonContent: String): AppRule =
        json.decodeFromString(AppRule.serializer(), jsonContent)

    /**
     * Parses a list of [AppRule]s from a JSON array string.
     *
     * @param jsonContent The raw JSON array string.
     * @return The parsed list of [AppRule]s.
     */
    fun loadRules(jsonContent: String): List<AppRule> =
        json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(AppRule.serializer()), jsonContent)
}
