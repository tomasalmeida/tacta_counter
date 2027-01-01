# App languages

## Intent

Offer the app in English, Spanish and Brazilian Portuguese, so players who do not read Portuguese can use it. Today every text is hardcoded in Portuguese.

## Goals

- The app follows the phone's language.
- Any other language gets English. European Portuguese gets the Brazilian text.
- On Android 13 and later, the app's language can also be chosen in system settings.
- All visible text is translated, including color names, ranks, errors and the app name.
- A photo that fails to load shows a translated message, never raw system text.

## Non-goals

- A language switcher inside the app.
- Translating the README or other documents.
- Changing detection or scoring, including the cause of the all-black photo failure.

## Approaches

| Approach | Trade-off |
|---|---|
| Follow the phone's language with Android string resources (chosen) | No new controls, settings or dependencies. Players cannot pick a language inside the app. |
| Also add an in-app switcher | Helps on shared phones, but adds a control, a saved setting and extra work for Android 12 and older. |

## Left to the builder

- Resource layout, translation wording and test setup.
