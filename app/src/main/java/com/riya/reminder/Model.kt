package com.riya.reminder

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit

enum class Repeat(private val res: Int) {
    ONCE(R.string.rep_once), DAILY(R.string.rep_daily), WEEKLY(R.string.rep_weekly), EVERY_N(R.string.rep_every_n), MONTHLY(R.string.rep_monthly);

    val label get() = tr(res)
}

enum class Category(private val res: Int) {
    MEDICINE(R.string.cat_medicine),
    WATER(R.string.cat_water),
    FOOD(R.string.cat_food),
    EXERCISE(R.string.cat_exercise),
    WORK(R.string.cat_work),
    CALL(R.string.cat_call),
    STUDY(R.string.cat_study),
    BILL(R.string.cat_bill),
    SLEEP(R.string.cat_sleep),
    OTHER(R.string.cat_other);

    val label get() = tr(res)
}

data class Reminder(
    val id: Long = 0,
    val title: String,
    val category: Category = Category.OTHER,
    /** Minutes since midnight, sorted. */
    val times: List<Int>,
    val repeat: Repeat = Repeat.ONCE,
    /** ISO day numbers, Monday = 1. Used by WEEKLY. */
    val weekDays: Set<Int> = emptySet(),
    val everyN: Int = 2,
    val startDate: LocalDate,
    /** Last day, inclusive. Null means it never ends. */
    val endDate: LocalDate? = null,
    val character: String = "riya",
    val customLine: String = "",
    val enabled: Boolean = true,
    val nextDueAt: Long? = null,
) {
    fun occursOn(date: LocalDate): Boolean {
        if (date < startDate || (endDate != null && date > endDate)) return false
        return when (repeat) {
            Repeat.ONCE -> date == startDate
            Repeat.DAILY -> true
            Repeat.WEEKLY -> date.dayOfWeek.value in weekDays
            Repeat.EVERY_N -> ChronoUnit.DAYS.between(startDate, date) % everyN.coerceAtLeast(1) == 0L
            Repeat.MONTHLY -> date.dayOfMonth == minOf(startDate.dayOfMonth, date.lengthOfMonth())
        }
    }

    /** First occurrence strictly after [after], or null when the reminder is finished. */
    fun nextAfter(after: LocalDateTime): LocalDateTime? {
        var day = maxOf(startDate, after.toLocalDate())
        val sorted = times.sorted()
        repeat(800) {
            if (endDate != null && day > endDate) return null
            if (repeat == Repeat.ONCE && day > startDate) return null
            if (occursOn(day)) for (m in sorted) {
                val at = day.atTime(LocalTime.ofSecondOfDay(m * 60L))
                if (at > after) return at
            }
            day = day.plusDays(1)
        }
        return null
    }

    fun repeatText(): String {
        val base = when (repeat) {
            Repeat.ONCE -> dateText(startDate)
            Repeat.DAILY -> tr(R.string.rep_daily)
            Repeat.WEEKLY -> if (weekDays.size == 7) tr(R.string.rep_daily) else weekDays.sorted().joinToString(", ") { dayShort(it) }
            Repeat.EVERY_N -> tr(R.string.every_n_days, everyN)
            Repeat.MONTHLY -> tr(R.string.monthly_on, startDate.dayOfMonth)
        }
        return if (endDate != null && repeat != Repeat.ONCE) tr(R.string.until, base, dateText(endDate)) else base
    }
}

private val HINDI_DAYS = listOf("सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि", "रवि")
val HINDI_MONTHS = listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")

private fun month(d: LocalDate) = if (Lang.hindi) HINDI_MONTHS[d.monthValue - 1] else d.month.getDisplayName(TextStyle.SHORT, Lang.locale)

/** [day] is an ISO number, Monday = 1. */
fun dayShort(day: Int): String = if (Lang.hindi) HINDI_DAYS[day - 1] else DayOfWeek.of(day).getDisplayName(TextStyle.SHORT, Lang.locale)

fun dateText(d: LocalDate, today: LocalDate = LocalDate.now()): String = when (d) {
    today -> tr(R.string.today)
    today.plusDays(1) -> tr(R.string.tomorrow)
    else -> "${d.dayOfMonth} ${month(d)}" + if (d.year != today.year) " ${d.year}" else ""
}

fun longDate(d: LocalDate) = "${if (Lang.hindi) HINDI_DAYS[d.dayOfWeek.value - 1] + "वार" else d.dayOfWeek.getDisplayName(TextStyle.FULL, Lang.locale)}, ${d.dayOfMonth} ${month(d)}"

/** 510 -> "8:30 AM", or "सुबह 8:30" in Hindi. */
fun timeText(minutes: Int): String {
    val h = minutes / 60
    val h12 = if (h % 12 == 0) 12 else h % 12
    val clock = "$h12:%02d".format(java.util.Locale.ENGLISH, minutes % 60)
    if (!Lang.hindi) return "$clock ${if (h < 12) "AM" else "PM"}"
    return when (h) { in 4..11 -> "सुबह"; in 12..15 -> "दोपहर"; in 16..19 -> "शाम"; else -> "रात" } + " $clock"
}

val WEEKEND = setOf(DayOfWeek.SATURDAY.value, DayOfWeek.SUNDAY.value)

private val CATEGORY_WORDS = listOf(
    Category.MEDICINE to "दवा दवाई दवाइ गोली टैबलेट कैप्सूल इंजेक्शन सिरप इंसुलिन विटामिन dawa dava dawai davai dawaai goli tablet capsule medicine syrup insulin injection vitamin pill",
    Category.WATER to "पानी जल paani pani water",
    Category.CALL to "कॉल फोन call phone fon",
    Category.EXERCISE to "योग योगा कसरत व्यायाम जिम वॉक टहलना टहलने दौड़ना प्राणायाम yoga yog gym walk exercise workout kasrat tahalna running",
    Category.BILL to "बिल किराया किस्त रिचार्ज emi bill rent kiraya recharge fees फीस",
    Category.STUDY to "पढ़ना पढ़ने पढ़ाई होमवर्क रिवीजन परीक्षा padhai padhna padhne study homework revision exam",
    Category.SLEEP to "सोना सोने नींद sona sone neend sleep bed",
    Category.WORK to "मीटिंग ऑफिस काम प्रोजेक्ट रिपोर्ट meeting office kaam project report work",
    Category.FOOD to "खाना नाश्ता लंच डिनर दूध फल khana nashta lunch dinner breakfast doodh milk fruit",
).map { (c, w) -> c to w.split(" ").map(::normalizeHindi).toSet() }

fun guessCategory(text: String): Category {
    val words = normalizeHindi(text).split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).toSet()
    return CATEGORY_WORDS.firstOrNull { (_, w) -> w.any { it in words } }?.first ?: Category.OTHER
}

/** Lower-case, Devanagari digits to ASCII, and spelling variants (nukta, chandrabindu) folded together. */
fun normalizeHindi(s: String): String = buildString {
    for (c in java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).lowercase()) when (c) {
        in '०'..'९' -> append('0' + (c - '०'))
        '\u093C', '\u200C', '\u200D' -> {}
        'ँ' -> append('ं')
        else -> append(c)
    }
}
