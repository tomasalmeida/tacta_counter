# Native Android Tacta Counter Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build a native Android app that counts visible Tacta points from a photo, allows score corrections, and compiles entirely inside Docker.

**Architecture:** A Kotlin/Jetpack Compose Android app handles photo selection, display, editing, and score state. A pure Kotlin RGBA detector ports `src/cv/` from the source repository and runs on a background dispatcher. A Docker image supplies the pinned JDK, Gradle, and Android SDK; a host script builds and copies the debug APK to `build-output/`.

**Tech Stack:** Kotlin 2.5.0, Jetpack Compose BOM 2026.04.01, AndroidX Activity/ExifInterface, JUnit, Docker, Android Gradle Plugin 9.5.0, Gradle 9.9.1, JDK 17, Android API 36 compile/target, minimum API 26.

**Spec:** `docs/superpowers/specs/2027-01-01-native-android-design.md`

## Global Constraints

- Use a native Kotlin app with Jetpack Compose.
- Run point detection locally; do not upload or persist photos or results.
- Keep image processing independent of Android UI types and on the UI-free RGBA model.
- Scale the working image to a maximum side of 2400 pixels and handle EXIF orientation.
- Preserve the source palette, detection thresholds, ranking, tie positions, edits, and undo behavior.
- Build and test using Docker; host setup requires Docker but no local Android SDK, Gradle, JDK, or Android Studio.
- Copy the resulting debug APK into the host `build-output/` directory.

## Review Focus

- EXIF-rotated and oversized photos must retain correct orientation and detector coordinates; pin with `photoDecodeAppliesExifOrientation` in Task 5 and `limitSizeNeverUpscalesAndCapsLongestSideAt2400` in Task 3.
- Empty or invalid images must produce a recoverable UI state; pin with `detectorReturnsEmptyForBlankImage` in Task 4 and `loadAndDetectRejectsNonImageContent` in Task 5.
- Similar hues, including purple/pink, must keep the source color grouping behavior; pin with `paletteSeparatesPurpleAndPinkFixture` in Task 4.
- Ties and color order must stay stable when points are added or removed; pin with `rankingUsesSharedPositionsAndPaletteOrderForTies` and `editingRecomputesScoresAfterLastColorPointRemoved` in Task 2.
- Touch edits on a zoomed or fitted image must map back to working-image coordinates; pin with `screenToImageCoordinatesRoundTripAtFitAndZoom` in Task 6.

---

## File Map

- `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`: Android project and pinned plugin/toolchain configuration.
- `app/build.gradle.kts`: Android app, Compose, ExifInterface, Robolectric, and unit-test dependencies.
- `Dockerfile`: pinned build container with JDK 17 and Android command-line SDK tools/platform packages.
- `scripts/build-android.sh`: host-facing Docker build command; writes `build-output/tacta-counter-debug.apk`.
- `scripts/test-android.sh`: runs JVM unit tests inside the same build container.
- `README.md`: Docker prerequisites, build/test commands, APK output location, installation steps, and privacy behavior.
- `app/src/main/AndroidManifest.xml`: app declaration, FileProvider, and required camera/file access declarations.
- `app/src/main/res/xml/file_paths.xml`: app-cache path exposed only to the camera capture activity through FileProvider.
- `app/src/main/java/com/tomasalmeida/tactacounter/MainActivity.kt`: Compose host and activity result launchers.
- `app/src/main/java/com/tomasalmeida/tactacounter/ui/StartScreen.kt`: take/select photo actions and error state.
- `app/src/main/java/com/tomasalmeida/tactacounter/ui/ResultScreen.kt`: image, markers, scores, toolbar, and correction controls.
- `app/src/main/java/com/tomasalmeida/tactacounter/ui/PhotoCanvas.kt`: fitted/zoomed image rendering, marker drawing, and coordinate transforms.
- `app/src/main/java/com/tomasalmeida/tactacounter/ui/ColorPicker.kt`: six Tacta color controls for add/recolor actions.
- `app/src/main/java/com/tomasalmeida/tactacounter/model/TactaColor.kt`: canonical color ids, labels, palette RGB, and ordering.
- `app/src/main/java/com/tomasalmeida/tactacounter/model/ScoreState.kt`: points, ranked scores, and bounded undo history.
- `app/src/main/java/com/tomasalmeida/tactacounter/cv/RgbaImage.kt`: image and detector result types.
- `app/src/main/java/com/tomasalmeida/tactacounter/cv/ImageOps.kt`: resize, white balance, planes, and integral box means.
- `app/src/main/java/com/tomasalmeida/tactacounter/cv/BlobFinder.kt`: adaptive thresholding and connected components.
- `app/src/main/java/com/tomasalmeida/tactacounter/cv/PointClassifier.kt`: background estimate, ring measurements, region test, thresholds, and duplicate suppression.
- `app/src/main/java/com/tomasalmeida/tactacounter/cv/ColorAssigner.kt`: hue histogram, clustering/splitting, palette naming, and detector score output.
- `app/src/main/java/com/tomasalmeida/tactacounter/data/PhotoLoader.kt`: content URI decoding, EXIF correction, resizing, and in-memory bitmap/RGBA conversion.
- `app/src/test/java/com/tomasalmeida/tactacounter/model/ScoreStateTest.kt`: score and edit behavior tests.
- `app/src/test/java/com/tomasalmeida/tactacounter/cv/`: image and detector tests.
- `app/src/test/resources/fixtures/`: copied source JPEGs and `expected.json` for detector parity.
- `app/src/test/java/com/tomasalmeida/tactacounter/data/PhotoLoaderTest.kt`: orientation, size, and bad-image tests.
- `app/src/test/resources/photo-rotated.jpg`: small JPEG with EXIF orientation 6 for the photo-loader unit test.

## Task 1: Create Android and Docker build skeleton

**Files:**
- Create: `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `app/build.gradle.kts`, `.gitignore`
- Create: `Dockerfile`, `scripts/build-android.sh`, `scripts/test-android.sh`, `README.md`
- Create: `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/tomasalmeida/tactacounter/MainActivity.kt`

**Interfaces:**
- Produces: `./scripts/build-android.sh` assembles the debug APK and copies it to `build-output/tacta-counter-debug.apk`.
- Produces: `./scripts/test-android.sh` runs `:app:testDebugUnitTest` inside the same container.

- [x] **Step 1: Create the minimal Android project**

Create the application and Compose configuration. Pin Gradle 9.9.1, JDK 17, AGP 9.5.0, Kotlin 2.5.0, Compose BOM 2026.04.01, and API 36. Configure `.gitignore` to exclude local Gradle state, `app/build/`, and `build-output/`.

- [x] **Step 2: Add Docker build and test scripts**

Docker installs Android platform/build tools inside the image. `build-android.sh` builds the image, mounts the workspace and `build-output/`, and runs `assembleDebug`; copy the APK to the output mount. `test-android.sh` invokes `:app:testDebugUnitTest`. The host scripts must not invoke a locally installed Gradle/JDK/SDK. Document Docker-only requirements and commands in `README.md`.

- [x] **Step 3: Build the starter APK and test task in Docker**

Run: `./scripts/test-android.sh && ./scripts/build-android.sh`
Expected: test task succeeds with zero tests and a non-empty `build-output/tacta-counter-debug.apk` exists.

- [x] **Step 4: Commit the scaffold**

```bash
git add settings.gradle.kts build.gradle.kts gradle.properties app Dockerfile scripts README.md
git commit -m "scaffold native Android app with Docker build"
```

## Task 2: Implement score model and reversible point edits

**Files:**
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/model/TactaColor.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/model/ScoreState.kt`
- Test: `app/src/test/java/com/tomasalmeida/tactacounter/model/ScoreStateTest.kt`

**Interfaces:**
- Produces: `enum class TactaColor(val label: String, val hue: Int, val spread: Int, val rgb: Int)` in order ORANGE, YELLOW, GREEN, BLUE, PURPLE, PINK matching source order.
- Produces: `data class PointMark(val id: Long, val x: Float, val y: Float, val color: TactaColor)`.
- Produces: `data class ScoreEntry(val color: TactaColor, val score: Int, val rank: Int)`.
- Produces: immutable `ScoreState(points: List<PointMark>, history: List<List<PointMark>>)` with `add(x, y, color)`, `recolor(id, color)`, `remove(id)`, and `undo()` methods returning new state.
- Produces: `rankScores(points: List<PointMark>): List<ScoreEntry>` sorted descending by count then canonical palette order; equal scores share rank (`1, 1, 3`). Colors with no remaining points are omitted.

- [x] **Step 1: Write failing score/edit tests**

Cover `rankingUsesSharedPositionsAndPaletteOrderForTies`, `editingRecomputesScoresAfterLastColorPointRemoved`, `addRecolorRemoveAndUndoRestorePreviousPoints`, and `undoHistoryIsLimitedTo200Snapshots`.

- [x] **Step 2: Run model tests to confirm failure**

Run: `./scripts/test-android.sh`
Expected: FAIL because model types and methods do not exist.

- [x] **Step 3: Implement palette, ranking, and immutable edit history**

Match source palette labels/colors and `scoresOf` behavior. Keep history capped at 200 before storing the next pre-edit snapshot.

- [x] **Step 4: Run model tests**

Run: `./scripts/test-android.sh`
Expected: all `ScoreStateTest` tests PASS.

- [x] **Step 5: Commit model behavior**

```bash
git add app/src/main/java/com/tomasalmeida/tactacounter/model app/src/test/java/com/tomasalmeida/tactacounter/model
git commit -m "add Tacta score and edit state model"
```

## Task 3: Port image preparation and bright-blob detection

**Files:**
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/cv/RgbaImage.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/cv/ImageOps.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/cv/BlobFinder.kt`
- Test: `app/src/test/java/com/tomasalmeida/tactacounter/cv/ImageOpsTest.kt`
- Test: `app/src/test/java/com/tomasalmeida/tactacounter/cv/BlobFinderTest.kt`

**Interfaces:**
- Produces: `data class RgbaImage(val width: Int, val height: Int, val pixels: ByteArray)` with exactly `width * height * 4` bytes in RGBA order.
- Produces: `data class Planes(val width: Int, val height: Int, val rgba: RgbaImage, val white: ByteArray, val hue: IntArray, val chroma: ByteArray, val value: ByteArray)`.
- Produces: `data class BrightBlob(val x: Float, val y: Float, val area: Int, val radius: Float, val elongation: Float, val fill: Float, val peak: Int)` and `data class BlobParams(val win: Int, val delta: Float, val minWhite: Float, val maxArea: Int)`.
- Produces: `limitSize(image: RgbaImage, maxSide: Int = 2400): RgbaImage`, `whiteBalance(image: RgbaImage): RgbaImage`, `computePlanes(image: RgbaImage): Planes`, `boxMean(src: ByteArray, width: Int, height: Int, radius: Int): FloatArray`, and `findBrightBlobs(planes: Planes, params: BlobParams): List<BrightBlob>`.

- [x] **Step 1: Write failing image-operation and blob tests**

Cover `limitSizeNeverUpscalesAndCapsLongestSideAt2400`, `whiteBalanceLeavesImageUnchangedWhenReferenceWhiteIsInsufficient`, `boxMeanMatchesNaiveWindowAtEdges`, `findBrightBlobsFindsCompactBrightDisk`, and `findBrightBlobsRejectsElongatedBrightStrokeByShapeMetrics`.

- [x] **Step 2: Run CV tests to confirm failure**

Run: `./scripts/test-android.sh`
Expected: FAIL because the image operations and blob finder do not exist.

- [x] **Step 3: Port source image and blob stages**

Port `src/cv/image.ts` and `src/cv/blobs.ts`, including integral-image local means, 8-connected component labeling, centroid/covariance metrics, and scale-aware caller parameters. Keep loops allocation-conscious and free of Android classes.

- [x] **Step 4: Run CV primitive tests**

Run: `./scripts/test-android.sh`
Expected: all `ImageOpsTest` and `BlobFinderTest` tests PASS.

- [x] **Step 5: Commit image preparation and candidates**

```bash
git add app/src/main/java/com/tomasalmeida/tactacounter/cv app/src/test/java/com/tomasalmeida/tactacounter/cv
git commit -m "port Tacta image preparation and blob detection"
```

## Task 4: Port point classification and color grouping

**Files:**
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/cv/PointClassifier.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/cv/ColorAssigner.kt`
- Create: `app/src/test/java/com/tomasalmeida/tactacounter/cv/PointClassifierTest.kt`
- Create: `app/src/test/java/com/tomasalmeida/tactacounter/cv/ColorAssignerTest.kt`
- Create: `app/src/test/resources/fixtures/game-2026-09-01-153937.jpeg`
- Create: `app/src/test/resources/fixtures/game-2026-09-01-154041.jpeg`
- Create: `app/src/test/resources/fixtures/game-2026-08-24-glass.jpeg`
- Create: `app/src/test/resources/fixtures/expected.json`

**Interfaces:**
- Consumes: `RgbaImage`, `BrightBlob`, `TactaColor` from Tasks 2–3.
- Produces: `data class DetectedPoint(val x: Float, val y: Float, val radius: Float, val color: TactaColor)`.
- Produces: `data class DetectionResult(val width: Int, val height: Int, val typicalRadius: Float, val points: List<DetectedPoint>, val colors: List<TactaColor>)`.
- Produces: `fun detectPoints(image: RgbaImage): DetectionResult`.

- [ ] **Step 1: Add tests for classifier thresholds, color grouping, and real-photo expected scores**

Cover `detectorReturnsEmptyForBlankImage`, `classifierRejectsWhiteMarksOutsideUniformColoredRegion`, `paletteSeparatesPurpleAndPinkFixture`, and `realPhotoCountsStayWithinSourceTolerance`. The fixture test must assert the same color keys and at most ±3 points per color for both expected photos; test the glass photo for the expected five colors and score range 26–69.

- [ ] **Step 2: Run detector tests to confirm failure**

Run: `./scripts/test-android.sh`
Expected: FAIL because classifier/color assignment and fixtures are not yet wired.

- [ ] **Step 3: Port classification and palette stages**

Port `src/cv/classify.ts`, `src/cv/detect.ts`, `src/cv/color.ts`, and `src/cv/palette.ts` with the source thresholds, two-pass detection, local card-background estimate, ring and region validation, duplicate suppression, hue histogram, purple/pink split, and palette naming. Preserve source score order and color names.

- [ ] **Step 4: Run all detector tests**

Run: `./scripts/test-android.sh`
Expected: synthetic detector tests pass and both real photo fixtures match source colors and scores within ±3.

- [ ] **Step 5: Commit the detector and fixtures**

```bash
git add app/src/main/java/com/tomasalmeida/tactacounter/cv app/src/test/java/com/tomasalmeida/tactacounter/cv app/src/test/resources/fixtures
git commit -m "port Tacta point detector and color grouping"
```

## Task 5: Load, orient, and process photos off the UI thread

**Files:**
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/data/PhotoLoader.kt`
- Modify: `app/src/main/AndroidManifest.xml`
- Test: `app/src/test/java/com/tomasalmeida/tactacounter/data/PhotoLoaderTest.kt`

**Interfaces:**
- Consumes: Android content `Uri`, `ContentResolver`, and `detectPoints(RgbaImage)` from Task 4.
- Produces: `data class LoadedPhoto(val bitmap: Bitmap, val detection: DetectionResult)`.
- Produces: `suspend fun loadAndDetect(context: Context, uri: Uri): LoadedPhoto`, which decodes and orients the image, scales it to ≤2400 pixels, converts it to RGBA, and calls the detector on `Dispatchers.Default`.
- Produces: `fun createCaptureUri(context: Context): Uri` using app cache and a FileProvider, with temporary capture data removed when the result session is discarded.

- [ ] **Step 1: Write failing photo loader tests**

Cover `photoDecodeAppliesExifOrientation` and `loadAndDetectRejectsNonImageContent`. Use `photo-rotated.jpg` with EXIF orientation 6 and a non-image URI/content stream for error handling. Longest-side scaling is covered by Task 3's `limitSizeNeverUpscalesAndCapsLongestSideAt2400`.

- [ ] **Step 2: Run photo tests to confirm failure**

Run: `./scripts/test-android.sh`
Expected: FAIL because photo loading and FileProvider configuration do not exist.

- [ ] **Step 3: Implement memory-only decode and background detection**

Use AndroidX ExifInterface for orientation metadata. Decode from the provided URI, normalize orientation before scaling, convert the final bitmap to the Task 3 RGBA shape, and invoke `detectPoints` away from the main thread. Do not persist the URI or image beyond the in-memory result flow; capture files live only in cache and are deleted on reset.

- [ ] **Step 4: Run photo loading tests**

Run: `./scripts/test-android.sh`
Expected: all `PhotoLoaderTest` tests PASS, including the API-facing failure mapping for invalid images.

- [ ] **Step 5: Commit photo loading**

```bash
git add app/src/main/AndroidManifest.xml app/src/main/java/com/tomasalmeida/tactacounter/data app/src/test/java/com/tomasalmeida/tactacounter/data
git commit -m "add private Android photo loading and detection flow"
```

## Task 6: Build Compose start, result, and correction screens

**Files:**
- Modify: `app/src/main/java/com/tomasalmeida/tactacounter/MainActivity.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/ui/StartScreen.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/ui/ResultScreen.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/ui/PhotoCanvas.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/ui/ColorPicker.kt`
- Create: `app/src/main/java/com/tomasalmeida/tactacounter/ui/PhotoViewport.kt`
- Test: `app/src/test/java/com/tomasalmeida/tactacounter/ui/PhotoViewportTest.kt`

**Interfaces:**
- Consumes: `ScoreState`, `PointMark`, `rankScores` from Task 2 and `LoadedPhoto` from Task 5.
- Produces: `data class PhotoViewport(...)` with fit/zoom transforms and `screenToImage(x: Float, y: Float): Offset?` / `imageToScreen(x: Float, y: Float): Offset` helpers, tested without a device.
- Produces: `PhotoCanvas(bitmap, points, showMarkers, onImageTap, onPointTap)` using `PhotoViewport` for touch mapping.
- Produces: `StartScreen(onTakePhoto, onChoosePhoto, errorMessage)`.
- Produces: `ResultScreen(bitmap, state, loading, onAdd, onRecolor, onRemove, onUndo, onToggleMarkers, onNewPhoto)`.
- MainActivity owns `Start`, `Processing`, and `Result` screen state and invokes `ActivityResultContracts.TakePicture` and `PickVisualMedia`.

- [ ] **Step 1: Write failing viewport and presentation-state tests**

Cover `screenToImageCoordinatesRoundTripAtFitAndZoom`, plus the Task 2 score/edit state cases used by the result controls.

- [ ] **Step 2: Run UI tests to confirm failure**

Run: `./scripts/test-android.sh`
Expected: model/unit tests remain passing and new viewport tests fail because transforms are not implemented.

- [ ] **Step 3: Implement Compose flow and touch editing**

Use Android's capture and visual media picker contracts. Show progress and retry states. Render the image and point markers with fit/zoom controls; convert all touch coordinates through `PhotoViewport`. Point taps open color/remove actions; empty-image taps open color/add actions. Include undo, marker visibility, score ranking with shared tie positions, and new-photo reset. Keep all screen state in memory.

- [ ] **Step 4: Run UI and full unit test suites in Docker**

Run: `./scripts/test-android.sh`
Expected: all model, image, detector, photo, and viewport unit tests PASS.

- [ ] **Step 5: Build the release-ready debug APK in Docker**

Run: `./scripts/build-android.sh`
Expected: `build-output/tacta-counter-debug.apk` exists and `aapt dump badging` inside the build container reports package `com.tomasalmeida.tactacounter`.

- [ ] **Step 6: Commit the native UI**

```bash
git add app/src/main/java/com/tomasalmeida/tactacounter app/src/test/java/com/tomasalmeida/tactacounter/ui
git commit -m "add native Tacta photo scoring interface"
```

## Task 7: Verify documented Docker-only workflow and final app behavior

**Files:**
- Modify: `README.md`
- Modify: `scripts/build-android.sh`, `scripts/test-android.sh` only if verification finds a workflow defect.
- Test: Docker build and test scripts.

**Interfaces:**
- Consumes: all app components from Tasks 1–6.
- Produces: documented clean-checkout commands that compile and test without host Gradle/JDK/SDK.

- [ ] **Step 1: Run test/build from the documented commands**

Run: `./scripts/test-android.sh && ./scripts/build-android.sh`
Expected: tests pass and APK is present in the documented host output path.

- [ ] **Step 2: Verify APK package and inspect permissions**

Run inside the container: `aapt dump badging build-output/tacta-counter-debug.apk` and `aapt dump permissions build-output/tacta-counter-debug.apk`.
Expected: expected package id; no internet permission; capture/picker flow has only permissions required for its chosen Android contracts.

- [ ] **Step 3: Commit Docker workflow verification adjustments**

```bash
git add README.md scripts/build-android.sh scripts/test-android.sh
git commit -m "document and verify Docker Android build"
```
