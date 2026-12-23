package io.github.pdfextractor

import java.util.Locale

/** Zeitangaben für die Fortschrittsanzeige (reine Logik, wie in der Android-App). */
object TimeFmt {
    /** 75_000 → "1:15", 3_725_000 → "1:02:05". Ziffern bewusst lateinisch. */
    fun format(ms: Long): String {
        val s = (ms.coerceAtLeast(0) + 500) / 1000
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec) else String.format(Locale.ROOT, "%d:%02d", m, sec)
    }

    /**
     * Geschätzte Restzeit aus Anteil [fraction] (0..1) und bisher vergangener Zeit.
     * null, solange noch keine sinnvolle Schätzung möglich ist.
     */
    fun remaining(fraction: Float, elapsedMs: Long): Long? {
        if (fraction >= 1f) return 0L
        if (fraction < 0.01f || elapsedMs < 1000) return null
        return (elapsedMs * (1f - fraction) / fraction).toLong()
    }
}
