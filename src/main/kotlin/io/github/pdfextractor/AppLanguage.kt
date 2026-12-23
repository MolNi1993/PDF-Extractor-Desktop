package io.github.pdfextractor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.Locale

/**
 * Sprache der Oberfläche (11 Sprachen). Gespeichert in den Einstellungen; Standard ist [AppInfo.DEFAULT_LANGUAGE].
 * [code] ist ein Compose-Zustand: ändert er sich, baut sich das Fenster in der neuen Sprache neu auf.
 */
object AppLanguage {
    /** Reihenfolge laut Vorgabe; in Auswahllisten steht die Standardsprache vorn ([ordered]). */
    val codes = listOf("de", "en", "zh", "hi", "es", "fr", "ar", "bn", "pt", "ru", "ur")

    /** Name jeder Sprache in ihr selbst (bleibt in jeder Oberflächensprache gleich). */
    val nativeNames = mapOf(
        "de" to "Deutsch",
        "en" to "English",
        "zh" to "中文（普通话）",
        "hi" to "हिन्दी",
        "es" to "Español",
        "fr" to "Français",
        "ar" to "العربية",
        "bn" to "বাংলা",
        "pt" to "Português",
        "ru" to "Русский",
        "ur" to "اردو"
    )

    val ordered: List<String> get() = listOf(AppInfo.DEFAULT_LANGUAGE) + codes.filter { it != AppInfo.DEFAULT_LANGUAGE }

    private const val KEY_LANG = "ui_language"
    private const val KEY_CHOSEN = "ui_language_chosen"

    var code: String by mutableStateOf(AppInfo.DEFAULT_LANGUAGE)
        private set

    /** Gebietsschema der aktuellen Oberflächensprache (für Zahlen und Datumsangaben). */
    @Volatile var locale: Locale = localeOf(AppInfo.DEFAULT_LANGUAGE)
        private set

    val isRtl: Boolean get() = code == "ar" || code == "ur"

    fun localeOf(code: String): Locale = when (code) {
        "zh" -> Locale.SIMPLIFIED_CHINESE
        else -> Locale.forLanguageTag(code)
    }


    /** Gespeicherte Sprache beim Start übernehmen. */
    fun install() = apply(Prefs.string(KEY_LANG)?.takeIf { it in codes } ?: AppInfo.DEFAULT_LANGUAGE)

    private fun apply(c: String) {
        locale = localeOf(c)
        Txt.install(c)
        code = c
    }

    fun set(c: String) {
        if (c !in codes) return
        Prefs.put(KEY_LANG, c)
        apply(c)
        DebugLog.line("UI language changed to $c")
    }

    /** Sprachwahl-Bildschirm beim ersten Start, bis eine Sprache bestätigt wurde. */
    fun needsFirstStartChoice(): Boolean = Prefs.string(KEY_CHOSEN) != "true"

    fun confirmChoice() {
        Prefs.put(KEY_CHOSEN, "true")
        DebugLog.line("First-start language confirmed: $code")
    }
}
