# Nakshatra Pocket Translator

Android app source repository for the Nakshatra Pocket Translator.

## App requirements
- Telugu speech translated to selected English or Hindi.
- Continuous speech recognition while the app is active.
- Optional background microphone foreground service (user-controlled; microphone permission and Android notification permission required).
- Text-to-speech output with best available language voice; female voice availability depends on the installed TTS engine and voice packs.

## Build
The Android project source and GitHub Actions workflow are being added from the supplied project archive. Once the Gradle project is present, open **Actions** and run **Build Nakshatra Pocket Translator APK**. The debug APK will be published as a workflow artifact.

## Important
A successful cloud build and real-device checks are required before calling the APK production-ready. Android may restrict background microphone access, and TTS voice gender/quality depends on the device's installed voice data.
