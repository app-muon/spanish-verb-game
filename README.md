# Spanish Conjugation

Android app for practicing Spanish verb conjugation through progressively unlocked levels. The project is built with Kotlin, Jetpack Compose, Room, and Navigation Compose, and ships with an offline question bank stored in app assets.

## What It Does

- Presents 13 standard playable levels covering Spanish tenses and moods from present indicative through subjunctive and imperative forms.
- Adds a `Random` mode at the top of the home screen that pulls 20 questions from currently unlocked levels.
- Draws 20 questions per attempt.
- Gives the player two attempts per question.
- Tracks score during a run and requires ``18/20` to pass a standard level.
- Unlocks the next standard level when the current one is passed.
- Saves unlock state, completion state, and best score locally with Room.
- Shows the tense, infinitive, person prompt, and sentence with a missing verb on the question screen.
- Shows the correct Spanish sentence and English translation after each question.
- Shows any incorrect attempt(s) on the result screen with the differences highlighted.
- Uses Android Text-to-Speech to read Spanish example sentences aloud on the result screen.
- Includes accented-character input buttons (`á`, `é`, `í`, `ó`, `ú`, `ñ`) for answer entry.
- Lets the player leave a test from the game screen, with a confirmation dialog before progress is discarded.

## Current Data Set

- 13 standard playable levels are exposed in the app, plus a `Random` practice mode.
- The bundled `questions.json` asset currently contains roughly 6,969 questions in total.
- One extra level entry exists in the asset file but has no questions, so it is ignored by the repository and not shown in the UI.

## Tech Stack

- Kotlin
- Jetpack Compose
- Material 3
- AndroidX Navigation Compose
- Room
- Gson
- KSP
- MVVM with `StateFlow`

## Project Structure

```text
app/
|-- src/main/java/com/example/spanishconjugation/
|   |-- data/                 # Question loading and domain models
|   |-- data/local/           # Room database and DAO
|   |-- navigation/           # App navigation graph
|   |-- ui/home/              # Home screen with level cards
|   |-- ui/game/              # Intro, question, result, and level-end UI
|   |-- util/                 # Text-to-speech wrapper
|   |-- viewmodel/            # Home and game view models
|   |-- MainActivity.kt
|   `-- SpanishConjugationApp.kt
`-- src/main/assets/questions.json
```

## Gameplay Flow

1. The home screen shows all standard levels and their lock/completion state.
2. A `Random` card appears first and builds a mixed test from unlocked levels.
3. Selecting an unlocked level opens a short intro with the tense name and grammar note.
4. Each run uses 20 shuffled questions.
5. In standard levels, all 20 questions come from that level. In `Random`, they are drawn from unlocked levels.
6. Each question shows the tense, infinitive, person prompt, and sentence with a missing verb.
7. Correct answers on either attempt count toward the score.
8. After each question, the app shows the completed Spanish sentence, the English translation, and optional TTS playback.
9. Progression from the result screen is manual via `Next`.
10. The player can exit a running test with the home icon and a confirmation prompt.
11. At the end of the run, the app shows the score and any incorrect answers.

## Requirements

- Android Studio with Android SDK installed
- JDK 11 available to Gradle
- `JAVA_HOME` set to your JDK installation, or `java` available on `PATH`
- Android device or emulator with API 24+

## Build And Run

Open the project in Android Studio and run the `app` configuration on an emulator or device.

From the command line:

```powershell
.\gradlew.bat assembleDebug
```

To install on a connected device or running emulator:

```powershell
.\gradlew.bat installDebug
```

## Testing

Run unit tests with:

```powershell
.\gradlew.bat testDebugUnitTest
```

Run instrumentation tests with:

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

## Notes

- The app is fully offline; questions are loaded from `app/src/main/assets/questions.json`.
- Progress is stored locally in the Room database `spanish_conjugation.db`.
- `Random` and Level 1 are pre-unlocked when the database is created.
- Answer checking trims whitespace and ignores letter case, but accented characters still matter because the app compares the actual strings.
- The `Random` mode does not unlock the next standard level; it is a mixed practice mode with its own best score.

## License

Licensed under the MIT License. See [LICENSE](LICENSE).
