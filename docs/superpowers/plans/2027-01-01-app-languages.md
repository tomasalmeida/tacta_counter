# App Languages Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Offer the app in English, Spanish and Brazilian Portuguese, following the phone's language.

**Architecture:** Move all hardcoded Portuguese text into Android string resources, with English as the default. State that outlives a language change holds resource IDs, never resolved text.

**Tech Stack:** Kotlin, Jetpack Compose, Android resources, Robolectric.

**Spec:** `docs/superpowers/specs/2027-01-01-app-languages-design.md`

## Global Constraints

- Any other language gets English. European Portuguese gets the Brazilian text.
- A photo that fails to load shows a translated message, never raw system text.
- No in-app language switcher, no new dependencies, no detection or scoring changes.
- `minSdk` stays 26.
- Tests run with `./scripts/test-android.sh` (all tests, in Docker).

## Review Focus

- Phone languages French then Spanish: the app is in Spanish (Task 3, APK check).
- Language changed while an error is shown: the error switches language (Task 2).
- Language changed while corrections are on screen: text switches, corrections stay (Task 1).
- Longer Spanish or English labels on a small phone: every control stays reachable (Task 1).
- European Portuguese phone: Brazilian text, not English (Task 1).

## Strings

Files: `app/src/main/res/values/strings.xml`, `values-es/strings.xml`, `values-pt-rBR/strings.xml`. Escape apostrophes as `\'`.

| Name | English | Spanish | Brazilian Portuguese |
|---|---|---|---|
| `app_name` | Tacta Counter | Contador Tacta | Contador Tacta |
| `subtitle` | Point counter | Contador de puntos | Contador de pontos |
| `start_prompt` | Choose a photo of the game to count the points. | Elige una foto de la partida para contar los puntos. | Escolha uma foto do jogo para contar os pontos. |
| `take_photo` | Take photo | Tomar foto | Tirar foto |
| `choose_photo` | Choose photo | Elegir foto | Escolher foto |
| `counting` | Counting points… | Contando los puntos… | Contando os pontos… |
| `undo` | Undo | Deshacer | Desfazer |
| `hide_markers` | Hide markers | Ocultar marcadores | Ocultar marcadores |
| `show_markers` | Show markers | Mostrar marcadores | Mostrar marcadores |
| `new_photo` | New photo | Nueva foto | Nova foto |
| `zoom_fit` | Fit | Ajustar | Ajustar |
| `fix_point_title` | Fix point | Corregir punto | Corrigir ponto |
| `current_color` | Current color: %1$s. | Color actual: %1$s. | Cor atual: %1$s. |
| `fix_point_hint` | Change the color or remove this point. | Cambia el color o elimina este punto. | Mudar a cor ou remover este ponto. |
| `remove_point` | Remove point | Eliminar punto | Remover ponto |
| `close` | Close | Cerrar | Fechar |
| `add_point_title` | Add point | Añadir punto | Adicionar ponto |
| `add_point_hint` | Choose the point's color. | Elige el color del punto. | Escolha a cor do ponto. |
| `cancel` | Cancel | Cancelar | Cancelar |
| `no_points` | No points detected. Try a sharper photo. | No se detectaron puntos. Prueba con una foto más nítida. | Nenhum ponto detectado. Tente uma foto mais nítida. |
| `error_no_camera` | No camera app available | No hay ninguna aplicación de cámara disponible | Nenhum aplicativo de câmera disponível |
| `error_open_photo` | Couldn't open the photo | No se pudo abrir la foto | Não foi possível abrir a foto |
| `error_invalid_image` | The selected file is not a valid image | El archivo seleccionado no es una imagen válida | O arquivo selecionado não é uma imagem válida |
| `error_processing` | Couldn't process the photo | No se pudo procesar la foto | Falha ao processar a foto |
| `color_orange` | Orange | Naranja | Laranja |
| `color_yellow` | Yellow | Amarillo | Amarelo |
| `color_green` | Green | Verde | Verde |
| `color_blue` | Blue | Azul | Azul |
| `color_purple` | Purple | Morado | Roxo |
| `color_pink` | Pink | Rosa | Rosa |

`string-array name="ranks"` (index 0 is rank 1; six colors, so six entries):

- English: `1st 2nd 3rd 4th 5th 6th`
- Spanish: `1.º 2.º 3.º 4.º 5.º 6.º`
- Portuguese: `1º 2º 3º 4º 5º 6º`

---

### Task 1: Translated screens

**Files:**
- Create: the three `strings.xml` files above (all entries)
- Modify: `model/TactaColor.kt`, `ui/StartScreen.kt`, `ui/ResultScreen.kt`, `ui/ColorPicker.kt`, `ui/PhotoCanvas.kt`, `app/src/main/AndroidManifest.xml`
- Test: create `app/src/test/java/com/tomasalmeida/tactacounter/LanguageTest.kt`; modify `MainActivityTest.kt`, `ui/ResultScreenTest.kt`, `ui/PhotoCanvasTest.kt`

**Interfaces:**
- Produces: `TactaColor.nameRes: Int` (`@StringRes`, replaces `label`); every name in the Strings table as `R.string.*`; `R.array.ranks`.

- [ ] **Step 1: Write the tests**

Existing tests keep their Portuguese assertions: prefix every `qualifiers` in the three existing test classes with `pt-rBR-`, including the landscape method. In `ResultScreenTest`, replace `color.label` with `RuntimeEnvironment.getApplication().getString(color.nameRes)`.

`LanguageTest` (`@Config(sdk = [35])`):

```kotlin
@Test
fun textFollowsThePhoneLanguage() {
    mapOf(
        "en-rUS" to "Take photo",
        "es-rMX" to "Tomar foto",
        "pt-rBR" to "Tirar foto",
        "pt-rPT" to "Tirar foto",
        "fr-rFR" to "Take photo",
    ).forEach { (locale, expected) ->
        RuntimeEnvironment.setQualifiers(locale)
        assertEquals(locale, expected, RuntimeEnvironment.getApplication().getString(R.string.take_photo))
    }
}
```

In `ResultScreenTest`, make `assertEverythingReachable()` read its toolbar and cancel labels with `getString`, then add:

```kotlin
@Test
@Config(qualifiers = "es-rES-w320dp-h533dp-xhdpi")
fun everythingIsReachableInSpanishOnASmallPhone() = assertEverythingReachable()

@Test
@Config(qualifiers = "en-rUS-w320dp-h533dp-xhdpi")
fun englishShowsEnglishRanksAndColors() {
    show(ScoreState().add(40f, 40f, TactaColor.BLUE).add(50f, 40f, TactaColor.BLUE).add(60f, 40f, TactaColor.PINK))
    compose.onNodeWithText("1st  Blue", substring = true).assertIsDisplayed()
    compose.onNodeWithText("2nd  Pink", substring = true).assertIsDisplayed()
}
```

In `MainActivityTest`:

```kotlin
@Test
fun changingThePhoneLanguageKeepsTheCorrections() {
    val controller = launch()
    pick(controller.get(), photoFile())
    awaitText("Nova foto")
    addBluePoint()

    RuntimeEnvironment.setQualifiers("+es-rES")
    controller.configurationChange()
    compose.waitForIdle()

    compose.onNodeWithText("1.º  Azul", substring = true).assertIsDisplayed()
    compose.onNodeWithText("Nueva foto").assertIsDisplayed()
}
```

- [ ] **Step 2: Run `./scripts/test-android.sh`.** Expected: compilation fails on `R.string` and `nameRes`.
- [ ] **Step 3: Implement.** Add the strings, use `stringResource` / `stringArrayResource` for every visible text, and set `android:label="@string/app_name"`. The "Tacta" heading, `+` and `−` stay literal. Errors stay as they are until Task 2.
- [ ] **Step 4: Run `./scripts/test-android.sh`.** Expected: `BUILD SUCCESSFUL`.
- [ ] **Step 5: Commit** as `translate screens to English, Spanish and Brazilian Portuguese`.

### Task 2: Translated errors

**Files:**
- Modify: `data/PhotoLoader.kt`, `TactaViewModel.kt`, `MainActivity.kt`, `ui/StartScreen.kt`
- Test: `MainActivityTest.kt`

**Interfaces:**
- Consumes: `R.string.error_*`.
- Produces: `class PhotoLoadException(@StringRes val messageRes: Int) : IllegalArgumentException()` in `PhotoLoader.kt`; `TactaViewModel.errorRes: Int?` (replaces `error`); `StartScreen(..., @StringRes errorRes: Int?, ...)`.

- [ ] **Step 1: Write the test**

```kotlin
@Test
fun aFailureInsideDetectionShowsATranslatedMessageThatFollowsTheLanguage() {
    val controller = launch()
    val black = File(app.cacheDir, "black.png")
    val bitmap = Bitmap.createBitmap(320, 240, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
    black.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    pick(controller.get(), black)
    awaitText("Falha ao processar a foto")

    RuntimeEnvironment.setQualifiers("+es-rES")
    controller.configurationChange()
    compose.waitForIdle()
    compose.onNodeWithText("No se pudo procesar la foto").assertIsDisplayed()
}
```

- [ ] **Step 2: Run `./scripts/test-android.sh`.** Expected: the new test times out, because the screen shows "Cannot round NaN value.".
- [ ] **Step 3: Implement.** `PhotoLoader` throws `PhotoLoadException` with `error_open_photo` or `error_invalid_image` (including where `require` is used now). The ViewModel shows that ID, and `error_processing` for any other exception. No-camera uses `error_no_camera`.
- [ ] **Step 4: Run `./scripts/test-android.sh`.** Expected: `BUILD SUCCESSFUL`, with the existing invalid-image and no-camera tests unchanged.
- [ ] **Step 5: Commit** as `translate photo and camera errors`.

### Task 3: System language setting and documents

**Files:**
- Create: `app/src/main/res/resources.properties` with `unqualifiedResLocale=en-US`
- Modify: `app/build.gradle.kts`, `README.md`, `docs/pending-and-decisions.md`

- [ ] **Step 1: Configure** in `android { androidResources { ... } }`: `generateLocaleConfig = true` (per-app language on Android 13+) and `localeFilters += listOf("en", "es", "pt-rBR")`. The filter drops other languages shipped by libraries, which would otherwise win over a supported second phone language.
- [ ] **Step 2: Run `./scripts/test-android.sh` and `./scripts/build-android.sh`.** Expected: both `BUILD SUCCESSFUL`.
- [ ] **Step 3: Check the APK.** With the build image's `aapt2 dump badging build-output/tacta-counter-debug.apk`, the `locales:` line lists only the default, `es` and `pt-BR` (plus `en` if listed). The generated locale config under `app/build/` lists `en-US`, `es`, `pt-BR`.
- [ ] **Step 4: Update the documents.**
  - `README.md`: one sentence naming the three languages and that the app follows the phone's language.
  - `docs/pending-and-decisions.md`: add an owner decision for the three languages; add a real-phone check for switching languages; replace the two raw-error known issues with "An all-black photo fails with a generic processing message."; update the test count and commit in the status lines.
- [ ] **Step 5: Commit** as `add per-app language setting`. Leave `docs/pending-and-decisions.md` uncommitted, since it was untracked before this work.
