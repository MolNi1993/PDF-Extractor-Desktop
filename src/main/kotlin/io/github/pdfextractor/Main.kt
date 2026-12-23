package io.github.pdfextractor

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.LocalWindowExceptionHandlerFactory
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowExceptionHandler
import androidx.compose.ui.window.WindowExceptionHandlerFactory
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import androidx.compose.ui.window.application
import io.github.pdfextractor.ui.AppTheme
import io.github.pdfextractor.ui.LanguageScreen
import io.github.pdfextractor.ui.MainScreen
import io.github.pdfextractor.ui.NativePickers
import io.github.pdfextractor.ui.WindowLink
import io.github.pdfextractor.ui.isDark
import kotlinx.coroutines.delay
import java.awt.Dimension
import java.awt.Frame
import java.awt.GraphicsEnvironment
import java.awt.Window
import java.io.File
import java.security.Security
import javax.imageio.ImageIO
import javax.swing.UIManager
import kotlin.system.exitProcess

fun main(args: Array<String>) {
    if (args.any { it == "--version" }) { println("${AppInfo.NAME} ${AppInfo.version}"); return }
    val paths = args.filterNot { it.startsWith("--") }.map(::File)
    if (!SingleInstance.acquire()) { SingleInstance.handOver(paths); return }

    prepareJava()
    Prefs.init()
    AppLanguage.install()
    DebugLog.init()
    Thread.setDefaultUncaughtExceptionHandler { t, e -> DebugLog.crash(t.name, e) }
    NativePickers.init()
    // Nur für den Ersatzdialog auf Linux-Systemen ohne xdg-desktop-portal
    if (!AppDirs.isWindows) runCatching { UIManager.setLookAndFeel("com.sun.java.swing.plaf.gtk.GTKLookAndFeel") }
    AppDirs.cleanTemp()
    runWindow(paths)
}

private fun prepareJava() {
    ImageIO.setUseCache(false) // keine Zwischendateien für die paar Symbole
    // Windows: Zufallszahlen vom Betriebssystem. Javas eigener Generator fragt sonst beim ersten Gebrauch alle
    // Netzwerkadapter ab, was mit vielen VPN- oder virtuellen Adaptern Sekunden dauert.
    if (AppDirs.isWindows) Security.getProvider("SunMSCAPI")?.let {
        Security.removeProvider(it.name)
        Security.insertProviderAt(it, 1)
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private fun runWindow(firstFiles: List<File>) = application {
    val icon = remember {
        listOf(16, 32, 48, 64, 128, 256).map { ImageIO.read(Prefs::class.java.getResource("/icon/icon-$it.png")) }
    }
    val windowState = remember { WindowMemory.restore() }
    val run by JobBus.state.collectAsState()
    val link = remember { WindowLink() }
    val scope = rememberCoroutineScope()
    val extractor = remember { Extractor(scope) } // überdauert den Wechsel der Sprache
    var theme by remember { mutableStateOf(Prefs.theme) }
    val dark = isDark(theme)

    fun exit(window: Window) {
        DebugLog.line("Program closed")
        WindowMemory.save(windowState)
        window.isVisible = false
        DebugLog.close()
        exitProcess(0)
    }

    Window(
        onCloseRequest = { link.requestExit() },
        state = windowState,
        title = (run as? JobState.Running)?.let { "${(it.fraction * 100).toInt()} % – ${AppInfo.NAME}" } ?: AppInfo.NAME,
        icon = remember { BitmapPainter(icon.last().toComposeImageBitmap()) },
        onPreviewKeyEvent = { e ->
            e.type == KeyEventType.KeyDown && e.isCtrlPressed && link.onShortcut(e.key, e.isShiftPressed)
        }
    ) {
        androidx.compose.runtime.CompositionLocalProvider(
            LocalWindowExceptionHandlerFactory provides WindowExceptionHandlerFactory {
                WindowExceptionHandler { t -> DebugLog.crash("UI", t); throw t }
            }
        ) {
            LaunchedEffect(Unit) {
                window.minimumSize = Dimension(480, 560)
                window.iconImages = icon // alle Größen, damit das Symbol in Titelleiste und Taskleiste scharf ist
                DebugLog.line("Main window opened")
                ExportRunner.onTick = { s -> onProgress(window, s) }
                if (firstFiles.isNotEmpty()) link.open(firstFiles.map { it.absoluteFile })
                while (true) { // zweiter Programmstart: Dateien übernehmen und Fenster nach vorn holen
                    delay(400)
                    SingleInstance.poll()?.let { more -> bringToFront(window); link.open(more) }
                }
            }
            LaunchedEffect(Unit) { delay(1_000); WindowMemory.settled(windowState) }
            LaunchedEffect(dark) { DesktopIntegration.darkTitleBar(window, dark) }
            AppTheme(dark) {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    key(AppLanguage.code) {
                        var chooseLanguage by remember { mutableStateOf(AppLanguage.needsFirstStartChoice()) }
                        if (chooseLanguage) {
                            LaunchedEffect(Unit) { link.requestExit = { exit(window) } }
                            LanguageScreen(
                                current = AppLanguage.code, onPick = AppLanguage::set,
                                onContinue = { AppLanguage.confirmChoice(); chooseLanguage = false }
                            )
                        } else {
                            MainScreen(
                                extractor, pickers = remember { NativePickers(window) }, link = link, theme = theme,
                                onTheme = { theme = it; Prefs.theme = it }, onExit = { exit(window) }, onLanguage = AppLanguage::set
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun bringToFront(window: Frame) {
    if (window.state == Frame.ICONIFIED) window.state = Frame.NORMAL
    window.isAlwaysOnTop = true // Windows lässt ein Programm im Hintergrund sonst nur in der Taskleiste blinken
    window.toFront()
    // Den Fokus an den Inhalt geben, nicht an den Rahmen – sonst reagieren die Tastenkürzel nicht mehr
    (window.mostRecentFocusOwner ?: window).requestFocus()
    window.isAlwaysOnTop = false
}

/** Taskleiste während des Exports, Benachrichtigung am Ende (kommt aus dem Export-Thread). */
private var lastPercent = -1
private fun onProgress(window: Frame, s: JobState) {
    val percent = (s as? JobState.Running)?.let { (it.fraction * 100).toInt() } ?: -1
    if (percent >= 0 && percent == lastPercent) return
    lastPercent = percent
    java.awt.EventQueue.invokeLater {
        DesktopIntegration.taskbarProgress(window, if (percent >= 0) percent / 100f else null)
        when (s) {
            is JobState.Done -> DesktopIntegration.notifyFinished(window, "${AppInfo.NAME} – ${Txt.get("done")}", s.message)
            is JobState.Failed -> DesktopIntegration.notifyFinished(window, "${AppInfo.NAME} – ${Txt.get("error")}", s.message)
            JobState.Cancelled -> DesktopIntegration.notifyFinished(window, "${AppInfo.NAME} – ${Txt.get("cancelled")}", Txt.get("cancelled_text"))
            JobState.Idle, is JobState.Running -> {}
        }
    }
}

/** Größe und Lage des Fensters über Neustarts hinweg behalten. */
private object WindowMemory {
    private val default = DpSize(1120.dp, 800.dp)

    fun restore(): WindowState = load().also { requested = it.size }

    private fun load(): WindowState {
        val v = Prefs.string("window")?.split(',')?.mapNotNull { it.trim().toIntOrNull() }?.takeIf { it.size == 5 }
        val screen = runCatching { GraphicsEnvironment.getLocalGraphicsEnvironment().maximumWindowBounds }.getOrNull()
        if (v == null) {
            val w = screen?.let { minOf(default.width, (it.width * 0.95).dp) } ?: default.width
            val h = screen?.let { minOf(default.height, (it.height * 0.95).dp) } ?: default.height
            return WindowState(position = WindowPosition(Alignment.Center), size = DpSize(w, h))
        }
        val (x, y, w, h, max) = v
        // Nur übernehmen, wenn die Titelleiste auf einem angeschlossenen Bildschirm liegt
        val visible = runCatching {
            GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices.any { it.defaultConfiguration.bounds.intersects(x + 60.0, y + 5.0, w - 120.0, 20.0) }
        }.getOrDefault(false)
        return WindowState(
            placement = if (max == 1) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = if (visible) WindowPosition(x.dp, y.dp) else WindowPosition(Alignment.Center),
            size = DpSize(w.coerceAtLeast(480).dp, h.coerceAtLeast(560).dp)
        )
    }

    /**
     * Java kennt die Breite des Fensterrahmens unter Linux erst, wenn das Fenster zu sehen ist, und schätzt sie vorher.
     * Ohne diesen Vermerk würde das Fenster deshalb mit jedem Start ein paar Bildpunkte kleiner.
     */
    fun settled(s: WindowState) { if (s.placement == WindowPlacement.Floating) shown = s.size to requested }
    private var requested: DpSize? = null
    private var shown: Pair<DpSize, DpSize?>? = null

    fun save(s: WindowState) {
        val max = if (s.placement == WindowPlacement.Maximized) 1 else 0
        val old = Prefs.string("window")?.split(',')
        // Maximiert: die Größe des normalen Fensters behalten
        val size = if (max == 1 && old?.size == 5) old.take(4).joinToString(",")
        else if (max == 1) return Prefs.put("window", "80,60,${default.width.value.toInt()},${default.height.value.toInt()},1")
        else {
            val size = shown?.takeIf { it.first == s.size }?.second ?: s.size // unverändert: die gewünschte Größe behalten
            "${s.position.x.value.toInt()},${s.position.y.value.toInt()},${size.width.value.toInt()},${size.height.value.toInt()}"
        }
        Prefs.put("window", "$size,$max")
    }
}
