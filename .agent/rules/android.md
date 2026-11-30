# Workspace Rules — Feed Eradicator (Android)

## Code standards
- All Kotlin code must compile with `jvmTarget = "17"`.
- All new public functions and classes require a KDoc comment.
- Preserve all existing KDoc and inline comments unless changing the code they describe.
- Use `sealed class` / `sealed interface` for all result/state types.
- Prefer `object` for stateless utilities (e.g., `RuleLoader`, `FixtureParser`, `NodeInfoConverter`).

## Module rules
- `:core:rules` must have **zero Android SDK dependencies** (pure Kotlin JVM module).
  Any Android import in `:core:rules` is a build error.
- `:core:accessibility` may depend on `:core:rules` but **not** on `:feature:*` modules.
- Feature modules may depend on `:core:*` but **not** on each other.
- The `:app` module is the only Hilt entry point (`@HiltAndroidApp`).

## Testing rules
- Every new `RuleEngine` path (new app rule, new detector type) must have a corresponding
  JVM unit test in `RuleEngineTest.kt` using a fixture XML file.
- Fixture XML files that are **synthetic** (not from a real device) must be marked with
  `⚠️  UNVERIFIED SELECTORS` in their header comment.
- `./gradlew build test lint` must be green before committing any milestone.

## Privacy rules
- No network calls without an explicit `INTERNET` permission addition reviewed in the PR.
- No logging of accessibility node text content (`node.text`) at INFO or higher.
- All PII stored on-device must use `EncryptedSharedPreferences` or Room with
  `SupportSQLiteOpenHelper` encrypted variant.

## Milestone gate
- Do not start the next milestone until the current Walkthrough artifact is approved.
- Each Walkthrough artifact must include: changed files, test results summary, and a list of
  any `TODO` comments introduced.

## Selector hygiene
- Every `VIEW_ID` detector value must include a comment in the fixture XML noting the
  FB/IG app version it was captured from (once real dumps are available).
- When a test breaks after an app update, create a new fixture file (e.g.
  `facebook_home_feed_v450.xml`) rather than overwriting the existing one.
