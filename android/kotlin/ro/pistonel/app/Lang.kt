package ro.pistonel.app

import android.content.Context
import java.util.Locale

/** The language of the app, kept where the notifications find it when the app itself is closed. */
object Lang {
    private const val FILE = "limba"
    private const val KEY = "limba"
    val ALL = listOf("ro" to "Română", "hu" to "Magyar", "en" to "English")

    fun set(context: Context, language: String) = prefs(context).edit().putString(KEY, known(language)).apply()

    /** Back to the phone's own. */
    fun follow(context: Context) = prefs(context).edit().remove(KEY).apply()

    /** "ro", "hu" or "en": the one picked in the settings, else the phone's own, else Romanian. */
    fun now(context: Context): String = known(prefs(context).getString(KEY, null) ?: ofPhone())

    fun pick(context: Context, romanian: String, hungarian: String, english: String): String = when (now(context)) {
        "hu" -> hungarian
        "en" -> english
        else -> romanian
    }

    private fun ofPhone(): String {
        val phone = android.content.res.Resources.getSystem().configuration.locales
        for (i in 0 until phone.size()) {
            val language = phone.get(i).language
            if (ALL.any { it.first == language }) return language
        }
        return Locale.getDefault().language
    }

    private fun known(language: String): String = if (language == "hu" || language == "en") language else "ro"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
}
