# Interactive_UI_for_Gemini — Browser Extensions

Bring the same Obsidian Studio experience from the Android app straight into desktop browsers (**Chrome / Edge / Brave / Arc / Vivaldi** and **Firefox Desktop**).

## Features
- **Live sandboxed inline HTML & SVG previews** directly inside `gemini.google.com` (`sandbox="allow-scripts"` with isolated opaque origin)
- **Full-screen sandbox modal** with **Live Code Editor**, **Desktop / Mobile viewport toggle**, **Obsidian / Light / Checkerboard backdrop cycle**, **Replay**, **Copy**, and **Download**
- **Preview Only vs Code & Preview** instant toggle
- **Quick Skill Prompt Injection + Auto-Attach** (all 6 built-in presets + create/delete custom skills)
- **Floating Obsidian Dock** on `gemini.google.com` + **Popup / Side Panel / Sidebar / Full Tab Studio UI**
- **Offline chat snapshots** (messages + canvases) saved locally with JSON export
- **Right-click context menu**: *"Import selection as HTML/SVG Canvas"*

## Install on Chrome / Edge / Brave / Chromium
1. Open `chrome://extensions` (or `edge://extensions` / `brave://extensions`).
2. Turn on **Developer mode** (top right).
3. Click **Load unpacked** and select `extension/dist/chrome` (or the extracted `Interactive_UI_for_Gemini-Chrome-Extension` folder).
4. Open `https://gemini.google.com` and click the extension icon (or **Side** to pin it in Chrome's Side Panel).

## Install on Firefox Desktop
1. Open `about:debugging#/runtime/this-firefox`.
2. Click **Load Temporary Add-on…** and select `manifest.json` inside `extension/dist/firefox` (or `Interactive_UI_for_Gemini-Firefox-Extension`).
3. To install permanently in Firefox, zip the contents of `dist/firefox` and submit it as an **unlisted (self-distributed)** signed `.xpi` at `https://addons.mozilla.org/developers/` — Mozilla signs it automatically so you can install it forever without temporary mode.

## Firefox for Android
Firefox for Android **Release** blocks arbitrary unsigned `.xpi` files. Your options:
1. **Unlisted signed `.xpi` (recommended for permanent install on Firefox Android Nightly/Beta/Release via Collection)**: Submit the Firefox build as unlisted on AMO (`addons.mozilla.org/developers`), add it to a custom collection, and install it on **Firefox Nightly for Android** (Settings → About → tap logo 5× → Custom Add-on Collection).
2. **USB live testing (`web-ext`)**: Works on Firefox Release, Beta, and Nightly for Android:
   ```bash
   npm install -g web-ext
   web-ext run --source-dir extension/dist/firefox --target=firefox-android
   ```
   *(Enable USB Debugging on Android + Remote debugging via USB in Firefox Android Settings.)*
