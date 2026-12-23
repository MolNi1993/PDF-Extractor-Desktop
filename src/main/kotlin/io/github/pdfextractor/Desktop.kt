package io.github.pdfextractor

import com.sun.jna.Native
import com.sun.jna.NativeLibrary
import com.sun.jna.Pointer
import com.sun.jna.ptr.IntByReference
import java.awt.Desktop
import java.awt.EventQueue
import java.awt.Frame
import java.awt.SystemTray
import java.awt.Taskbar
import java.awt.TrayIcon
import java.awt.Window
import java.io.File
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO

/** Anbindung an Windows bzw. den Linux-Desktop. Jede Funktion ist freiwillig: Schlägt sie fehl, läuft alles weiter. */
object DesktopIntegration {

    private fun which(name: String): Boolean =
        System.getenv("PATH").orEmpty().split(File.pathSeparatorChar).any { it.isNotEmpty() && File(it, name).canExecute() }

    /** Startet ein Hilfsprogramm, ohne auf sein Ende zu warten. */
    private fun launch(vararg cmd: String) {
        ProcessBuilder(*cmd).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .also { cleanEnvironment(it.environment()) }.start()
    }

    /** AppImage und Starter setzen eigene Suchpfade; fremde Programme sollen sie nicht erben. */
    private fun cleanEnvironment(env: MutableMap<String, String>) {
        listOf("LD_LIBRARY_PATH", "JAVA_TOOL_OPTIONS", "_JAVA_OPTIONS").forEach { env.remove(it) }
    }

    /** Datei oder Ordner mit dem dafür eingestellten Programm öffnen. */
    fun open(target: File) {
        Thread({
            runCatching {
                if (!AppDirs.isWindows && which("xdg-open")) launch("xdg-open", target.path)
                else Desktop.getDesktop().open(target)
            }.onFailure { DebugLog.error("Could not open ${target.path}", it) }
        }, "open").apply { isDaemon = true }.start()
    }

    /** Fortschritt im Symbol der Taskleiste; null blendet ihn aus. */
    fun taskbarProgress(window: Window, fraction: Float?) {
        runCatching {
            if (!Taskbar.isTaskbarSupported()) return
            val tb = Taskbar.getTaskbar()
            val value = fraction?.let { (it * 100).toInt().coerceIn(0, 100) } ?: -1
            if (tb.isSupported(Taskbar.Feature.PROGRESS_VALUE_WINDOW)) tb.setWindowProgressValue(window, value)
            else if (tb.isSupported(Taskbar.Feature.PROGRESS_VALUE)) tb.setProgressValue(value)
        }
    }

    /** Meldung am Ende eines Laufs – nur, wenn das Fenster gerade nicht im Vordergrund ist. */
    fun notifyFinished(window: Window, title: String, text: String) {
        if (window.isActive && !((window as? Frame)?.state == Frame.ICONIFIED)) return
        runCatching {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.USER_ATTENTION_WINDOW))
                Taskbar.getTaskbar().requestWindowUserAttention(window)
        }
        runCatching {
            if (AppDirs.isWindows) trayMessage(title, text)
            else if (which("notify-send")) launch("notify-send", "-a", AppInfo.NAME, "-i", "io.github.pdfextractor", title, text)
        }.onFailure { DebugLog.error("Notification not shown", it) }
    }

    /** Windows zeigt Meldungen eines Infobereich-Symbols als Benachrichtigung an; das Symbol verschwindet danach wieder. */
    private fun trayMessage(title: String, text: String) = EventQueue.invokeLater {
        if (!SystemTray.isSupported()) return@invokeLater
        val tray = SystemTray.getSystemTray()
        val icon = TrayIcon(ImageIO.read(DesktopIntegration::class.java.getResource("/icon/icon-32.png")), AppInfo.NAME).apply { isImageAutoSize = true }
        runCatching {
            tray.add(icon)
            icon.displayMessage(title, text, TrayIcon.MessageType.NONE)
            javax.swing.Timer(12_000) { tray.remove(icon) }.apply { isRepeats = false; start() }
        }
    }

    /** Windows: Titelleiste passend zum dunklen Farbschema. */
    fun darkTitleBar(window: Window, dark: Boolean) {
        if (!AppDirs.isWindows) return
        runCatching {
            NativeLibrary.getInstance("dwmapi").getFunction("DwmSetWindowAttribute")
                .invokeInt(arrayOf(Native.getComponentPointer(window), 20, IntByReference(if (dark) 1 else 0), 4))
        }
    }

    /** Linux: dunkles Farbschema des Desktops (Windows meldet Compose selbst). null = unbekannt. */
    fun linuxPrefersDark(): Boolean? {
        if (AppDirs.isWindows) return null
        fun gsetting(key: String): String? = runCatching {
            val p = ProcessBuilder("gsettings", "get", "org.gnome.desktop.interface", key).redirectError(ProcessBuilder.Redirect.DISCARD)
                .also { cleanEnvironment(it.environment()) }.start()
            if (!p.waitFor(1500, TimeUnit.MILLISECONDS)) { p.destroy(); return null }
            p.inputStream.bufferedReader().readText().trim().trim('\'').takeIf { p.exitValue() == 0 && it.isNotEmpty() }
        }.getOrNull()
        kdePrefersDark()?.let { return it }
        return when (gsetting("color-scheme")) {
            "prefer-dark" -> true
            "prefer-light" -> false
            else -> gsetting("gtk-theme")?.contains("dark", ignoreCase = true)
        }
    }

    /** KDE Plasma: Hintergrundfarbe der Fenster aus kdeglobals. */
    private fun kdePrefersDark(): Boolean? = runCatching {
        if (System.getenv("XDG_CURRENT_DESKTOP")?.contains("KDE") != true) return null
        val f = File(System.getenv("XDG_CONFIG_HOME") ?: "${System.getProperty("user.home")}/.config", "kdeglobals")
        val rgb = f.readLines().dropWhile { it.trim() != "[Colors:Window]" }.drop(1).takeWhile { !it.startsWith("[") }
            .first { it.startsWith("BackgroundNormal=") }.substringAfter('=').split(',').map { it.trim().toInt() }
        rgb.sum() < 3 * 128
    }.getOrNull()
}

/** Verhindert während eines Laufs den Ruhezustand (der Bildschirm darf ausgehen). */
object KeepAwake {
    private const val ES_CONTINUOUS = 0x80000000.toInt()
    private const val ES_SYSTEM_REQUIRED = 0x00000001

    private fun windows(flags: Int) = runCatching {
        NativeLibrary.getInstance("kernel32").getFunction("SetThreadExecutionState").invoke(Pointer::class.java, arrayOf(flags))
    }

    /** Linux: systemd-inhibit hält die Sperre, solange sein Kindprozess läuft; der endet mit unserer Eingabe. */
    private fun linux(): Process? = runCatching {
        ProcessBuilder("systemd-inhibit", "--what=sleep:idle", "--who=${AppInfo.NAME}", "--why=Exporting pages", "cat")
            .redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
    }.getOrNull()

    fun during(block: () -> Unit) {
        if (AppDirs.isWindows) {
            windows(ES_CONTINUOUS or ES_SYSTEM_REQUIRED) // gilt für den aufrufenden Thread
            try { block() } finally { windows(ES_CONTINUOUS) }
        } else {
            val p = linux()
            try { block() } finally { p?.let { runCatching { it.outputStream.close() } } }
        }
    }
}
