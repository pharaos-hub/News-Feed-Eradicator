package com.feederadicator.rules.model

import kotlinx.serialization.Serializable

/**
 * The category of feed-like content that a [com.feederadicator.rules.model.BlockTargetRule]
 * targets.
 */
@Serializable
enum class BlockTarget {
    /** The main chronological or algorithmic home feed (e.g. Facebook News Feed, Instagram Home). */
    HOME_FEED,

    /** Short-form vertical video surfaces (e.g. Instagram Reels, Facebook Watch, TikTok). */
    SHORT_VIDEO,

    /** Discovery/algorithmic browse surfaces (e.g. Instagram Explore, Reddit Popular). */
    EXPLORE,

    /** Every screen in the app. Use sparingly; may block Messages, Search, etc. */
    ALL,
}
