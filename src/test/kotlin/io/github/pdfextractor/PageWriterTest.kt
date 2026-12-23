package io.github.pdfextractor

import org.apache.pdfbox.cos.COSArray
import org.apache.pdfbox.cos.COSDictionary
import org.apache.pdfbox.cos.COSName
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink
import java.io.File
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Was in Auszug und verkleinertem Original erhalten bleibt – und was nicht mehr darin stecken darf. */
class PageWriterTest {
    @BeforeTest fun init() = TestSupport.init()

    private fun extract(vararg pages: Int): File = TestSupport.export(TestSupport.features(), pages.map { it - 1 }).file
    private fun reduce(vararg pages: Int): File = TestSupport.features().also { TestSupport.export(it, pages.map { p -> p - 1 }, delete = true, out = TestSupport.dir()) }

    private fun outlineTitles(d: PDDocument): List<String> {
        val out = mutableListOf<String>()
        fun walk(n: org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineNode, depth: Int) =
            n.children().forEach { out += "  ".repeat(depth) + it.title; walkChildren(it, depth, out) }
        d.documentCatalog.documentOutline?.let { walk(it, 0) }
        return out
    }
    private fun walkChildren(n: org.apache.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem, depth: Int, out: MutableList<String>) {
        n.children().forEach { out += "  ".repeat(depth + 1) + it.title; walkChildren(it, depth + 1, out) }
    }

    @Test fun inheritedFontsAndSizesSurvive() {
        val f = extract(2, 3, 9)
        assertContains(TestSupport.text(f, 1), "MARK-02")
        assertContains(TestSupport.text(f, 2), "MARK-03")
        PDDocument.load(f).use { d ->
            assertEquals(420f, d.getPage(0).mediaBox.width)
            assertEquals(90, d.getPage(2).rotation) // geerbte Drehung der dritten Gruppe
            assertNotNull(d.getPage(0).resources.getFont(COSName.getPDFName("F1")))
        }
    }

    @Test fun removedPagesAreReallyGone() {
        assertEquals(listOf(2, 3), TestSupport.marks(extract(2, 3)))
        val reduced = reduce(3, 9)
        assertEquals((1..12).filter { it != 3 && it != 9 }, TestSupport.marks(reduced))
        val raw = TestSupport.rawContent(reduced)
        for (gone in listOf("FIELD-ON-9", "Value 3", "ALT-03", "ALT-09")) assertFalse(gone in raw, gone)
        assertContains(raw, "ALT-04")
    }

    @Test fun linksWorkInsideTheResultAndNeverLeadOutside() {
        PDDocument.load(extract(2, 3, 10)).use { d ->
            val links = d.getPage(0).annotations.filterIsInstance<PDAnnotationLink>()
            assertEquals(3, links.size)
            assertEquals(1, (links[0].destination as org.apache.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination).retrievePageNumber())
            assertNull(links[1].action)                                              // zeigte auf Seite 9
            assertEquals("https://example.org/", (links[2].action as org.apache.pdfbox.pdmodel.interactive.action.PDActionURI).uri)
            val named = Cos.namedDests(d)
            assertEquals(setOf("chapter-10", "chapter-3"), named.keys)
            assertEquals(d.getPage(2).cosObject, Cos.dict(Cos.array(named["chapter-10"])!!.get(0)))
        }
    }

    @Test fun outlineKeepsMatchingEntries() {
        PDDocument.load(extract(1, 2, 7)).use { assertEquals(listOf("Part 1", "  Page 1", "  Page 2", "Page 7"), outlineTitles(it)) }
        PDDocument.load(reduce(1, 2, 3, 4)).use { assertEquals(listOf("Part 2", "  Page 5", "  Page 6", "  Page 7", "  Page 8", "Part 3", "  Page 9", "  Page 10", "  Page 11", "  Page 12"), outlineTitles(it)) }
        PDDocument.load(extract(6)).use { assertEquals(listOf("Page 6"), outlineTitles(it)) }
    }

    @Test fun formFieldsFollowTheirPages() {
        PDDocument.load(extract(3)).use { d ->
            val form = d.documentCatalog.acroForm!!
            assertEquals(listOf("name", "both"), form.fields.map { it.fullyQualifiedName })
            assertEquals(1, form.getField("both").widgets.size)
            assertEquals("Value 3", form.getField("name").valueAsString)
        }
        PDDocument.load(reduce(3)).use { d -> assertEquals(listOf("secret", "both"), d.documentCatalog.acroForm!!.fields.map { it.fullyQualifiedName }) }
    }

    @Test fun attachmentsStayInTheOriginalOnly() {
        assertFalse("ATTACHMENT-CONTENT" in TestSupport.rawContent(extract(1)))
        assertContains(TestSupport.rawContent(reduce(1)), "ATTACHMENT-CONTENT")
    }

    @Test fun pageLabelsAndMetadataSurvive() {
        PDDocument.load(extract(3, 4, 5, 9)).use { d ->
            assertEquals(listOf("iii", "iv", "1", "5"), d.documentCatalog.pageLabels.labelsByPageIndices.toList())
            assertEquals("Feature test", d.documentInformation.title)
        }
    }

    @Test fun startPageOnRemovedPageIsDropped() {
        PDDocument.load(reduce(9)).use { assertNull(it.documentCatalog.openAction) }
        PDDocument.load(reduce(1)).use { assertNotNull(it.documentCatalog.openAction) }
    }

    @Test fun tagsStayConsistent() {
        for (f in listOf(extract(2, 5), reduce(1, 3, 4, 6, 7, 8, 9, 10, 11, 12))) PDDocument.load(f).use { d ->
            val root = Cos.dict(d.documentCatalog.cosObject.getItem(COSName.STRUCT_TREE_ROOT))!!
            val sections = Cos.array(Cos.dict(root.getItem(COSName.K))!!.getItem(COSName.K))!!
            assertEquals(2, sections.size())
            val nums = Cos.array(Cos.dict(root.getItem(TestSupport.name("ParentTree")))!!.getItem(TestSupport.name("Nums")))!!
            assertEquals(listOf(1, 4), (0 until nums.size() step 2).map { nums.getInt(it) })
            d.pages.forEachIndexed { i, p ->
                val para = Cos.dict((Cos.deref(nums.get(2 * i + 1)) as COSArray).get(0))!!
                assertEquals(p.cosObject, Cos.dict(para.getItem(TestSupport.name("Pg"))))
                assertEquals(nums.getInt(2 * i), p.structParents)
            }
            assertEquals(4, Cos.array(Cos.dict(root.getItem(TestSupport.name("IDTree")))!!.getItem(COSName.NAMES))!!.size())
        }
    }

    /** Alle Seiten teilen sich eine Bilderliste; jede zeichnet nur ihr eigenes Bild (Seite 2 über eine Form ohne eigene Liste). */
    @Test fun imagesOfRemovedPagesAreDropped() {
        val f = File(TestSupport.dir(), "Shared.pdf")
        PDDocument().use { d ->
            fun stream(text: String, form: Boolean = true) = d.document.createCOSStream().apply {
                if (form) { setItem(COSName.TYPE, COSName.XOBJECT); setItem(COSName.SUBTYPE, COSName.FORM); setItem(COSName.BBOX, org.apache.pdfbox.pdmodel.common.PDRectangle.A4) }
                createOutputStream().use { it.write(text.toByteArray()) }
            }
            val objects = COSDictionary()
            for (i in 1..3) objects.setItem("X$i", stream("% IMAGE-$i").apply { setItem(COSName.RESOURCES, COSDictionary()) })
            objects.setItem("Lazy", stream("/X2 Do"))
            val res = COSDictionary().apply { setItem(COSName.XOBJECT, objects) }
            for (c in listOf("q /X1 Do Q", "/Lazy Do", "/X3 Do")) d.addPage(org.apache.pdfbox.pdmodel.PDPage().apply {
                cosObject.setItem(COSName.RESOURCES, res); cosObject.setItem(COSName.CONTENTS, stream(c, form = false))
            })
            d.save(f)
        }
        fun images(file: File) = Regex("IMAGE-\\d").findAll(TestSupport.rawContent(file)).map { it.value }.toSortedSet().toList()
        assertEquals(listOf("IMAGE-1"), images(TestSupport.export(f, listOf(0)).file))
        assertEquals(listOf("IMAGE-1", "IMAGE-3"), images(TestSupport.export(f, listOf(0, 2)).file))
        assertContains(images(TestSupport.export(f, listOf(1)).file), "IMAGE-2") // im Zweifel bleibt alles erhalten
    }

    @Test fun pageUsedTwiceIsKept() {
        val f = File(TestSupport.dir(), "Twice.pdf")
        PDDocument.load(TestSupport.features()).use { d ->
            val kids = COSArray()
            val pages = d.pages.map { it.cosObject }.take(3)
            (pages + pages[0]).forEach { kids.add(it) }
            val root = COSDictionary().apply { setItem(COSName.TYPE, COSName.PAGES); setItem(COSName.KIDS, kids); setInt(COSName.COUNT, 4); setItem(COSName.MEDIA_BOX, org.apache.pdfbox.pdmodel.common.PDRectangle.A4) }
            root.setItem(COSName.RESOURCES, d.getPage(0).resources)
            pages.forEach { it.setItem(COSName.PARENT, root) }
            d.documentCatalog.cosObject.setItem(COSName.PAGES, root)
            d.save(f)
        }
        val r = TestSupport.export(f, listOf(0), delete = true)
        PDDocument.load(f).use { assertEquals(3, it.numberOfPages) }
        assertContains(TestSupport.text(f, 3), "MARK-01")
        assertContains(TestSupport.text(r.file), "MARK-01")
    }
}
