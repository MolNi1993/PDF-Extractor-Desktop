package io.github.pdfextractor

import java.util.Properties

/**
 * Übersetzte Texte. Quelle ist tools/strings/ (alle Sprachen nebeneinander); tools/gen_strings.py erzeugt daraus
 * die Dateien i18n/<sprache>.properties.
 */
object Txt {
    @Volatile private var texts: Properties = Properties()

    fun install(code: String) {
        val p = Properties()
        Txt::class.java.getResourceAsStream("/i18n/$code.properties")!!.reader(Charsets.UTF_8).use { p.load(it) }
        texts = p
    }

    fun get(id: String, vararg args: Any?): String {
        val raw = texts.getProperty(id) ?: return "#$id"
        return if (args.isEmpty()) raw else String.format(AppLanguage.locale, raw, *args)
    }

    /** Pfade und Dateinamen in Anzeige-Texten als eigene Leserichtung einbetten (Arabisch/Urdu); nie für Dateinamen. */
    fun iso(s: String) = "\u2068$s\u2069"

    /** Zahlen mit Einheit („7,2 GB“) und Uhrzeiten nur dort einbetten, wo die Oberfläche von rechts nach links läuft. */
    fun num(s: String) = if (AppLanguage.isRtl) iso(s) else s
}
