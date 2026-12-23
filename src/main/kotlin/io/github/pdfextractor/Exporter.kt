package io.github.pdfextractor

import com.sun.jna.NativeLibrary
import com.sun.jna.WString
import org.apache.pdfbox.pdmodel.encryption.InvalidPasswordException
import java.io.BufferedOutputStream
import java.io.File
import java.io.FilterOutputStream
import java.io.OutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.PosixFileAttributeView

/**
 * Ablauf eines Exports. Zuerst entstehen alle neuen Dateien vollständig unter vorläufigen Namen und werden geprüft; erst
 * danach bekommt der Auszug seinen Namen und das Original wird ersetzt. Ein Abbruch oder Fehler davor hinterlässt nichts.
 */
object Exporter {
    private const val TEMP_PREFIX = ".pdf-extractor-"

    /** @param beforeReplace gibt die Eingabe-PDF frei (Windows ersetzt keine geöffneten Dateien) */
    fun run(req: ExportRequest, progress: (Float, String) -> Unit, cancelled: () -> Boolean, beforeReplace: () -> Unit = {}): ExportResult {
        val src = req.source
        val pages = req.pages0.distinct().sorted()
        val total = src.pageCount
        DebugLog.section("Export")
        DebugLog.line("Source: ${src.file.path} (${src.stamp.size} bytes, $total pages)")
        DebugLog.line("Pages: ${pages.size} [${Paths.rangeLabel(pages)}], delete from original: ${req.deleteAfter}")
        progress(0f, Txt.get("step_reading"))
        require(pages.isNotEmpty() && pages.first() >= 0 && pages.last() < total) { "invalid page selection" }

        if (!src.file.isFile || !src.file.canRead()) throw UserException(Txt.get("err_input_unreadable"))
        if (FileStamp.of(src.file) != src.stamp) throw SourceChangedException()
        if (req.deleteAfter && pages.size >= total) throw UserException(Txt.get("err_delete_all"))
        val outDir = req.outDir ?: src.file.absoluteFile.parentFile
        if (!outDir.isDirectory) throw UserException(Txt.get("err_output_unavailable") + "\n" + Txt.iso(outDir.path))
        // Verknüpfungen auflösen, damit das Original selbst ersetzt wird und nicht nur die Verknüpfung
        val original = src.file.toPath().toRealPath()
        if (req.deleteAfter && !Files.isWritable(original)) throw UserException(Txt.get("err_original_readonly"))

        val selected = pages.toHashSet()
        val writer = PageWriter(original.toFile(), AppDirs.temp)
        val temps = ArrayList<Path>()
        val share = if (req.deleteAfter) 0.47f else 0.95f
        fun step(dir: Path, from: Float, text: String, count: Int, attachments: Boolean, keep: (Int) -> Boolean): Path {
            progress(from, text)
            val tmp = createTemp(dir).also { temps.add(it) }
            val estimate = (src.stamp.size.toDouble() * count / total).coerceAtLeast(50_000.0)
            CountingStream(BufferedOutputStream(Files.newOutputStream(tmp), 256 * 1024), cancelled) { written ->
                progress(from + share * (0.1 + 0.85 * (written / estimate).coerceAtMost(1.0)).toFloat(), text)
            }.use { writer.write(total, it, attachments, cancelled, keep) }
            val n = writer.pageCount(tmp.toFile())
            if (n != count) throw UserException(Txt.get("err_check_failed", n, count))
            DebugLog.line("  Checked: $n pages, ${Files.size(tmp)} bytes")
            return tmp
        }
        try {
            val extract = step(outDir.toPath(), 0f, Txt.get("step_saving_new"), pages.size, attachments = false) { it in selected }
            val reduced = if (!req.deleteAfter) null
            else step(original.parent, share, Txt.get("step_saving_original"), total - pages.size, attachments = true) { it !in selected }
            if (cancelled()) throw CancelledException()

            if (FileStamp.of(src.file) != src.stamp) throw SourceChangedException()

            // Ab hier nur noch Umbenennen – das lässt sich nicht mehr abbrechen und dauert nur einen Augenblick
            if (reduced != null) {
                progress(0.96f, Txt.get("step_replace_original"))
                beforeReplace()
            }
            val base = Paths.outputBaseName(src.name, pages, Txt.get("file_pages"), Txt.get("file_extract"), Paths.room(outDir))
            val target = moveToFreeName(extract, outDir, base)
            DebugLog.line("Saved: ${target.path}")
            if (reduced != null) {
                try { replace(original, reduced) } catch (e: Exception) {
                    DebugLog.error("Original could not be replaced", e)
                    throw UserException(Txt.get("err_original_write") + "\n\n" + Txt.get("saved_at", Txt.iso(target.path)), e)
                }
                DebugLog.line("Original replaced, now ${total - pages.size} pages")
            }
            progress(1f, Txt.get("done"))
            return ExportResult(target, pages.size, req.deleteAfter)
        } catch (e: InvalidPasswordException) {
            throw PasswordException()
        } finally {
            temps.forEach { runCatching { Files.deleteIfExists(it) } }
        }
    }

    /** Vorläufige Datei im Zielordner, damit das Umbenennen am Ende auf demselben Laufwerk geschieht. */
    private fun createTemp(dir: Path): Path = try {
        // Reste eines abgestürzten Laufs (älter als ein Tag) entfernen
        runCatching {
            Files.newDirectoryStream(dir, "$TEMP_PREFIX*.tmp").use { old ->
                old.filter { Files.getLastModifiedTime(it).toMillis() < System.currentTimeMillis() - 86_400_000L }.forEach { Files.deleteIfExists(it) }
            }
        }
        val name = generateSequence(System.nanoTime()) { it + 1 }.map { dir.resolve("$TEMP_PREFIX${it.toString(36)}.tmp") }.first { !Files.exists(it) }
        Files.createFile(name)
    } catch (e: java.nio.file.FileSystemException) {
        DebugLog.error("No write access to $dir", e)
        throw UserException(Txt.get("err_no_write_in", Txt.iso(dir.toString())), e)
    }

    private fun moveToFreeName(tmp: Path, dir: File, base: String): File {
        for (f in Paths.candidates(dir, base)) {
            if (f.exists()) continue
            try { Files.move(tmp, f.toPath()); return f } catch (e: FileAlreadyExistsException) { continue }
        }
        error("no free file name")
    }

    /** Ersetzt [original] in einem Schritt durch [reduced]; Zugriffsrechte und Besitzer bleiben. */
    internal fun replace(original: Path, reduced: Path) {
        if (AppDirs.isWindows) {
            // ReplaceFile behält Berechtigungen, Erstellungsdatum und Attribute der ersetzten Datei
            val ok = runCatching {
                NativeLibrary.getInstance("kernel32").getFunction("ReplaceFileW").invokeInt(
                    arrayOf(WString(longPath(original)), WString(longPath(reduced)), null, 2 /* REPLACEFILE_IGNORE_MERGE_ERRORS */, null, null)
                ) != 0
            }.getOrDefault(false)
            if (ok) return
            DebugLog.line("ReplaceFile not possible, moving the file instead")
        } else runCatching {
            val old = Files.getFileAttributeView(original, PosixFileAttributeView::class.java).readAttributes()
            val new = Files.getFileAttributeView(reduced, PosixFileAttributeView::class.java)
            runCatching { new.setGroup(old.group()) }
            runCatching { new.owner = old.owner() }
            new.setPermissions(old.permissions())
        }
        try { Files.move(reduced, original, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
        catch (e: AtomicMoveNotSupportedException) { Files.move(reduced, original, StandardCopyOption.REPLACE_EXISTING) }
    }

    private fun longPath(p: Path): String = p.toAbsolutePath().toString().let {
        when { it.length < 240 || it.startsWith("\\\\?\\") -> it; it.startsWith("\\\\") -> "\\\\?\\UNC\\" + it.drop(2); else -> "\\\\?\\$it" }
    }

    /** Zählt die geschriebenen Bytes für den Fortschritt und beendet das Schreiben bei Abbruch. */
    private class CountingStream(out: OutputStream, val cancelled: () -> Boolean, val onWrite: (Long) -> Unit) : FilterOutputStream(out) {
        private var count = 0L
        private var reported = 0L
        override fun write(b: Int) { out.write(b); bump(1) }
        override fun write(b: ByteArray, off: Int, len: Int) { out.write(b, off, len); bump(len) }
        private fun bump(n: Int) {
            count += n
            if (count - reported < 64 * 1024) return
            reported = count
            if (cancelled()) throw CancelledException()
            onWrite(count)
        }
    }
}
