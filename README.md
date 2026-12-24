# Riya Reminder

**English** | [हिंदी](README.hi.md)

An offline Android reminder app that talks. When it is time, an animated character fills the screen, speaks your reminder in English or Hindi, and keeps coming back until you answer.

**[Download the APK](https://github.com/CodeBhaukaal/riya-reminder/releases/latest)** (Android 8 or newer)

![Screens](docs/screens-en.png)
![Characters](docs/characters.png)

## Features

- **Two languages:** the whole app in English and Hindi. It follows your phone, or you choose in Settings.
- **Say it or type it:** "Take medicine every day at 8 am", "Turn off the gas in 10 minutes", "रोज़ रात 9 बजे दवा खाना", "har 2 ghante paani peena".
- **Rings until you answer:** one minute of tune and voice, then again every 5 minutes. You can change the gap or make it ring non-stop.
- **Repeats:** once, daily, chosen days, every few days, monthly, or for a set number of days.
- **Five characters:** Riya, Arjun, Dadi Maa, Doctor Sahab and Mithu the parrot.
- **Offline:** the voices and the sentence understanding run on the phone. No account, no API key. Speech recognition may use the internet on some phones.
- **Gemini, if you want it:** bigger plans through the Gemini app or on-device Gemini Nano.
- Reminders come back by themselves after a restart.

## Install

1. Download `RiyaReminder.apk` from [Releases](https://github.com/CodeBhaukaal/riya-reminder/releases/latest), open it and allow the install.
2. Turn on the permissions the app asks for. Do not skip the battery one: some phones stop reminders without it.
3. Tap **Settings > Set a test reminder**, lock the phone and watch it ring.

> Tested on an emulator so far, not on every phone. Do not make this your only reminder for critical medicine.

## Build it

You need [Android Studio](https://developer.android.com/studio) and Android SDK 36.

```
git clone https://github.com/CodeBhaukaal/riya-reminder.git
```

Open the folder in Android Studio, let it sync and press **Run**. From a command line (JDK 17+, SDK path in `ANDROID_HOME`):

| Task | Windows | Mac / Linux |
|---|---|---|
| Phone APK | `gradlew.bat assembleRelease` | `sh gradlew assembleRelease` |
| Tests | `gradlew.bat testDebugUnitTest` | `sh gradlew testDebugUnitTest` |
| Release for a PC emulator | `gradlew.bat assembleRelease -Pemu` | `sh gradlew assembleRelease -Pemu` |

The APK lands in `app/build/outputs/apk/release/app-release.apk`.

## Make it yours

Code lives in `app/src/main/java/com/riya/reminder/`.

| To change | Edit |
|---|---|
| App name and all screen text | `app/src/main/res/values/strings.xml` (English), `values-hi/strings.xml` (Hindi) |
| App icon | `res/drawable/ic_launcher_fg.xml`, background `ic_bg` in `res/values/themes.xml` |
| Colours and font | `ui/Theme.kt` |
| What characters say | `Lines` in `Characters.kt` |
| Voice, pitch, pace and backdrop of a character | `CHARACTERS` in `Characters.kt` (`englishSpeaker` picks one of 109 English speakers) |
| How characters look | `ui/CharacterArt.kt` |
| How long it rings | `RING_MS` in `Ring.kt` |
| "Ring again" choices | `ui/SettingsScreen.kt`; default is `nagMinutes` in `Store.kt` |
| Snooze buttons (5, 15, 30 min) | `ui/AlarmScreen.kt` |
| Words the app understands | `TAGS` in `Understand.kt` |
| Ready-made plans (water, study, exercise) | `preset` in `Understand.kt` |

### Add a language

1. Copy `res/values/strings.xml` to `res/values-xx/strings.xml` and translate it (`xx` is the language code, such as `mr` for Marathi).
2. Add the code to `SUPPORTED` in `Lang.kt` and a name to `LanguagePicker` in `ui/SettingsScreen.kt`.
3. That covers the screens. For the character to speak it, add its sentences to `Lines` and a voice as below. To understand spoken requests, add its words to `Understand.kt`.

### Add a character

1. Add a `Persona(...)` with a new `id` to `CHARACTERS` in `Characters.kt`, and its name to both `strings.xml` files.
2. Draw it in `ui/CharacterArt.kt` (copying `arjun` is an easy start) and add it to `when (who.id)` inside `Character`.
3. Give it its own sentences in `Lines` if you like. Otherwise it says what Riya says.

### Add a tune

1. Put the file at `app/src/main/res/raw/tune_name.wav`.
2. Add it to `tuneRes` in `Ring.kt` and to `TUNES` in `ui/SettingsScreen.kt`.

The current tunes come from `tools/make_music.py` (needs Python and numpy).

### Use another voice

1. Get a `vits-piper-...` voice from [sherpa-onnx tts-models](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models).
2. Save its `.onnx` file as `model.onnx`, next to its `tokens.txt`, in `app/src/main/assets/tts/name/`.
3. Set `voice = "name"` for the character in `Characters.kt`. That is its Hindi voice; the English one is the `ENGLISH` folder in `Voice.kt`.
4. For other languages, also copy that language's `_dict` file from the download's `espeak-ng-data` into `assets/tts/espeak-ng-data`.

Do not move sherpa-onnx to 2.x: it dropped espeak, and these voices stop working.

### Ship your own version

Change `applicationId` in `app/build.gradle.kts` and set your own key in `signingConfig`. Release builds are signed with your PC's debug key until you do.

## How the code is split

| File | Job |
|---|---|
| `Model.kt` | A reminder and when it is next due |
| `Lang.kt` | App language |
| `Understand.kt` | Sentence to reminder, offline |
| `Engine.kt` | Sets alarms, repeats them, restores them after a restart |
| `Ring.kt` | Tune, voice, vibration, notifications |
| `Voice.kt` | On-device voices |
| `Assist.kt` | Microphone, Gemini Nano, Gemini app |
| `Store.kt` | Database and settings |
| `ui/` | All screens and characters |

After changing `Understand.kt`, add your sentence to `UnderstandTest.kt` and run the tests.

## Licence

The project's own code is [MIT](LICENSE): use it, change it, share it. **The bundled voices and espeak-ng have their own terms.** The Hindi voice of Riya, Dadi Maa and Mithu may not be used commercially. Read [THIRD_PARTY.md](THIRD_PARTY.md) before selling the app or putting it on a store.
