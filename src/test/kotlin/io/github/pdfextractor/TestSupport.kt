package io.github.pdfextractor

import org.apache.pdfbox.cos.COSArray
import org.apache.pdfbox.cos.COSBase
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.cos.COSStream
import org.apache.pdfbox.cos.COSString
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.text.PDFTextStripper
import java.io.File
import java.nio.file.Files
import java.util.Collections
import java.util.IdentityHashMap

object TestSupport {
    fun init(lang: String = "en") {
        Prefs.init(File.createTempFile("prefs", ".properties"))
        AppLanguage.set(lang)
        DebugLog.init(File(AppDirs.temp, "test-logs"))
    }

    fun dir(): File = Files.createTempDirectory("pdfex test ä").toFile()

    /** Das künstliche PDF aus tools/make_test_pdf.py. */
    fun features(dir: File = dir(), name: String = "Features.pdf"): File =
        File(dir, name).also { f -> TestSupport::class.java.getResourceAsStream("/Features.pdf")!!.use { i -> f.outputStream().use { i.copyTo(it) } } }

    /** PDF, dessen Seite i die Breite 100+i hat (so ist jede Seite erkennbar). */
    fun numbered(n: Int, file: File = File(dir(), "Numbered.pdf")): File {
        PDDocument().use { d -> repeat(n) { d.addPage(PDPage(PDRectangle(100f + it, 200f))) }; d.save(file) }
        return file
    }

    fun widths(f: File): List<Int> = PDDocument.load(f).use { d -> d.pages.map { it.mediaBox.width.toInt() - 100 } }

    fun source(f: File) = SourceDoc(f, PDDocument.load(f).use { it.numberOfPages }, FileStamp.of(f))

    fun export(f: File, pages: List<Int>, delete: Boolean = false, out: File? = null) =
        Exporter.run(ExportRequest(source(f), pages, delete, out), { _, _ -> }, { false })

    fun text(f: File, page: Int? = null): String = PDDocument.load(f).use { d ->
        PDFTextStripper().apply { if (page != null) { startPage = page; endPage = page } }.getText(d)
    }

    /** Alles, was in der Datei steckt – auch Objekte, die in keinem Programm sichtbar sind. */
    fun rawContent(f: File): String = PDDocument.load(f).use { d ->
        val out = StringBuilder()
        val seen = Collections.newSetFromMap(IdentityHashMap<COSBase, Boolean>())
        val stack = ArrayDeque<COSBase>()
        d.document.objects.forEach { stack.addLast(it) }
        stack.addLast(d.document.trailer)
        while (stack.isNotEmpty()) {
            val o = Cos.deref(stack.removeLast()) ?: continue
            if (!seen.add(o)) continue
            when (o) {
                is COSString -> out.append(o.string).append('\n')
                is COSDictionary -> {
                    if (o is COSStream) out.append(o.createInputStream().use { it.readBytes().toString(Charsets.ISO_8859_1) }).append('\n')
                    o.keySet().forEach { k -> o.getItem(k)?.let { stack.addLast(it) } }
                }
                is COSArray -> for (i in 0 until o.size()) o.get(i)?.let { stack.addLast(it) }
                else -> {}
            }
        }
        out.toString()
    }

    fun marks(f: File): List<Int> = Regex("MARK-(\\d\\d)").findAll(rawContent(f)).map { it.groupValues[1].toInt() }.distinct().sorted().toList()

    fun name(s: String): COSName = COSName.getPDFName(s)
}
