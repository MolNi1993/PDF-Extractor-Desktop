package io.github.pdfextractor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import io.github.pdfextractor.ui.AppTheme
import io.github.pdfextractor.ui.LanguageScreen
import io.github.pdfextractor.ui.MainScreen
import io.github.pdfextractor.ui.Overlay
import io.github.pdfextractor.ui.Pickers
import io.github.pdfextractor.ui.WindowLink
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.jetbrains.skia.EncodedImageFormat
import java.awt.Color
import java.io.File
import kotlin.random.Random

/*
 * Rendert die Oberfläche in typischen Zuständen als PNG – ohne Fenster, direkt aus dem Programmcode.
 * Alle Bilder für die README haben dieselbe Größe (1680 × 1140 px). Das Beispieldokument ist frei erfunden.
 *
 *     ./gradlew screenshots
 */

private const val W = 1120
private const val H = 760
private const val SCALE = 1.5f

private object NoPickers : Pickers {
    override suspend fun file(): File? = null
    override suspend fun folder(title: String, start: File?): File? = null
    override suspend fun save(suggestedName: String): File? = null
}

private fun shoot(target: File, dark: Boolean = false, w: Int = W, h: Int = H, ready: () -> Boolean = { true }, content: @Composable () -> Unit) {
    val scene = ImageComposeScene((w * SCALE).toInt(), (h * SCALE).toInt(), Density(SCALE), coroutineContext = Dispatchers.Unconfined) {
        AppTheme(dark) { Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content() } }
    }
    try {
        var t = 0L
        fun frame() = scene.render(t).also { t += 50_000_000L }
        val deadline = System.currentTimeMillis() + 20_000
        var n = 0
        while (n < 25 || (!ready() && System.currentTimeMillis() < deadline)) { frame().close(); n++; if (!ready()) Thread.sleep(20) }
        repeat(6) { frame().close() }
        target.parentFile.mkdirs()
        frame().use { target.writeBytes(it.encodeToData(EncodedImageFormat.PNG)!!.bytes) }
    } finally {
        scene.close()
    }
}

/** Beispieldokument mit Überschriften, Textzeilen, Diagrammen und Bildern – ohne lesbaren Text, also für jede Sprache passend. */
private fun sample(file: File): File {
    val rnd = Random(7)
    PDDocument().use { d ->
        repeat(24) { n ->
            val page = PDPage(PDRectangle.A4)
            d.addPage(page)
            PDPageContentStream(d, page).use { c ->
                fun bar(x: Float, y: Float, w: Float, h: Float, color: Color) { c.setNonStrokingColor(color); c.addRect(x, y, w, h); c.fill() }
                val accent = listOf(Color(0x1A237E), Color(0x00838F), Color(0xBF4400))[n / 8]
                var y = 740f
                bar(60f, y, if (n % 8 == 0) 330f else 200f + rnd.nextInt(120), if (n % 8 == 0) 30f else 18f, if (n % 8 == 0) accent else Color(0x33363F))
                y -= 46f
                fun lines(k: Int) = repeat(k) { i -> bar(60f, y, if (i == k - 1) 180f + rnd.nextInt(150) else 455f + rnd.nextInt(20), 7f, Color(0xA9ACB8)); y -= 17f }
                lines(5)
                y -= 16f
                when (n % 4) {
                    1 -> { bar(60f, y - 170f, 475f, 170f, Color(0xDCE6F5)); repeat(7) { i -> val h = 30f + rnd.nextInt(110); bar(90f + i * 62f, y - 160f, 36f, h, accent) }; y -= 200f }
                    2 -> { repeat(5) { r -> repeat(4) { k -> bar(60f + k * 119f, y - 22f, 116f, 22f, if (r == 0) accent else if (r % 2 == 0) Color(0xEEF0F6) else Color(0xDDE1EC)) }; y -= 25f }; y -= 22f }
                    3 -> { bar(60f, y - 210f, 475f, 210f, Color(0xB8DDE2)); c.setNonStrokingColor(Color(0x4C9AA3)); c.moveTo(60f, y - 210f); c.lineTo(210f, y - 70f); c.lineTo(300f, y - 150f); c.lineTo(410f, y - 40f); c.lineTo(535f, y - 210f); c.fill(); y -= 240f }
                }
                while (y > 120f) { lines(minOf(6, ((y - 90f) / 17f).toInt())); y -= 14f }
            }
        }
        d.save(file)
    }
    return file
}

private val scope = CoroutineScope(Dispatchers.Default.limitedParallelism(1))
private lateinit var ex: Extractor

private fun main(target: File, job: JobState = JobState.Idle, dark: Boolean = false, overlay: Overlay = Overlay.NONE, w: Int = W, h: Int = H) {
    JobBus.state.value = job
    // Fertig, wenn alle sichtbaren Seiten gezeichnet sind
    var last = -1
    var same = 0
    shoot(target, dark, w, h, ready = {
        val n = ex.images.count
        if (n == last && (n > 0 || ex.source == null)) same++ else same = 0
        last = n
        same > 15
    }) { MainScreen(ex, NoPickers, WindowLink(), if (dark) ThemeMode.DARK else ThemeMode.LIGHT, {}, {}, {}, startWith = overlay) }
    JobBus.state.value = JobState.Idle
}

private fun waitFor(what: () -> Boolean) { val end = System.currentTimeMillis() + 10_000; while (!what()) { check(System.currentTimeMillis() < end) { "timeout" }; Thread.sleep(20) } }

fun main() {
    Prefs.init(File.createTempFile("screens", ".properties"))
    DebugLog.init(File("build/screens-log"))
    val folder = File("/home/user/Documents").takeIf { it.isDirectory || it.mkdirs() } ?: File("/tmp/Documents").apply { mkdirs() }
    val readme = listOf("en", "fr", "de", "ru", "zh", "hi")
    val names = mapOf("de" to "Handbuch", "fr" to "Manuel", "ru" to "Руководство", "zh" to "手册", "hi" to "पुस्तिका", "ar" to "دليل", "ur" to "رہنما", "es" to "Manual", "pt" to "Manual", "bn" to "নির্দেশিকা")
    for (code in AppLanguage.codes) {
        AppLanguage.set(code)
        val dir = if (code in readme) File("docs/images/$code") else File("build/screens/$code")
        val check = File("build/screens/$code")
        val pdf = sample(File(folder, (names[code] ?: "Manual") + ".pdf"))
        ex = Extractor(scope)
        shoot(File(dir, "1_language.png")) { LanguageScreen(code, {}, {}) }
        main(File(dir, "2_start.png"))
        ex.open(listOf(pdf)); waitFor { ex.source != null && !ex.loading }
        ex.toggle(2); ex.toggle(3); ex.toggle(4); ex.toggle(8)
        main(File(dir, "3_pages.png"))
        val now = System.currentTimeMillis()
        main(File(dir, "4_running.png"), JobState.Running(0.62f, Txt.get("step_saving_new"), now - 38_000))
        main(File(dir, "5_delete.png"), overlay = Overlay.DELETE)
        val out = File(folder, Paths.outputBaseName(pdf.name, ex.selected.sorted(), Txt.get("file_pages"), Txt.get("file_extract")) + ".pdf")
        val done = Txt.get("done_message", 4, Txt.iso(out.path)) + "\n" + Txt.get("done_duration", Txt.num("0:02"))
        main(File(dir, "6_finished.png"), JobState.Done(done, out, false), dark = true)
        main(File(check, "settings.png"), overlay = Overlay.SETTINGS)
        main(File(check, "settings_dark.png"), overlay = Overlay.SETTINGS, dark = true)
        main(File(check, "failed.png"), JobState.Failed(Txt.get("err_original_write") + "\n\n" + Txt.get("saved_at", Txt.iso(out.path))))
        main(File(check, "about.png"), overlay = Overlay.ABOUT)
        main(File(check, "logs.png"), overlay = Overlay.LOGS)
        main(File(check, "narrow.png"), w = 480, h = 760)
        main(File(check, "narrow_running.png"), JobState.Running(0.62f, Txt.get("step_saving_new"), now - 38_000), w = 480, h = 560)
        ex.chooseOutDir(File("/home/user/Documents/Exports/2026/School/Handouts"))
        ex.zoom(3)
        main(File(check, "large.png"), w = 900, h = 700)
        ex.zoom(-3); ex.chooseOutDir(null)
        println("$code ok")
        pdf.delete()
    }
    kotlin.system.exitProcess(0)
}
