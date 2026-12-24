package com.riya.reminder

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import java.util.Locale

/**
 * App language: the user's choice, or the phone's language when that is one we have, otherwise English.
 * To add a language: res/values-xx/strings.xml, its code in [SUPPORTED], and a chip in LanguagePicker.
 */
object Lang {
    private val SUPPORTED = setOf("en", "hi")
    private lateinit var base: Context
    private lateinit var localized: Context

    var locale: Locale = Locale.ENGLISH; private set
    val hindi get() = locale.language == "hi"

    fun init(context: Context) { base = context; refresh() }

    /** Also called when the phone's own language changes. */
    fun refresh() {
        val chosen = App.prefs.now.language
        val code = if (chosen in SUPPORTED) chosen else Resources.getSystem().configuration.locales[0].language.takeIf { it in SUPPORTED } ?: "en"
        locale = Locale.forLanguageTag("$code-IN")
        localized = wrap(base)
    }

    fun choose(code: String) {
        App.prefs.update { it.copy(language = code) }
        refresh()
        Notes.createChannels(base)      // renames them
    }

    /** For activities, so that system pickers follow the app language too. */
    fun wrap(c: Context): Context = c.createConfigurationContext(Configuration(c.resources.configuration).also { it.setLocale(locale) })

    fun text(@StringRes id: Int, args: Array<out Any>): String = if (args.isEmpty()) localized.getString(id) else localized.getString(id, *args)
}

/** Text in the app language; works in services and notifications as well as on screen. */
fun tr(@StringRes id: Int, vararg args: Any): String = Lang.text(id, args)
