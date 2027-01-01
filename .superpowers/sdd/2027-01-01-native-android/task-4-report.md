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

- `app/src/main/java/com/robsonbaioco/tactacounter/cv/PointClassifier.kt`
- `app/src/main/java/com/robsonbaioco/tactacounter/cv/ColorAssigner.kt`
- `app/src/test/java/com/robsonbaioco/tactacounter/cv/PointClassifierTest.kt`
- `app/src/test/java/com/robsonbaioco/tactacounter/cv/ColorAssignerTest.kt`
- `app/src/test/resources/fixtures/expected.json`
- `app/src/test/resources/fixtures/game-2026-08-24-glass.jpeg`
- `app/src/test/resources/fixtures/game-2026-09-01-154041.jpeg`

The first source photo fixture already existed in the worktree. Recent user photos were already present and are referenced by the regression test, but were not added to this commit.

## Self-review and concerns

- The Kotlin detector matches the source pipeline and threshold decisions while preserving the plan’s Android-facing data types. The real-photo tolerance checks pass.
- Full-suite green status is blocked only by the existing Robolectric/JDK mismatch described above. No detector assertion was weakened.
