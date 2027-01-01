# Task 4 implementation report

## Implemented

- Replaced the hue-only detector with the planned `DetectedPoint(x, y, radius, color)` and source-shaped `DetectionResult` interface.
- Ported two-pass bright-blob detection, photo-local dark card background estimation, ring color/contrast/uniformity checks, same-color region/extent validation, duplicate suppression, hue histogram peak detection, chroma-plane purple/pink splitting, and injective palette naming.
- Copied all three source photo fixtures and `expected.json` into the Android test resources.
- Added blank-image, neutral white-mark rejection, exact source score tolerance, purple/pink separation, glass-photo color/range, and recent user-photo sanity checks. Recent user photos are checked for nonempty point output, valid in-bounds coordinates, and color list consistency; no expected scores were invented.

## TDD evidence

- **RED:** `./scripts/test-android.sh` failed to compile the new tests against the old detector interface: `DetectedPoint` had no `color` property and the test could not group scores. This was expected because the previous implementation exposed hue instead of color assignment. The same run also showed concurrent Task 5 `PhotoLoaderTest` compilation errors (`loadAndDetect` unresolved); I did not modify those files.
- **GREEN (detector tests):** The final full command `./scripts/test-android.sh` completed detector execution with `PointClassifierTest` 6/6 passing and `ColorAssignerTest` 1/1 passing. This included the two exact per-color ±3 source checks and both recent-photo checks.
- **Full suite limitation:** 16 of 17 tests passed. The remaining `PhotoLoaderTest` fails before execution because Robolectric reports `Android SDK 36 requires Java 21 (have Java 17)`. The Docker image is pinned to JDK 17 by the plan; this is outside Task 4.

## Files changed

- `app/src/main/java/com/tomasalmeida/tactacounter/cv/PointClassifier.kt`
- `app/src/main/java/com/tomasalmeida/tactacounter/cv/ColorAssigner.kt`
- `app/src/test/java/com/tomasalmeida/tactacounter/cv/PointClassifierTest.kt`
- `app/src/test/java/com/tomasalmeida/tactacounter/cv/ColorAssignerTest.kt`
- `app/src/test/resources/fixtures/expected.json`
- `app/src/test/resources/fixtures/game-2026-08-24-glass.jpeg`
- `app/src/test/resources/fixtures/game-2026-09-01-154041.jpeg`

The first source photo fixture already existed in the worktree. Recent user photos were already present and are referenced by the regression test, but were not added to this commit.

## Self-review and concerns

- The Kotlin detector matches the source pipeline and threshold decisions while preserving the plan’s Android-facing data types. The real-photo tolerance checks pass.
- Full-suite green status is blocked only by the existing Robolectric/JDK mismatch described above. No detector assertion was weakened.

## Review fix: bound and reuse region traversal storage

- Replaced per-candidate full-image queue allocation with one reusable `RegionMeter` queue sized to `min(image pixel count, maximum region cap)`. Seed insertion and neighbor insertion both stop at the cap.
- Removed per-dequeued-pixel neighbor-array allocation; the flood fill now checks the four neighbors directly.
- Added `regionMeterBoundsAndReusesTraversalQueue`, which fills a 20×20 uniform image from an oversized seed ring and verifies area stops at 12 and queue capacity stays at or below 12.
- **RED:** `./scripts/test-android.sh` failed compiling the new regression against the pre-fix private `RegionMeter` constructor (`maxQueueSize` parameter and `queueCapacity` unavailable), confirming the test exercises the new bounded-queue contract.
- **GREEN focused:** `docker run --rm --user "$(id -u):$(id -g)" --volume "$PWD:/workspace" --volume "$PWD/.gradle-docker-cache:/gradle-cache" --env HOME=/tmp --env GRADLE_USER_HOME=/gradle-cache --workdir /workspace --entrypoint gradle tacta-counter-android:local --no-daemon :app:testDebugUnitTest --tests 'com.tomasalmeida.tactacounter.cv.PointClassifierTest' --tests 'com.tomasalmeida.tactacounter.cv.ColorAssignerTest'` — `BUILD SUCCESSFUL in 19s`, 32 actionable tasks.
- **Full suite:** `./scripts/test-android.sh` — 19 tests ran; the detector and color tests passed. Two PhotoLoader tests failed initializing Robolectric’s native runtime on Linux aarch64. The photo-loader agent is addressing that unrelated environment setup.

## Follow-up verification after user fixtures were added

- `PointClassifierTest` now reads `expected.json` and asserts the exact color set and score for both user photos. The obsolete source-photo fixture entries were removed with the source fixture files from the current fixture set.
- `PhotoLoaderSizingTest.decodeSampleKeepsLargestSideAtOrBelowWorkingLimit` covers 2400, 4096, and 7000-pixel inputs. It passed in the full Docker suite.
- `./scripts/test-android.sh` — 16 tests completed; all non-Robolectric tests passed. `PhotoLoaderTest` could not fetch `android-all-instrumented` because Maven Central returned HTTP 429. The test needs a successful runtime-artifact fetch before it can be considered verified.
- `./scripts/build-android.sh` — `BUILD SUCCESSFUL`; APK metadata reports application ID `com.tomasalmeida.tactacounter`.
