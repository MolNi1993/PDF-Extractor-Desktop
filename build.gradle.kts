import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.security.MessageDigest

plugins {
    kotlin("jvm") version "2.4.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
}

val appVersion: String by project
version = appVersion

val composeVersion = "1.13.0"
val pdfboxVersion = "2.0.37"
val filekitVersion = "0.17.1"
val jnaVersion = "5.19.1"
val coroutinesVersion = "1.10.2"

dependencies {
    implementation("org.jetbrains.compose.desktop:desktop-jvm:$composeVersion")
    implementation("org.jetbrains.compose.material3:material3-desktop:$composeVersion")
    implementation("org.jetbrains.compose.material:material-icons-core-desktop:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:$coroutinesVersion")
    implementation("org.apache.pdfbox:pdfbox:$pdfboxVersion")
    implementation("io.github.vinceglb:filekit-dialogs-jvm:$filekitVersion")
    implementation("net.java.dev.jna:jna:$jnaVersion")

    testImplementation(kotlin("test-junit"))
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
}
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// ---------------------------------------------------------------------------------------------
// PDFium (zeichnet die Seitenübersicht) als fertige Bibliothek je Betriebssystem. Quelle sind die Pakete des Projekts
// pypdfium2 auf PyPI; sie enthalten auch die Lizenztexte. Geladen wird einmal, geprüft mit SHA-256.
// ---------------------------------------------------------------------------------------------
data class Pdfium(val url: String, val sha256: String)

val pdfium = mapOf(
    "windows" to Pdfium(
        "https://files.pythonhosted.org/packages/9d/52/65bdecbc4f7114ec841e10d919226f2e159aee0437ca8f0453d3292389ab/pypdfium2-5.16.0-py3-none-win_amd64.whl",
        "20b6c37a2e88c2f8a446f4c64fa782fb55851202026bff743583be7ea7be47dc"
    ),
    "linux" to Pdfium(
        "https://files.pythonhosted.org/packages/20/28/d021e6719da9ebceb75703cf14f7a497aca52e6540061cee6c3194108fd5/pypdfium2-5.16.0-py3-none-manylinux_2_17_x86_64.manylinux2014_x86_64.whl",
        "0e3db86fab2a61f32fee081bad893fd7935bf2ff48f1dadd4d38d53d27058e75"
    )
)
pdfium.forEach { (os, p) ->
    val archive = layout.buildDirectory.file("downloads/pdfium-$os.zip")
    val download = tasks.register("downloadPdfium-$os") {
        inputs.property("sha256", p.sha256)
        outputs.file(archive)
        doLast {
            val f = archive.get().asFile
            uri(p.url).toURL().openStream().use { input -> f.outputStream().use { input.copyTo(it) } }
            val sum = MessageDigest.getInstance("SHA-256").digest(f.readBytes()).joinToString("") { "%02x".format(it) }
            if (sum != p.sha256) { f.delete(); throw GradleException("PDFium: falsche Prüfsumme $sum") }
        }
    }
    tasks.register<Sync>("pdfium-$os") {
        dependsOn(download)
        into(layout.buildDirectory.dir("pdfium/$os"))
        from(zipTree(archive)) {
            include("pypdfium2_raw/pdfium.dll", "pypdfium2_raw/libpdfium.so", "pypdfium2-*/licenses/BUILD_LICENSES/*", "pypdfium2-*/licenses/BUILD_LICENSES/all_except_musl/*", "pypdfium2-*/licenses/BUILD_LICENSES/SHARED/*")
            eachFile { path = if (name.endsWith(".dll") || name.endsWith(".so")) name else "licenses/$name" }
            includeEmptyDirs = false
        }
    }
}
val hostOs = if (System.getProperty("os.name").startsWith("Windows")) "windows" else "linux"
fun JavaForkOptions.usePdfium() {
    val name = if (hostOs == "windows") "pdfium.dll" else "libpdfium.so"
    systemProperty("pdfextractor.pdfium", layout.buildDirectory.file("pdfium/$hostOs/$name").get().asFile.path)
}

// Programm direkt aus dem Quellcode starten: ./gradlew run
tasks.register<JavaExec>("run") {
    dependsOn("pdfium-$hostOs")
    classpath = sourceSets.main.get().runtimeClasspath
    mainClass.set("io.github.pdfextractor.MainKt")
    usePdfium()
}

// Version aus gradle.properties ins Programm schreiben
tasks.processResources {
    val v = appVersion
    inputs.property("version", v)
    filesMatching("version.properties") { expand("version" to v) }
}

tasks.test {
    useJUnit()
    dependsOn("pdfium-$hostOs")
    usePdfium()
    maxHeapSize = "1g"
    // Eigene Ordner für Einstellungen und Zwischendateien, damit Tests nichts im Benutzerordner anlegen
    systemProperty("pdfextractor.data", layout.buildDirectory.dir("test-data").get().asFile.path)
    systemProperty("java.awt.headless", "true")
    environment("LC_ALL", "C.UTF-8") // Umlaute in Dateinamen auch auf Rechnern ohne eingestellte Sprache
}

// Bildschirmfotos für die README (docs/images/<sprache>/) und Kontrollbilder in allen 11 Sprachen (build/screens/)
tasks.register<JavaExec>("screenshots") {
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass.set("io.github.pdfextractor.ScreenshotsKt")
    dependsOn("pdfium-$hostOs")
    usePdfium()
    maxHeapSize = "700m"
    systemProperty("pdfextractor.data", layout.buildDirectory.dir("screens-data").get().asFile.path)
    environment("LC_ALL", "C.UTF-8")
    systemProperty("java.awt.headless", "true")
}

// ---------------------------------------------------------------------------------------------
// Programmdateien je Betriebssystem: Jars und entpackte native Bibliotheken nach build/dist/<os>/app
// (packaging/build_packages.sh ergänzt Laufzeit und Starter und baut daraus die Pakete)
// ---------------------------------------------------------------------------------------------
/** androidx und JetBrains liefern einige Jars mit demselben Dateinamen; die von JetBrains bekommen eine Vorsilbe. */
fun distName(f: File): String =
    if (f.path.replace('\\', '/').contains(Regex("/org\\.jetbrains\\.(compose|androidx)"))) "jb-${f.name}" else f.name

tasks.jar {
    val cp = configurations.runtimeClasspath
    inputs.files(cp)
    archiveFileName = "pdf-extractor.jar"
    manifest { attributes("Main-Class" to "io.github.pdfextractor.MainKt") }
    doFirst {
        // Feste Reihenfolge der Bibliotheken; die Starter müssen nur diese eine Datei kennen
        manifest.attributes("Class-Path" to cp.get().filterNot { it.name.startsWith("skiko-awt-runtime-") }.map { distName(it) }.sorted().joinToString(" "))
    }
}

data class Target(val os: String, val skiko: List<String>, val jna: String)

listOf(
    Target("windows", listOf("skiko-windows-x64.dll", "icudtl.dat"), "win32-x86-64/jnidispatch.dll"),
    Target("linux", listOf("libskiko-linux-x64.so"), "linux-x86-64/libjnidispatch.so")
).forEach { t ->
    tasks.register<Sync>("dist-${t.os}") {
        val cp = configurations.runtimeClasspath.get()
        into(layout.buildDirectory.dir("dist/${t.os}/app"))
        from(tasks.jar)
        dependsOn("pdfium-${t.os}")
        from(layout.buildDirectory.dir("pdfium/${t.os}")) { include("*.dll", "*.so") }
        from(cp) {
            exclude("skiko-awt-runtime-*.jar")
            eachFile { name = distName(file) }
        }
        from({ zipTree(cp.first { it.name.startsWith("skiko-awt-runtime-") }) }) { include(t.skiko) }
        from({ zipTree(cp.first { it.name.startsWith("jna-5") }) }) {
            include("com/sun/jna/${t.jna}")
            eachFile { path = name }
            includeEmptyDirs = false
        }
        duplicatesStrategy = DuplicatesStrategy.FAIL
    }
}
