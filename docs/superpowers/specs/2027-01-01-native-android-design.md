# Native Android Tacta Counter Design

## Intent

Build a native Android app for counting visible Tacta points from a photo of the finished board. It should keep the useful behavior of the existing browser project while providing Android-native screens and photo selection/capture. The detector and all image processing run on-device; photos are not uploaded or saved by the app.

## Goals

- Let a player take a board photo or choose an existing image.
- Detect visible white points, infer the six possible Tacta colors, and rank their scores.
- Let the player correct detected points, remove false positives, and add missed points.
- Support undo and restarting with another photo.
- Preserve the source app's privacy behavior: no photo upload and no persistent photo storage.
- Provide a usable result screen on common Android phone sizes.
- Compile the Android app in Docker so the host machine does not need Android Studio, Android SDK, Gradle, or a local JDK installation.

## Non-goals

- Accounts, cloud sync, match history, or multiplayer features.
- Changing Tacta's scoring rule: each visible white mark on a player's colored card is one point; ties share first place.
- Editing the source web application or its deployment.

## Approaches

1. **Native Kotlin app and detector port (selected).** Use a native Android UI and port the existing TypeScript image-processing pipeline to Kotlin. This preserves automatic photo counting and correction tools while making the app native.
2. **Native manual scorekeeper.** Easier to build, but loses automatic photo counting, the defining feature of the existing project.
3. **Android wrapper around the web app.** Reuses the current detector and UI, but the experience remains web-based rather than native.

## User flow and screens

### Start

Show the Tacta Counter name, a short explanation, and two clear actions: take a photo and choose a photo. The app requests camera access only when the player chooses capture. A picker selection uses Android's system photo picker where available.

### Processing

Show a progress state while image decoding, resizing, detection, and color grouping run away from the main UI thread. Handle invalid or unreadable images with a retry message.

### Results and correction

Show the board photo with detected points marked and a ranked score list. The list shows color, score, and shared ranks for ties. Tapping a detected marker offers the six colors and remove; tapping an unmarked location offers the six colors to add a point. Provide undo, show/hide markers, zoom/fit, and a new-photo action. Recompute totals from the current point list after each edit, matching the web app's behavior.

### State and privacy

Keep the selected image and point edits in memory for the current screen only. Do not add database, preferences, or network storage for photos or results. Starting over or leaving the app discards the working photo and corrections.

## Technical direction

- Build an Android-only app in Kotlin with Jetpack Compose for the screens and state presentation.
- Provide a Docker-based build entry point that installs and runs the Android build toolchain inside the container and writes the resulting APK into a host-mounted output directory. Document the exact build command and required Docker installation; do not require local Android SDK/Gradle/JDK setup.
- Use Android photo capture and system image selection, decode orientation correctly, and scale the working image to the existing detector's 2400-pixel maximum side.
- Port the existing pure TypeScript detector stages (white balance, candidate blobs, point validation, color grouping, and score ranking) to Kotlin. The authoritative source is `https://github.com/robsonbaioco/tacta_counter`, especially `src/cv/` and the edit/scoring behavior in `src/main.ts` and `src/ui/scoreboard.ts`. Keep thresholds and palette mapping aligned with that project.
- Run detection off the UI thread. Keep point coordinates in the scaled working-image coordinate space and map them to the displayed image for touch editing.
- Keep image processing independent of Android UI types where practical, taking an RGBA pixel buffer and returning detected points and colors.
- Include detector-level tests based on synthetic inputs and the source project's real photo fixtures in `tests/fixtures/`, including `expected.json` counts. The public repository includes three JPEG examples and manually counted expected scores for two of them; target the source test's ±3-point per-color tolerance and preserve the expected color sets.

## Constraints and open implementation calls

- The current workspace contains no Android project; this is a new app scaffold.
- Docker must be available on the host to build the APK; first build may download the container image and Android dependencies.
- The source repository is a TypeScript web app, so detector parity is a Kotlin port rather than shared code.
- Android minimum SDK, package identifier, app label/icon, and build tooling versions will be set to sensible current project defaults during implementation unless repository or environment constraints require otherwise.
- The current workspace is empty, so implementation must bring the relevant source fixtures into the Android project workspace.

## Acceptance criteria

- A player can choose or capture a board photo and receive a color-ranked score without network access.
- The result screen supports the source app's point correction actions and undo, and scores update immediately.
- Ties are ranked as shared positions.
- The app does not persist or upload the photo.
- The project builds as an Android application and includes automated checks for scoring and point-edit behavior.
- A documented Docker command builds the APK without local Android development tools and places it in the documented output directory.
