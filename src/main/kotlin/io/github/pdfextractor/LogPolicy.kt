package io.github.pdfextractor

/**
 * Regeln, wann das Debug-Protokoll schreibt:
 *  - in den ersten 24 Stunden nach der Erstinstallation,
 *  - danach in den ersten [minutes] Minuten nach jedem App-Start (Standard: 1 Minute),
 *  - jederzeit, wenn es manuell sofort aktiviert wurde (bis zum Beenden der App),
 *  - immer, wenn „dauerhaft“ eingestellt ist.
 */
object LogPolicy {
    const val FIRST_INSTALL_WINDOW_MS = 24L * 60L * 60L * 1000L
    const val DEFAULT_MINUTES = 1
    const val MIN_MINUTES = 0
    const val MAX_MINUTES = 100_000
    const val OPEN_END = Long.MAX_VALUE

    enum class Reason { FIRST_INSTALL, AFTER_START, MANUAL, PERMANENT }

    data class Status(val active: Boolean, val until: Long, val reason: Reason?)

    fun clampMinutes(m: Int): Int = m.coerceIn(MIN_MINUTES, MAX_MINUTES)

    fun status(
        now: Long,
        firstInstall: Long,
        sessionStart: Long,
        minutes: Int,
        permanent: Boolean,
        manual: Boolean
    ): Status {
        if (permanent) return Status(true, OPEN_END, Reason.PERMANENT)
        if (manual) return Status(true, OPEN_END, Reason.MANUAL)
        val installEnd = if (firstInstall > 0L) firstInstall + FIRST_INSTALL_WINDOW_MS else 0L
        val sessionEnd = if (sessionStart > 0L) sessionStart + clampMinutes(minutes) * 60_000L else 0L
        val installActive = now < installEnd
        val sessionActive = now < sessionEnd
        return when {
            installActive && (!sessionActive || installEnd >= sessionEnd) ->
                Status(true, installEnd, Reason.FIRST_INSTALL)
            sessionActive -> Status(true, sessionEnd, Reason.AFTER_START)
            else -> Status(false, 0L, null)
        }
    }
}
