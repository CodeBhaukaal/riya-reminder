package com.riya.reminder

/** Who speaks. Voices live in assets/tts. Pitch and pace shape one model into different people. */
data class Persona(
    val id: String, private val nameRes: Int, private val aboutRes: Int,
    /** Hindi voice folder, and the speaker number in the English voice. */
    val voice: String, val englishSpeaker: Int, val pitch: Float, val pace: Float,
    val female: Boolean,
    /** Backdrop colours, top to bottom. */
    val top: Long, val bottom: Long,
) {
    val name get() = tr(nameRes)
    val about get() = tr(aboutRes)
}

val CHARACTERS = listOf(
    Persona("riya", R.string.who_riya, R.string.about_riya, "priya", 87, 1.0f, 1.0f, true, 0xFF3D4DB3, 0xFFF08A6B),
    Persona("arjun", R.string.who_arjun, R.string.about_arjun, "rohan", 92, 1.06f, 1.04f, false, 0xFF0E6E78, 0xFF8FD3A5),
    Persona("dadi", R.string.who_dadi, R.string.about_dadi, "priya", 87, 0.86f, 0.88f, true, 0xFF8A2F5E, 0xFFF5B65C),
    Persona("doctor", R.string.who_doctor, R.string.about_doctor, "rohan", 26, 0.92f, 0.95f, false, 0xFF1F5FA8, 0xFF9ADBE8),
    Persona("mithu", R.string.who_mithu, R.string.about_mithu, "priya", 87, 1.42f, 1.08f, false, 0xFF2C7A4B, 0xFFFFD166),
)

fun characterOf(id: String) = CHARACTERS.firstOrNull { it.id == id } ?: CHARACTERS[0]

object Lines {
    /** "दवा खाना" -> "दवा खाने", so that "... का समय" reads correctly. */
    fun oblique(title: String): String {
        val t = title.trim()
        return when {
            t.endsWith("ना") && t.length > 3 -> t.dropLast(1) + "े"
            t.endsWith("नाश्ता") -> t.dropLast(1) + "े"
            else -> t
        }
    }

    /** Hindi tasks are spoken in Hindi even in an English app, because an English voice cannot read them. */
    fun reminder(r: Reminder, nag: Boolean, userName: String): String =
        if (Speech.isHindi(r.customLine.ifBlank { r.title }) || (r.customLine.isBlank() && Lang.hindi)) hindi(r, nag, userName) else english(r, nag, userName)

    fun english(r: Reminder, nag: Boolean, userName: String): String {
        val name = if (userName.isBlank() || Speech.hasDevanagari(userName)) "" else ", ${userName.trim()}"
        if (r.customLine.isNotBlank()) return if (nag) "Reminding you again$name. ${r.customLine}" else r.customLine
        val what = r.title.trim().trimEnd('.')
        val c = r.character
        if (nag) return when (c) {
            "dadi" -> "My dear$name, still not done? It is time for this: $what. Come, do it now."
            "doctor" -> "Please pay attention$name. This is still pending: $what. Kindly do it now."
            "mithu" -> "Mithu is back! $what! $what! Hurry up$name!"
            "arjun" -> "Hey$name, this is still left: $what. Let's finish it now!"
            else -> "Hello$name, I am reminding you again. $what."
        }
        val start = when (c) {
            "dadi" -> "My dear$name, listen. It is time. $what."
            "doctor" -> "Hello$name. It is time. $what."
            "mithu" -> "Mithu says, it is time$name! $what!"
            "arjun" -> "Come on$name! It is time. $what."
            else -> "Hello$name! It is time. $what."
        }
        val end = when (r.category) {
            Category.MEDICINE -> "Your health comes first, so please do it now."
            Category.WATER -> "One glass of water, and you will feel fresh."
            Category.EXERCISE -> "A little effort, and energy for the whole day."
            Category.SLEEP -> "Rest well. Tomorrow is a new day."
            Category.BILL -> "Better to finish it today."
            Category.STUDY -> "Start now, with full focus."
            else -> "Tell me when it is done."
        }
        return "$start $end"
    }

    private fun hindi(r: Reminder, nag: Boolean, userName: String): String {
        val name = if (userName.isBlank()) "" else " ${userName.trim()} जी"
        if (r.customLine.isNotBlank()) return if (nag) "फिर से याद दिला रही हूँ$name. ${r.customLine}".asSpokenBy(r.character) else r.customLine
        val what = oblique(Translit.toDevanagari(r.title))
        val c = r.character
        if (nag) return when (c) {
            "dadi" -> "बेटा$name, अभी तक नहीं किया? $what का समय निकल रहा है। चलो, अभी कर लो।"
            "doctor" -> "ध्यान दीजिए$name. $what का समय निकल रहा है। कृपया अभी कर लीजिए।"
            "mithu" -> "मिट्ठू फिर आ गया! $what, $what! जल्दी करो$name!"
            "arjun" -> "अरे$name, $what अभी बाकी है! चलिए, अभी निपटा देते हैं।"
            else -> "सुनिए$name, मैं फिर से याद दिला रही हूँ। $what का समय हो चुका है।"
        }
        val start = when (c) {
            "dadi" -> "बेटा$name, सुनो। $what का समय हो गया है।"
            "doctor" -> "नमस्ते$name. $what का समय हो गया है।"
            "mithu" -> "मिट्ठू बोला! $what का समय हो गया$name!"
            "arjun" -> "चलिए$name! $what का समय हो गया है।"
            else -> "सुनिए$name! $what का समय हो गया है।"
        }
        val end = when (r.category) {
            Category.MEDICINE -> "सेहत सबसे पहले है, अभी ले लीजिए।"
            Category.WATER -> "एक गिलास पानी, और ताज़गी शुरू।"
            Category.EXERCISE -> "थोड़ी सी मेहनत, और दिन भर की ऊर्जा।"
            Category.SLEEP -> "अब आराम कीजिए, कल नया दिन है।"
            Category.BILL -> "आज ही निपटा दीजिए।"
            Category.STUDY -> "मन लगाकर शुरू कीजिए।"
            else -> "हो जाए तो मुझे बता दीजिए।"
        }
        return "$start $end"
    }

    private fun String.asSpokenBy(c: String) = if (characterOf(c).female) this else replace("रही हूँ", "रहा हूँ")

    fun thanks(r: Reminder) = thanks(r.character, Speech.isHindi(r.title) || Lang.hindi)

    private fun thanks(c: String, hindi: Boolean) = if (!hindi) when (c) {
        "dadi" -> "Well done, my dear! Stay happy."
        "doctor" -> "Very good. Keep taking care of yourself."
        "mithu" -> "Wow, wow! Mithu is happy!"
        "arjun" -> "Great! One more thing done."
        else -> "Wonderful! All done."
    } else when (c) {
        "dadi" -> "शाबाश बेटा! खुश रहो।"
        "doctor" -> "बहुत अच्छे। ऐसे ही ध्यान रखिए।"
        "mithu" -> "वाह वाह! मिट्ठू खुश हुआ!"
        "arjun" -> "बढ़िया! एक काम पूरा हुआ।"
        else -> "बहुत बढ़िया! हो गया।"
    }

    fun hello(p: Persona, hindi: Boolean) = if (!hindi) when (p.id) {
        "dadi" -> "Hello dear, I am Dadi Maa. I will remind you of everything on time."
        "doctor" -> "Hello, I am Doctor Sahab. I will look after your medicines."
        "mithu" -> "Mithu, Mithu! I will not let you forget!"
        "arjun" -> "I am Arjun. Come on, let's make today a great day!"
        else -> "Hello! I am Riya. I will remind you of everything on time."
    } else when (p.id) {
        "dadi" -> "बेटा, मैं दादी माँ। समय पर सब याद दिलाऊँगी।"
        "doctor" -> "नमस्ते, मैं डॉक्टर साहब। आपकी दवा का ध्यान मैं रखूँगा।"
        "mithu" -> "मिट्ठू मिट्ठू! मैं भूलने नहीं दूँगा!"
        "arjun" -> "मैं अर्जुन हूँ। चलिए, आज का दिन बढ़िया बनाते हैं!"
        else -> "नमस्ते! मैं रिया हूँ। आपको हर बात समय पर याद दिलाऊँगी।"
    }
}

/** Decides which voice can read a text. */
object Speech {
    private val HINGLISH = ("dawa dava dawai davai dawaai goli khana khane lena lene leni pani paani peena pina ki ka ke ko hai aur subah shaam sham raat roz kal aaj karna karni karne " +
        "jana jaana doodh dudh bijli bharna yog padhai padhna sona uthna nashta bhai didi ghar dena lana bhejna milna kharidna khareedna").split(" ").toSet()

    fun hasDevanagari(s: String) = s.any { it in '\u0900'..'\u097F' }

    fun isHindi(s: String) = hasDevanagari(s) || Regex("[A-Za-z]+").findAll(s).any { it.value.lowercase() in HINGLISH }

    /** "8:30" as a person says it. In an English reply, a Hindi task name is left out rather than misread. */
    fun reply(s: String): String =
        if (Lang.hindi) s.replace(Regex("(\\d{1,2}):00"), "$1 बजे").replace(Regex("(\\d{1,2}):(\\d\\d)"), "$1 बजकर $2 मिनट")
        else s.replace(":00 ", " ").filterNot { it in '\u0900'..'\u097F' }
}

/** Hinglish ("BP ki dawa") to Devanagari, because the voice models only pronounce Hindi script well. */
object Translit {
    private val WORDS = ("dawa दवा dava दवा dawai दवाई davai दवाई goli गोली khana खाना khane खाने lena लेना lene लेने leni लेनी pani पानी paani पानी peena पीना pina पीना " +
        "ki की ka का ke के ko को se से mein में me में hai है aur और subah सुबह shaam शाम sham शाम raat रात dopahar दोपहर roz रोज़ kal कल aaj आज karna करना karni करनी " +
        "jana जाना jaana जाना doodh दूध dudh दूध maa माँ papa पापा mummy मम्मी bill बिल bijli बिजली bharna भरना yoga योग yog योग gym जिम walk वॉक call कॉल phone फ़ोन " +
        "meeting मीटिंग office ऑफ़िस doctor डॉक्टर medicine मेडिसिन tablet टैबलेट capsule कैप्सूल syrup सिरप injection इंजेक्शन vitamin विटामिन insulin इंसुलिन water वॉटर " +
        "drink ड्रिंक take टेक eat ईट exercise एक्सरसाइज़ study स्टडी homework होमवर्क school स्कूल bus बस train ट्रेन ticket टिकट recharge रिचार्ज mobile मोबाइल rent रेंट " +
        "padhai पढ़ाई padhna पढ़ना sona सोना uthna उठना nashta नाश्ता lunch लंच dinner डिनर breakfast ब्रेकफ़ास्ट birthday बर्थडे party पार्टी check चेक pressure प्रेशर sugar शुगर " +
        "test टेस्ट report रिपोर्ट fees फ़ीस bank बैंक light लाइट gas गैस car कार the द and एंड for फ़ॉर to टू of ऑफ़ my माय go गो bhai भाई didi दीदी ghar घर").split(" ")
        .chunked(2).associate { it[0] to it[1] }
    private val LETTERS = "ए बी सी डी ई एफ जी एच आई जे के एल एम एन ओ पी क्यू आर एस टी यू वी डब्ल्यू एक्स वाई ज़ेड".split(" ")
    private val CONS = listOf("chh" to "छ", "ksh" to "क्ष", "kh" to "ख", "gh" to "घ", "ch" to "च", "jh" to "झ", "th" to "थ", "dh" to "ध", "ph" to "फ", "bh" to "भ", "sh" to "श",
        "ck" to "क", "b" to "ब", "c" to "क", "d" to "द", "f" to "फ़", "g" to "ग", "h" to "ह", "j" to "ज", "k" to "क", "l" to "ल", "m" to "म", "n" to "न", "p" to "प", "q" to "क",
        "r" to "र", "s" to "स", "t" to "ट", "v" to "व", "w" to "व", "x" to "क्स", "y" to "य", "z" to "ज़")
    private val VOWELS = listOf("aa" to ("आ" to "ा"), "ai" to ("ऐ" to "ै"), "au" to ("औ" to "ौ"), "ee" to ("ई" to "ी"), "oo" to ("ऊ" to "ू"), "ou" to ("औ" to "ौ"), "ea" to ("ई" to "ी"),
        "a" to ("अ" to ""), "e" to ("ए" to "े"), "i" to ("इ" to "ि"), "o" to ("ओ" to "ो"), "u" to ("उ" to "ु"))

    fun toDevanagari(text: String) = Regex("[A-Za-z]+").replace(text) { m -> word(m.value) }

    private fun word(w: String): String {
        val l = w.lowercase()
        WORDS[l]?.let { return it }
        if (w.length <= 4 && w.all { it.isUpperCase() } || l.none { it in "aeiouy" }) return l.map { LETTERS[it - 'a'] }.joinToString(" ")
        val out = StringBuilder(); var i = 0; var afterCons = false
        while (i < l.length) {
            val v = VOWELS.firstOrNull { l.startsWith(it.first, i) }
            if (v != null) {
                i += v.first.length
                val last = i == l.length
                out.append(when {
                    !afterCons -> v.second.first
                    last && v.first == "a" -> "ा"
                    last && v.first == "i" -> "ी"
                    last && v.first == "u" -> "ू"
                    last && v.first == "e" && l.length > 3 && !l.endsWith("ne") -> ""      // silent English e
                    else -> v.second.second
                })
                afterCons = false
            } else {
                val c = CONS.first { l.startsWith(it.first, i) }
                if (afterCons) out.append("्")
                out.append(c.second); i += c.first.length; afterCons = true
            }
        }
        return out.toString()
    }
}
