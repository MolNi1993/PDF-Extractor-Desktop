package io.github.pdfextractor

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Merkt sich Ausgabeordner und Einstellungen über Neustarts hinweg (settings.properties). */
object Prefs {
    private val props = Properties()
    private var file: File? = null

    @Synchronized
    fun init(target: File = File(AppDirs.config, "settings.properties")) {
        props.clear()
        file = target
        runCatching { if (target.isFile) target.reader(Charsets.UTF_8).use { props.load(it) } }
    }

    @Synchronized
    fun string(key: String): String? = props.getProperty(key)

    fun put(key: String, value: String?) = putAll(mapOf(key to value))

    @Synchronized
    private fun putAll(values: Map<String, String?>) {
        values.forEach { (k, v) -> if (v == null) props.remove(k) else props.setProperty(k, v) }
        val f = file ?: return
        // Erst vollständig schreiben, dann austauschen – ein Absturz hinterlässt nie eine halbe Datei
        runCatching {
            f.parentFile?.mkdirs()
            val tmp = File(f.path + ".tmp")
            tmp.writer(Charsets.UTF_8).use { props.store(it, null) }
            runCatching { Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE) }
                .recoverCatching { Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING) }.getOrThrow()
        }.onFailure { DebugLog.error("Settings could not be saved", it) }
    }

    private fun bool(key: String, default: Boolean) = string(key)?.toBooleanStrictOrNull() ?: default
    private fun int(key: String, default: Int) = string(key)?.toIntOrNull() ?: default

    var logMinutes: Int
        get() = LogPolicy.clampMinutes(int("log_minutes", LogPolicy.DEFAULT_MINUTES))
        set(v) = put("log_minutes", LogPolicy.clampMinutes(v).toString())

    var logPermanent: Boolean
        get() = bool("log_permanent", false)
        set(v) = put("log_permanent", v.toString())

    var theme: ThemeMode
        get() = runCatching { ThemeMode.valueOf(string("theme") ?: "SYSTEM") }.getOrDefault(ThemeMode.SYSTEM)
        set(v) = put("theme", v.name)

    /** Gewählter Ausgabeordner; null = Ordner der Eingabe-PDF. */
    var outDir: File?
        get() = string("out_dir")?.let(::File)?.takeIf { it.isAbsolute }
        set(v) = put("out_dir", v?.path)

    /** Größenstufe der Seitenübersicht. */
    var thumbSize: Int
        get() = int("thumb_size", 2)
        set(v) = put("thumb_size", v.toString())
}
