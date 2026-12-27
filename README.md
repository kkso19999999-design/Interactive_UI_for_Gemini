# Interactive_UI_for_Gemini

An **Obsidian Studio** companion for `gemini.google.com` available as both an **Android APK** and a **Chrome / Chromium Desktop Extension** (Chrome, Edge, Brave, Arc, Vivaldi).

> **Disclaimer:** Independent, unofficial companion tool for Google Gemini — not affiliated with, endorsed by, or sponsored by Google.

## Quick Downloads (Pre-built Artifacts)

| Platform | File | Notes |
| --- | --- | --- |
| **Android** | [`Interactive_UI_for_Gemini.apk`](Interactive_UI_for_Gemini.apk) | Compiled debug APK (`android/` source) with file upload & browser-style permissions |
| **Chrome / Chromium** | [`Interactive_UI_for_Gemini-Chrome-Extension.crx`](Interactive_UI_for_Gemini-Chrome-Extension.crx) | Packed Chrome extension (v1.0.0 `.crx`; see `extension/` for v1.0.1 source without the `tabs` permission) |

## Repository Structure

```text
Interactive_UI_for_Gemini/
├── Interactive_UI_for_Gemini.apk                    # Compiled Android APK
├── Interactive_UI_for_Gemini-Chrome-Extension.crx   # Packed Chrome extension (.crx)
├── README.md                                        # Project overview & setup
├── PRIVACY.md                                       # Local-only privacy policy
├── android/                                         # Android app source (Kotlin / Jetpack Compose)
└── extension/                                       # Chrome / Chromium MV3 extension source
    ├── chrome/                                      # Manifest & MV3 service worker
    └── shared/                                      # Content script, double-sandboxed preview host, Studio UI & icons
```

---

## Mobile App (Android)

An Obsidian Studio WebView container for `gemini.google.com` featuring:
- **Inline & full-screen sandboxed HTML/SVG multi-canvas previews** (code peek toggle, backdrop switcher, edit & replay)
- **Preview Only vs Code & Preview** display mode
- **Quick Skill Prompt Injection & Auto-Attach** (6 built-in presets + custom skills)
- **Offline chat snapshots** stored locally with Room
- **Browser-style file uploads & site permissions** (`onShowFileChooser` with Files, Photos, Camera, and Video options; Camera/Mic/Location permission prompts + `DownloadManager` support)

> **Author's Test Note (4G Network):** In the author's tests on Android over a **4G network**, loading the **sidebar button** and the **model selector** can take some extra time (sometimes around a minute or so). Once loaded, both work normally.

### Build the Android APK from Source
Open `android/` in [Android Studio](https://developer.android.com/studio) or run:
```bash
cd android
./gradlew assembleDebug
```
The compiled APK is output to `android/app/build/outputs/apk/debug/app-debug.apk`.
GitHub Actions ([`.github/workflows/build-apk.yml`](.github/workflows/build-apk.yml)) also builds a debug APK automatically whenever files under `android/` change and commits it to the repo root.

---

## Desktop Browser Extension (Chrome / Chromium)

Same Obsidian Studio workflow directly inside Chrome, Edge, Brave, Arc, or Vivaldi:
- **Double-sandboxed live previews** on `https://gemini.google.com/*` (`sandbox.html` + inner `sandbox="allow-scripts"` iframe without `allow-same-origin` — isolated from Gemini's CSP, Trusted Types, cookies, and extension APIs)
- **Full-screen preview modal** with Live Code Editor, Desktop/Mobile viewport toggle, Obsidian/Light/Checkerboard backdrop cycle, Replay, Copy, and Download
- **Preview Only vs Code & Preview** toggle
- **Floating Obsidian Dock** on Gemini pages + **Popup / Side Panel / Full Tab Studio UI**
- **Skill prompt presets & Auto-Attach**, custom skills, right-click *"Import selection as HTML/SVG Canvas"*, and **offline JSON-exportable chat snapshots**

### Version Note (`v1.0.1`)
- The `"tabs"` permission has been **removed** from `extension/chrome/manifest.json` in `v1.0.1` to eliminate the broad *"Read your browsing history"* store warning. All existing functionality relies only on `"host_permissions": ["https://gemini.google.com/*"]`, `"activeTab"`, `"storage"`, `"sidePanel"`, and `"contextMenus"`.
- The top-level `.crx` file was packed from the earlier `v1.0.0` build; you can repack a fresh `.crx` from `extension/` whenever you'd like it updated.

### Install Unpacked
1. Copy the contents of `extension/shared/` and `extension/chrome/` into a single folder.
2. Open `chrome://extensions` (or `edge://extensions` / `brave://extensions`).
3. Turn on **Developer mode** (top right), click **Load unpacked**, and select that folder.
4. Open `https://gemini.google.com` and click the extension icon (or **Side** to dock it in the Side Panel).

---

## Privacy
All canvases, skills, preferences, and snapshots stay strictly on your device. See [`PRIVACY.md`](PRIVACY.md).
