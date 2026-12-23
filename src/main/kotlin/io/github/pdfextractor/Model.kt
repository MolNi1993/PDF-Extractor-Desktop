package io.github.pdfextractor

import kotlinx.coroutines.flow.MutableStateFlow
import java.io.File
import java.io.IOException
import java.nio.file.FileSystemException

/** Zustand der Datei auf dem Datenträger; ändert er sich, passt die Seitenauswahl womöglich nicht mehr. */
data class FileStamp(val size: Long, val modified: Long) {
    companion object { fun of(f: File) = FileStamp(f.length(), f.lastModified()) }
}

/** Geöffnete Eingabe-PDF. */
data class SourceDoc(val file: File, val pageCount: Int, val stamp: FileStamp) {
    val name: String get() = file.name
}

/** Auftrag für einen Export; [outDir] null = Ordner der Eingabe-PDF. */
data class ExportRequest(val source: SourceDoc, val pages0: List<Int>, val deleteAfter: Boolean, val outDir: File?)

/** Ergebnis eines Exports. */
data class ExportResult(val file: File, val pages: Int, val deleted: Boolean)

sealed interface JobState {
    data object Idle : JobState
    /** [startedAt] = Startzeit (ms) für vergangene Zeit und Restzeit. */
    data class Running(val fraction: Float, val message: String, val startedAt: Long) : JobState
    data class Done(val message: String, val file: File, val deleted: Boolean) : JobState
    data class Failed(val message: String) : JobState
    data object Cancelled : JobState
}

/** Zustand zwischen Export-Thread und Oberfläche. */
object JobBus {
    val state = MutableStateFlow<JobState>(JobState.Idle)
    @Volatile var cancelFlag: Boolean = false
}

class CancelledException : Exception("cancelled")

/** Fehler mit fertigem Text in der Oberflächensprache. */
open class UserException(message: String, cause: Throwable? = null) : IOException(message, cause)
class PasswordException : UserException(Txt.get("err_password"))
class SourceChangedException : UserException(Txt.get("err_changed"))

/** Kurzer Fehlertext mit Pfad und Grund, z. B. „/daten/x.txt – AccessDenied“. */
fun Throwable.brief(): String =
    if (this is FileSystemException && file != null) "${Txt.iso(file)} – ${reason?.takeIf { it.isNotBlank() } ?: javaClass.simpleName.removeSuffix("Exception")}"
    else message?.takeIf { it.isNotBlank() } ?: javaClass.simpleName
