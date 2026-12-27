# GOJO-Android

A small Android 9+ Kotlin/ViewBinding foundation for a user-controlled assistant. Package: `com.gojo.assistant`. The project is configured for Kotlin 1.9.20, AGP 8.2.0, compile/target SDK 34, and min SDK 26. APKs are built on GitHub Actions (Java 17 / Gradle 8.5); this repository intentionally does not ask users to build on-device.

## Included and working foundation

- Obsidian HUD with a lightweight Canvas cyan/purple ring and a manually toggled Limitless visual state.
- System strip with available RAM/storage and battery level/temperature.
- Explicit one-shot Android speech UI; there is no looping `SpeechRecognizer`, `AudioRecord` wake listener, wake-word engine, or owner voiceprint. The wake toggle explains that limitation.
- Local command routing for status, accessibility-tree read, launching a matching installed app, opening/searching URLs, YouTube search, Home, and Back. YouTube search does not auto-play or auto-tap results.
- Optional Android Accessibility service reads a bounded visible tree locally and blocks it when banking/payment/credential terms appear. Enabling accessibility is a user action in Android Settings.
- API key encryption at rest using AndroidKeyStore AES-GCM; HTTPS-only provider settings and live chat/vision-model endpoint checks through the OpenAI-compatible chat-completions route. A vision model ID check is not image understanding; no image capture/upload is implemented.
- Loopback-only MCP server at `http://127.0.0.1:8765/mcp`, with a generated Bearer token, `gojo_status`, and `gojo_read_screen` tools. It is not exposed on the LAN. Android may stop the non-foreground service when the app is backgrounded or reclaimed.
- `gojo-bridge` plugin metadata and a skill description for the limited MCP tools.
- GitHub Actions workflow uploads the debug APK as `gojo-android-apk`.

## Not implemented (do not assume otherwise)

No always-on wake word, speaker verification/enrollment, continuous mic capture, overlay pill/target ring, MediaProjection capture, remote vision request, tap/type/swipe automation, multi-step planner, YouTube auto-play, voice replies, or full requested MCP tool set is included. No dry-run mode exists; unsupported commands explicitly return unavailable. The UI does not claim remote `FLAG_SECURE` control: Android apps cannot set another app's window flags. The app itself uses `FLAG_SECURE` to protect its own window. Accessibility safety heuristics are not a guarantee of detecting every sensitive screen.

Android controls microphone ownership, projection consent, accessibility, and overlay grants. A speech recognition provider may use its own service/network; this app does not upload raw audio or generate a speaker fingerprint. Never provide phone unlock credentials, passwords, OTPs, CVVs, or banking data.

## Build

Pushes to `main` run `.github/workflows/build-apk.yml`. Download the artifact from the completed Actions run. The workflow invokes `gradle assembleDebug --no-daemon` on `ubuntu-latest` with Java 17 and Gradle 8.5.
