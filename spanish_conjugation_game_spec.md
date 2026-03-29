# Spanish Verb Conjugation Game — Android App Spec

## Overview

A gamified Android app that teaches Spanish verb conjugation through progressive levels. Each level corresponds to a tense or mood, unlocking sequentially as the user demonstrates mastery.

---

## Level Structure

Levels are ordered from easiest to hardest. Each level is locked until the previous one is passed.

| # | Level Name | Tense/Mood |
|---|-----------|------------|
| 1 | The Present | Presente de indicativo |
| 2 | The Simple Past | Pretérito indefinido |
| 3 | The Imperfect | Pretérito imperfecto |
| 4 | The Future | Futuro simple |
| 5 | The Conditional | Condicional simple |
| 6 | The Perfect | Pretérito perfecto |
| 7 | The Pluperfect | Pretérito pluscuamperfecto |
| 8 | The Future Perfect | Futuro perfecto |
| 9 | The Conditional Perfect | Condicional perfecto |
| 10 | The Subjunctive | Presente de subjuntivo |
| 11 | The Perfect Subjunctive | Pretérito perfecto de subjuntivo |
| 12 | The Imperative | Imperativo (positive and negative) |
| 13 | The Past Subjunctive | Pretérito imperfecto de subjuntivo |

> **Note:** Levels 1–5 cover simple indicative tenses (A1–B1). Levels 6–9 cover compound indicative tenses (B1–B2). Levels 10–13 cover the subjunctive mood and imperative (B2–C1).

---

## Gameplay Flow

### Home Screen
- Shows all 13 levels as cards/tiles
- Completed levels: green checkmark, score displayed
- Current unlocked level: highlighted/pulsing
- Locked levels: padlock icon, greyed out
- User can replay any previously completed level

### Level Start Screen
- Level name and tense description
- Brief grammar note (2–3 sentences) reminding the user of the conjugation rules
- "Start" button

### Question Screen

Each question presents:
1. **A Spanish sentence** with the verb blanked out: `Ella _______ (hablar) cada día.`
2. **The infinitive** in parentheses
3. **A text input field** for the user to type the conjugated form
4. **Attempt counter**: shows attempt 1 of 2 or attempt 2 of 2

**Attempt logic:**
- User types answer and taps "Submit"
- **Correct on attempt 1:** Green highlight, score +1, brief positive sound, auto-advance after 1.5s
- **Wrong on attempt 1:** Red shake animation, input clears, attempt 2 unlocked
- **Correct on attempt 2:** Yellow highlight (partial credit), score +1, advance to result screen
- **Wrong on attempt 2:** Red highlight, score +0, advance to result screen

**Result Screen (shown after attempt 2 or correct answer):**
- Shows the full correct sentence in Spanish
- Shows the correct conjugated form highlighted
- English translation of the sentence shown below
- **Text-to-speech narration** of the Spanish sentence plays automatically
- "Next" button to advance (or auto-advance after 4s)

### End-of-Level Screen
- Score displayed: e.g., "28 / 30"
- Any incorrect responses are listed with the correct answer.
- **Pass (≥ 28/30):** Celebration animation, "Level Complete!" message, next level unlocked notification, "Continue" button
- **Fail (< 28/30):** Encouraging message, score shown, "Try Again" button
- Option to return to Home

---

## Scoring & Progression

- Pass threshold: **28 out of 30 correct** (either attempt counts as correct)
- Passing a level permanently unlocks the next level
- The user's best score for each level is saved locally
- No time pressure — the game is accuracy-focused

---

## Text-to-Speech (TTS)

- Use Android's built-in `TextToSpeech` API with `Locale("es", "ES")
- Narration triggers automatically on the result screen
- A replay button (speaker icon) allows the user to hear the sentence again
- TTS pitch and speed should be set to natural values (pitch 1.0, speed 0.85)

---

## Data Model

### Question Object
```kotlin
data class Question(
    val id: String,
    val level: Int,                  // 1–14
    val infinitive: String,          // e.g. "hablar"
    val template: String,            // e.g. "Ella _______ cada día."
    val answer: String,              // e.g. "habla"
    val sentenceEs: String,          // e.g. "Ella habla cada día."
    val sentenceEn: String,          // e.g. "She speaks every day."
    val person: String,              // e.g. "3"
    val number: String               // e.g. "Sing"
)
```

### User Progress Object
```kotlin
data class LevelProgress(
    val level: Int,
    val unlocked: Boolean,
    val completed: Boolean,
    val bestScore: Int               // out of 30
)
```

---

## Question Bank

30 questions are drawn randomly from the bank for each level attempt. The bank contains between 100–500 questions per level.

### Coverage Requirements Per Level

Each level's bank covers:
- All 6 grammatical persons: yo, tú, él/ella, nosotros, vosotros, ellos/ellas
- A mix of regular -ar, -er, -ir verbs and key irregular verbs
- A range of sentence contexts (daily life, travel, work, family, emotions)
- For level 12 (Imperative): roughly equal split of positive and negative forms

---

## Technical Architecture

### Tech Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose
- **Architecture:** MVVM with StateFlow
- **Local Storage:** Room database (progress, scores)
- **Question Bank:** JSON file bundled in assets, loaded at runtime
- **TTS:** Android `TextToSpeech` API
- **Navigation:** Jetpack Navigation Compose

### Key Components

```
app/
├── data/
│   ├── Question.kt              # Data class
│   ├── LevelProgress.kt         # Data class
│   ├── QuestionRepository.kt    # Loads from JSON asset
│   └── ProgressDatabase.kt      # Room DB
├── ui/
│   ├── home/HomeScreen.kt       # Level grid
│   ├── game/GameScreen.kt       # Question display
│   ├── game/ResultScreen.kt     # Post-answer screen
│   └── game/LevelEndScreen.kt   # Score & unlock screen
├── viewmodel/
│   ├── HomeViewModel.kt
│   └── GameViewModel.kt
└── assets/
    └── questions.json           # Full question bank
```

### questions.json Structure
```json
{
  "levels": [
    {
      "level": 1,
      "name": "The Present",
      "tense": "Presente de indicativo",
      "grammarNote": "Regular -ar verbs take: -o, -as, -a, -amos, -áis, -an. Common irregulars include ser, ir, tener, and hacer.",
      "questions": [
        {
          "id": "l01_0001",
          "infinitive": "hablar",
          "template": "Ella _______ español muy bien.",
          "answer": "habla",
          "sentenceEs": "Ella habla español muy bien.",
          "sentenceEn": "She speaks Spanish very well.",
          "person": "3",
          "number": "Sing"
        }
      ]
    }
  ]
}
```

---

## UI/UX Notes

- **Keyboard:** Auto-show soft keyboard on question screen; dismiss on result screen. Show additional buttons on the
screen for vowels with accents and ñ.
- **Answer matching:** Trim whitespace; case-insensitive
- **Answer normalisation:** Do NOT strip accents for comparison — accent errors should count as wrong (this is a learning tool)
- **Progress persistence:** Use Room; survive app kills and device restarts
- **Offline:** All questions bundled in assets; no network required
- **Accessibility:** Content descriptions on all interactive elements; TTS replay button always visible

---
