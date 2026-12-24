# रिया रिमाइंडर (Riya Reminder)

[English](README.md) | **हिंदी**

हिंदी और English में बोलकर याद दिलाने वाला Android ऐप। समय होने पर एक animated किरदार पूरी स्क्रीन पर आता है, बोलता है, और जब तक आप जवाब न दें तब तक फिर-फिर बजता है।

**[APK डाउनलोड करें](https://github.com/CodeBhaukaal/riya-reminder/releases/latest)** (Android 8 या नया)

![किरदार](docs/characters.png)
![स्क्रीन](docs/screens.png)

## क्या-क्या है

- **दो भाषाएँ:** पूरा ऐप हिंदी और English में। फ़ोन की भाषा अपने आप, या सेटिंग से बदलिए।
- **बोलकर या लिखकर रिमाइंडर:** "रोज़ सुबह 8 बजे दवा खाना", "10 मिनट बाद गैस बंद करना", "har 2 ghante paani peena"। हिंदी, Hinglish और English, तीनों।
- **जवाब तक बजता है:** 1 मिनट धुन और आवाज़, फिर हर 5 मिनट में दोबारा। समय बदल सकते हैं, या लगातार बजा सकते हैं।
- **दोहराना:** एक बार, रोज़, चुने हुए दिन, हर कुछ दिन में, हर महीने, या तय दिनों तक।
- **5 किरदार:** रिया, अर्जुन, दादी माँ, डॉक्टर साहब, मिट्ठू।
- **ऑफ़लाइन:** आवाज़ और वाक्य समझना फ़ोन के अंदर होता है। कोई account या API key नहीं चाहिए। माइक से बोलने पर कुछ फ़ोन internet इस्तेमाल कर सकते हैं।
- **Gemini (चाहें तो):** बड़े प्लान फ़ोन के Gemini ऐप या Gemini Nano से।
- फ़ोन restart होने पर रिमाइंडर अपने आप वापस लग जाते हैं।

## फ़ोन में डालना

1. [Releases](https://github.com/CodeBhaukaal/riya-reminder/releases/latest) से `RiyaReminder.apk` डाउनलोड करके खोलिए। Android पूछे तो install की अनुमति दीजिए।
2. ऐप जो अनुमतियाँ माँगे, चालू कीजिए। बैटरी वाली रोक ज़रूर हटाइए, वरना कुछ फ़ोन रिमाइंडर रोक देते हैं।
3. **सेटिंग > जाँच वाला रिमाइंडर लगाओ** दबाइए और फ़ोन lock करके देखिए।

> ऐप अभी emulator पर जाँचा गया है, हर फ़ोन पर नहीं। ज़रूरी दवाओं के लिए सिर्फ़ इसी पर निर्भर मत रहिए।

## Code से बनाना

ज़रूरत: [Android Studio](https://developer.android.com/studio) और Android SDK 36।

```
git clone https://github.com/CodeBhaukaal/riya-reminder.git
```

Folder को Android Studio में खोलिए, sync होने दीजिए और **Run** दबाइए। Command line से (JDK 17+, और SDK का रास्ता `ANDROID_HOME` में):

| काम | Windows | Mac / Linux |
|---|---|---|
| फ़ोन का APK | `gradlew.bat assembleRelease` | `sh gradlew assembleRelease` |
| Tests | `gradlew.bat testDebugUnitTest` | `sh gradlew testDebugUnitTest` |
| PC emulator के लिए release | `gradlew.bat assembleRelease -Pemu` | `sh gradlew assembleRelease -Pemu` |

APK यहाँ बनता है: `app/build/outputs/apk/release/app-release.apk`

## अपने हिसाब से बदलना

Code का रास्ता: `app/src/main/java/com/riya/reminder/`

| क्या बदलना है | कहाँ |
|---|---|
| ऐप का नाम और स्क्रीन के सारे शब्द | English: `app/src/main/res/values/strings.xml`, हिंदी: `values-hi/strings.xml` |
| ऐप का icon | `res/drawable/ic_launcher_fg.xml`, पीछे का रंग `res/values/themes.xml` में `ic_bg` |
| रंग और font | `ui/Theme.kt` |
| किरदार क्या बोले | `Characters.kt` में `Lines` |
| किरदार की आवाज़ (English में 109 में से एक: `englishSpeaker`), pitch और रफ़्तार, पीछे के रंग | `Characters.kt` में `CHARACTERS` |
| किरदार की शक्ल | `ui/CharacterArt.kt` |
| कितनी देर बजे | `Ring.kt` में `RING_MS` |
| दोबारा बजने के विकल्प (2, 5, 10, 15 मिनट) | `ui/SettingsScreen.kt`, शुरुआती मान `Store.kt` के `Prefs` में `nagMinutes` |
| "5, 15, 30 मिनट बाद" वाले बटन | `ui/AlarmScreen.kt` |
| नए शब्द सिखाना (जैसे "सुबह" का कोई और रूप) | `Understand.kt` में `TAGS` |
| तैयार प्लान (पानी, पढ़ाई, कसरत) | `Understand.kt` में `preset` |
| Hinglish शब्दों का उच्चारण | `Characters.kt` में `Translit` |

### नई भाषा जोड़ना

1. `res/values/strings.xml` को `res/values-xx/strings.xml` में copy करके अनुवाद कीजिए (`xx` भाषा का code, जैसे मराठी `mr`)।
2. `Lang.kt` के `SUPPORTED` में code और `ui/SettingsScreen.kt` के `LanguagePicker` में नाम जोड़िए।
3. इससे स्क्रीन बदल जाएगी। किरदार उस भाषा में बोले, इसके लिए `Lines` में वाक्य और नीचे के तरीके से आवाज़ जोड़नी होगी। बोले हुए वाक्य समझने के लिए `Understand.kt` में शब्द जोड़िए।

### नया किरदार जोड़ना

1. `Characters.kt` की `CHARACTERS` सूची में एक `Persona(...)` जोड़िए और उसे नई `id` दीजिए।
2. `ui/CharacterArt.kt` में उसे बनाने वाला function लिखिए (`arjun` को copy करके शुरू करना आसान है) और `Character` के अंदर `when (who.id)` में जोड़िए।
3. चाहें तो `Lines` में उसकी अपनी बातें लिखिए। न लिखें तो वह रिया वाली बातें बोलेगा। उसका नाम दोनों `strings.xml` में जोड़िए।

### नई धुन जोड़ना

1. File को `app/src/main/res/raw/tune_naam.wav` नाम से रखिए।
2. `Ring.kt` के `tuneRes` में और `ui/SettingsScreen.kt` के `TUNES` में उसका नाम जोड़िए।

मौजूदा धुनें `tools/make_music.py` से बनी हैं (Python और numpy चाहिए)।

### दूसरी आवाज़ लगाना

1. [sherpa-onnx tts-models](https://github.com/k2-fsa/sherpa-onnx/releases/tag/tts-models) से कोई `vits-piper-...` आवाज़ लीजिए।
2. उसकी `.onnx` file को `model.onnx` नाम देकर `tokens.txt` के साथ `app/src/main/assets/tts/naam/` में रखिए।
3. `Characters.kt` में किरदार की `voice` को `"naam"` कीजिए।
4. हिंदी या English के अलावा भाषा हो, तो उस download के `espeak-ng-data` से उस भाषा की `_dict` file भी `assets/tts/espeak-ng-data` में डालिए।

sherpa-onnx को 2.x पर मत ले जाइए: उसमें espeak नहीं है और हिंदी आवाज़ नहीं बनेगी।

### अपना अलग ऐप बनाकर बाँटना

`app/build.gradle.kts` में `applicationId` बदलिए और `signingConfig` में अपनी key लगाइए। अभी release इस्तेमाल करने वाले के PC की debug key से sign होता है।

## Code कैसे बँटा है

| File | काम |
|---|---|
| `Model.kt` | रिमाइंडर और अगली बार कब बजेगा |
| `Lang.kt` | ऐप की भाषा |
| `Understand.kt` | वाक्य से रिमाइंडर, बिना internet |
| `Engine.kt` | Alarm लगाना, दोबारा बजाना, restart के बाद वापस लगाना |
| `Ring.kt` | धुन, आवाज़, कंपन, notification |
| `Voice.kt` | फ़ोन के अंदर चलने वाली आवाज़ |
| `Assist.kt` | माइक, Gemini Nano, Gemini ऐप |
| `Store.kt` | Database और settings |
| `ui/` | सारी screens और किरदार |

`Understand.kt` में कुछ बदलें तो `UnderstandTest.kt` में अपना वाक्य जोड़कर tests चला लीजिए।

## Licence

इस project का अपना code [MIT](LICENSE) है: इस्तेमाल कीजिए, बदलिए, बाँटिए। **पर साथ की आवाज़ों और espeak-ng की शर्तें अलग हैं।** रिया, दादी और मिट्ठू की हिंदी आवाज़ का व्यावसायिक इस्तेमाल मना है। ऐप बेचने या store पर डालने से पहले [THIRD_PARTY.md](THIRD_PARTY.md) पढ़िए।
