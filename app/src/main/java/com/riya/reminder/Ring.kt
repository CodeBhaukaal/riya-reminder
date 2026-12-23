package com.riya.reminder

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

object Notes {
    private const val RING = "ring"
    private const val WAITING = "waiting"

    fun createChannels(c: Context) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(RING, "रिमाइंडर बजना", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "समय होने पर बजने वाला रिमाइंडर"
            setSound(null, null); enableVibration(false)      // RingService plays the sound itself
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        })
        nm.createNotificationChannel(NotificationChannel(WAITING, "जवाब बाकी है", NotificationManager.IMPORTANCE_LOW).apply {
            description = "बजने के बाद जिनका जवाब नहीं मिला"
        })
    }

    fun ringing(c: Context, id: Long?): Notification = build(c, id, RING)
        .setPriority(NotificationCompat.PRIORITY_MAX)
        .apply { if (id != null) setFullScreenIntent(open(c, id), true) }
        .build()

    fun showWaiting(c: Context, id: Long, loud: Boolean = false) {
        if (App.store.pendingFor(id) == null) return
        c.getSystemService(NotificationManager::class.java).notify(waitingId(id), build(c, id, if (loud) RING else WAITING).build())
    }

    fun cancelWaiting(c: Context, id: Long) = c.getSystemService(NotificationManager::class.java).cancel(waitingId(id))

    private fun waitingId(id: Long) = 1000 + id.toInt()

    private fun build(c: Context, id: Long?, channel: String): NotificationCompat.Builder {
        val r = id?.let(App.store::reminder)
        val b = NotificationCompat.Builder(c, channel)
            .setSmallIcon(R.drawable.ic_bell).setColor(0xFF2B3A8C.toInt())
            .setCategory(NotificationCompat.CATEGORY_ALARM).setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true).setContentTitle(r?.title ?: "रिमाइंडर")
        if (id != null && r != null) {
            val nag = App.prefs.now.nagMinutes
            b.setContentText(if (channel == RING) "समय हो गया है। हो जाए तो बता दीजिए।" else "आपके जवाब का इंतज़ार है, फिर याद दिलाऊँगी")
            b.setContentIntent(open(c, id))
            b.addAction(0, "हो गया", action(c, id, Engine.DONE))
            b.addAction(0, "$nag मिनट बाद", action(c, id, Engine.SNOOZE))
        }
        return b
    }

    private fun open(c: Context, id: Long) = PendingIntent.getActivity(
        c, id.toInt(), alarmIntent(c, id), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    fun alarmIntent(c: Context, id: Long): Intent =
        Intent(c, AlarmActivity::class.java).putExtra("id", id).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun action(c: Context, id: Long, what: String) = PendingIntent.getBroadcast(
        c, id.toInt(), Intent(c, AlarmReceiver::class.java).setAction(what).putExtra("id", id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
}

fun tuneRes(name: String) = when (name) { "musicbox" -> R.raw.tune_musicbox; "bells" -> R.raw.tune_bells; else -> R.raw.tune_sitar }

val ALARM_AUDIO: AudioAttributes = AudioAttributes.Builder()
    .setUsage(AudioAttributes.USAGE_ALARM).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build()

fun tunePlayer(c: Context, tune: String): MediaPlayer? =
    MediaPlayer.create(c, tuneRes(tune), ALARM_AUDIO, AudioManager.AUDIO_SESSION_ID_GENERATE)?.apply { isLooping = true }

/** Plays the tune and the character's voice until the user answers or the ringing time is over. */
class RingService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var watcher: Job? = null
    private var session: Job? = null
    private var music: MediaPlayer? = null
    private var wake: PowerManager.WakeLock? = null
    private var volumeBefore: Int? = null
    private val audio by lazy { getSystemService(AudioManager::class.java) }
    private val vibrator by lazy { getSystemService(Vibrator::class.java) }

    override fun onBind(intent: Intent?) = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        foreground(App.engine.ringing.value.firstOrNull())
        if (watcher == null) watcher = scope.launch {
            App.engine.ringing.map { it.firstOrNull() }.distinctUntilChanged().collect { id ->
                session?.cancel(); silence()
                if (id == null) finish() else session = launch { ring(id) }
            }
        }
        return START_NOT_STICKY
    }

    private fun foreground(id: Long?) = ServiceCompat.startForeground(
        this, 1, Notes.ringing(this, id),
        if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else 0,
    )

    private suspend fun ring(id: Long) {
        val r = App.store.reminder(id) ?: return App.engine.quiet(id)
        val p = App.prefs.now
        val limit = if (p.continuous) MAX_CONTINUOUS_MS else minOf(RING_MS, p.nagMinutes * 60_000L - 10_000)
        holdAwake(limit + 5_000)
        Notes.cancelWaiting(this, id)
        foreground(id)
        // Lock screen is handled by the full-screen notification; this covers an unlocked phone when allowed.
        runCatching { startActivity(Notes.alarmIntent(this, id)) }

        val nag = (App.store.pendingFor(id)?.rings ?: 1) > 1
        val inCall = audio.mode == AudioManager.MODE_IN_CALL || audio.mode == AudioManager.MODE_IN_COMMUNICATION
        if (p.vibrate || inCall) vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500, 1400), 0))
        val talk = scope.launch {
            if (inCall) return@launch
            if (p.forceLoud) raiseVolume()
            music = tunePlayer(this@RingService, p.tune)?.also { it.setVolume(.25f, .25f); it.start() }
            for (v in 1..6) { delay(250); volume(.25f + v * .1f) }
            delay(1200)
            while (true) {
                volume(.12f)
                App.voice.say(Lines.reminder(r, nag, p.userName), characterOf(r.character), alarm = true)
                volume(.85f)
                delay(6500)
            }
        }
        try { delay(limit) } finally { talk.cancel() }
        silence()
        App.engine.quiet(id)          // stays pending; the next ring is already scheduled
        Notes.showWaiting(this, id)
    }

    private fun volume(v: Float) { runCatching { music?.setVolume(v, v) } }

    private fun raiseVolume() {
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_ALARM)
        val now = audio.getStreamVolume(AudioManager.STREAM_ALARM)
        val want = (max * .7f).toInt()
        if (now < want) runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, want, 0); if (volumeBefore == null) volumeBefore = now }
    }

    private fun silence() {
        App.voice.stop()
        runCatching { music?.stop() }; music?.release(); music = null
        vibrator?.cancel()
        volumeBefore?.let { runCatching { audio.setStreamVolume(AudioManager.STREAM_ALARM, it, 0) } }; volumeBefore = null
    }

    private fun holdAwake(ms: Long) {
        if (wake?.isHeld == true) wake?.release()
        wake = getSystemService(PowerManager::class.java).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "riya:ring").apply { acquire(ms) }
    }

    private fun finish() {
        watcher?.cancel(); watcher = null
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel(); silence()
        if (wake?.isHeld == true) wake?.release()
        super.onDestroy()
    }

    companion object {
        const val RING_MS = 60_000L
        const val MAX_CONTINUOUS_MS = 30 * 60_000L
    }
}
