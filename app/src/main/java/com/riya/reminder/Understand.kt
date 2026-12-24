package com.riya.reminder

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** What was understood from one sentence. [reminders] is empty when something is [missing]. */
data class Understood(val reminders: List<Reminder>, val missing: Missing? = null)

enum class Missing { TIME, TITLE, EVERYTHING }

/**
 * The on-device scheduling brain: turns Hindi, Hinglish or English into reminders with no network and no account.
 * Words are mapped to tags, time and repeat patterns consume tokens, and what is left is the title.
 */
object Understand {
    private enum class T {
        BAJE, AM, PM, MORNING, NOON, EVENING, NIGHT, EVERY, DAY, WEEK, MONTH, HOUR, MINUTE, DAILY, TODAY, TOMORROW, DAYAFTER,
        LATER, IN, UNTIL, FOR, TIMES, SKIPDAY, SECOND, HALF, PLUSHALF, PLUSQ, MINUSQ, AND, FROM, DATE, NOISE, WEAK, WEEKEND, WEEKDAY, AFTERHOUR, BEDTIME
    }

    private class Tok(val raw: String, val n: String) {
        var used = false
        val num: Double? = n.toDoubleOrNull() ?: NUM[n]
        val clock: Int? = Regex("(\\d{1,2}):(\\d{2})").matchEntire(n)?.let { m ->
            val (h, mi) = m.destructured; if (h.toInt() < 24 && mi.toInt() < 60) h.toInt() * 60 + mi.toInt() else null
        }
        val tags: Set<T> = TAGS[n].orEmpty()
        val dow: Int? = DOW[n]
        val month: Int? = MON[n]
        fun has(t: T) = !used && t in tags
    }

    private fun words(s: String) = s.split(" ").filter { it.isNotBlank() }.map(::normalizeHindi)

    private val TAGS: Map<String, Set<T>> = buildMap<String, MutableSet<T>> {
        fun put(t: T, s: String) = words(s).forEach { getOrPut(it) { mutableSetOf() }.add(t) }
        put(T.BAJE, "बजे बजकर बज baje bje bajey bajkar o'clock oclock")
        put(T.AM, "am a.m a.m. एएम"); put(T.PM, "pm p.m p.m. पीएम")
        put(T.MORNING, "सुबह सवेरे सुबे subah subha savere morning"); put(T.NOON, "दोपहर दोपहरी dopahar dopeher dophar dopahr afternoon noon")
        put(T.EVENING, "शाम shaam sham evening"); put(T.NIGHT, "रात रात्रि raat rat night tonight")
        put(T.EVERY, "हर प्रत्येक har every each"); put(T.DAY, "दिन दिनों din dino dinon day days")
        put(T.WEEK, "हफ्ते हफ्ता हफ़्ते हफ़्ता सप्ताह hafte hafta week weeks"); put(T.MONTH, "महीने महीना माह mahine mahina month months")
        put(T.HOUR, "घंटे घंटा घंटों घण्टे घण्टा ghante ghanta ghanto hour hours hr hrs"); put(T.MINUTE, "मिनट मिनिट minute minutes min mins minat")
        put(T.DAILY, "रोज रोजाना प्रतिदिन डेली roz roj rozana rojana daily everyday"); put(T.TODAY, "आज aaj today tonight")
        put(T.TOMORROW, "कल kal tomorrow"); put(T.DAYAFTER, "परसों परसो parso parson")
        put(T.LATER, "बाद baad bad later after"); put(T.IN, "में mein me in"); put(T.UNTIL, "तक tak until till"); put(T.FOR, "लिए liye for")
        put(T.TIMES, "बार baar bar times"); put(T.SKIPDAY, "छोड़कर छोड़के छोड chhodkar chodkar chhodke chodke"); put(T.SECOND, "दूसरे dusre doosre alternate other")
        put(T.HALF, "आधे आधा aadhe aadha adhe half"); put(T.PLUSHALF, "साढ़े साढे sadhe saadhe sade"); put(T.PLUSQ, "सवा sava sawa"); put(T.MINUSQ, "पौने paune pone")
        put(T.AND, "और तथा व aur or and &"); put(T.FROM, "से se from"); put(T.DATE, "तारीख tarikh tareekh")
        put(T.WEEKEND, "वीकेंड weekend weekends"); put(T.WEEKDAY, "weekday weekdays")
        put(T.NOISE, "मुझे मुझको हमें mujhe mujhko muje याद यद yaad yad दिला दिलाना दिलाओ दिलाओगी दिलाना दिलवाना दिलादो दिलाते dila dilana dilao diladena dilado " +
            "रिमाइंडर रिमाइन्डर reminder reminders remainder अलार्म alarm remind लगा लगाओ लगादो laga lagao lagado सेट set प्लीज please pls रिया riya हेलो hello hey ok ओके ठीक schedule शेड्यूल")
        put(T.WEAK, "को ko का ka की ki के ke में mein me से se पर par pe और aur and कि दो do दे de कर kar करो karo है hai हैं hain हूं लिए liye तक tak at on to for the a an in of " +
            "i my भी bhi तो to बजे baje कि that is बाद एक ek जी ji चाहिए chahiye वाला wala पे बोलना बता बताना हर har")
    }

    private val NUM: Map<String, Double> = buildMap {
        val hi = "एक,ek,one|दो,do,two|तीन,teen,tin,three|चार,char,chaar,four|पांच,पाँच,panch,paanch,five|छह,छः,छे,छ,chhe,che,chheh,six|सात,saat,sat,seven|आठ,aath,ath,eight|नौ,nau,no,nine|" +
            "दस,das,dus,ten|ग्यारह,gyarah,gyara,eleven|बारह,barah,bara,twelve|तेरह,terah|चौदह,chaudah|पंद्रह,पन्द्रह,pandrah,fifteen|सोलह,solah|सत्रह,satrah|अठारह,atharah|उन्नीस,unnis|बीस,bees,bis,twenty|" +
            "इक्कीस,ikkis|बाईस,बाइस,bais|तेईस,तेइस,teis|चौबीस,chaubis|पच्चीस,pacchis,pachis|छब्बीस,chhabbis|सत्ताईस,sattais|अट्ठाईस,atthais|उनतीस,untis|तीस,tees,tis,thirty|इकतीस,iktis"
        hi.split("|").forEachIndexed { i, s -> s.split(",").forEach { put(normalizeHindi(it), i + 1.0) } }
        for ((w, v) in listOf("डेढ़" to 1.5, "dedh" to 1.5, "ढाई" to 2.5, "dhai" to 2.5, "पैंतालीस" to 45.0, "paintalis" to 45.0, "चालीस" to 40.0, "chalis" to 40.0, "पचास" to 50.0, "pachas" to 50.0))
            put(normalizeHindi(w), v)
        remove("no")
    }

    private val DOW: Map<String, Int> = buildMap {
        listOf("सोमवार सोम somvar somwar monday mon", "मंगलवार मंगल mangalvar mangalwar mangal tuesday tue", "बुधवार बुध budhvar budhwar budh wednesday wed",
            "गुरुवार गुरूवार बृहस्पतिवार वीरवार guruvar guruwar thursday thu", "शुक्रवार शुक्र shukravar shukrawar friday fri",
            "शनिवार शनि shanivar shaniwar saturday sat.", "रविवार इतवार संडे ravivar raviwar itvaar itwar sunday sun")
            .forEachIndexed { i, s -> words(s).forEach { put(it, i + 1) } }
        mapOf("मंडे" to 1, "ट्यूजडे" to 2, "वेडनेसडे" to 3, "थर्सडे" to 4, "फ्राइडे" to 5, "सैटरडे" to 6).forEach { (k, v) -> put(normalizeHindi(k), v) }
    }

    private val MON: Map<String, Int> = buildMap {
        HINDI_MONTHS.forEachIndexed { i, s -> put(normalizeHindi(s), i + 1) }
        listOf("january jan", "february feb", "march", "april apr", "may", "june", "july", "august aug", "september sept", "october oct", "november nov", "december dec")
            .forEachIndexed { i, s -> words(s).forEach { put(it, i + 1) } }
    }

    // ---- entry points ----

    fun parse(text: String, now: LocalDateTime = LocalDateTime.now(), character: String = "riya", hindi: Boolean = true): Understood {
        if (text.lines().count { '|' in it } > 0) PlanFormat.parse(text, now, character).let { if (it.isNotEmpty()) return Understood(it) }
        preset(text, now, character, hindi)?.let { return Understood(it) }

        val pieces = text.split(Regex("[\\n।;]+|\\.\\s+|\\bफिर\\b")).map { it.trim() }.filter { it.isNotEmpty() }.flatMap { split(it, now) }
        val drafts = pieces.map { one(it, now) }
        val good = drafts.filter { it.times.isNotEmpty() && it.title.isNotEmpty() }
        if (good.isNotEmpty()) {
            val shared = good.firstOrNull { it.repeat != null }
            return Understood(good.map { d -> (if (d.repeat == null && d.date == null && shared != null) d.copy(repeat = shared.repeat, days = shared.days, n = shared.n, length = shared.length) else d).toReminder(now, character) })
        }
        val d = drafts.firstOrNull { it.title.isNotEmpty() || it.times.isNotEmpty() } ?: return Understood(emptyList(), Missing.EVERYTHING)
        return Understood(emptyList(), if (d.title.isEmpty()) Missing.TITLE else Missing.TIME)
    }

    /** "8 बजे दवा और 6 बजे वॉक" is two reminders; "8 और 6 बजे दवा" is one. */
    private fun split(s: String, now: LocalDateTime): List<String> {
        val cuts = Regex("(?i)(?<=\\s)(और|aur|and|तथा)(?=\\s)|,").findAll(s).toList()
        for (c in cuts) {
            val a = s.substring(0, c.range.first).trim(); val b = s.substring(c.range.last + 1).trim()
            if (a.isEmpty() || b.isEmpty()) continue
            val da = one(a, now); val db = one(b, now)
            if (da.times.isNotEmpty() && da.title.isNotEmpty() && db.times.isNotEmpty() && db.title.isNotEmpty()) return listOf(a) + split(b, now)
        }
        return listOf(s)
    }

    private data class Draft(
        val title: String, val times: List<Int>, val repeat: Repeat?, val days: Set<Int>, val n: Int, val date: LocalDate?, val length: Int?,
        val exact: LocalDateTime? = null, val vague: Boolean = false,
    ) {
        fun toReminder(now: LocalDateTime, character: String): Reminder {
            val category = guessCategory(title)
            val today = now.toLocalDate()
            if (exact != null) return Reminder(title = title, category = category, times = listOf(exact.hour * 60 + exact.minute), startDate = exact.toLocalDate(), character = character)
            // Medicine, or several times a day, with no date given is meant to repeat.
            val r = repeat ?: if (date == null && (times.size > 1 || category == Category.MEDICINE || length != null)) Repeat.DAILY else Repeat.ONCE
            var t = times
            val clock = now.hour * 60 + now.minute
            var start = date ?: today
            if (r == Repeat.ONCE) {
                if (vague && start == today) t = t.map { m -> if (m <= clock && m < 720 && m + 720 > clock) m + 720 else m }
                if (date == null || date == today) if (t.all { it <= clock }) start = today.plusDays(1)
            }
            return Reminder(title = title, category = category, times = t.distinct().sorted(), repeat = r, weekDays = days, everyN = n,
                startDate = start, endDate = if (r != Repeat.ONCE && length != null) start.plusDays(length - 1L) else null, character = character)
        }
    }

    private fun one(text: String, now: LocalDateTime): Draft {
        val prepared = text.replace(Regex("(\\d)[.](\\d\\d)(?!\\d)"), "$1:$2").replace(Regex("(\\d)\\s*(?=[ap]\\.?m\\b)", RegexOption.IGNORE_CASE), "$1 ")
        val toks = Regex("[\\p{L}\\p{M}\\u200c\\u200d.']+|[\\p{Nd}]+:[\\p{Nd}]+|\\p{Nd}+|[,&-]").findAll(prepared).map { Tok(it.value, normalizeHindi(it.value).trimEnd('.')) }.toList()
        val today = now.toLocalDate()
        fun at(i: Int) = toks.getOrNull(i)?.takeUnless { it.used }
        fun has(i: Int, t: T) = at(i)?.has(t) == true
        fun num(i: Int) = at(i)?.num
        fun use(vararg i: Int) = i.forEach { toks[it].used = true }
        fun period(i: Int): T? = at(i)?.let { k -> listOf(T.MORNING, T.NOON, T.EVENING, T.NIGHT).firstOrNull { it in k.tags } }

        var repeat: Repeat? = null; var n = 2; var length: Int? = null; var date: LocalDate? = null
        val days = sortedSetOf<Int>(); val times = mutableListOf<Int>(); var exact: LocalDateTime? = null; var vague = false
        var stepMinutes: Int? = null

        // "हर 2 घंटे", "हर आधे घंटे", "every 30 minutes"
        for (i in toks.indices) if (has(i, T.EVERY)) {
            val value = when { has(i + 1, T.HALF) -> .5; num(i + 1) != null -> num(i + 1)!!; has(i + 1, T.HOUR) -> 1.0; else -> continue }
            val u = if (has(i + 1, T.HOUR)) i + 1 else i + 2
            val unit = when { has(u, T.HOUR) -> 60; has(u, T.MINUTE) -> 1; else -> 0 }
            if (unit > 0) { stepMinutes = (value * unit).toInt().coerceAtLeast(5); (i..u).forEach { use(it) }; if (has(u + 1, T.IN)) use(u + 1); break }
        }
        // "10 मिनट बाद", "in 2 hours", "आधे घंटे में"
        if (stepMinutes == null) for (i in toks.indices) {
            val value = if (has(i, T.HALF)) .5 else num(i) ?: continue
            val unit = when { has(i + 1, T.HOUR) -> 60; has(i + 1, T.MINUTE) -> 1; else -> continue }
            val after = has(i + 2, T.LATER) || has(i + 2, T.IN); val before = has(i - 1, T.IN) || has(i - 1, T.LATER)
            if (!after && !before) continue
            exact = now.plusMinutes((value * unit).toLong().coerceAtLeast(1)).withSecond(0).withNano(0)
            use(i, i + 1); if (after) use(i + 2) else use(i - 1)
            times += exact!!.hour * 60 + exact!!.minute
            break
        }
        // "5 दिन तक", "for 5 days", "2 हफ्ते के लिए"
        for (i in toks.indices) {
            val v = num(i) ?: continue
            val unit = when { has(i + 1, T.DAY) -> 1; has(i + 1, T.WEEK) -> 7; has(i + 1, T.MONTH) -> 30; else -> continue }
            val end = (i + 2..i + 3).firstOrNull { has(it, T.UNTIL) || has(it, T.FOR) }
            if (end != null) { length = (v * unit).toInt(); (i..end).forEach { use(it) } }
            else if (has(i - 1, T.FOR)) { length = (v * unit).toInt(); use(i - 1, i, i + 1) }
        }
        // "दिन में 3 बार", "3 times a day"
        var perDay: Int? = null
        for (i in toks.indices) if (num(i) != null && has(i + 1, T.TIMES)) {
            perDay = num(i)!!.toInt().coerceIn(1, 8); use(i, i + 1)
            if (has(i - 1, T.IN) && has(i - 2, T.DAY)) use(i - 1, i - 2)
            for (j in i + 2..i + 3) if (has(j, T.DAY)) { use(j); if (j == i + 3) toks[i + 2].used = true }
        }
        // Repeats
        for (i in toks.indices) {
            if (toks[i].used) continue
            when {
                has(i, T.DAILY) -> { repeat = Repeat.DAILY; use(i) }
                has(i, T.WEEKEND) -> { repeat = Repeat.WEEKLY; days += WEEKEND; use(i) }
                has(i, T.WEEKDAY) -> { repeat = Repeat.WEEKLY; days += 1..5; use(i) }
                num(i) != null && has(i + 1, T.DAY) && has(i + 2, T.SKIPDAY) -> { repeat = Repeat.EVERY_N; n = num(i)!!.toInt() + 1; use(i, i + 1, i + 2) }
                has(i, T.SECOND) && has(i + 1, T.DAY) -> { repeat = Repeat.EVERY_N; n = 2; use(i, i + 1); if (has(i - 1, T.EVERY)) use(i - 1) }
                has(i, T.EVERY) && num(i + 1) != null && (has(i + 2, T.DAY) || has(i + 2, T.WEEK)) -> {
                    n = num(i + 1)!!.toInt() * if (has(i + 2, T.WEEK)) 7 else 1
                    repeat = if (n <= 1) Repeat.DAILY else Repeat.EVERY_N; use(i, i + 1, i + 2); if (has(i + 3, T.IN)) use(i + 3)
                }
                has(i, T.EVERY) && has(i + 1, T.DAY) -> { repeat = Repeat.DAILY; use(i, i + 1) }
                has(i, T.EVERY) && has(i + 1, T.WEEK) -> { repeat = Repeat.EVERY_N; n = 7; use(i, i + 1) }
                has(i, T.EVERY) && has(i + 1, T.MONTH) -> { repeat = Repeat.MONTHLY; use(i, i + 1) }
                has(i, T.EVERY) && toks.getOrNull(i + 1)?.dow != null -> { repeat = Repeat.WEEKLY; use(i) }
                has(i, T.EVERY) && period(i + 1) != null -> { repeat = Repeat.DAILY; use(i) }
            }
        }
        toks.forEach { k -> if (!k.used && k.dow != null) { days += k.dow; k.used = true } }
        if (days.size > 1 && repeat == null) repeat = Repeat.WEEKLY
        if (days.size == 1 && repeat != Repeat.WEEKLY) {
            date = generateSequence(today) { it.plusDays(1) }.first { it.dayOfWeek.value == days.first() }
            if (repeat == Repeat.EVERY_N && n == 7) { repeat = Repeat.WEEKLY; date = null }
            if (date != null) days.clear()
        }
        // Dates
        for (i in toks.indices) {
            val v = num(i)?.toInt()
            when {
                v != null && v in 1..31 && at(i + 1)?.month != null -> { date = future(today, at(i + 1)!!.month!!, v); use(i, i + 1) }
                v != null && v in 1..31 && at(i - 1)?.month != null -> { date = future(today, at(i - 1)!!.month!!, v); use(i, i - 1) }
                v != null && v in 1..31 && has(i + 1, T.DATE) -> { date = futureDay(today, v); use(i, i + 1) }
                has(i, T.DAYAFTER) -> { date = today.plusDays(2); use(i) }
                has(i, T.TOMORROW) -> { date = today.plusDays(1); use(i) }
                has(i, T.TODAY) && period(i) == null -> { date = today; use(i) }
            }
        }
        // Clock times
        if (exact == null) {
            var i = 0; var carried: T? = null
            while (i < toks.size) {
                val p = period(i); val start = i
                var j = if (p != null) i + 1 else i
                while (p != null && (has(j, T.IN) || has(j, T.FROM) || has(j, T.WEAK) && num(j) == null && toks[j].n in LINK)) j++
                val shift = when { has(j, T.PLUSHALF) -> 30; has(j, T.PLUSQ) -> 15; has(j, T.MINUSQ) -> -15; else -> null }
                if (shift != null) j++
                val k = at(j)
                var minutes = k?.clock
                val hour = if (minutes == null) k?.num?.takeIf { it <= 24 && it * 2 % 1 == 0.0 } else null
                if (minutes == null && hour != null) minutes = (hour * 60).toInt()
                if (minutes == null) {
                    if (p != null) carried = p
                    i++; continue
                }
                var end = j
                val baje = has(j + 1, T.BAJE)
                if (baje) { end = j + 1; if (num(j + 2) != null && has(j + 3, T.MINUTE)) { minutes += num(j + 2)!!.toInt(); end = j + 3 } }
                val ampm = if (has(end + 1, T.AM)) T.AM else if (has(end + 1, T.PM)) T.PM else null
                if (ampm != null) end++
                var per = p
                // "8 बजे सुबह", unless that word belongs to the next time ("8 बजे और रात 9")
                if (per == null && ampm == null && period(end + 1) != null && at(end + 2)?.let { it.num == null && it.clock == null } != false) { per = period(end + 1); end++ }
                val listed = !baje && generateSequence(j + 1) { it + 1 }.takeWhile { it < toks.size && (toks[it].n == "," || has(it, T.AND) || toks[it].num != null || period(it) != null || toks[it].clock != null || has(it, T.FROM) || has(it, T.BAJE)) }.any { has(it, T.BAJE) }
                if (!(baje || ampm != null || per != null || k?.clock != null || shift != null || listed)) { i++; continue }
                if (shift != null) minutes += shift
                val h = minutes / 60; val explicit24 = h > 12 || k?.clock != null && k.n.startsWith("0")
                val use = per ?: carried.takeIf { listed || times.isNotEmpty() }
                minutes = when {
                    explicit24 -> minutes
                    ampm == T.AM -> minutes % 720
                    ampm == T.PM -> minutes % 720 + 720
                    use == T.MORNING -> minutes % 720
                    use == T.NOON -> if (h in 10..11) minutes else minutes % 720 + 720
                    use == T.EVENING -> minutes % 720 + 720
                    use == T.NIGHT -> if (h == 12 || h < 5) minutes % 720 else minutes % 720 + 720
                    else -> { vague = true; if (h == 12) minutes else if (h < 6) minutes + 720 else minutes }
                }
                if (per != null) carried = per
                times += minutes.coerceIn(0, 1439)
                (start..end).forEach { toks[it].used = true }
                i = end + 1
                if (has(i, T.AND) || toks.getOrNull(i)?.n == ",") if (looksLikeTime(toks, i + 1)) { toks[i].used = true }
            }
            // Only "सुबह शाम" with no hour
            if (times.isEmpty() && stepMinutes == null) toks.indices.forEach { q ->
                period(q)?.let { p -> times += when (p) { T.MORNING -> 480; T.NOON -> 840; T.EVENING -> 1080; else -> 1260 }; toks[q].used = true
                    if (has(q + 1, T.AND) && period(q + 2) != null) toks[q + 1].used = true }
            }
        }
        if (stepMinutes != null) {
            val from = times.getOrNull(0) ?: 480; val to = times.getOrNull(1)?.takeIf { it > from } ?: 1320
            times.clear(); var t = from; while (t <= to) { times += t; t += stepMinutes }
            if (repeat == null && date == null) repeat = Repeat.DAILY
        } else if (perDay != null && times.isEmpty()) {
            times += when (perDay) { 1 -> listOf(540); 2 -> listOf(540, 1260); 3 -> listOf(480, 840, 1200); 4 -> listOf(480, 720, 960, 1200)
                else -> List(perDay) { 480 + it * 840 / (perDay - 1) } }
            if (repeat == null) repeat = Repeat.DAILY
        }
        if (repeat == Repeat.WEEKLY && days.isEmpty()) days += (date ?: today).dayOfWeek.value

        return Draft(title(toks), times.distinct(), repeat, days.toSet(), n, date, length, exact, vague)
    }

    private val LINK = words("के ke को ko का ka").toSet()

    private val GIVE = words("देना dena").toSet()

    private fun looksLikeTime(t: List<Tok>, i: Int): Boolean {
        val k = t.getOrNull(i) ?: return false
        return k.num != null || k.clock != null || k.tags.any { it in setOf(T.MORNING, T.NOON, T.EVENING, T.NIGHT, T.PLUSHALF, T.PLUSQ, T.MINUSQ) }
    }

    private fun title(toks: List<Tok>): String {
        // "लगा देना" is a command, "किराया देना" is the task
        toks.forEachIndexed { i, k -> if (k.n in GIVE && i > 0 && T.NOISE in toks[i - 1].tags) k.used = true }
        val left = toks.filter { !it.used && T.NOISE !in it.tags && it.n !in setOf(",", "-", "&", "'") }.toMutableList()
        while (left.isNotEmpty() && T.WEAK in left.first().tags) left.removeAt(0)
        var trimmed = false
        while (left.isNotEmpty() && T.WEAK in left.last().tags) { left.removeAt(left.lastIndex); trimmed = true }
        if (left.isEmpty()) return ""
        var s = left.joinToString(" ") { it.raw }.trim(' ', '.', '\'')
        // "दवा खाने [की याद दिला]" -> "दवा खाना"
        if (trimmed || left.size > 1) s = s.replace(Regex("(?<=\\p{L}|\\p{M})ने$"), "ना").replace(Regex("(?i)\\b(kha|le|pee|pi|ja|jaa|kar|de|so|padh|bhar|la|laa|uth|likh|bhej|mil|dekh|kharid|khareed|chal|naha|laga|bana)ne$"), "$1na")
        return s.replaceFirstChar { it.uppercase() }
    }

    private fun future(today: LocalDate, month: Int, day: Int): LocalDate {
        fun on(y: Int) = LocalDate.of(y, month, 1).let { it.withDayOfMonth(minOf(day, it.lengthOfMonth())) }
        return on(today.year).let { if (it < today) on(today.year + 1) else it }
    }

    private fun futureDay(today: LocalDate, day: Int): LocalDate {
        fun on(d: LocalDate) = d.withDayOfMonth(1).let { it.withDayOfMonth(minOf(day, it.lengthOfMonth())) }
        return on(today).let { if (it < today) on(today.plusMonths(1).withDayOfMonth(1)) else it }
    }

    // ---- ready-made plans, for "पानी पीने का प्लान बना दो" ----

    private val PLAN_WORDS = words("प्लान plan रूटीन routine दिनचर्या dincharya टाइमटेबल timetable").toSet()

    private val PRESET_EN = mapOf(
        "पानी पीना" to "Drink water", "वॉक पर जाना" to "Go for a walk", "कसरत करना" to "Exercise", "सोना" to "Sleep", "सुबह की पढ़ाई" to "Morning study",
        "शाम की पढ़ाई" to "Evening study", "रिवीजन करना" to "Revision", "सुबह की दवा" to "Morning medicine", "रात की दवा" to "Night medicine",
        "उठकर पानी पीना" to "Drink water after waking", "योग करना" to "Yoga", "नाश्ता करना" to "Breakfast", "लंच करना" to "Lunch", "डिनर करना" to "Dinner",
    )

    private fun preset(text: String, now: LocalDateTime, character: String, hindi: Boolean): List<Reminder>? {
        val w = normalizeHindi(text).split(Regex("[^\\p{L}\\p{M}\\p{N}]+"))
        if (w.none { it in PLAN_WORDS } || w.any { it.any(Char::isDigit) }) return null
        val items: List<Pair<String, List<Int>>> = when (guessCategory(text)) {
            Category.WATER -> listOf("पानी पीना" to (480..1200 step 120).toList())
            Category.EXERCISE -> listOf("वॉक पर जाना" to listOf(390), "कसरत करना" to listOf(1080), "सोना" to listOf(1350))
            Category.STUDY -> listOf("सुबह की पढ़ाई" to listOf(360), "शाम की पढ़ाई" to listOf(1050), "रिवीजन करना" to listOf(1230))
            Category.MEDICINE -> listOf("सुबह की दवा" to listOf(540), "रात की दवा" to listOf(1260))
            Category.OTHER, Category.FOOD, Category.WORK -> if (w.any { it in words("दिन day daily रोज roz दिनचर्या dincharya रूटीन routine सेहत health") })
                listOf("उठकर पानी पीना" to listOf(390), "योग करना" to listOf(420), "नाश्ता करना" to listOf(510), "लंच करना" to listOf(780), "वॉक पर जाना" to listOf(1080), "डिनर करना" to listOf(1200), "सोना" to listOf(1350)) else return null
            else -> return null
        }
        return items.map { (h, m) -> (if (hindi) h else PRESET_EN.getValue(h)) to m }.map { (t, m) -> Reminder(title = t, category = guessCategory(t), times = m, repeat = Repeat.DAILY, startDate = now.toLocalDate(), character = character) }
    }
}

/** The line format Gemini is asked to answer in: `08:00,20:00 | DAILY | 5 | दवा खाना`. */
object PlanFormat {
    fun prompt(request: String, today: LocalDate = LocalDate.now(), hindi: Boolean = true) = """
        You turn a request into phone reminders. Today is $today (${today.dayOfWeek}).
        Answer ONLY with lines in this format, one reminder per line, no other text:
        TIMES | REPEAT | DAYS | TITLE
        TIMES: 24-hour HH:MM, comma separated.
        REPEAT: ONCE yyyy-mm-dd, DAILY, WEEKLY MON,WED, EVERY 3 (every 3 days), or MONTHLY 15.
        DAYS: how many days it runs, or - for always.
        TITLE: short, in ${if (hindi) "Hindi (Devanagari)" else "English"}.
        Example: 08:00,20:00 | DAILY | 5 | ${if (hindi) "दवा खाना" else "Take medicine"}
        Request: $request
    """.trimIndent()

    private val DAYS = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

    fun parse(text: String, now: LocalDateTime, character: String): List<Reminder> = text.lines().mapNotNull { runCatching { line(it, now, character) }.getOrNull() }.take(30)

    private fun line(raw: String, now: LocalDateTime, character: String): Reminder? {
        val p = raw.trim().trim('|', '`', '*', ' ').split("|").map { it.trim() }
        if (p.size != 4) return null
        val times = Regex("(\\d{1,2}):(\\d{2})").findAll(p[0]).map { LocalTime.of(it.groupValues[1].toInt(), it.groupValues[2].toInt()).toSecondOfDay() / 60 }.distinct().sorted().toList()
        val title = p[3].trim('*', '`', ' ').take(80)
        if (times.isEmpty() || title.isEmpty()) return null
        val today = now.toLocalDate()
        val rule = p[1].uppercase(); val arg = rule.substringAfter(' ', "").trim()
        val base = Reminder(title = title, category = guessCategory(title), times = times, startDate = today, character = character)
        val r = when (rule.substringBefore(' ')) {
            "ONCE" -> base.copy(repeat = Repeat.ONCE, startDate = if (arg.isEmpty()) today.plusDays(if (times.all { it <= now.hour * 60 + now.minute }) 1 else 0) else LocalDate.parse(arg))
            "DAILY" -> base.copy(repeat = Repeat.DAILY)
            "WEEKLY" -> base.copy(repeat = Repeat.WEEKLY, weekDays = arg.split(",").map { DAYS.indexOf(it.trim().take(3)) + 1 }.filter { it > 0 }.toSet().ifEmpty { return null })
            "EVERY" -> arg.filter(Char::isDigit).toInt().let { n -> if (n <= 1) base.copy(repeat = Repeat.DAILY) else base.copy(repeat = Repeat.EVERY_N, everyN = n) }
            "MONTHLY" -> { val d = arg.filter(Char::isDigit).toInt(); var m = today.withDayOfMonth(1)
                if (minOf(d, m.lengthOfMonth()) < today.dayOfMonth) m = m.plusMonths(1)
                base.copy(repeat = Repeat.MONTHLY, startDate = m.withDayOfMonth(minOf(d, m.lengthOfMonth()))) }
            else -> return null
        }
        val length = p[2].filter(Char::isDigit).toLongOrNull()
        return if (length != null && length > 0 && r.repeat != Repeat.ONCE) r.copy(endDate = r.startDate.plusDays(length - 1)) else r
    }
}
