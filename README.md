# GOJO-Android

GOJO is a lightweight Kotlin/ViewBinding Android 9+ assistant foundation (`com.gojo.assistant`). Configured for Kotlin 1.9.20, AGP 8.2.0, `minSdk 26`, `compileSdk 34`, and `targetSdk 34`. APK assembly runs on GitHub Actions with Ubuntu, Java 17, and Gradle 8.5; do not build on the OPPO device.

## v2 implemented

- Custom adaptive Six Eyes launcher icon and rotating cyan/violet Canvas HUD; `limitless on` and `limitless off` change the visual mode.
- System strip with available RAM/storage, battery percentage/temperature, and actual local MCP listening status.
- Explicit one-shot Android speech UI only. There is no looping `SpeechRecognizer`, Vosk integration, wake-word listener, or owner speaker model.
- Local command router supports status, local screen-tree read, installed-app launch, HTTPS/HTTP URL opening, browser search, YouTube search, Home/Back, and Limitless visual mode. YouTube results are not auto-played.
- Optional Accessibility service reads a bounded visible tree locally and blocks it when selected English/Hindi banking, payment, OTP, PIN, password, or card markers are found. These keyword checks are best-effort, not a guarantee of detecting all sensitive content.
- `FLAG_SECURE` protects GOJO's own UI. Android does not allow GOJO to set that flag on another app's window or guarantee that another app's banking UI can be detected.
- Settings sanitize quoted base URLs, save provider/model IDs, encrypt entered provider/TTS/Whisper keys using AndroidKeyStore AES-GCM, report live permissions, and make real OpenAI-compatible chat-completions requests for each configured model ID. The “vision” check verifies only model endpoint availability; it does not send an image or prove vision capability.
- SAF image selection shows a local in-chat preview and full-screen pinch zoom. The selected image stays on-device; there is no remote image URL fetch, OCR, capture, or image analysis.
- “Import ZIP from Downloads” uses the Android document picker and safe path/size-bounded extraction into `filesDir/vosk-models/imported`. It does not install or activate a Vosk runtime/model; imported archives are local files only.
- Loopback Bearer-authenticated MCP at `http://127.0.0.1:8765/mcp` exposes only implemented status, sanitized screen read, installed app/HTTPS/search/YouTube launches, Back, Home, and Stop tools. `gojo-bridge` metadata and SKILL.md match this implemented set.
- GitHub Actions uploads `gojo-android-apk`.

## Not implemented

Vosk wake recognition and model downloads, owner voice enrollment, speech speaker verification, Groq Whisper transcription, ML Kit OCR, MediaProjection screen capture, image URL viewing, tap/type/swipe automation, multi-step LLM planner, YouTube auto-play, foreground overlay pill/target highlight, TTS, flashlight/media/download/file tools, and the rest of the originally requested MCP methods are not implemented. Unsupported actions are not advertised as tools. No autonomous or dry-run execution mode exists.

Android controls microphone availability, screen-capture consent, Accessibility and overlay grants, background-service lifetime, and whether external speech recognition uses network services. No raw microphone audio is recorded by GOJO. Never enter device PINs, passwords, OTPs, CVVs, or banking data.

## Build

Pushes to `main` and `workflow_dispatch` run `.github/workflows/build-apk.yml`. Download the artifact from a successful Actions run. The workflow invokes `gradle assembleDebug --no-daemon` on `ubuntu-latest` with Java 17 and Gradle 8.5.
