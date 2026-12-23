package io.github.pdfextractor

import java.io.File
import java.io.RandomAccessFile
import java.nio.channels.FileLock

/**
 * Nur ein Fenster: Wird das Programm ein zweites Mal gestartet (z. B. über „Öffnen mit“), reicht der
 * zweite Prozess seine Dateien über den Ordner „inbox“ an den ersten weiter und beendet sich. Bewusst ohne
 * Netzwerk-Sockets, damit keine Firewall nachfragt.
 */
object SingleInstance {
    private var lock: FileLock? = null
    private val inbox get() = File(AppDirs.config, "inbox")

    /** true = dieser Prozess ist der erste (oder die Sperre lässt sich nicht einrichten). */
    fun acquire(): Boolean {
        return try {
            val ch = RandomAccessFile(File(AppDirs.config, "instance.lock"), "rw").channel
            lock = ch.tryLock()
            if (lock == null) { ch.close(); false } else {
                // Reste früherer Abstürze entfernen; frische Dateien stammen von gleichzeitig gestarteten Prozessen
                inbox.listFiles { f -> f.lastModified() < System.currentTimeMillis() - 30_000 }?.forEach { it.delete() }
                true
            }
        } catch (e: Exception) {
            true
        }
    }

    /** Dateien an das bereits laufende Fenster übergeben (leere Liste = nur nach vorn holen). */
    fun handOver(files: List<File>) {
        runCatching {
            inbox.mkdirs()
            val name = "${System.currentTimeMillis()}-${ProcessHandle.current().pid()}"
            val tmp = File(inbox, "$name.tmp")
            tmp.writeText(files.joinToString("\n") { it.absolutePath })
            tmp.renameTo(File(inbox, "$name.txt"))
        }
    }

    /** Eingegangene Übergaben abholen; null = nichts da. */
    fun poll(): List<File>? {
        val msgs = inbox.listFiles { f -> f.name.endsWith(".txt") }?.sortedBy { it.name }.orEmpty()
        if (msgs.isEmpty()) return null
        return msgs.flatMap { m ->
            val lines = runCatching { m.readLines() }.getOrDefault(emptyList())
            m.delete()
            lines.filter { it.isNotBlank() }.map(::File)
        }
    }
}
