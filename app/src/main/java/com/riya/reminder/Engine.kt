package com.riya.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Decides when things ring. Every reminder has one alarm for its next occurrence, and, once it has rung,
 * a second alarm that repeats until the user answers "done" or "skip".
 */
class Engine(private val context: Context, private val store: Store, private val prefs: PrefStore) {
    private val alarms = context.getSystemService(AlarmManager::class.java)
    private val _ringing = MutableStateFlow<List<Long>>(emptyList())

    /** Reminders making sound right now; the first one is on screen. */
    val ringing: StateFlow<List<Long>> = _ringing

    fun save(r: Reminder): Reminder {
        if (r.id != 0L) stop(r.id)
        return schedule(store.save(r), System.currentTimeMillis())
    }

    fun setEnabled(r: Reminder, on: Boolean) { save(r.copy(enabled = on)) }

    fun delete(id: Long) { stop(id); cancel(id, DUE); store.delete(id) }

    fun done(id: Long) = answer(id, Outcome.DONE)
    fun skip(id: Long) = answer(id, Outcome.SKIPPED)

    /** Ticked off from the list before it rang. */
    fun doneEarly(id: Long, dueAt: Long) {
        val r = store.reminder(id) ?: return
        store.log(r, dueAt, Outcome.DONE)
        if (r.nextDueAt == dueAt) schedule(r, dueAt)
    }

    fun snooze(id: Long, minutes: Int) {
        val p = store.pendingFor(id) ?: return
        val at = System.currentTimeMillis() + minutes * 60_000L
        store.setPending(p.copy(nextRingAt = at))
        setAlarm(id, NAG, at)
        quiet(id)
    }

    /** Sound stops for now, the reminder stays pending and its next ring is already set. */
    fun quiet(id: Long) { _ringing.value = _ringing.value - id }

    fun onDue(id: Long) {
        val r = store.reminder(id) ?: return
        val due = r.nextDueAt ?: return
        val now = System.currentTimeMillis()
        if (!r.enabled) return
        if (due > now + 30_000) { setAlarm(id, DUE, due); return }   // stale alarm after an edit or clock change
        store.pendingFor(id)?.let { store.log(r, it.dueAt, Outcome.MISSED) }
        // If several occurrences passed while the phone was off, ring only for the latest.
        var latest = due
        while (true) { val n = next(r, latest) ?: break; if (n > now) break; store.log(r, latest, Outcome.MISSED); latest = n }
        schedule(r, latest)
        ring(id, latest, 0)
    }

    fun onNag(id: Long) {
        val p = store.pendingFor(id) ?: return
        ring(id, p.dueAt, p.rings)
    }

    /** After a restart, app update or clock change. */
    fun rescheduleAll() {
        val now = System.currentTimeMillis()
        for (r in store.reminders.value) {
            if (r.enabled) {
                val due = r.nextDueAt
                // Something came due while we were not running: ring shortly instead of dropping it.
                if (due != null && due <= now) setAlarm(r.id, DUE, now + 5_000) else schedule(r, now)
            }
            store.pendingFor(r.id)?.let { setAlarm(r.id, NAG, maxOf(it.nextRingAt, now + 8_000)) }
        }
    }

    private fun answer(id: Long, outcome: Outcome) {
        val p = store.pendingFor(id) ?: return quiet(id)
        store.reminder(id)?.let { store.log(it, p.dueAt, outcome) }
        stop(id)
    }

    private fun stop(id: Long) { store.clearPending(id); cancel(id, NAG); quiet(id); Notes.cancelWaiting(context, id) }

    private fun ring(id: Long, dueAt: Long, rings: Int) {
        val nextRing = System.currentTimeMillis() + prefs.now.nagMinutes * 60_000L
        store.setPending(Pending(id, dueAt, nextRing, rings + 1))
        setAlarm(id, NAG, nextRing)
        if (id !in _ringing.value) _ringing.value = _ringing.value + id
        try {
            context.startForegroundService(Intent(context, RingService::class.java))
        } catch (e: Exception) {        // background start refused: the notification still reaches the user
            Log.w("Riya", "ring service refused", e)
            quiet(id); Notes.showWaiting(context, id, loud = true)
        }
    }

    private fun next(r: Reminder, after: Long): Long? {
        var t = LocalDateTime.ofInstant(Instant.ofEpochMilli(after), ZoneId.systemDefault())
        while (true) {
            t = r.nextAfter(t) ?: return null
            val ms = t.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            if (ms > after && !store.isLogged(r.id, ms)) return ms
        }
    }

    private fun schedule(r: Reminder, after: Long): Reminder {
        val next = if (r.enabled) next(r, after) else null
        val saved = store.save(r.copy(nextDueAt = next))
        if (next != null) setAlarm(r.id, DUE, next) else cancel(r.id, DUE)
        return saved
    }

    private fun setAlarm(id: Long, kind: String, at: Long) {
        val pi = pending(id, kind)
        if (android.os.Build.VERSION.SDK_INT >= 31 && !alarms.canScheduleExactAlarms()) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            // setAlarmClock is exact and is not held back by battery saving (Doze).
            val show = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
            alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        }
    }

    private fun cancel(id: Long, kind: String) = alarms.cancel(pending(id, kind))

    private fun pending(id: Long, kind: String) = PendingIntent.getBroadcast(
        context, id.toInt(), Intent(context, AlarmReceiver::class.java).setAction(kind).putExtra("id", id),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    companion object {
        const val DUE = "com.riya.reminder.DUE"
        const val NAG = "com.riya.reminder.NAG"
        const val DONE = "com.riya.reminder.DONE"
        const val SNOOZE = "com.riya.reminder.SNOOZE"
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getLongExtra("id", 0)
        val e = App.engine
        when (intent.action) {
            Engine.DUE -> e.onDue(id)
            Engine.NAG -> e.onNag(id)
            Engine.DONE -> e.done(id)
            Engine.SNOOZE -> { e.snooze(id, App.prefs.now.nagMinutes); Notes.showWaiting(context, id) }
        }
    }
}

class SystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = App.engine.rescheduleAll()
}
