# Interactive UI for Gemini — Chrome / Chromium Extension

Bring the same Obsidian Studio experience from the Android app straight into desktop Chromium browsers (**Chrome, Edge, Brave, Arc, Vivaldi**).

## Features
- **Double-sandboxed live inline HTML & SVG previews** directly inside `gemini.google.com` (`sandbox.html` + inner `sandbox="allow-scripts"` iframe without `allow-same-origin`)
- **Full-screen sandbox modal** with **Live Code Editor**, **Desktop / Mobile viewport toggle**, **Obsidian / Light / Checkerboard backdrop cycle**, **Replay**, **Copy**, and **Download**
- **Preview Only vs Code & Preview** instant toggle
- **Quick Skill Prompt Injection + Auto-Attach** (all 6 built-in presets + create/delete custom skills)
- **Floating Obsidian Dock** on `gemini.google.com` + **Popup / Side Panel / Full Tab Studio UI**
- **Offline chat snapshots** (messages + canvases) saved locally with JSON export
- **Right-click context menu**: *"Import selection as HTML/SVG Canvas"*

## Install Unpacked
1. Copy the contents of `extension/shared/` and `extension/chrome/` into a single folder.
2. Open `chrome://extensions` (or `edge://extensions` / `brave://extensions`).
3. Turn on **Developer mode** (top right).
4. Click **Load unpacked** and select that folder.
5. Open `https://gemini.google.com` and click the extension icon (or **Side** to pin it in the Side Panel).
