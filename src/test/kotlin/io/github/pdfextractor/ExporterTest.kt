package io.github.pdfextractor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.encryption.AccessPermission
import org.apache.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExporterTest {
    @BeforeTest fun init() = TestSupport.init("de")

    private fun leftovers(dir: File) = dir.list()!!.filter { it.endsWith(".tmp") }

    @Test fun extractKeepsOnlySelectedPagesInOrder() {
        val src = TestSupport.numbered(20)
        val before = src.readBytes()
        val progress = ArrayList<Float>()
        val r = Exporter.run(ExportRequest(TestSupport.source(src), listOf(14, 2, 3, 4, 9), false, null), { f, _ -> progress += f }, { false })
        assertEquals(listOf(2, 3, 4, 9, 14), TestSupport.widths(r.file))
        assertEquals("Numbered_Seiten_3-5_10_15.pdf", r.file.name)
        assertEquals(src.parentFile, r.file.parentFile)
        assertEquals(1f, progress.last())
        assertTrue(progress.zipWithNext().all { it.first <= it.second })
        assertContentEquals(before, src.readBytes())
        assertTrue(leftovers(src.parentFile).isEmpty())
    }

    @Test fun exportAndDelete() {
        val src = TestSupport.numbered(10)
        val out = TestSupport.dir()
        var released = false
        val r = Exporter.run(ExportRequest(TestSupport.source(src), listOf(0, 5, 9), true, out), { _, _ -> }, { false }, { released = true })
        assertEquals(listOf(1, 2, 3, 4, 6, 7, 8), TestSupport.widths(src))
        assertEquals(listOf(0, 5, 9), TestSupport.widths(r.file))
        assertEquals(out, r.file.parentFile)
        assertTrue(released)
        assertTrue(leftovers(src.parentFile).isEmpty() && leftovers(out).isEmpty())
    }

    @Test fun existingFilesAreNeverOverwritten() {
        val src = TestSupport.numbered(3)
        assertEquals("Numbered_Seiten_1.pdf", TestSupport.export(src, listOf(0)).file.name)
        assertEquals("Numbered_Seiten_1 (1).pdf", TestSupport.export(src, listOf(0)).file.name)
        assertEquals("Numbered_Seiten_1 (2).pdf", TestSupport.export(src, listOf(0)).file.name)
    }

    @Test fun cannotRemoveAllPages() {
        val src = TestSupport.numbered(3)
        val e = assertFailsWith<UserException> { TestSupport.export(src, listOf(0, 1, 2), delete = true) }
        assertEquals(Txt.get("err_delete_all"), e.message)
        assertEquals(3, TestSupport.widths(src).size)
    }

    @Test fun cancelLeavesNothingBehind() {
        val src = TestSupport.numbered(8)
        val before = src.readBytes()
        // Abbruch an jeder möglichen Stelle
        var checks = 0
        while (true) {
            var n = 0
            val req = ExportRequest(TestSupport.source(src), listOf(0, 1), true, null)
            val done = try { Exporter.run(req, { _, _ -> }, { n++ == checks }); true } catch (e: CancelledException) { false }
            if (done) break
            assertEquals(listOf("Numbered.pdf"), src.parentFile.list()!!.toList())
            assertContentEquals(before, src.readBytes())
            checks++
        }
        assertTrue(checks >= 4)
    }

    @Test fun changedFileIsNotTouched() {
        val src = TestSupport.numbered(8)
        val doc = TestSupport.source(src)
        TestSupport.numbered(6, src)
        src.setLastModified(doc.stamp.modified + 5_000)
        val before = src.readBytes()
        assertFailsWith<SourceChangedException> { Exporter.run(ExportRequest(doc, listOf(1), true, null), { _, _ -> }, { false }) }
        assertContentEquals(before, src.readBytes())
    }

    @Test fun missingOutputFolder() {
        val src = TestSupport.numbered(3)
        val e = assertFailsWith<UserException> { TestSupport.export(src, listOf(0), out = File(src.parentFile, "fehlt")) }
        assertTrue(e.message!!.startsWith(Txt.get("err_output_unavailable")))
    }

    private fun protect(f: File, owner: String, user: String): File = File(f.parentFile, "Protected.pdf").also { t ->
        PDDocument.load(f).use { d -> d.protect(StandardProtectionPolicy(owner, user, AccessPermission().apply { setCanPrint(false) }).apply { encryptionKeyLength = 128 }); d.save(t) }
    }

    @Test fun passwordProtectedFileIsReported() {
        val f = protect(TestSupport.numbered(3), "owner", "user")
        assertFailsWith<PasswordException> { runBlocking { PageRenderer.open(f) } }
        assertFailsWith<PasswordException> { Exporter.run(ExportRequest(SourceDoc(f, 3, FileStamp.of(f)), listOf(0), false, null), { _, _ -> }, { false }) }
    }

    @Test fun permissionsOnlyFileWorks() {
        val f = protect(TestSupport.features(), "owner", "")
        val r = TestSupport.export(f, listOf(1, 2), delete = true)
        assertEquals(listOf(2, 3), TestSupport.marks(r.file))
        assertEquals(10, TestSupport.source(f).pageCount)
    }

    @Test fun linksAndPermissionsOfTheOriginalSurvive() {
        if (AppDirs.isWindows) return
        val src = TestSupport.numbered(5)
        val perms = PosixFilePermissions.fromString("rw-rw----")
        Files.setPosixFilePermissions(src.toPath(), perms)
        val link = File(TestSupport.dir(), "Verweis.pdf")
        Files.createSymbolicLink(link.toPath(), src.toPath())
        val r = TestSupport.export(link, listOf(0), delete = true)
        assertEquals("Verweis_Seiten_1.pdf", r.file.name)
        assertEquals(link.parentFile, r.file.parentFile)
        assertTrue(Files.isSymbolicLink(link.toPath()))
        assertEquals(listOf(1, 2, 3, 4), TestSupport.widths(src))
        assertEquals(perms, Files.getPosixFilePermissions(src.toPath()))
    }

    /** Windows ersetzt keine Datei, die ein anderes Programm geöffnet hält. */
    @Test fun lockedOriginalIsReported() {
        if (!AppDirs.isWindows) return
        val src = TestSupport.numbered(6)
        val before = src.readBytes()
        val e = java.io.RandomAccessFile(src, "r").use { assertFailsWith<UserException> { TestSupport.export(src, listOf(1), delete = true) } }
        assertTrue(e.message!!.startsWith(Txt.get("err_original_write")))
        assertContentEquals(before, src.readBytes())
        assertEquals(listOf(1), TestSupport.widths(File(src.parentFile, "Numbered_Seiten_2.pdf")))
        // Reste werden hier nicht geprüft: Wine gibt die vorläufige Datei nach dem Fehlschlag erst beim Beenden frei
    }

    @Test fun rendererDrawsPagesAndReleasesTheFile() = runBlocking {
        val f = TestSupport.features()
        val r = PageRenderer.open(f)
        assertEquals(12, r.pageCount)
        val a = r.render(0, 210, 300)!!
        assertTrue(a.width in 200..210 && a.height in 290..300, "${a.width}×${a.height}")
        val wide = r.render(8, 210, 300)!! // gedreht: Querformat
        assertTrue(wide.width > wide.height)
        val px = IntArray(a.width * a.height).also { a.readPixels(it) }
        assertTrue(px.count { it and 0xFFFFFF < 0x404040 } > 100, "page is empty")
        assertEquals(0xFFFFFF, px[0] and 0xFFFFFF)
        // Seite 3 trägt ausgefüllte Formularfelder mit blauem Rand
        val form = r.render(2, 420, 600)!!
        val fp = IntArray(form.width * form.height).also { form.readPixels(it) }
        assertTrue(fp.count { (it and 0xFF) > 200 && (it shr 16 and 0xFF) < 60 } > 200, "form fields not drawn")
        r.close()
        assertNull(r.render(0, 100, 100))
        assertTrue(f.delete())
        assertFailsWith<UserException> { PageRenderer.open(File(f.parentFile, "x.pdf").apply { writeText("no pdf") }) }
        Unit
    }

    /** Der ganze Ablauf, wie ihn das Fenster steuert. */
    @Test fun controllerFlow() = runBlocking {
        JobBus.state.value = JobState.Idle
        val ex = Extractor(CoroutineScope(coroutineContext + Dispatchers.Default.limitedParallelism(1)))
        suspend fun waitFor(what: () -> Boolean) { repeat(200) { if (what()) return; delay(25) }; error("timeout: ${ex.message} ${JobBus.state.value}") }
        suspend fun finish(): JobState { waitFor { JobBus.state.value !is JobState.Running }; val s = JobBus.state.value; ex.onJobEnded(s); JobBus.state.value = JobState.Idle; return s }
        val src = TestSupport.numbered(12)
        ex.open(listOf(src, TestSupport.numbered(2)))
        waitFor { ex.source != null && !ex.loading }
        assertEquals(12, ex.source!!.pageCount)
        assertTrue(ex.message!!.contains("Numbered.pdf"))
        ex.message = null
        assertFalse(ex.canExport)
        ex.toggle(2); ex.selectRangeTo(5); ex.toggle(3)
        assertEquals(setOf(2, 4, 5), ex.selected)
        ex.invertSelection(); assertEquals(9, ex.selected.size)
        ex.clearSelection(); ex.selectRangeTo(7); assertEquals(setOf(7), ex.selected)
        ex.toggle(8)
        ex.export(true)
        assertTrue(finish() is JobState.Done)
        waitFor { ex.source?.pageCount == 10 && !ex.loading }
        assertTrue(ex.selected.isEmpty())
        // Datei wird von außen geändert: Meldung und neu laden statt falsche Seiten zu löschen
        ex.toggle(0)
        TestSupport.numbered(4, src); src.setLastModified(System.currentTimeMillis() + 10_000)
        ex.export(true)
        assertEquals(Txt.get("err_changed"), (finish() as JobState.Failed).message)
        waitFor { ex.source?.pageCount == 4 && !ex.loading }
        assertTrue(ex.selected.isEmpty())
        // Unlesbare Datei: die bisherige bleibt geöffnet
        ex.open(listOf(File(src.parentFile, "kaputt.pdf").apply { writeText("x") }))
        waitFor { ex.message != null && !ex.loading }
        assertEquals(4, ex.source!!.pageCount)
        ex.reset()
        waitFor { ex.source == null }
    }
}
