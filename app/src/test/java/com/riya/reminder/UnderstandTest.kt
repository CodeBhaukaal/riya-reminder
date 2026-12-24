package com.riya.reminder

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class UnderstandTest {
    // Thursday, 24 December 2026, 10:00
    private val now = LocalDateTime.of(2026, 12, 24, 10, 0)
    private val today: LocalDate = now.toLocalDate()

    private fun one(s: String): Reminder {
        val u = Understand.parse(s, now)
        assertEquals("$s -> $u", 1, u.reminders.size)
        return u.reminders[0]
    }

    private fun check(s: String, title: String, times: List<Int>, repeat: Repeat, start: LocalDate = today, end: LocalDate? = null, days: Set<Int> = emptySet(), n: Int = 2) {
        val r = one(s)
        assertEquals(s, title, r.title); assertEquals(s, times, r.times); assertEquals(s, repeat, r.repeat)
        assertEquals(s, start, r.startDate); assertEquals(s, end, r.endDate); assertEquals(s, days, r.weekDays)
        if (repeat == Repeat.EVERY_N) assertEquals(s, n, r.everyN)
    }

    private fun hm(h: Int, m: Int = 0) = h * 60 + m

    @Test fun dailyMedicine() {
        check("रोज़ सुबह 8 बजे दवा खाने की याद दिलाना", "दवा खाना", listOf(hm(8)), Repeat.DAILY)
        check("मुझे रोज रात 9 बजे दवा खाने की याद दिला दो", "दवा खाना", listOf(hm(21)), Repeat.DAILY)
        check("roz subah 8 baje dawa khane ki yaad dila do", "Dawa khana", listOf(hm(8)), Repeat.DAILY)
        check("सुबह 8 और रात 9 बजे BP की दवा लेने का रिमाइंडर लगाओ", "BP की दवा लेना", listOf(hm(8), hm(21)), Repeat.DAILY)
        check("सुबह शाम दवा लेनी है", "दवा लेनी", listOf(hm(8), hm(18)), Repeat.DAILY)
        check("दिन में 3 बार दवा 5 दिन तक", "दवा", listOf(hm(8), hm(14), hm(20)), Repeat.DAILY, end = today.plusDays(4))
        check("take medicine 3 times a day for 5 days", "Take medicine", listOf(hm(8), hm(14), hm(20)), Repeat.DAILY, end = today.plusDays(4))
    }

    @Test fun clockForms() {
        check("कल शाम साढ़े पाँच बजे मीटिंग", "मीटिंग", listOf(hm(17, 30)), Repeat.ONCE, today.plusDays(1))
        check("कल सुबह पौने नौ बजे बैंक जाना है", "बैंक जाना", listOf(hm(8, 45)), Repeat.ONCE, today.plusDays(1))
        check("दोपहर डेढ़ बजे लंच", "लंच", listOf(hm(13, 30)), Repeat.ONCE)
        check("call mummy at 7:30 pm", "Call mummy", listOf(hm(19, 30)), Repeat.ONCE)
        check("kal 6pm ko gym jana hai", "Gym jana", listOf(hm(18)), Repeat.ONCE, today.plusDays(1))
        check("8 बजकर 20 मिनट पर दूध लाना", "दूध लाना", listOf(hm(20, 20)), Repeat.ONCE)
        check("remind me to drink water at 9 am", "Drink water", listOf(hm(9)), Repeat.ONCE, today.plusDays(1))
        check("आज रात १० बजे सोना है", "सोना", listOf(hm(22)), Repeat.ONCE)
        check("4 बजे चाय", "चाय", listOf(hm(16)), Repeat.ONCE)
    }

    @Test fun relative() {
        check("10 मिनट बाद गैस बंद करना", "गैस बंद करना", listOf(hm(10, 10)), Repeat.ONCE)
        check("आधे घंटे में फोन करना", "फोन करना", listOf(hm(10, 30)), Repeat.ONCE)
        check("remind me in 2 hours to call Amit", "Call Amit", listOf(hm(12)), Repeat.ONCE)
        check("do ghante baad khana khana", "Khana khana", listOf(hm(12)), Repeat.ONCE)
    }

    @Test fun repeats() {
        check("हर 3 दिन में सुबह 7 बजे पौधों को पानी देना", "पौधों को पानी देना", listOf(hm(7)), Repeat.EVERY_N, n = 3)
        check("एक दिन छोड़कर रात 9 बजे इंजेक्शन", "इंजेक्शन", listOf(hm(21)), Repeat.EVERY_N, n = 2)
        check("हर सोमवार सुबह 10 बजे मीटिंग", "मीटिंग", listOf(hm(10)), Repeat.WEEKLY, days = setOf(1))
        check("सोमवार बुधवार और शुक्रवार शाम 6 बजे जिम", "जिम", listOf(hm(18)), Repeat.WEEKLY, days = setOf(1, 3, 5))
        check("शनिवार को 11 बजे डॉक्टर के पास जाना", "डॉक्टर के पास जाना", listOf(hm(11)), Repeat.ONCE, today.plusDays(2))
        check("हर महीने 5 तारीख को सुबह 10 बजे किराया देना", "किराया देना", listOf(hm(10)), Repeat.MONTHLY, LocalDate.of(2027, 1, 5))
        check("25 दिसंबर को सुबह 9 बजे केक लाना", "केक लाना", listOf(hm(9)), Repeat.ONCE, LocalDate.of(2026, 12, 25))
        check("हर 2 घंटे में पानी पीना", "पानी पीना", listOf(8, 10, 12, 14, 16, 18, 20, 22).map { hm(it) }, Repeat.DAILY)
        check("सुबह 9 से शाम 6 बजे तक हर 3 घंटे पानी पीना", "पानी पीना", listOf(9, 12, 15, 18).map { hm(it) }, Repeat.DAILY)
    }

    @Test fun severalInOneSentence() {
        val r = Understand.parse("रोज़ सुबह 7 बजे योग और रात 9 बजे दवा खाना", now).reminders
        assertEquals(listOf("योग", "दवा खाना"), r.map { it.title })
        assertEquals(listOf(listOf(hm(7)), listOf(hm(21))), r.map { it.times })
        assertTrue(r.all { it.repeat == Repeat.DAILY })
    }

    @Test fun asksForWhatIsMissing() {
        assertEquals(Missing.TIME, Understand.parse("दवा खाने की याद दिलाना", now).missing)
        assertEquals(Missing.TITLE, Understand.parse("सुबह 8 बजे रिमाइंडर लगाओ", now).missing)
        assertEquals(Missing.EVERYTHING, Understand.parse("रिमाइंडर लगा दो", now).missing)
        check("दवा खाने की याद दिलाना 9 बजे", "दवा खाना", listOf(hm(9)), Repeat.DAILY)
    }

    @Test fun plans() {
        assertEquals(7, Understand.parse("पानी पीने का प्लान बना दो", now).reminders[0].times.size)
        assertEquals(7, Understand.parse("मेरे दिन का routine बना दो", now).reminders.size)
        val g = Understand.parse("```\n08:00, 20:00 | DAILY | 5 | दवा खाना\nनमस्ते\n10:00 | WEEKLY MON,WED | - | जिम\n25:00 | DAILY | - | गलत\n09:00 | ONCE 2026-12-30 | - | बैंक\n```", now).reminders
        assertEquals(listOf("दवा खाना", "जिम", "बैंक"), g.map { it.title })
        assertEquals(today.plusDays(4), g[0].endDate); assertEquals(setOf(1, 3), g[1].weekDays)
    }

    @Test fun nextOccurrence() {
        val base = Reminder(title = "x", times = listOf(hm(8), hm(20)), startDate = today)
        assertEquals(today.atTime(20, 0), base.copy(repeat = Repeat.DAILY).nextAfter(now))
        assertEquals(today.plusDays(1).atTime(8, 0), base.copy(repeat = Repeat.DAILY).nextAfter(today.atTime(20, 0)))
        assertEquals(null, base.nextAfter(today.atTime(20, 0)))
        assertEquals(today.plusDays(3).atTime(8, 0), base.copy(repeat = Repeat.EVERY_N, everyN = 3).nextAfter(today.atTime(21, 0)))
        assertEquals(null, base.copy(repeat = Repeat.DAILY, endDate = today).nextAfter(today.atTime(20, 0)))
        val monthly = base.copy(repeat = Repeat.MONTHLY, startDate = LocalDate.of(2027, 1, 31))
        assertEquals(LocalDate.of(2027, 2, 28).atTime(8, 0), monthly.nextAfter(LocalDate.of(2027, 1, 31).atTime(21, 0)))
    }

    @Test fun speech() {
        assertEquals("दवा खाने", Lines.oblique("दवा खाना"))
        assertEquals("बी पी की दवा", Translit.toDevanagari("BP ki dawa"))
        assertTrue(Translit.toDevanagari("Ramesh ko gift dena").none { it in 'a'..'z' })
    }

    /** Every example shown in the English app must work. */
    @Test fun english() {
        check("Take medicine every day at 8 am", "Take medicine", listOf(hm(8)), Repeat.DAILY)
        check("Turn off the gas in 10 minutes", "Turn off the gas", listOf(hm(10, 10)), Repeat.ONCE)
        check("Drink water every 2 hours", "Drink water", listOf(8, 10, 12, 14, 16, 18, 20, 22).map { hm(it) }, Repeat.DAILY)
        check("Gym on Monday and Wednesday at 6 pm", "Gym", listOf(hm(18)), Repeat.WEEKLY, days = setOf(1, 3))
        check("Remind me to call mom tomorrow at 5 pm", "Call mom", listOf(hm(17)), Repeat.ONCE, today.plusDays(1))
        check("pay rent every month on 5 january at 10 am", "Pay rent", listOf(hm(10)), Repeat.MONTHLY, LocalDate.of(2027, 1, 5))
        check("meeting every monday at 10:30 am", "Meeting", listOf(hm(10, 30)), Repeat.WEEKLY, days = setOf(1))
        check("take vitamins every 3 days at 9 pm", "Take vitamins", listOf(hm(21)), Repeat.EVERY_N, n = 3)
        val plan = Understand.parse("Make a daily routine", now, hindi = false).reminders
        assertEquals(7, plan.size); assertTrue(plan.none { Speech.hasDevanagari(it.title) })
        assertEquals("Drink water", Understand.parse("make a water plan", now, hindi = false).reminders[0].title)
    }

    @Test fun picksTheVoiceThatCanReadTheText() {
        assertTrue(Speech.isHindi("दवा खाना")); assertTrue(Speech.isHindi("BP ki dawa"))
        assertTrue(!Speech.isHindi("Take medicine")); assertTrue(!Speech.isHindi("Call Amit to the office"))
        val r = Reminder(title = "Take medicine", category = Category.MEDICINE, times = listOf(0), startDate = today)
        for (c in CHARACTERS) for (nag in listOf(false, true)) assertTrue(!Speech.isHindi(Lines.english(r.copy(character = c.id), nag, "Asha")))
    }

    /** Both languages must have the same strings with the same placeholders. */
    @Test fun translationsMatch() {
        fun load(dir: String) = Regex("<string name=\"(\\w+)\">(.*?)</string>").findAll(java.io.File("src/main/res/$dir/strings.xml").readText()).associate { it.groupValues[1] to it.groupValues[2] }
        val en = load("values"); val hi = load("values-hi")
        assertEquals(en.keys, hi.keys)
        fun holes(s: String) = Regex("%\\d\\$[ds]").findAll(s).map { it.value }.toSet()
        for ((k, v) in en) assertEquals(k, holes(v), holes(hi.getValue(k)))
        assertTrue(en.values.none(Speech::hasDevanagari))
    }
}
