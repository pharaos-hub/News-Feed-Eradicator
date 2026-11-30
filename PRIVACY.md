# Privacy Policy — Feed Eradicator

**Last updated:** November 2026

## Summary

Feed Eradicator is a 100% on-device tool. **It never collects, transmits, or stores any personal data outside your device.**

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

Feed Eradicator stores the following data **locally on your device only**, in encrypted or system-protected storage:

| Data | Where stored | Purpose |
|---|---|---|
| Per-app blocking toggles | DataStore | Remembers your on/off choices |
| Block schedule (days/hours) | DataStore | Runs the schedule you configure |
| Strict mode PIN (hashed) | EncryptedSharedPreferences | Protects strict mode from easy bypass |
| Block event log (app, timestamp, duration) | Room database (local SQLite) | Powers the Stats dashboard |
| Unlock event log (duration, timestamp) | Room database (local SQLite) | Tracks daily unlock cap usage |

None of this data is transmitted to any server, shared with any third party, or backed up to cloud services (Android backup is disabled).

---

## Network access

Feed Eradicator **does not have the `INTERNET` permission** in its Milestone 1–9 releases. It cannot make network requests.

If the optional Milestone 10 feature (remote rule updates) is enabled, the app will:
- Download rule definition files (JSON) from a CDN operated by the developer.
- Verify each file's SHA-256 digest before applying it.
- Never transmit any user data, device identifiers, or usage statistics in these requests.
- Fall back to the bundled rules if the network is unavailable or validation fails.

The optional remote rule update feature will be clearly disclosed in-app and in the Play Store listing when available.

---

## Children's privacy

Feed Eradicator is not directed at children under 13 and does not knowingly collect information from children.

---

## Contact

For privacy questions or requests, open an issue on the project's GitHub repository.
