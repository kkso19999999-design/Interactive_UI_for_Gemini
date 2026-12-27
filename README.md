# Interactive_UI_for_Gemini

An Android Obsidian Studio web container for `gemini.google.com` with skill prompt injection, inline and full-screen sandboxed HTML/SVG multi-canvas previews, adaptive Web UI sync, and MHTML plus structured offline chat snapshots.

## Build an APK on GitHub Actions

This repository includes `.github/workflows/build-apk.yml`, which compiles a debug APK on every push or pull request to `main` (and can also be triggered manually from the **Actions** tab via **Run workflow**).

To download the APK:
1. Open the **Actions** tab in GitHub.
2. Select the latest **Build Android APK** run.
3. Download the `Interactive_UI_for_Gemini-debug-apk` artifact and extract the `.apk` file.

## Build Locally

**Prerequisites:** [Android Studio](https://developer.android.com/studio)

1. Open this directory in Android Studio.
2. *(Optional)* Copy `.env.example` to `.env` and set `GEMINI_API_KEY` if you want to package an API key into `BuildConfig`.
3. Build via **Build → Build Bundle(s) / APK(s) → Build APK(s)** or run:
   ```bash
   ./gradlew assembleDebug
   ```
   The output APK will be at `app/build/outputs/apk/debug/app-debug.apk`.
