package com.riya.reminder

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

enum class ItemState { UPCOMING, WAITING, DONE, SKIPPED, MISSED }

data class TodayItem(val reminder: Reminder, val minutes: Int, val dueAt: Long, val state: ItemState)

fun todayItems(reminders: List<Reminder>, pending: List<Pending>, logs: List<LogEntry>, now: LocalDateTime = LocalDateTime.now()): List<TodayItem> {
    val zone = ZoneId.systemDefault(); val day: LocalDate = now.toLocalDate()
    fun ms(d: LocalDateTime) = d.atZone(zone).toInstant().toEpochMilli()
    val nowMs = ms(now)
    val list = reminders.flatMap { r ->
        val log = logs.filter { it.reminderId == r.id }.associateBy { it.dueAt }
        val wait = pending.firstOrNull { it.reminderId == r.id }
        val slots = if (r.occursOn(day)) r.times.map { it to ms(day.atTime(LocalTime.ofSecondOfDay(it * 60L))) } else emptyList()
        val today = slots.mapNotNull { (m, at) ->
            val state = when {
                wait?.dueAt == at -> ItemState.WAITING
                log[at] != null -> when (log[at]!!.outcome) { Outcome.DONE -> ItemState.DONE; Outcome.SKIPPED -> ItemState.SKIPPED; Outcome.MISSED -> ItemState.MISSED }
                at > nowMs && r.enabled -> ItemState.UPCOMING
                else -> return@mapNotNull null
            }
            TodayItem(r, m, at, state)
        }
        // Still waiting since an earlier day
        val old = wait?.takeIf { w -> slots.none { it.second == w.dueAt } }?.let { w ->
            val t = LocalDateTime.ofInstant(Instant.ofEpochMilli(w.dueAt), zone); TodayItem(r, t.hour * 60 + t.minute, w.dueAt, ItemState.WAITING)
        }
        today + listOfNotNull(old)
    }
    return list.sortedBy { it.dueAt }
}
