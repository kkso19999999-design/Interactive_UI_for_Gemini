# Privacy Policy — Interactive UI for Gemini

**Last updated:** December 27, 2026

Interactive UI for Gemini (both the Android app and the browser extensions) is an independent, unofficial companion tool for `gemini.google.com`. It is not affiliated with, endorsed by, or operated by Google.

## Data Collection & Storage
- **No external servers or analytics:** We do not collect, transmit, sell, or share any personal data, prompts, conversations, or browsing history with any developer-controlled server or third party.
- **Local storage only:** Saved HTML/SVG canvases, custom skill prompt presets, offline chat snapshots, and UI preferences are stored exclusively on your own device (`storage.local` in browser extensions; local Room/DataStore database in the Android app).
- **Site access scope:** The browser extension runs only on `https://gemini.google.com/*` to detect HTML/SVG code blocks, render sandboxed inline previews, and inject skill prompts you choose to apply. Sandboxed previews run inside an isolated `sandbox="allow-scripts"` frame without `allow-same-origin` access to your cookies or extension APIs.
- **Android permissions:** Camera, microphone, location, and file picker permissions are requested strictly on demand when you interact with upload, voice, camera, or location features inside the WebView—just like a standard mobile browser—and can be revoked at any time in Android Settings.

## Contact
If you have questions or find an issue, please open an issue in this repository once it is public.
