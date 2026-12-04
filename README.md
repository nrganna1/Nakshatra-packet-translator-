# Nakshatra Pocket Translator

Native Android (Kotlin + Jetpack Compose) translator for **Telugu**, **English**, and **Hindi** with continuous speech listening, natural female voice output, and a foreground microphone service for lock-screen listening.

## Key Capabilities
- **Languages**: Telugu (`తెలుగు`), English, and Hindi (`हिन्दी`) — voice and text translation.
- **Continuous Speech Listening**: Real-time partial transcripts and automatic continuous listening with dedicated **Start Listening** and **Stop Listening** controls.
- **Background Mode (Screen-Locked Listening)**: Android `microphone` foreground service (`TranslatorForegroundService`) with `PARTIAL_WAKE_LOCK` and a persistent notification with a **Stop** action.
- **Natural Female Voice Output**: `TextToSpeech` voice selector prioritizing high-quality female voices for `te-IN`, `en-IN`/`en-US`, and `hi-IN`, with automatic mic pause/resume during playback.
- **Accurate Translation**: Powered by Gemini (`gemini-3.8-flash`) via Firebase AI Logic and Firebase App Check.

## Building with GitHub Actions
Push the repository to GitHub (`main` or `master` branch) or trigger **Build Nakshatra Pocket Translator APK** manually from the **Actions** tab.
The workflow (`.github/workflows/android-apk.yml`) automatically:
1. Sets up JDK 17, Android SDK, and Gradle `9.3.1`.
2. Restores `debug.keystore` from `debug.keystore.base64`.
3. Runs `:app:testDebugUnitTest`.
4. Builds and uploads `nakshatra-pocket-translator-debug-apk` (`app/build/outputs/apk/debug/app-debug.apk`).

Optional release APK signing in GitHub Actions: add repository secrets `KEYSTORE_BASE64`, `STORE_PASSWORD`, and `KEY_PASSWORD`.

## Local CLI Build
```bash
[ -f debug.keystore ] || base64 -d debug.keystore.base64 > debug.keystore
gradle :app:testDebugUnitTest
gradle :app:assembleDebug
```
