# Feed Eradicator 🧘

**Feed Eradicator** is an open-source Android app (Kotlin + Jetpack Compose) that works like the
[News Feed Eradicator](https://west.io/news-feed-eradicator/) Chrome extension — but for mobile
social apps. When you open a supported app and land on the home feed, the feed area is replaced by
a calm screen showing a rotating motivational quote or your own custom message.

Messages, Search, Profiles, and Posting remain fully usable.

---

## Supported apps

| App | Home Feed | Short Video | Explore |
|---|---|---|---|
| Facebook | ✅ | ✅ | — |
| Instagram | ✅ | ✅ (Reels) | ✅ |
| YouTube | ✅ | ✅ (Shorts) | — |
| Reddit | ✅ | — | ✅ |
| X (Twitter) | ✅ | — | — |
| TikTok | ✅ | ✅ | — |
| LinkedIn | ✅ | — | — |
| Threads | ✅ | — | — |

---

## How it works

Feed Eradicator uses Android's **Accessibility Service** to detect when the feed area of a
supported app is visible, then draws a replacement overlay window over it using
`WindowManager`. The overlay is a Compose UI — it never intercepts your taps to the
underlying app's navigation bar.

All detection happens on-device. No data ever leaves your phone. See [PRIVACY.md](PRIVACY.md).

---

## Architecture

```
:app                    → Navigation host, Hilt graph root
:core:rules             → Pure-Kotlin rule engine (JVM testable, no Android deps)
:core:accessibility     → AccessibilityService, NodeInfoConverter
:core:overlay           → OverlayManager, Compose overlay window
:core:data              → Room DB, DataStore, repositories
:core:schedule          → WorkManager jobs for schedule enforcement
:core:unlock            → Temporary unlock, friction gate, strict mode
:feature:onboarding     → Permission disclosure and setup wizard
:feature:home           → Per-app toggles and status
:feature:settings       → Granularity, schedule, strict mode editor
:feature:stats          → Blocks dashboard, streaks, time-saved
```

---

## Getting started

### Prerequisites

- Android Studio Ladybug (2024.2) or later
- JDK 17+
- Android SDK Platform 35, Build-Tools 35

### Build

```bash
git clone https://github.com/<your-org>/feed-eradicator
cd feed-eradicator
./gradlew assembleDebug
```

### Run tests

```bash
./gradlew :core:rules:test           # JVM-only rule engine tests (no device needed)
./gradlew test                       # All unit tests
./gradlew lint                       # Lint + detekt
./gradlew connectedAndroidTest       # Instrumented tests (requires emulator/device)
```

### Install on device

```bash
./gradlew installDebug
```

Then open Feed Eradicator and follow the onboarding to grant Accessibility and Overlay permissions.

---

## Adding a new app rule

Use the `/add-app` workflow (see `.agent/skills/add-app/SKILL.md`) or follow these steps:

1. Open the target app on your phone/emulator and navigate to its home feed.
2. Capture the view hierarchy:
   ```bash
   adb shell uiautomator dump /sdcard/dump.xml
   adb pull /sdcard/dump.xml core/rules/src/test/resources/fixtures/<appname>_home_feed.xml
   ```
3. Examine the XML and identify stable view IDs and content descriptions for the feed area.
4. Create `app/src/main/assets/rules/<appname>.json` following the [rule schema](docs/rule-schema.json).
5. Add a fixture-based test in `core/rules/src/test/kotlin/com/feederadicator/rules/RuleEngineTest.kt`.
6. Run `./gradlew :core:rules:test` — all tests must pass.

---

## iOS

> **iOS is not currently supported.**
>
> iOS has no inter-app overlay API equivalent to Android's `AccessibilityService` +
> `WindowManager`. A third-party app cannot draw over the feed of Instagram, TikTok, or any
> other installed app.
>
> A future iOS version could use:
> - **Screen Time API** — to limit or schedule access to specific apps on a timer.
> - **Safari Content Blocker extension** — to hide the feed on the web versions of social
>   sites when browsed in Safari.
>
> Neither of these can intercept the native-app feed the way this Android app can.

---

## Contributing

PRs welcome. Please read [PRIVACY.md](PRIVACY.md) before adding any data collection.

---

## License

Apache 2.0 — see [LICENSE](LICENSE).
