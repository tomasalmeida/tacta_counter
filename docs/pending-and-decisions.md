# Pending items and decisions

Status as of 2027-01-01 (code at `e8468e2`, merged into `main` through pull request #1).

All 62 unit tests passed in Docker and the debug APK built. The tests run on the JVM with Robolectric, not on a phone or emulator.

## Pending

### Verify on a real phone

- [ ] Take a photo with the camera, and pick one from the gallery.
- [ ] Compare the counts with a manual count on several boards.
- [ ] Recolor, remove, add and undo points, both at fit and zoomed in.
- [ ] Pinch and drag the photo.
- [ ] Rotate the phone on the result screen and while the camera is open.
- [ ] Check that system bars do not cover any control.
- [ ] Try HEIC and rotated photos, and watch speed and memory on large ones.
- [ ] Switch the phone between English, Spanish and Brazilian Portuguese, and on Android 13 or later change the app's language in system settings.
- [ ] Have a Spanish speaker check the Spanish wording.

### Known issues

- An all-black photo fails with a generic processing message (`whiteBalance` in `ImageOps.kt`). The user can retry.
- A very fast double tap could open two pickers or cameras, and the later photo would replace the earlier one.
- The debug APK includes an exported, empty test activity added by `ui-test-manifest`.
- Rotating the phone closes an open dialog and resets zoom. The photo and corrections are kept.
- The correction dialog can cover the highlighted point.

### Detector accuracy

- Exact counts are backed by only two real photos, both with yellow, green and pink cards. Orange, blue and purple are covered by synthetic tests only.
- Results are sensitive to how a photo is resized. With bilinear resizing, a card number was counted as a point.

### Before publishing or sharing

- [ ] Set up a release build with a permanent signing key.
- [ ] Update the implementation plan in `docs/superpowers/plans/`, which still lists the removed 2026 photos.

## Decisions

### Made by the project owner

| Decision | Effect |
|---|---|
| Package and application ID are `com.tomasalmeida.tactacounter` | Installs separately from any build with the old ID. |
| Remove the original repository's references and fixture photos, but keep the ported code | Only the two 2027 photos remain as fixtures. |
| Keep a README link to the web version | Players can count points without installing anything. |
| The app is in English, Spanish and Brazilian Portuguese and follows the phone's language, with no switcher inside the app | Other languages get English. European Portuguese gets the Brazilian text. |
| Uninstalling before each new build is acceptable | No persistent debug signing key. |

### Made during implementation

| Decision | Reason | Cost if wrong |
|---|---|---|
| Minimum color peak mass is 1.5 (the web app uses 4) | A value of 4 drops a color that has only 2 or 3 dots. | The app and web version may name colors differently, or noise may become a color. |
| Downscale photos with area averaging, not bilinear filtering | Bilinear resizing produced a false point on one fixture. | Counts may differ from the web version. |
| Compile with Android API 36 instead of 37 | The SDK repository rejected API 37. | Slightly older API and Compose features. |
| Use Android Gradle Plugin 9.5.0 instead of 9.6.0 | 9.6.0 was not available from Google Maven. | Older build plugin. |
| Run tests in a `linux/amd64` container and cache the Robolectric runtime | Robolectric has no Linux arm64 runtime, and Maven Central returned HTTP 429. | Slower tests on Apple Silicon. |
| `findBrightBlobs` takes precomputed planes and a parameter object | Both detection passes reuse the same planes. | Internal API differs from the first plan. |
| Track task progress by hand | The installed workflow lacked two of its scripts. | Less reliable bookkeeping. |
