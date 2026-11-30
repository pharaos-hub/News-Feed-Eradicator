package com.feederadicator.rules

/**
 * Metadata for a single social app that Feed Eradicator can monitor.
 *
 * Defined in `:core:rules` (pure JVM, no Android deps) so it can be referenced by
 * the rule engine, data layer, and feature modules without introducing circular deps.
 *
 * @param appId       Unique identifier matching the JSON rule filename (e.g. `"facebook"`).
 * @param appPackage  Android package name (e.g. `"com.facebook.katana"`).
 * @param displayName Human-readable name shown in the app UI.
 */
data class SupportedApp(
    val appId: String,
    val appPackage: String,
    val displayName: String,
)

/**
 * The canonical list of apps supported by Feed Eradicator.
 *
 * Each entry has a corresponding JSON rule file at `app/src/main/assets/rules/<appId>.json`.
 * Rule files for YouTube, Reddit, X, TikTok, LinkedIn and Threads are added in Milestone 9;
 * their entries are listed here so the UI can show them with a "coming soon" state.
 */
object SupportedApps {

    val ALL: List<SupportedApp> = listOf(
        SupportedApp("facebook",  "com.facebook.katana",         "Facebook"),
        SupportedApp("instagram", "com.instagram.android",       "Instagram"),
        SupportedApp("youtube",   "com.google.android.youtube",  "YouTube"),
        SupportedApp("reddit",    "com.reddit.frontpage",        "Reddit"),
        SupportedApp("x",         "com.twitter.android",         "X (Twitter)"),
        SupportedApp("tiktok",    "com.zhiliaoapp.musically",    "TikTok"),
        SupportedApp("linkedin",  "com.linkedin.android",        "LinkedIn"),
        SupportedApp("threads",   "com.instagram.barcelona",     "Threads"),
    )

    /**
     * Packages enabled by default when the user first installs the app.
     * Facebook and Instagram are on; others require the user to opt in.
     */
    val DEFAULT_ENABLED_PACKAGES: Set<String> = setOf(
        "com.facebook.katana",
        "com.instagram.android",
    )
}
