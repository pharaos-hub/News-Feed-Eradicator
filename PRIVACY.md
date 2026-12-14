# Privacy Policy — Feed Eradicator

**Last updated:** December 2026

## Summary

Feed Eradicator is a privacy-first application. **It never collects, transmits, or stores any personal data outside your device.**

---

## Data accessed via the Android Accessibility API

Feed Eradicator uses Android's Accessibility Service to detect when you are viewing a social media feed within supported apps (Facebook, Instagram, YouTube, Reddit, X, TikTok, LinkedIn, Threads).

Specifically, the service:
- **Reads the on-screen view hierarchy** (the tree of UI elements currently displayed) of supported apps, solely to determine whether the home feed area is visible.
- **Does not read, log, or retain** the text content of posts, messages, comments, or any personal information.
- **Does not intercept keystrokes** or touch events.
- **Does not access** contacts, location, camera, microphone, files, or clipboard.

The list of supported apps that are monitored is declared in the Accessibility Service configuration and can be inspected at any time. Only those apps are observed — there is no blanket access to all apps on your device.

### Why Accessibility API?

Android does not provide any other mechanism for a third-party app to detect which screen is active inside another running app. The Accessibility API is the only standard Android channel that makes Feed Eradicator's core function possible.

---

## Data stored on your device

Feed Eradicator stores the following data **locally on your device only**, in private system-protected storage:

| Data | Where stored | Purpose |
|---|---|---|
| Per-app blocking toggles | DataStore | Remembers your on/off choices |
| Block schedule (days/hours) | DataStore | Runs the schedule you configure |
| Strict mode PIN hash + salt | DataStore | Protects strict mode from easy bypass (plaintext PIN never stored) |
| Block event log (app, timestamp, duration) | Room database (local SQLite) | Powers the Stats dashboard |
| Unlock cap counter & timer | DataStore | Tracks daily unlock cap usage |
| Remote rule update toggle & timestamp | DataStore | Controls opt-in rule updates and shows last-updated status |
| Cached rule JSON files | Internal app files (`filesDir`) | Stores verified remote rule updates |

None of this data is transmitted to any server, shared with any third party, or backed up to cloud services (Android backup is disabled).

---

## Network access (Milestone 10 — Remote Rule Updates)

Feed Eradicator declares the `INTERNET` permission solely for **opt-in remote rule updates**:

- **Off by default:** Background rule checks only run if you opt in under **Settings → Rule updates**, or when you explicitly tap **Update now**.
- **Read-only HTTPS GET:** Requests only fetch a versioned rule manifest and rule JSON files; **no user data, device identifiers, IP logs, cookies, or usage statistics are transmitted**.
- **SHA-256 verification & schema validation:** Every downloaded rule file is checked against its declared SHA-256 digest and validated against the `AppRule` schema before caching. Any file failing validation is discarded.
- **Automatic local fallback:** If the device is offline, a download fails, or validation fails, the app seamlessly falls back to the rules bundled inside the APK.

---

## Children's privacy

Feed Eradicator is not directed at children under 13 and does not knowingly collect information from children.

---

## Contact

For privacy questions or requests, open an issue on the project's GitHub repository.
