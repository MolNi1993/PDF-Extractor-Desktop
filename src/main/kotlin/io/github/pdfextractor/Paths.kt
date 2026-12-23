package io.github.pdfextractor

import java.io.File

/** Dateinamen und Seitenbereiche (reine Logik). */
object Paths {
    /** Linux begrenzt Dateinamen auf 255 Bytes; Luft für „ (99).pdf“. */
    private const val MAX_BYTES = 240
    /** Windows: Explorer und viele PDF-Programme öffnen nur Pfade unter 260 Zeichen. */
    private const val MAX_WINDOWS_PATH = 249

    fun sanitize(name: String): String =
        name.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_").trim().trim('.').trimEnd()

    /** Seiten (0-basiert) → "3-5,9" (1-basiert). */
    fun rangeLabel(pages0: List<Int>): String {
        if (pages0.isEmpty()) return ""
        val p = pages0.sorted().map { it + 1 }
        val parts = ArrayList<String>()
        var s = p[0]
        var prev = p[0]
        for (i in 1 until p.size) {
            if (p[i] == prev + 1) { prev = p[i]; continue }
            parts += if (s == prev) "$s" else "$s-$prev"
            s = p[i]; prev = p[i]
        }
        parts += if (s == prev) "$s" else "$s-$prev"
        return parts.joinToString(",")
    }

    /**
     * Ausgabedateiname (ohne Endung) für einen Auszug, z. B. "Buch_Seiten_3-5_9".
     * [pagesWord] und [extractWord] kommen in der gewählten Sprache vom Aufrufer; [room] = Platz in Zeichen.
     */
    fun outputBaseName(
        sourceName: String, pages0: List<Int>, pagesWord: String = "pages", extractWord: String = "extract", room: Int = Int.MAX_VALUE
    ): String {
        val base = sanitize(if (sourceName.endsWith(".pdf", ignoreCase = true)) sourceName.dropLast(4) else sourceName).ifEmpty { "pdf" }
        val pw = sanitize(pagesWord).replace(' ', '_')
        val range = rangeLabel(pages0)
        val suffix = if (range.length <= 40) "_${pw}_${range.replace(',', '_')}"
        else "_${sanitize(extractWord).replace(' ', '_')}_${pages0.size}_$pw"
        return cut(base, (room - suffix.length).coerceAtLeast(8), MAX_BYTES - suffix.toByteArray().size) + suffix
    }

    /** Platz für einen Dateinamen ohne Endung in [dir]. */
    fun room(dir: File): Int = if (AppDirs.isWindows) MAX_WINDOWS_PATH - dir.path.length else Int.MAX_VALUE

    /** Kürzt auf höchstens [maxChars] Zeichen und [maxBytes] Bytes (UTF-8), ohne ein Zeichen zu zerschneiden. */
    fun cut(s: String, maxChars: Int, maxBytes: Int): String {
        var chars = 0
        var bytes = 0
        while (chars < s.length) {
            val cp = s.codePointAt(chars)
            val n = Character.charCount(cp)
            val b = when { cp < 0x80 -> 1; cp < 0x800 -> 2; cp < 0x10000 -> 3; else -> 4 }
            if (chars + n > maxChars || bytes + b > maxBytes) break
            chars += n
            bytes += b
        }
        return if (chars == s.length) s else s.substring(0, chars).trimEnd('.', ' ')
    }

    /** Freie Dateinamen der Reihe nach: „x.pdf“, „x (1).pdf“, „x (2).pdf“ … */
    fun candidates(dir: File, baseName: String, extension: String = "pdf"): Sequence<File> =
        sequenceOf(File(dir, "$baseName.$extension")) + generateSequence(1) { it + 1 }.map { File(dir, "$baseName ($it).$extension") }
}
