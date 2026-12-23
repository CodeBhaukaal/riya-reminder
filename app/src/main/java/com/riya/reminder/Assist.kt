package com.riya.reminder

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import com.google.mlkit.genai.common.DownloadStatus
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/** Gemini Nano: Google's model that runs on the phone itself. Only some newer phones have it. */
object Nano {
    enum class State { UNKNOWN, UNSUPPORTED, DOWNLOADABLE, DOWNLOADING, READY }

    var state by mutableStateOf(State.UNKNOWN); private set
    private val model by lazy { Generation.getClient() }

    suspend fun refresh() {
        state = try {
            when (model.checkStatus()) {
                FeatureStatus.AVAILABLE -> State.READY
                FeatureStatus.DOWNLOADABLE -> State.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> State.DOWNLOADING
                else -> State.UNSUPPORTED
            }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { State.UNSUPPORTED }
    }

    suspend fun download() {
        state = State.DOWNLOADING
        try {
            model.download().collect { if (it is DownloadStatus.DownloadCompleted) state = State.READY else if (it is DownloadStatus.DownloadFailed) state = State.DOWNLOADABLE }
        } catch (e: CancellationException) { throw e } catch (e: Exception) { state = State.DOWNLOADABLE }
    }

    suspend fun plan(request: String, character: String): List<Reminder> = try {
        val r = model.generateContent(generateContentRequest(TextPart(PlanFormat.prompt(request))) { temperature = .1f; topK = 5; maxOutputTokens = 256 })
        PlanFormat.parse(r.candidates.firstOrNull()?.text.orEmpty(), LocalDateTime.now(), character)
    } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }
}

/** Hands the request to the Gemini app the user already has. The answer comes back through Share or Paste. */
object GeminiApp {
    private const val PACKAGE = "com.google.android.apps.bard"

    /** Returns false when the app is missing: the prompt is on the clipboard and the website opens. */
    fun ask(c: Context, request: String): Boolean {
        val prompt = PlanFormat.prompt(request)
        try {
            c.startActivity(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, prompt).setPackage(PACKAGE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return true
        } catch (_: Exception) {}
        c.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Gemini", prompt))
        runCatching { c.startActivity(Intent(Intent.ACTION_VIEW, "https://gemini.google.com/app".toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        return false
    }

    fun pasted(c: Context): String = c.getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(c)?.toString().orEmpty()
}

/** Voice typing in Hindi. Uses the phone's offline recogniser when it has one. */
class Ear(private val context: Context, private val onText: (String) -> Unit, private val onProblem: (String) -> Unit) {
    var listening by mutableStateOf(false); private set
    var partial by mutableStateOf(""); private set
    var level by mutableFloatStateOf(0f); private set
    private var recognizer: SpeechRecognizer? = null

    fun start(preferOnDevice: Boolean = true) {
        stop()
        val onDevice = preferOnDevice && Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        if (!onDevice && !SpeechRecognizer.isRecognitionAvailable(context)) return onProblem("इस फ़ोन में आवाज़ पहचानने की सुविधा नहीं मिली। नीचे लिखकर बता दीजिए।")
        val r = if (onDevice && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(context) else SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onResults(b: Bundle) { val t = b.best(); stop(); if (t.isNotBlank()) onText(t) else onProblem("कुछ सुनाई नहीं दिया। फिर से बोलिए।") }
            override fun onPartialResults(b: Bundle) { partial = b.best() }
            override fun onRmsChanged(db: Float) { level = ((db + 2) / 12).coerceIn(0f, 1f) }
            override fun onError(code: Int) {
                stop()
                // The offline recogniser may lack the Hindi pack; the normal one is the fallback.
                if (onDevice && code !in setOf(SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT)) return start(false)
                onProblem(when (code) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "कुछ सुनाई नहीं दिया। फिर से बोलिए।"
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "माइक की अनुमति चाहिए।"
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "इंटरनेट नहीं है और ऑफ़लाइन हिंदी पैक भी नहीं मिला। नीचे लिखकर बता दीजिए।"
                    else -> "अभी सुन नहीं पाई। फिर से कोशिश कीजिए या लिखकर बता दीजिए।"
                })
            }
            override fun onReadyForSpeech(b: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onBufferReceived(b: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(t: Int, b: Bundle?) = Unit
        })
        listening = true
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN").putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, onDevice)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true))
    }

    fun stop() { recognizer?.destroy(); recognizer = null; listening = false; partial = ""; level = 0f }

    private fun Bundle.best() = getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
}

sealed interface Msg {
    data class Me(val text: String) : Msg
    /** [created] reminders are already set; [proposal] ones wait for a tap. */
    data class Bot(val text: String, val created: List<Long> = emptyList(), val proposal: List<Reminder> = emptyList(), val offerGemini: String? = null) : Msg
}

/** The conversation with the character. */
class Chat(private val context: Context) {
    val messages = mutableStateListOf<Msg>()
    var busy by mutableStateOf(false); private set
    private var unfinished: String? = null

    private val who get() = characterOf(App.prefs.now.character)

    fun send(raw: String) {
        val text = raw.trim(); if (text.isEmpty() || busy) return
        messages += Msg.Me(text)
        val n = normalizeHindi(text)
        if (Regex("(कौन|क्या|kaun|kya|what|show|दिखा|dikha)").containsMatchIn(n) && Regex("(आज|aaj|today|reminder|रिमाइंडर)").containsMatchIn(n) && Understand.parse(text).reminders.isEmpty()) return today()

        val said = if (Regex("\\d{1,2}").matches(n) && unfinished != null) "$text बजे" else text
        var u = Understand.parse(said, character = who.id)
        val before = unfinished
        var full = said
        if (u.reminders.isEmpty() && before != null) { full = "$before $said"; u = Understand.parse(full, character = who.id) }
        if (u.reminders.isNotEmpty()) { unfinished = null; return create(u.reminders) }

        if (App.prefs.now.nano && Nano.state == Nano.State.READY && full.split(" ").size >= 3) {
            busy = true
            App.scope.launch {
                val r = try { Nano.plan(full, who.id) } finally { busy = false }
                if (r.isNotEmpty()) { unfinished = null; create(r) } else ask(u.missing, full)
            }
        } else ask(u.missing, full)
    }

    private fun ask(missing: Missing?, full: String) {
        val plan = Regex("(प्लान|plan|routine|रूटीन|schedule|शेड्यूल|दिनचर्या)").containsMatchIn(normalizeHindi(full))
        when {
            plan -> { unfinished = null; say(Msg.Bot("यह प्लान थोड़ा बड़ा है। इसे अपने फ़ोन के Gemini से बनवा लेते हैं?", offerGemini = full)) }
            missing == Missing.TIME -> { unfinished = full; say(Msg.Bot("ठीक है, कितने बजे याद दिलाऊँ?")) }
            missing == Missing.TITLE -> { unfinished = full; say(Msg.Bot("किस बात की याद दिलाऊँ?")) }
            else -> { unfinished = null; say(Msg.Bot("समझ नहीं आया। ऐसे कहिए: रोज़ सुबह 8 बजे दवा खाना।")) }
        }
    }

    private fun create(list: List<Reminder>) {
        val saved = list.map { App.engine.save(it).also(App.voice::prepare) }
        val first = saved.first()
        val spoken = if (saved.size == 1) "हो गया! ${first.repeatText()} ${first.times.take(3).joinToString(", ") { timeText(it) }}${if (first.times.size > 3) " और आगे भी" else ""}, ${first.title}।"
        else "हो गया! ${saved.size} रिमाइंडर लगा दिए।"
        say(Msg.Bot(spoken, created = saved.map { it.id }))
    }

    /** Text shared from another app is not the user's own command, so it is shown first and set only on a tap. */
    fun propose(text: String) {
        val r = Understand.parse(text, character = who.id).reminders
        if (r.isEmpty()) say(Msg.Bot("इस टेक्स्ट में समय और काम नहीं मिला। Gemini का पूरा जवाब कॉपी करके फिर चिपकाइए।"))
        else say(Msg.Bot("${r.size} रिमाइंडर मिले। देखकर लगा दीजिए।", proposal = r))
    }

    fun accept(m: Msg.Bot) { messages.remove(m); create(m.proposal) }

    fun problem(text: String) { messages += Msg.Bot(text) }

    fun gemini(request: String) {
        val opened = GeminiApp.ask(context, request)
        messages += Msg.Bot(if (opened) "Gemini में जवाब आए तो उसे कॉपी कीजिए, या शेयर करके 'रिमाइंडर लगाओ' चुनिए। फिर यहाँ 'Gemini का जवाब चिपकाओ' दबाइए।"
        else "Gemini ऐप नहीं मिला, इसलिए वेबसाइट खोली है। सवाल कॉपी हो चुका है, वहाँ चिपकाइए और जवाब कॉपी करके यहाँ ले आइए।")
    }

    private fun today() {
        val items = todayItems(App.store.reminders.value, App.store.pending.value, App.store.logs.value).filter { it.state == ItemState.UPCOMING || it.state == ItemState.WAITING }
        say(Msg.Bot(if (items.isEmpty()) "आज अब कुछ बाकी नहीं है।" else "आज ${items.size} काम बाकी हैं: " + items.take(5).joinToString(", ") { "${timeText(it.minutes)} ${it.reminder.title}" } + "।"))
    }

    private fun say(m: Msg.Bot) { messages += m; App.voice.play(m.text, who) }
}
