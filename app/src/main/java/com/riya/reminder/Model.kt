package com.riya.reminder

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.temporal.ChronoUnit

enum class Repeat(val label: String) {
    ONCE("एक बार"), DAILY("रोज़"), WEEKLY("चुने हुए दिन"), EVERY_N("हर कुछ दिन में"), MONTHLY("हर महीने")
}

enum class Category(val label: String) {
    MEDICINE("दवा"), WATER("पानी"), FOOD("खाना"), EXERCISE("कसरत"), WORK("काम"), CALL("कॉल"),
    STUDY("पढ़ाई"), BILL("बिल"), SLEEP("नींद"), OTHER("अन्य")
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
            Repeat.DAILY -> "रोज़"
            Repeat.WEEKLY -> if (weekDays.size == 7) "रोज़" else weekDays.sorted().joinToString(", ") { DAY_SHORT[it - 1] }
            Repeat.EVERY_N -> "हर $everyN दिन में"
            Repeat.MONTHLY -> "हर महीने ${startDate.dayOfMonth} तारीख"
        }
        return if (endDate != null && repeat != Repeat.ONCE) "$base, ${dateText(endDate)} तक" else base
    }
}

val DAY_SHORT = listOf("सोम", "मंगल", "बुध", "गुरु", "शुक्र", "शनि", "रवि")
val DAY_LONG = listOf("सोमवार", "मंगलवार", "बुधवार", "गुरुवार", "शुक्रवार", "शनिवार", "रविवार")
val MONTHS = listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर")

fun dateText(d: LocalDate, today: LocalDate = LocalDate.now()): String = when (d) {
    today -> "आज"
    today.plusDays(1) -> "कल"
    else -> "${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}" + if (d.year != today.year) " ${d.year}" else ""
}

fun longDate(d: LocalDate) = "${DAY_LONG[d.dayOfWeek.value - 1]}, ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"

/** 510 -> "सुबह 8:30" */
fun timeText(minutes: Int): String {
    val h = minutes / 60
    val part = when (h) { in 4..11 -> "सुबह"; in 12..15 -> "दोपहर"; in 16..19 -> "शाम"; else -> "रात" }
    val h12 = if (h % 12 == 0) 12 else h % 12
    return "$part $h12:%02d".format(java.util.Locale.ENGLISH, minutes % 60)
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
