# Tacta Counter for Android

Native Android app for counting the visible white points on Tacta cards from a board photo. Point detection and scoring run on the phone. The app does not upload or save photos or match results.

The app is available in English, Spanish and Brazilian Portuguese. It follows the phone's language and uses English for any other one. On Android 13 and later, its language can also be changed in system settings.

## Build with Docker

Install Docker Desktop or Docker Engine. No local Android Studio, Android SDK, Gradle, or JDK is needed.

Build the debug APK:

```sh
./scripts/build-android.sh
```

The APK is written to `build-output/tacta-counter-debug.apk`. The first build downloads the pinned Gradle/JDK container and Android SDK packages. Docker caches the Gradle downloads under `.gradle-docker-cache/` for later builds.

Run JVM tests inside Docker:

```sh
./scripts/test-android.sh
```

Tests run in an x86_64 container (emulated on Apple Silicon) because Robolectric has no Linux arm64 runtime. The first run downloads about 200 MB for it and caches it under `.gradle-docker-cache/`.

Install the APK on an Android phone by copying it to the device and opening it. Android may ask to allow app installs from the file manager used to open it.

## Try it without installing

If you just want to count points without installing an app, a web version that runs entirely in the browser is available at [robsonbaioco.github.io/tacta_counter](https://robsonbaioco.github.io/tacta_counter/) ([source](https://github.com/robsonbaioco/tacta_counter)).
