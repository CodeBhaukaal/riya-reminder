package com.riya.reminder

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.k2fsa.sherpa.onnx.OfflineTts
import com.k2fsa.sherpa.onnx.OfflineTtsConfig
import com.k2fsa.sherpa.onnx.OfflineTtsModelConfig
import com.k2fsa.sherpa.onnx.OfflineTtsVitsModelConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Speech, fully on the phone. A small neural model (Piper via sherpa-onnx) writes a WAV that is cached,
 * so a reminder that was saved earlier speaks at once. If the model fails, Android's own voice takes over.
 */
class Voice(private val context: Context, private val prefs: PrefStore) {
    private val cache = File(context.cacheDir, "voice").apply { mkdirs() }
    private val renderLock = Mutex()
    private var loaded: Pair<String, OfflineTts>? = null
    private var player: MediaPlayer? = null
    private var system: TextToSpeech? = null
    private var systemReady: CompletableDeferred<Boolean>? = null

    private val _mouth = MutableStateFlow(0f)
    /** 0 closed to 1 wide open, follows the sound being played. */
    val mouth: StateFlow<Float> = _mouth
    private val _line = MutableStateFlow<String?>(null)
    /** Text being spoken now, for the speech bubble. */
    val line: StateFlow<String?> = _line

    private var current: Job? = null
    private var turn = 0

    /**
     * A crash in native code kills the app and cannot be caught. The file says "a render was in progress";
     * finding it at start-up twice in a row means this phone cannot run the model, so its own voice is used instead.
     */
    private val strikes = File(context.filesDir, "voice_strikes")

    init { if (strikes.exists() && strikes.length() >= 2) { strikes.delete(); prefs.update { it.copy(aiVoice = false) } } }

    /** Fire and forget, replacing whatever is being said. */
    fun play(text: String, who: Persona, onEnd: () -> Unit = {}) {
        stop()
        current = App.scope.launch { say(text, who, alarm = false); onEnd() }
    }

    /** Speaks and returns when finished. */
    suspend fun say(text: String, who: Persona, alarm: Boolean) {
        val hindi = Speech.isHindi(text)
        val spoken = if (hindi) Translit.toDevanagari(text) else text
        val mine = ++turn
        _line.value = text
        try {
            val file = if (prefs.now.aiVoice) render(spoken, who, hindi) else null
            if (file != null) playFile(file, who, alarm) else saySystem(spoken, who, alarm, hindi)
        } finally {
            if (turn == mine) { _mouth.value = 0f; _line.value = null }   // a newer line may already be speaking
        }
    }

    /** Renders ahead of time so that the alarm does not have to wait. */
    fun prepare(r: Reminder) {
        if (!prefs.now.aiVoice) return
        App.scope.launch {
            for (line in listOf(Lines.reminder(r, false, prefs.now.userName), Lines.reminder(r, true, prefs.now.userName), Lines.thanks(r))) {
                val hindi = Speech.isHindi(line)
                render(if (hindi) Translit.toDevanagari(line) else line, characterOf(r.character), hindi)
            }
        }
    }

    fun stop() {
        current?.cancel(); current = null
        releasePlayer()
        runCatching { system?.stop() }
        _mouth.value = 0f; _line.value = null
    }

    fun trim() {
        if (renderLock.tryLock()) try { loaded?.second?.release(); loaded = null } finally { renderLock.unlock() }
    }

    private suspend fun render(text: String, who: Persona, hindi: Boolean): File? = withContext(Dispatchers.Default) {
        val voice = if (hindi) who.voice else ENGLISH
        val speaker = if (hindi) 0 else who.englishSpeaker
        val key = "%s%d_%.2f_%08x_%d.wav".format(Locale.ENGLISH, voice, speaker, who.pace, text.hashCode(), text.length)
        val file = File(cache, key)
        if (file.length() > 44) { file.setLastModified(System.currentTimeMillis()); return@withContext file }
        renderLock.withLock {
            if (file.length() > 44) return@withLock file
            try {
                strikes.appendText("x")
                val audio = engine(voice).generate(text = text, sid = speaker, speed = who.pace)
                if (audio.samples.isEmpty()) return@withLock null
                val tmp = File(cache, "$key.tmp")
                writeWav(tmp, audio.samples, audio.sampleRate)
                tmp.renameTo(file)
                cache.listFiles()?.sortedByDescending { it.lastModified() }?.drop(200)?.forEach { it.delete() }
                file
            } catch (e: Throwable) {      // includes UnsatisfiedLinkError on unusual CPUs
                Log.e("Riya", "neural voice failed", e)
                null
            } finally { strikes.delete() }
        }
    }

    private fun engine(voice: String): OfflineTts {
        loaded?.let { if (it.first == voice) return it.second else it.second.release() }
        loaded = null
        val espeak = File(context.filesDir, "espeak-ng-data")
        val marker = File(espeak, ".ok")
        if (!marker.exists()) { copyAssets("tts/espeak-ng-data", espeak); marker.createNewFile() }
        val config = OfflineTtsConfig(
            model = OfflineTtsModelConfig(
                vits = OfflineTtsVitsModelConfig(
                    model = "tts/$voice/model.onnx", tokens = "tts/$voice/tokens.txt", dataDir = espeak.absolutePath,
                    // The values each model was published with
                    noiseScale = if (voice == ENGLISH) .333f else .667f, noiseScaleW = if (voice == ENGLISH) .333f else .8f,
                    lengthScale = if (voice == ENGLISH) 1.4f else 1f,
                ),
                numThreads = 2,
            ),
        )
        return OfflineTts(context.assets, config).also { loaded = voice to it }
    }

    private fun copyAssets(path: String, to: File) {
        val children = context.assets.list(path).orEmpty()
        if (children.isEmpty()) context.assets.open(path).use { i -> to.outputStream().use(i::copyTo) }
        else { to.mkdirs(); children.forEach { copyAssets("$path/$it", File(to, it)) } }
    }

    private fun writeWav(f: File, samples: FloatArray, rate: Int) {
        val peak = samples.maxOf { abs(it) }.coerceAtLeast(.01f)
        val gain = .95f / peak
        val b = ByteBuffer.allocate(44 + samples.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()).putInt(36 + samples.size * 2).put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16).put("data".toByteArray()).putInt(samples.size * 2)
        for (s in samples) b.putShort((s * gain * 32767).toInt().coerceIn(-32768, 32767).toShort())
        f.writeBytes(b.array())
    }

    /** Loudness for each 40 ms, scaled 0..1. */
    private fun envelope(f: File): FloatArray = RandomAccessFile(f, "r").use { raf ->
        val bytes = ByteArray(raf.length().toInt()); raf.readFully(bytes)
        val b = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val step = b.getInt(24) * STEP_MS / 1000
        val n = (bytes.size - 44) / 2
        val env = FloatArray(n / step + 1) { k ->
            var sum = 0.0; var c = 0
            for (i in k * step until minOf(n, (k + 1) * step)) { val s = b.getShort(44 + i * 2) / 32768.0; sum += s * s; c++ }
            if (c == 0) 0f else sqrt(sum / c).toFloat()
        }
        val top = env.max().coerceAtLeast(.01f)
        FloatArray(env.size) { (env[it] / top).let { v -> if (v < .08f) 0f else v } }
    }

    private suspend fun playFile(f: File, who: Persona, alarm: Boolean) {
        val env = withContext(Dispatchers.IO) { envelope(f) }
        releasePlayer()
        val done = CompletableDeferred<Unit>()
        val mp = MediaPlayer()
        player = mp
        try {
            mp.setAudioAttributes(attrs(alarm))
            mp.setDataSource(f.absolutePath)
            mp.setOnCompletionListener { done.complete(Unit) }
            mp.setOnErrorListener { _, _, _ -> done.complete(Unit); true }
            mp.prepare()
            if (who.pitch != 1f) runCatching { mp.playbackParams = mp.playbackParams.setPitch(who.pitch).setSpeed(1f) }
            mp.start()
            val end = System.currentTimeMillis() + mp.duration + 3_000
            while (coroutineContext.isActive && !done.isCompleted && System.currentTimeMillis() < end) {
                _mouth.value = env.getOrElse(mp.currentPosition / STEP_MS) { 0f }
                delay(33)
            }
        } catch (e: IllegalStateException) {   // released by stop()
            Log.d("Riya", "playback stopped")
        } finally {
            if (player === mp) releasePlayer()
        }
    }

    private fun releasePlayer() { player?.let { p -> player = null; runCatching { p.stop() }; p.release() } }

    private fun attrs(alarm: Boolean) = AudioAttributes.Builder()
        .setUsage(if (alarm) AudioAttributes.USAGE_ALARM else AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()

    private suspend fun saySystem(text: String, who: Persona, alarm: Boolean, hindi: Boolean) {
        val ready = systemReady ?: CompletableDeferred<Boolean>().also { d ->
            systemReady = d
            system = TextToSpeech(context) { d.complete(it == TextToSpeech.SUCCESS) }
        }
        if (withTimeoutOrNull(5_000) { ready.await() } != true) { systemReady = null; return }
        val tts = system ?: return
        tts.language = Locale.forLanguageTag(if (hindi) "hi-IN" else "en-IN")
        tts.setPitch(who.pitch); tts.setSpeechRate(who.pace); tts.setAudioAttributes(attrs(alarm))
        val done = CompletableDeferred<Unit>()
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) { done.complete(Unit) }
            @Deprecated("Deprecated in Java") override fun onError(id: String?) { done.complete(Unit) }
            override fun onError(id: String?, code: Int) { done.complete(Unit) }
            override fun onStop(id: String?, interrupted: Boolean) { done.complete(Unit) }
        })
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), "line") != TextToSpeech.SUCCESS) return
        try {
            withTimeoutOrNull(30_000) {
                var t = 0f
                while (!done.isCompleted) { t += .5f; _mouth.value = if (tts.isSpeaking) abs(sin(t) * sin(t * .37f + 1)) else 0f; delay(50) }
            }
        } finally { runCatching { tts.stop() } }
    }

    private companion object {
        const val STEP_MS = 40
        /** One model with 109 speakers; Persona.englishSpeaker picks one. */
        const val ENGLISH = "english"
    }
}
