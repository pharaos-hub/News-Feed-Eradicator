---
name: add-app
description: >
  Step-by-step workflow for adding a new social app to FeedEradicator's
  blocking rule set. Follow every step in order.
---

# Add a New App to FeedEradicator

Use this workflow whenever you want to add blocking support for a new social
media app.

---

## Prerequisites

- Android device or emulator with the target app installed
- ADB connected and authorized (`adb devices` shows your device)
- JDK on your machine (to run Gradle tests)

---

## Step 1 — Register the App

Open `core/rules/src/main/kotlin/com/feederadicator/rules/SupportedApps.kt` and
add an entry to `SupportedApps.ALL`:

```kotlin
SupportedApp(
    id          = "myapp",                       // short slug, lowercase, no spaces
    packageName = "com.example.myapp",           // exact Android package name
    displayName = "My App"                       // shown in the UI
)
```

> **Constraint**: `appId` must be unique. The slug is used as the JSON rule file
> name and as the DataStore key prefix.

---

## Step 2 — Capture AccessibilityNodeInfo from a Real Device

Navigate to the screen you want to block (e.g. the home feed), then dump the
view hierarchy:

```bash
# Capture to device storage
adb shell uiautomator dump /sdcard/feed_dump.xml

# Pull to your machine
adb pull /sdcard/feed_dump.xml .
```

Repeat for each screen that must **not** be blocked (search, messages, profile,
etc.) so you can identify exclusion content-descs or view IDs.

> ⚠️ **Never ship synthetic fixtures as production truth.** Always verify
> `resource-id` and `content-desc` values against a real dump.

---

## Step 3 — Identify Detectors and Exclusions

Open the XML dump(s) and look for:

| What to find | Where to look |
|---|---|
| **Blocking view ID** | A `resource-id` unique to the feed RecyclerView (e.g. `com.example.myapp:id/feed_list`) |
| **Exclusion content-desc** | A `content-desc` that is present **only** on non-feed screens (e.g. `"Search"`, `"Messages"`) |

Prefer `VIEW_ID` detectors with `matchMode: "EXACT"` where possible; fall back
to `matchMode: "CONTAINS"` when the ID suffix is stable but the package prefix
varies across versions.

---

## Step 4 — Write the JSON Rule File

Create `app/src/main/assets/rules/{appId}.json` following this schema:

```json
{
  "appId":      "myapp",
  "appPackage": "com.example.myapp",
  "version":    1,
  "enabled":    true,
  "blockTargets": [
    {
      "target": "HOME_FEED",
      "detectors": [
        {
          "type":      "VIEW_ID",
          "value":     "com.example.myapp:id/feed_list",
          "matchMode": "EXACT",
          "scope":     "ANY_NODE"
        }
      ],
      "exclusions": [
        { "type": "CONTENT_DESC", "value": "Search",   "matchMode": "CONTAINS" },
        { "type": "CONTENT_DESC", "value": "Messages", "matchMode": "CONTAINS" }
      ]
    }
  ]
}
```

**Valid values:**
- `type`: `VIEW_ID` | `CONTENT_DESC`
- `matchMode`: `EXACT` | `CONTAINS`
- `scope`: `ANY_NODE` | `FOCUSED_NODE`
- `target`: `HOME_FEED` | `SHORT_VIDEO` | `EXPLORE` (extend `BlockTarget.kt` if adding new targets)

---

## Step 5 — Write Synthetic Fixture XMLs for Tests

Create two files under `core/rules/src/test/resources/fixtures/`:

1. `{appId}_home_feed.xml` — simulates the blocked screen
2. `{appId}_messages.xml` (or `_search.xml`) — simulates an excluded screen

Minimal template:

```xml
<?xml version="1.0" encoding="UTF-8"?>
<!-- ⚠️ SYNTHETIC fixture — view IDs/content-descs are approximate.
     Verify against a real device before shipping. -->
<node index="0" package="com.example.myapp" class="android.widget.FrameLayout"
      resource-id="" content-desc="" scrollable="false" bounds="[0,0][1080,2400]">
  <node index="0" package="com.example.myapp" class="android.widget.RecyclerView"
        resource-id="com.example.myapp:id/feed_list" content-desc="Feed"
        scrollable="true" bounds="[0,0][1080,2200]" />
</node>
```

**When a real device dump is available**, replace the synthetic file with the
real dump so tests reflect actual app behavior.

---

## Step 6 — Copy Rule JSON to Test Resources

```bash
cp app/src/main/assets/rules/{appId}.json \
   core/rules/src/test/resources/rules/{appId}.json
```

Both paths must be kept in sync when the rule is updated.

---

## Step 7 — Write Rule Engine Tests

Add a test class (or extend `RuleEngineM9Test.kt`) in
`core/rules/src/test/kotlin/com/feederadicator/rules/`:

```kotlin
@Test
fun `myapp home feed is blocked`() {
    val rule    = loadRule("myapp")
    val fixture = loadFixture("myapp_home_feed")
    val result  = engine.evaluate(rule, fixture)
    assertThat(result).isInstanceOf(DetectionResult.Match::class.java)
    assertThat((result as DetectionResult.Match).target).isEqualTo("HOME_FEED")
}

@Test
fun `myapp messages is not blocked`() {
    val rule    = loadRule("myapp")
    val fixture = loadFixture("myapp_messages")
    val result  = engine.evaluate(rule, fixture)
    assertThat(result).isInstanceOf(DetectionResult.NoMatch::class.java)
}
```

---

## Step 8 — Run Tests

```bash
./gradlew :core:rules:test
```

All new tests must be green before committing.

---

## Step 9 — Commit

```bash
git add .
git commit -m "feat: add blocking rules for My App"
git push origin main
```

---

## Checklist

- [ ] `SupportedApps.ALL` updated
- [ ] `app/src/main/assets/rules/{appId}.json` written
- [ ] `core/rules/src/test/resources/rules/{appId}.json` written (copy)
- [ ] `core/rules/src/test/resources/fixtures/{appId}_home_feed.xml` written
- [ ] `core/rules/src/test/resources/fixtures/{appId}_excluded.xml` written
- [ ] Rule engine tests written and green
- [ ] `./gradlew :core:rules:test build lint` — all green
