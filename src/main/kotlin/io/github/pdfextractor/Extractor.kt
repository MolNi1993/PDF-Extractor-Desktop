package io.github.pdfextractor

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.File

/** Zustand des Hauptfensters: geöffnete PDF, Auswahl, Ausgabeordner. Alle Aufrufe kommen aus dem Fenster-Thread. */
class Extractor(private val scope: CoroutineScope) {
    var source by mutableStateOf<SourceDoc?>(null); private set
    var renderer by mutableStateOf<PageRenderer?>(null); private set
    var selected by mutableStateOf<Set<Int>>(emptySet()); private set
    var outDir by mutableStateOf(Prefs.outDir); private set
    var loading by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)
    /** Stufe der Seitengröße in der Übersicht, siehe [THUMB_SIZES]. */
    var thumbSize by mutableIntStateOf(Prefs.thumbSize.coerceIn(THUMB_SIZES.indices)); private set
    /** Zählt hoch, wenn ein Dokument geladen wurde (Schlüssel für Bilder und Bildlauf). */
    var docVersion by mutableIntStateOf(0); private set

    val images = ImageCache(IMAGE_CACHE_BYTES)
    private var lastClicked = -1
    private var loadJob: Job? = null

    // ---------- Öffnen ----------

    /** Öffnet die erste der übergebenen Dateien; mehrere gleichzeitig sind nicht vorgesehen. */
    fun open(files: List<File>) {
        val pdfs = files.filter { it.name.endsWith(".pdf", ignoreCase = true) }.ifEmpty { files }
        val first = pdfs.firstOrNull() ?: return
        open(first, note = if (pdfs.size > 1) Txt.get("only_first", Txt.iso(first.name)) else null)
    }

    private fun open(file: File, note: String? = null, keepSelection: Boolean = false) {
        if (JobBus.state.value is JobState.Running) return
        val previous = loadJob
        val before = source
        val selection = selected
        loadJob = scope.launch {
            previous?.cancel()
            previous?.join()
            loading = true
            var opened: PageRenderer? = null
            try {
                DebugLog.line("Opening ${file.path}")
                val doc = withContext(Dispatchers.IO) {
                    if (!file.isFile || !file.canRead()) throw UserException(Txt.get("err_input_unreadable") + "\n" + Txt.iso(file.path))
                    val stamp = FileStamp.of(file)
                    val r = PageRenderer.open(file).also { opened = it }
                    if (r.pageCount < 1) throw UserException(Txt.get("err_format"))
                    SourceDoc(file.absoluteFile, r.pageCount, stamp)
                }
                release()
                images.clear()
                docVersion++
                source = doc
                renderer = opened
                val same = keepSelection && before?.pageCount == doc.pageCount
                selected = if (same) selection else emptySet()
                if (!same) lastClicked = -1
                opened = null
                message = note ?: message
                DebugLog.line("Loaded: ${doc.name}, ${doc.pageCount} pages, ${doc.stamp.size} bytes")
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                DebugLog.error("PDF could not be opened", t)
                message = if (t is PasswordException) t.message else Txt.get("err_open_pdf", if (t is UserException) "\n" + t.message else t.brief())
                // Nach einem Export kann das bisher geöffnete Original verschwunden sein
                if (renderer?.isClosed != false) { renderer = null; source = null }
            } finally {
                opened?.close()
                loading = false
            }
        }
    }

    private suspend fun release() {
        renderer?.close()
        renderer = null
    }

    // ---------- Auswahl ----------

    fun toggle(i: Int) {
        selected = if (i in selected) selected - i else selected + i
        lastClicked = i
    }

    /** Bereich von der zuletzt angeklickten Seite bis [i] markieren. */
    fun selectRangeTo(i: Int) {
        val from = if (lastClicked >= 0) lastClicked else i
        selected = selected + (minOf(from, i)..maxOf(from, i))
        lastClicked = i
    }

    fun selectAll() { selected = (0 until (source?.pageCount ?: 0)).toSet() }
    fun clearSelection() { selected = emptySet(); lastClicked = -1 }
    fun invertSelection() { selected = (0 until (source?.pageCount ?: 0)).filterTo(LinkedHashSet()) { it !in selected } }

    // ---------- Ansicht und Ausgabeordner ----------

    fun zoom(steps: Int) {
        val v = (thumbSize + steps).coerceIn(THUMB_SIZES.indices)
        if (v == thumbSize) return
        thumbSize = v
        Prefs.thumbSize = v
    }

    fun chooseOutDir(dir: File?) {
        outDir = dir
        Prefs.outDir = dir
        DebugLog.line("Output folder: ${dir?.path ?: "folder of the input PDF"}")
    }

    fun outputLabel(): String = when {
        outDir != null -> Txt.get("out_chosen", Txt.iso(outDir!!.path))
        source != null -> Txt.get("out_input_folder", Txt.iso(source!!.file.parent.orEmpty()))
        else -> Txt.get("out_same")
    }

    // ---------- Export ----------

    val canExport: Boolean get() = source != null && selected.isNotEmpty() && !loading && JobBus.state.value !is JobState.Running

    fun export(delete: Boolean) {
        val s = source ?: return
        if (!canExport) return
        val r = renderer
        ExportRunner.start(ExportRequest(s, selected.sorted(), delete, outDir)) { runBlocking { r?.close() } }
    }

    fun cancel() { DebugLog.line("Cancel requested"); JobBus.cancelFlag = true }

    /** Nach dem Ende eines Exports: Auswahl leeren bzw. ein geändertes Original neu einlesen. */
    fun onJobEnded(end: JobState) {
        val s = source ?: return
        val changed = FileStamp.of(s.file) != s.stamp
        if (changed || renderer?.isClosed == true) open(s.file, keepSelection = end !is JobState.Done && !changed)
        else if (end is JobState.Done) clearSelection()
    }

    // ---------- Zurücksetzen ----------

    /** Schließt die PDF und setzt Auswahl, Ausgabeordner und Seitengröße zurück. */
    fun reset() {
        if (JobBus.state.value is JobState.Running) return
        DebugLog.line("Reset")
        val loadingJob = loadJob
        loadJob = scope.launch {
            loadingJob?.cancel()
            loadingJob?.join()
            release()
            images.clear()
            docVersion++
            source = null
            clearSelection()
            message = null
        }
        chooseOutDir(null)
        zoom(DEFAULT_THUMB - thumbSize)
        JobBus.state.value = JobState.Idle
    }

    companion object {
        /** Breite einer Seite in der Übersicht (dp); die größten Stufen sind groß genug zum Lesen. */
        val THUMB_SIZES = listOf(100, 130, 165, 210, 280, 380, 520, 720)
        const val DEFAULT_THUMB = 2
        private const val IMAGE_CACHE_BYTES = 192L * 1024 * 1024
    }
}

/** Zuletzt gezeichnete Seiten, begrenzt nach Speicherbedarf. */
class ImageCache(private val maxBytes: Long) {
    private val map = LinkedHashMap<Int, ImageBitmap>(64, 0.75f, true)
    private var bytes = 0L
    private var dropped = 0L

    private fun size(b: ImageBitmap) = b.width.toLong() * b.height * 4

    val count: Int get() = map.size

    operator fun get(page: Int): ImageBitmap? = map[page]

    operator fun set(page: Int, image: ImageBitmap) {
        map.put(page, image)?.let(::drop)
        bytes += size(image)
        val it = map.entries.iterator()
        while (bytes > maxBytes && map.size > 1 && it.hasNext()) { val e = it.next(); if (e.key != page) { it.remove(); drop(e.value) } }
    }

    fun clear() { map.values.forEach(::drop); map.clear() }

    /**
     * Die Bildpunkte liegen außerhalb des Java-Speichers und werden erst mit der Speicherbereinigung frei. Die sieht
     * nur die winzigen Java-Objekte und liefe viel zu selten von selbst.
     */
    private fun drop(b: ImageBitmap) {
        bytes -= size(b)
        dropped += size(b)
        if (dropped > maxBytes) { dropped = 0; Thread({ System.gc() }, "gc").apply { isDaemon = true }.start() }
    }
}
