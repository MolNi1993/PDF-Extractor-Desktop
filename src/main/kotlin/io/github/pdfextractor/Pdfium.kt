package io.github.pdfextractor

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.sun.jna.Callback
import com.sun.jna.Library
import com.sun.jna.Memory
import com.sun.jna.Native
import com.sun.jna.NativeLong
import com.sun.jna.Pointer
import com.sun.jna.Structure
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import org.jetbrains.skia.ColorAlphaType
import org.jetbrains.skia.ColorType
import org.jetbrains.skia.Image
import org.jetbrains.skia.ImageInfo
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.concurrent.Executors

/** Die hier gebrauchten Funktionen von PDFium – derselben Bibliothek, mit der auch Android PDF-Seiten zeichnet. */
@Suppress("FunctionName")
private interface PdfiumLib : Library {
    fun FPDF_InitLibrary()
    fun FPDF_LoadCustomDocument(access: PdfiumFile, password: String?): Pointer?
    fun FPDF_GetLastError(): NativeLong
    fun FPDF_GetPageCount(doc: Pointer): Int
    fun FPDF_LoadPage(doc: Pointer, index: Int): Pointer?
    fun FPDF_GetPageWidthF(page: Pointer): Float
    fun FPDF_GetPageHeightF(page: Pointer): Float
    fun FPDFBitmap_CreateEx(width: Int, height: Int, format: Int, buffer: Pointer, stride: Int): Pointer?
    fun FPDFBitmap_FillRect(bitmap: Pointer, left: Int, top: Int, width: Int, height: Int, color: NativeLong)
    fun FPDF_RenderPageBitmap(bitmap: Pointer, page: Pointer, x: Int, y: Int, width: Int, height: Int, rotate: Int, flags: Int)
    fun FPDFBitmap_Destroy(bitmap: Pointer)
    fun FPDF_ClosePage(page: Pointer)
    fun FPDF_CloseDocument(doc: Pointer)
    // Formularfelder zeichnet PDFium nur mit einer „Formularumgebung“
    fun FPDF_GetFormType(doc: Pointer): Int
    fun FPDFDOC_InitFormFillEnvironment(doc: Pointer, info: Pointer): Pointer?
    fun FPDF_SetFormFieldHighlightAlpha(form: Pointer, alpha: Byte)
    fun FORM_OnAfterLoadPage(page: Pointer, form: Pointer)
    fun FPDF_FFLDraw(form: Pointer, bitmap: Pointer, page: Pointer, x: Int, y: Int, width: Int, height: Int, rotate: Int, flags: Int)
    fun FORM_OnBeforeClosePage(page: Pointer, form: Pointer)
    fun FPDFDOC_ExitFormFillEnvironment(form: Pointer)
}

private fun interface ReadBlock : Callback {
    fun invoke(param: Pointer?, position: NativeLong, buffer: Pointer, size: NativeLong): Int
}

/** Entspricht FPDF_FILEACCESS. */
@Structure.FieldOrder("length", "read", "param")
internal class PdfiumFile : Structure() {
    @JvmField var length: NativeLong = NativeLong(0)
    @JvmField var read: Callback? = null
    @JvmField var param: Pointer? = null
}

/** Zeichnet die Seiten einer PDF. PDFium ist nicht für mehrere Threads gebaut: alles läuft auf einem einzigen. */
class PageRenderer private constructor(private val channel: FileChannel) {
    @Volatile private var closed = false
    val isClosed: Boolean get() = closed

    /** Seit dem Laden gelesene Bytes; PDFium behält sie bis zum Schließen des Dokuments im Speicher. */
    private var bytesRead = 0L
    private val access = PdfiumFile().apply {
        length = NativeLong(channel.size(), true)
        read = ReadBlock { _, position, buffer, size -> if (runCatching { readBlock(position, buffer, size.toLong()) }.getOrDefault(false)) 1 else 0 }
        write()
    }
    private lateinit var doc: Pointer

    /** FPDF_FORMFILLINFO: Version 2, alle Rückrufe leer (fürs reine Zeichnen nicht nötig). */
    private val formInfo = Memory(1024).apply { clear(); setInt(0, 2) }
    private var form: Pointer? = null

    val pageCount: Int

    init {
        load()
        pageCount = lib.FPDF_GetPageCount(doc)
    }

    private fun readBlock(position: NativeLong, buffer: Pointer, size: Long): Boolean {
        // unsigned long: unter Windows 32 Bit
        val start = if (NativeLong.SIZE == 4) position.toLong() and 0xFFFFFFFFL else position.toLong()
        val target = buffer.getByteBuffer(0, size)
        while (target.hasRemaining()) if (channel.read(target, start + target.position()) < 0) return false
        bytesRead += size
        return true
    }

    private fun load() {
        doc = lib.FPDF_LoadCustomDocument(access, null)
            ?: throw if (lastError() == ERR_PASSWORD) PasswordException() else UserException(Txt.get("err_format"))
        form = if (lib.FPDF_GetFormType(doc) == 0) null
        else lib.FPDFDOC_InitFormFillEnvironment(doc, formInfo)?.also { lib.FPDF_SetFormFieldHighlightAlpha(it, 0) }
        bytesRead = 0
    }

    /** Unter Windows legt PDFium den Fehler beim Betriebssystem ab, wo ihn der nächste Aufruf überschreibt; JNA hebt ihn auf. */
    private fun lastError(): Long = if (AppDirs.isWindows) Native.getLastError().toLong() else lib.FPDF_GetLastError().toLong()

    private fun unload() {
        form?.let { lib.FPDFDOC_ExitFormFillEnvironment(it) }
        form = null
        lib.FPDF_CloseDocument(doc)
    }

    /** Seite [index] auf weißem Grund, eingepasst in [maxWidth] × [maxHeight] Bildpunkte; null, wenn sie nicht darstellbar ist. */
    suspend fun render(index: Int, maxWidth: Int, maxHeight: Int): ImageBitmap? = withContext(thread) {
        if (closed) null else runCatching { draw(index, maxWidth, maxHeight) }.onFailure { DebugLog.error("Page ${index + 1} not drawn", it) }.getOrNull()
    }

    private fun draw(index: Int, maxWidth: Int, maxHeight: Int): ImageBitmap? {
        if (bytesRead > RELOAD_AFTER) { // große Scans: Speicher freigeben
            unload()
            try { load() } catch (t: Throwable) { closed = true; channel.close(); throw t }
        }
        val page = lib.FPDF_LoadPage(doc, index) ?: return null
        form?.let { lib.FORM_OnAfterLoadPage(page, it) }
        try {
            val pw = lib.FPDF_GetPageWidthF(page).coerceAtLeast(1f)
            val ph = lib.FPDF_GetPageHeightF(page).coerceAtLeast(1f)
            val scale = minOf(maxWidth / pw, maxHeight / ph)
            val w = (pw * scale).toInt().coerceIn(1, maxWidth)
            val h = (ph * scale).toInt().coerceIn(1, maxHeight)
            Memory(w.toLong() * h * 4).use { mem ->
                val bmp = lib.FPDFBitmap_CreateEx(w, h, BGRX, mem, w * 4) ?: return null
                try {
                    lib.FPDFBitmap_FillRect(bmp, 0, 0, w, h, NativeLong(0xFFFFFFFFL, true))
                    lib.FPDF_RenderPageBitmap(bmp, page, 0, 0, w, h, 0, ANNOTATIONS)
                    form?.let { lib.FPDF_FFLDraw(it, bmp, page, 0, 0, w, h, 0, ANNOTATIONS) }
                } finally {
                    lib.FPDFBitmap_Destroy(bmp)
                }
                val bytes = mem.getByteArray(0, w * h * 4)
                return Image.makeRaster(ImageInfo(w, h, ColorType.BGRA_8888, ColorAlphaType.OPAQUE), bytes, w * 4).use { it.toComposeImageBitmap() }
            }
        } finally {
            form?.let { lib.FORM_OnBeforeClosePage(page, it) }
            lib.FPDF_ClosePage(page)
        }
    }

    /** Gibt die Datei frei; kehrt erst zurück, wenn sie wirklich geschlossen ist. */
    suspend fun close() = withContext(thread + kotlinx.coroutines.NonCancellable) {
        if (closed) return@withContext
        closed = true
        unload()
        channel.close()
    }

    companion object {
        private const val BGRX = 3
        private const val ANNOTATIONS = 1
        private const val ERR_PASSWORD = 4L
        private const val RELOAD_AFTER = 160L * 1024 * 1024
        private val thread = Executors.newSingleThreadExecutor { r -> Thread(null, r, "pdf-render", 16L * 1024 * 1024).apply { isDaemon = true } }.asCoroutineDispatcher()

        /** Der Starter übergibt den Programmordner; in der Entwicklungsumgebung nennt Gradle den Pfad der Bibliothek. */
        private val lib: PdfiumLib by lazy {
            val name = if (AppDirs.isWindows) "pdfium.dll" else "libpdfium.so"
            val path = System.getProperty("pdfextractor.pdfium") ?: File(AppDirs.programDir, "app/$name").path
            Native.load(path, PdfiumLib::class.java).also { it.FPDF_InitLibrary() }
        }

        /** Öffnet [file]. Andere Programme dürfen die Datei weiterhin lesen, ändern und löschen. */
        suspend fun open(file: File): PageRenderer = withContext(thread) {
            val channel = FileChannel.open(file.toPath(), StandardOpenOption.READ)
            try { PageRenderer(channel) } catch (t: Throwable) {
                channel.close()
                throw t
            }
        }
    }
}
