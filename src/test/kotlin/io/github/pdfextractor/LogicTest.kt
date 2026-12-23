package io.github.pdfextractor

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LogicTest {
    private val h = 3_600_000L
    private val min = 60_000L

    @Test fun timeFormat() {
        assertEquals("0:00", TimeFmt.format(0))
        assertEquals("1:15", TimeFmt.format(75_000))
        assertEquals("1:02:05", TimeFmt.format(3_725_000))
    }

    @Test fun remainingTime() {
        assertNull(TimeFmt.remaining(0.005f, 10_000))
        assertNull(TimeFmt.remaining(0.5f, 500))
        assertEquals(30_000L, TimeFmt.remaining(0.25f, 10_000))
        assertEquals(0L, TimeFmt.remaining(1f, 10_000))
    }

    @Test fun rangeLabelAndNames() {
        assertEquals("3-5,9", Paths.rangeLabel(listOf(2, 3, 4, 8)))
        assertEquals("1", Paths.rangeLabel(listOf(0)))
        assertEquals("1-3,5-6,10", Paths.rangeLabel(listOf(9, 0, 1, 2, 4, 5)))
        assertEquals("Buch_Seiten_3-5_9", Paths.outputBaseName("Buch.pdf", listOf(2, 3, 4, 8), "Seiten", "Auszug"))
        assertEquals("Book_pages_3-5_9", Paths.outputBaseName("Book.PDF", listOf(2, 3, 4, 8)))
        assertEquals("Buch_Auszug_50_Seiten", Paths.outputBaseName("Buch.pdf", (0 until 100 step 2).toList(), "Seiten", "Auszug"))
        assertEquals("a_b_c", Paths.sanitize("a/b:c"))
    }

    @Test fun longNamesFitTheFileSystem() {
        val name = Paths.outputBaseName("हिन्दी दस्तावेज़ ".repeat(20) + ".pdf", listOf(0, 1), "पेज", "अंश")
        assertTrue(("$name (99).pdf").toByteArray().size <= 255)
        assertTrue(name.endsWith("_पेज_1-2"))
        assertEquals(60, Paths.outputBaseName("x".repeat(300) + ".pdf", listOf(0), room = 60).length)
    }

    @Test fun freeNames() {
        assertEquals(listOf("x.pdf", "x (1).pdf", "x (2).pdf"), Paths.candidates(File("d"), "x").take(3).map { it.name }.toList())
    }

    @Test fun logRules() {
        fun active(now: Long, start: Long, permanent: Boolean = false, manual: Boolean = false, minutes: Int = 1) =
            LogPolicy.status(now, 1L, start, minutes, permanent, manual).active
        assertTrue(active(23 * h, 23 * h - 10 * min))
        assertFalse(active(25 * h, 25 * h - 2 * min))
        assertTrue(active(100 * h + 30_000, 100 * h))
        assertFalse(active(100 * h + 61_000, 100 * h))
        assertTrue(active(100 * h + 9 * min, 100 * h, minutes = 10))
        assertFalse(active(100 * h + 1, 100 * h, minutes = 0))
        assertTrue(active(105 * h, 100 * h, permanent = true))
        assertTrue(active(105 * h, 100 * h, manual = true))
    }

    @Test fun allLanguagesAreComplete() {
        TestSupport.init()
        val reference = keys("en")
        for (c in AppLanguage.codes) {
            assertEquals(reference, keys(c), c)
            AppLanguage.set(c)
            assertFalse(Txt.get("done_message", 3, "x").startsWith("#"), c)
        }
    }

    private fun keys(code: String) = java.util.Properties().apply {
        LogicTest::class.java.getResourceAsStream("/i18n/$code.properties")!!.reader().use { load(it) }
    }.keys.map { it.toString() }.toSortedSet()
}
