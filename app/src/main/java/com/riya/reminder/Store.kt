package com.riya.reminder

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.time.LocalDate

enum class Outcome { DONE, SKIPPED, MISSED }

data class LogEntry(val reminderId: Long, val title: String, val dueAt: Long, val actedAt: Long, val outcome: Outcome)

/** A reminder that has rung and is still waiting for the user's answer. */
data class Pending(val reminderId: Long, val dueAt: Long, val nextRingAt: Long, val rings: Int)

/** Lives in device-protected storage so alarms still work after a restart, before the first unlock. */
class Store(context: Context) : SQLiteOpenHelper(context, "riya.db", null, 1) {
    private val _reminders = MutableStateFlow<List<Reminder>>(emptyList())
    private val _pending = MutableStateFlow<List<Pending>>(emptyList())
    private val _logs = MutableStateFlow<List<LogEntry>>(emptyList())
    val reminders: StateFlow<List<Reminder>> = _reminders
    val pending: StateFlow<List<Pending>> = _pending
    val logs: StateFlow<List<LogEntry>> = _logs

    init { refresh() }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE reminder(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, category TEXT NOT NULL,
            times TEXT NOT NULL, repeat TEXT NOT NULL, week_days TEXT NOT NULL, every_n INTEGER NOT NULL, start_date TEXT NOT NULL,
            end_date TEXT, persona TEXT NOT NULL, custom_line TEXT NOT NULL, enabled INTEGER NOT NULL, next_due INTEGER)""")
        db.execSQL("CREATE TABLE pending(reminder_id INTEGER PRIMARY KEY, due_at INTEGER NOT NULL, next_ring INTEGER NOT NULL, rings INTEGER NOT NULL)")
        db.execSQL("""CREATE TABLE log(reminder_id INTEGER NOT NULL, title TEXT NOT NULL, due_at INTEGER NOT NULL, acted_at INTEGER NOT NULL,
            outcome TEXT NOT NULL, PRIMARY KEY(reminder_id, due_at))""")
    }

    override fun onUpgrade(db: SQLiteDatabase, old: Int, new: Int) = Unit

    fun reminder(id: Long) = _reminders.value.firstOrNull { it.id == id }
    fun pendingFor(id: Long) = _pending.value.firstOrNull { it.reminderId == id }

    @Synchronized fun save(r: Reminder): Reminder {
        val v = ContentValues().apply {
            put("title", r.title); put("category", r.category.name); put("times", r.times.sorted().joinToString(","))
            put("repeat", r.repeat.name); put("week_days", r.weekDays.sorted().joinToString(",")); put("every_n", r.everyN)
            put("start_date", r.startDate.toString()); put("end_date", r.endDate?.toString()); put("persona", r.character)
            put("custom_line", r.customLine); put("enabled", if (r.enabled) 1 else 0); put("next_due", r.nextDueAt)
        }
        val saved = if (r.id == 0L) r.copy(id = writableDatabase.insertOrThrow("reminder", null, v))
        else r.also { writableDatabase.update("reminder", v, "id=?", arrayOf("${r.id}")) }
        refresh()
        return saved
    }

    @Synchronized fun delete(id: Long) {
        for (t in listOf("pending", "log")) writableDatabase.delete(t, "reminder_id=?", arrayOf("$id"))
        writableDatabase.delete("reminder", "id=?", arrayOf("$id"))
        refresh()
    }

    @Synchronized fun setPending(p: Pending) {
        writableDatabase.insertWithOnConflict("pending", null, ContentValues().apply {
            put("reminder_id", p.reminderId); put("due_at", p.dueAt); put("next_ring", p.nextRingAt); put("rings", p.rings)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        refresh()
    }

    @Synchronized fun clearPending(id: Long) {
        writableDatabase.delete("pending", "reminder_id=?", arrayOf("$id")); refresh()
    }

    @Synchronized fun log(r: Reminder, dueAt: Long, outcome: Outcome) {
        writableDatabase.insertWithOnConflict("log", null, ContentValues().apply {
            put("reminder_id", r.id); put("title", r.title); put("due_at", dueAt)
            put("acted_at", System.currentTimeMillis()); put("outcome", outcome.name)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        refresh()
    }

    fun isLogged(id: Long, dueAt: Long) = _logs.value.any { it.reminderId == id && it.dueAt == dueAt }

    private fun refresh() {
        val db = writableDatabase
        _reminders.value = db.rawQuery("SELECT * FROM reminder ORDER BY id DESC", null).rows { c ->
            Reminder(
                c.getLong(0), c.getString(1), Category.valueOf(c.getString(2)), ints(c.getString(3)), Repeat.valueOf(c.getString(4)),
                ints(c.getString(5)).toSet(), c.getInt(6), LocalDate.parse(c.getString(7)), c.getString(8)?.let(LocalDate::parse),
                c.getString(9), c.getString(10), c.getInt(11) == 1, if (c.isNull(12)) null else c.getLong(12),
            )
        }
        _pending.value = db.rawQuery("SELECT * FROM pending ORDER BY due_at", null).rows { Pending(it.getLong(0), it.getLong(1), it.getLong(2), it.getInt(3)) }
        val since = System.currentTimeMillis() - 60 * 86_400_000L
        _logs.value = db.rawQuery("SELECT * FROM log WHERE due_at > $since ORDER BY due_at", null)
            .rows { LogEntry(it.getLong(0), it.getString(1), it.getLong(2), it.getLong(3), Outcome.valueOf(it.getString(4))) }
    }

    private fun ints(s: String) = s.split(",").mapNotNull { it.toIntOrNull() }
    private fun <T> Cursor.rows(f: (Cursor) -> T): List<T> = use { buildList { while (moveToNext()) add(f(this@rows)) } }
}

data class Prefs(
    val userName: String = "",
    val character: String = "riya",
    val nagMinutes: Int = 5,
    val continuous: Boolean = false,
    val tune: String = "sitar",
    val vibrate: Boolean = true,
    val forceLoud: Boolean = true,
    val aiVoice: Boolean = true,
    val nano: Boolean = false,
    val onboarded: Boolean = false,
    /** "system", "en" or "hi" */
    val language: String = "system",
)

class PrefStore(context: Context) {
    private val sp = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        Prefs(
            sp.getString("name", "")!!, sp.getString("character", "riya")!!, sp.getInt("nag", 5), sp.getBoolean("continuous", false),
            sp.getString("tune", "sitar")!!, sp.getBoolean("vibrate", true), sp.getBoolean("loud", true),
            sp.getBoolean("aiVoice", true), sp.getBoolean("nano", false), sp.getBoolean("onboarded", false), sp.getString("language", "system")!!,
        )
    )
    val state: StateFlow<Prefs> = _state
    val now get() = _state.value

    fun update(f: (Prefs) -> Prefs) {
        val p = f(_state.value); _state.value = p
        sp.edit().putString("name", p.userName).putString("character", p.character).putInt("nag", p.nagMinutes)
            .putBoolean("continuous", p.continuous).putString("tune", p.tune).putBoolean("vibrate", p.vibrate)
            .putBoolean("loud", p.forceLoud).putBoolean("aiVoice", p.aiVoice).putBoolean("nano", p.nano)
            .putBoolean("onboarded", p.onboarded).putString("language", p.language).apply()
    }
}
