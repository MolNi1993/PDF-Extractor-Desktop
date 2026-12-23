<p align="center">
  <img src="docs/icon.png" width="112" alt="Symbol von PDF Extractor Desktop">
</p>

<h1 align="center">PDF Extractor Desktop</h1>

<p align="center">
  <b>Ausgewählte Seiten einer PDF als neue PDF speichern oder aus dem Original herausnehmen – unter Windows und Linux</b><br>
  Seitenübersicht · Exportieren und löschen · Links und Lesezeichen bleiben · 11 Oberflächensprachen · offline
</p>

<p align="center">
  <a href="LICENSE"><img alt="Lizenz: Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="Version 2.0" src="https://img.shields.io/badge/Version-2.0-success"></a>
  <img alt="Keine Internetverbindung nötig" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.fr.md">Français</a> ·
  <b>Deutsch</b> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

PDF Extractor zeigt jede Seite einer PDF als Vorschaubild. Klicke die gewünschten Seiten an und speichere sie als neue PDF – oder nimm sie in einem Schritt aus dem Original heraus. Alles geschieht auf deinem Rechner; das Programm verbindet sich nie mit dem Internet.

Dies ist die Desktop-Ausgabe der Android-App [PDF Extractor](https://github.com/MolNi1993/PDF-Extractor).

**Download:** Installationsprogramm, portable Ausgabe, AppImage und `.deb`-Paket liegen auf der [Releases-Seite](../../releases/latest). Benötigt Windows 10 oder 11 (64 Bit) oder eine 64-Bit-Linux-Distribution (x86-64). Java muss nicht installiert sein.

<table align="center">
<tr>
<td align="center"><img src="docs/images/de/3_pages.png" width="410" alt="Seitenübersicht mit Auswahl"><br><sub>Seitenübersicht mit Auswahl</sub></td>
<td align="center"><img src="docs/images/de/4_running.png" width="410" alt="Fortschritt und Restzeit"><br><sub>Fortschritt und Restzeit</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/de/5_delete.png" width="410" alt="Exportieren und löschen"><br><sub>Exportieren und löschen</sub></td>
<td align="center"><img src="docs/images/de/6_finished.png" width="410" alt="Ergebnis (dunkles Farbschema)"><br><sub>Ergebnis (dunkles Farbschema)</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/de/2_start.png" width="410" alt="So geht’s los"><br><sub>So geht’s los</sub></td>
<td align="center"><img src="docs/images/de/1_language.png" width="410" alt="Erster Start: Sprache wählen"><br><sub>Erster Start: Sprache wählen</sub></td>
</tr>
</table>

## Funktionen

* **Seitenübersicht** – jede Seite als Vorschaubild, in acht Größen von winzig bis lesbar. Ein Klick markiert eine Seite, Umschalt+Klick den ganzen Bereich bis zur zuletzt angeklickten Seite. „Alle“, „Keine“ und „Umkehren“ helfen bei großen Auswahlen.
* **Exportieren** – erzeugt eine neue PDF nur mit den markierten Seiten, in der ursprünglichen Reihenfolge.
* **Exportieren und löschen** – entfernt diese Seiten zusätzlich aus dem Original. Beide Dateien werden zuerst vollständig geschrieben und auf die richtige Seitenzahl geprüft; erst dann wird das Original ersetzt. Bei Abbruch oder Fehler davor bleibt alles, wie es war.
* **Wirklich entfernt** – gelöschte Seiten bleiben nicht unsichtbar in der Datei. Lesezeichen, Links und Formularfelder, die zu ihnen führen, werden bereinigt, sodass die Seiten auch keinen Platz mehr belegen.
* **Auf den behaltenen Seiten bleibt erhalten** – Links zwischen ihnen, Lesezeichen, Formularfelder, Kommentare, Ebenen, Tags für Vorleseprogramme, Seitenbezeichnungen und Dokumenteigenschaften. Angehängte Dateien bleiben nur im Original.
* **Ausgabeordner** nach Wahl, standardmäßig der Ordner der Eingabe-PDF. Vorhandene Dateien werden nie überschrieben.
* **Fortschritt** – Prozent, vergangene Zeit und geschätzte Restzeit im Fenster, in der Titelleiste und in der Windows-Taskleiste. Endet ein Export im Hintergrund, erscheint eine Benachrichtigung.
* **Ziehen und Ablegen** einer PDF in das Fenster oder „Öffnen mit“ im Dateimanager.
* **11 Sprachen** – Englisch, Deutsch, Mandarin (vereinfachtes Chinesisch), Hindi, Spanisch, Französisch, Arabisch, Bengali, Portugiesisch, Russisch und Urdu. Die Sprache wählst du beim ersten Start; ändern lässt sie sich unter ⋮ → „Einstellungen“. Arabisch und Urdu laufen von rechts nach links.
* **Helles und dunkles Farbschema**, standardmäßig wie das System.

## Installation

**Windows**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Setup.exe` | Installation für den aktuellen Benutzer, ohne Administratorrechte. Legt einen Startmenü-Eintrag an und auf Wunsch eine Verknüpfung auf dem Desktop sowie „Mit PDF Extractor öffnen“ im Kontextmenü von PDF-Dateien. Dein Standardprogramm für PDFs bleibt unverändert. |
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Portable.zip` | Entpacken und `PDFExtractor.exe` starten. Einstellungen und Protokolle bleiben im Programmordner. |

Die Dateien sind nicht mit einem gekauften Zertifikat signiert. Windows SmartScreen kann deshalb beim ersten Start warnen: „Weitere Informationen“ → „Trotzdem ausführen“. Den Download kannst du mit der Prüfsumme in `SHA256SUMS.txt` vergleichen.

**Linux**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` | Für Debian, Ubuntu, Linux Mint und andere: `sudo apt install ./PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` |
| `PDF-Extractor-Desktop-v2.0-Linux-x86_64.AppImage` | Für alle Distributionen (glibc 2.17 oder neuer): ausführbar machen (`chmod +x`) und starten. |

## Tastenkürzel

| | |
|---|---|
| Ctrl+O | PDF öffnen |
| Ctrl+A / Ctrl+Shift+A | Alle Seiten markieren / keine |
| Ctrl+I | Auswahl umkehren |
| Ctrl++ / Ctrl+- | Seiten größer / kleiner (auch Strg+Mausrad) |
| Ctrl+E | Exportieren |
| Ctrl+Shift+E | Exportieren und löschen |
| Ctrl+L | Debug-Protokolle |
| Ctrl+, | Einstellungen |

## Gut zu wissen

* PDFs, die sich nur mit Kennwort öffnen lassen, können nicht verarbeitet werden. PDFs, die nur gegen Drucken oder Kopieren geschützt sind, dagegen schon; die Ergebnisse werden ohne diesen Schutz gespeichert.
* Eine digitale Signatur wird ungültig, wenn Seiten entfernt werden, denn sie gilt nur für die unveränderte Datei.
* Ändert ein anderes Programm die geöffnete PDF, lädt PDF Extractor sie vor dem Export neu und bittet dich, die Seiten noch einmal auszuwählen.
* Windows kann eine Datei nicht ersetzen, die in einem anderen Programm geöffnet ist. Dann wird die neue PDF gespeichert, das Original bleibt unverändert, und eine Meldung weist darauf hin.

## Daten und Datenschutz

Das Programm enthält keine Netzwerkfunktionen, keine Telemetrie und keine Update-Prüfung. Es speichert nur seine Einstellungen und Debug-Protokolle:

| | Einstellungen | Protokolle |
|---|---|---|
| Windows | `%LOCALAPPDATA%\PDF Extractor` | `…\logs` |
| Windows, portabel | `data` im Programmordner | `data\logs` |
| Linux | `~/.config/pdf-extractor` | `~/.local/state/pdf-extractor/logs` |

Das Debug-Protokoll läuft in den ersten 24 Stunden nach dem ersten Start, danach nur in der ersten Minute nach jedem Start (einstellbar, auch dauerhaft). Es enthält Dateinamen, Seitenzahlen, Zeiten, das Betriebssystem und Fehler, aber keine Inhalte deiner PDFs; der Pfad des Benutzerordners wird durch `~` ersetzt. Nach einem Absturz wird immer ein Absturzbericht im selben Ordner gespeichert.

## Selbst bauen

Voraussetzung: JDK 17 oder neuer. Die Pakete für beide Systeme entstehen unter Linux und brauchen zusätzlich `curl`, `python3`, `unzip`, `nsis`, `gcc-mingw-w64-x86-64`, `squashfs-tools` und `dpkg-deb`.

```bash
./gradlew run                              # Programm aus dem Quellcode starten
./gradlew test                             # automatische Tests
bash packaging/build_packages.sh           # alle Pakete in build/packages/
bash packaging/build_packages.sh windows   # nur ein Betriebssystem
./gradlew screenshots                      # Bilder in docs/images/
python3 tools/gen_strings.py               # Texte aller 11 Sprachen neu erzeugen
```

Alle Texte stehen in `tools/strings/*.py`, je Eintrag mit allen Sprachen nebeneinander.

## Fremde Software

[Apache PDFBox](https://pdfbox.apache.org/), [PDFium](https://pdfium.googlesource.com/pdfium/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) und eine verkleinerte Java-Laufzeit von [Eclipse Temurin](https://adoptium.net/). Die vollständige Liste mit Lizenzen steht in [packaging/licenses](packaging/licenses/THIRD-PARTY.txt).

## Lizenz

[Apache License 2.0](LICENSE)
