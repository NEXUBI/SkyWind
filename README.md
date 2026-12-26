# SKY WIND

Personal offline-first audio studio for Android.

## First build
- Import audio files from device storage (MP3, WAV, FLAC, M4A, OGG supported by Android's media stack).
- Keep a local library of imported files.
- Play and pause selected audio.
- Remove items from the in-app library (original files are never deleted).

## Build APK
Every push to `main` triggers GitHub Actions. Open **Actions → Android APK → latest run → Artifacts** and download `sky-wind-debug-apk`. Install the APK on an Android device (allow installation from this source if Android asks).

This is the first functional foundation. Multitrack mixing, binaural generator, subliminal editor, project save/export and voice recording are planned next.


Build workflow is configured in `.github/workflows/android.yml`.

Build workflow updated: Android SDK is installed via setup-android action.

Version 0.2.0 includes Russian light-blue UI and a custom butterfly launcher icon.

Release workflow now builds a signed release APK and publishes it as a GitHub Release.
