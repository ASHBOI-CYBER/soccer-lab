package com.skillerai.soccerlab.core

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/**
 * The app's language (as Lang in the iOS app's UI/Theme.swift). The words are the iOS string catalog
 * (SoccerMax/Resources/Localizable.xcstrings), turned into assets/i18n/<code>.json at build time (app/build.gradle.kts).
 * Keys are the English text, in the iOS form with Java formats: "%d drills on your Fix List".
 *
 *   tr("Continue")                        -> "Weiter"
 *   trf("Tell us about you, %s", name)    -> "Erzähl uns von dir, Alex"
 *   plural("%d days trained", 3)          -> "3 Tage trainiert"
 *
 * Compose redraws when the language changes because `code` is snapshot state: read it (through tr) in composition.
 */
object Lang {
    /** The app's languages, each in its own words, in the order the first onboarding page lists them. */
    val all = listOf(
        "en" to "English", "de" to "Deutsch", "nl" to "Nederlands", "pt" to "Português",
        "es" to "Español", "fr" to "Français", "it" to "Italiano",
    )

    var code by mutableStateOf("en")
        private set
    val isEnglish get() = code == "en"

    /** Its name in English ("German"), for the AI functions: they answer in this language. */
    val englishName get() = Locale(code).getDisplayLanguage(Locale.ENGLISH).ifBlank { "English" }

    /** For dates and numbers: the app's language with the phone's region. */
    val locale: Locale get() = Locale(code, Locale.getDefault().country)

    private var table: Map<String, Any> = emptyMap()
    private var upper: Map<String, String> = emptyMap()
    private var english: Map<String, Any> = emptyMap()
    private lateinit var app: Context
    private const val KEY = "sm.lang"

    /** At launch: the saved choice, else the phone's language when the app has it, else English. */
    fun start(context: Context) {
        app = context.applicationContext
        english = load("en")
        val saved = Prefs.string(KEY)
        val phone = Locale.getDefault().language
        set(saved ?: all.firstOrNull { it.first == phone }?.first ?: "en")
    }

    /** True once the player picked a language (the first onboarding page), so later launches keep it. */
    val picked get() = Prefs.string(KEY) != null

    /** The player picked a language: everything switches at once and stays that way. */
    fun use(c: String) {
        if (all.none { it.first == c }) return
        Prefs.set(KEY, c)
        set(c)
        for (h in onChange.toList()) runCatching { h() }
    }

    /** Called after every language change by the player (the Library reloads in its words: `Library.reload()`). */
    val onChange = mutableListOf<() -> Unit>()

    private fun set(c: String) {
        table = if (c == "en") emptyMap() else load(c)
        upper = buildMap { for ((k, v) in table) if (v is String && k != k.uppercase()) put(k.uppercase(), v.uppercase(Locale(c))) }
        code = c
    }

    private fun load(c: String): Map<String, Any> = runCatching {
        val text = app.assets.open("i18n/$c.json").bufferedReader().use { it.readText() }
        Json.parseToJsonElement(text).let { it as JsonObject }.mapValues { (_, v) ->
            if (v is JsonPrimitive) v.content else (v as JsonObject).mapValues { it.value.jsonPrimitive.content }
        }
    }.getOrDefault(emptyMap())

    internal fun lookup(key: String): String {
        @Suppress("UNUSED_VARIABLE") val read = code   // read the state, so Compose redraws on a change
        if (key.isEmpty()) return key
        val v = table[key] ?: return upper[key] ?: key
        return if (v is String) v else key
    }

    internal fun pluralFormat(key: String, n: Long): String {
        @Suppress("UNUSED_VARIABLE") val read = code
        val forms = (table[key] ?: english[key]) as? Map<*, *> ?: return (table[key] as? String) ?: key
        val form = if (n == 1L) "one" else "other"
        return (forms[form] ?: forms["other"]) as? String ?: key
    }
}

/** The text in the app's language, if the catalog has it; else the text as it is (as tr() in the iOS app). */
fun tr(s: String): String = Lang.lookup(s)

/** A sentence with values in it: the catalog key is the English with Java formats ("%d drills", "Hi, %s"). */
fun trf(key: String, vararg args: Any?): String = runCatching { String.format(Lang.locale, Lang.lookup(key), *args) }
    .getOrDefault(key)

/** A sentence that changes with a count ("1 day trained" / "3 days trained"), key with one %d. */
fun plural(key: String, n: Number, vararg more: Any?): String =
    runCatching { String.format(Lang.locale, Lang.pluralFormat(key, n.toLong()), n, *more) }.getOrDefault(key)

/** A catalog word in lower case for the middle of a sentence ("your passing"). German keeps its capitals. */
fun lower(s: String): String = if (Lang.code == "de") s else s.lowercase(Lang.locale)
