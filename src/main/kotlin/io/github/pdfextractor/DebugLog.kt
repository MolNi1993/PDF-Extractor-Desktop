package io.github.pdfextractor

import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter
import java.io.Writer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ausführliches Debug-Protokoll als .txt-Datei – eine Datei je Programmstart (Sitzung).
 * Geschrieben wird nur, solange [LogPolicy] es erlaubt; Zeilen außerhalb des Zeitfensters entfallen. Absturzberichte
 * werden immer geschrieben. Die Protokolltexte sind bewusst englisch (einheitlich für alle Oberflächensprachen);
 * der Pfad des Benutzerordners (und damit der Benutzername) wird durch „~“ ersetzt.
 */
object DebugLog {
    private const val FILE_PREFIX = "DebugLog_"
    private const val KEEP_FILES = 50
    private const val KEY_FIRST_START = "first_start"

    private val lock = Any()
    private val stamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT)
    private val fileStamp = SimpleDateFormat("yyyy-MM-dd_HH-mm-ss", Locale.ROOT)
    private val full = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT)

    @Volatile private var dir: File? = null
    @Volatile private var firstStart = 0L
    @Volatile private var sessionStart = 0L
    private var file: File? = null
    private var writer: Writer? = null

    /** Manuell sofort aktiviert – gilt bis zum Beenden des Programms oder bis zum Ausschalten. */
    @Volatile var manual = false
        private set

    fun init(target: File = AppDirs.logs) {
        dir = target.apply { mkdirs() }
        sessionStart = System.currentTimeMillis()
        firstStart = Prefs.string(KEY_FIRST_START)?.toLongOrNull()
            ?: sessionStart.also { Prefs.put(KEY_FIRST_START, it.toString()) }
        line("Session started")
    }

    val folder: File get() = dir ?: AppDirs.logs

    fun status(now: Long = System.currentTimeMillis()): LogPolicy.Status =
        if (dir == null) LogPolicy.Status(false, 0L, null)
        else LogPolicy.status(now, firstStart, sessionStart, Prefs.logMinutes, Prefs.logPermanent, manual)

    fun activate(on: Boolean) {
        if (on) {
            manual = true
            line("Logging manually activated")
        } else {
            line("Logging manually deactivated")
            manual = false
        }
    }

    fun line(text: String) {
        val st = status()
        if (!st.active) return
        synchronized(lock) {
            runCatching { // Protokollierung darf das Programm niemals stören
                val w = writer ?: open(st)
                w.append(stamp.format(Date())).append("  ").append(AppDirs.redact(text)).append('\n')
                w.flush()
            }
        }
    }

    fun section(title: String) {
        line("")
        line("──────── $title ────────")
    }

    fun error(text: String, t: Throwable? = null) = line("[ERROR] $text" + if (t == null) "" else "\n" + stack(t).trim())

    private fun stack(t: Throwable) = StringWriter().also { t.printStackTrace(PrintWriter(it)) }.toString()

    fun currentFile(): File? = synchronized(lock) { file }

    fun close() = synchronized(lock) {
        runCatching { writer?.close() }
        writer = null
        file = null
    }

    private fun system() = "${System.getProperty("os.name")} ${System.getProperty("os.version")} (${System.getProperty("os.arch")})"

    /** Linux: Name der Distribution und Art der Oberfläche – oft entscheidend für die Fehlersuche. */
    private fun distribution(): String? {
        if (AppDirs.isWindows) return null
        val name = runCatching {
            File("/etc/os-release").readLines().first { it.startsWith("PRETTY_NAME=") }.substringAfter('=').trim('"')
        }.getOrDefault("unknown")
        val session = listOfNotNull(System.getenv("XDG_CURRENT_DESKTOP"), System.getenv("XDG_SESSION_TYPE")).joinToString(", ")
        return if (session.isEmpty()) name else "$name ($session)"
    }

    private fun open(st: LogPolicy.Status): Writer {
        val f = File(folder, FILE_PREFIX + fileStamp.format(Date()) + ".txt")
        val w = FileOutputStream(f, true).writer(Charsets.UTF_8)
        val reason = when (st.reason) {
            LogPolicy.Reason.FIRST_INSTALL -> "first 24 hours after the first start"
            LogPolicy.Reason.AFTER_START -> "first ${Prefs.logMinutes} minute(s) after program start"
            LogPolicy.Reason.MANUAL -> "manually activated"
            LogPolicy.Reason.PERMANENT -> "permanent logging enabled"
            null -> "-"
        }
        val until = if (st.until == LogPolicy.OPEN_END) "open end" else full.format(Date(st.until))
        w.append("${AppInfo.NAME} – debug log\n")
        w.append("Created:      ${full.format(Date())}\n")
        w.append("App version:  ${AppInfo.version}\n")
        w.append("System:       ${system()}\n")
        distribution()?.let { w.append("Distribution: $it\n") }
        w.append("Java:         ${System.getProperty("java.vendor")} ${System.getProperty("java.version")}\n")
        w.append("UI language:  ${AppLanguage.code}\n")
        w.append("Logging:      $reason, until $until\n\n")
        w.flush()
        file = f
        writer = w
        listLogs().drop(KEEP_FILES).forEach { it.delete() }
        return w
    }

    /** Absturzbericht – immer, auch wenn die Protokollierung ruht. */
    fun crash(thread: String, t: Throwable) {
        error("Uncaught exception in thread '$thread'", t)
        runCatching {
            File(folder, "Crash_" + fileStamp.format(Date()) + ".txt")
                .writeText(AppDirs.redact("${AppInfo.NAME} ${AppInfo.version}\n${system()}\n\n" + stack(t)))
        }
    }

    fun listLogs(): List<File> =
        folder.listFiles { f -> f.isFile && f.name.endsWith(".txt") }?.sortedByDescending { it.lastModified() } ?: emptyList()

    fun delete(f: File) {
        if (f == currentFile()) close() // Windows löscht keine geöffneten Dateien
        f.delete()
    }

    fun deleteAll() {
        close()
        listLogs().forEach { it.delete() }
    }
}
