package com.feederadicator.accessibility.di

/**
 * Hilt module for `:core:accessibility`.
 *
 * ─── M3 update ───────────────────────────────────────────────────────────────
 * The hard-coded [RuleEngine] provider from M1 has been removed.
 * [FeedEradicatorService] now injects [RuleRepository] directly and rebuilds
 * [RuleEngine] reactively when preferences change.
 *
 * All remaining accessibility-layer dependencies are satisfied by their own
 * [@Inject constructor][javax.inject.Inject] bindings or by [DataModule] and [OverlayModule].
 * ──────────────────────────────────────────────────────────────────────────────
 */
// No providers needed in this module for M3+.
// The file is kept so future milestones have a place to add accessibility-specific bindings.
