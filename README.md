<p align="center">
  <img src="docs/icon.png" width="112" alt="PDF Extractor Desktop icon">
</p>

<h1 align="center">PDF Extractor Desktop</h1>

<p align="center">
  <b>Save selected pages of a PDF as a new PDF, or move them out of the original – on Windows and Linux</b><br>
  page overview · export and delete · links and bookmarks kept · 11 interface languages · offline
</p>

<p align="center">
  <a href="LICENSE"><img alt="License: Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="Version 2.0" src="https://img.shields.io/badge/Version-2.0-success"></a>
  <img alt="No internet connection required" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <b>English</b> ·
  <a href="README.fr.md">Français</a> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <a href="README.zh.md">中文</a> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

PDF Extractor shows every page of a PDF as a thumbnail. Click the pages you need and save them as a new PDF – or move them out of the original in one step. Everything happens on your computer; the program never connects to the internet.

This is the desktop edition of the Android app [PDF Extractor](https://github.com/MolNi1993/PDF-Extractor).

**Download:** installer, portable edition, AppImage and `.deb` package are on the [Releases page](../../releases/latest). Requires Windows 10 or 11 (64-bit) or a 64-bit Linux distribution (x86-64). Java does not need to be installed.

<table align="center">
<tr>
<td align="center"><img src="docs/images/en/3_pages.png" width="410" alt="Page overview with selection"><br><sub>Page overview with selection</sub></td>
<td align="center"><img src="docs/images/en/4_running.png" width="410" alt="Progress and time left"><br><sub>Progress and time left</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/en/5_delete.png" width="410" alt="Export and delete"><br><sub>Export and delete</sub></td>
<td align="center"><img src="docs/images/en/6_finished.png" width="410" alt="Result (dark theme)"><br><sub>Result (dark theme)</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/en/2_start.png" width="410" alt="Getting started"><br><sub>Getting started</sub></td>
<td align="center"><img src="docs/images/en/1_language.png" width="410" alt="First start: choose the language"><br><sub>First start: choose the language</sub></td>
</tr>
</table>

## Features

* **Page overview** – every page as a thumbnail, in eight sizes from tiny to readable. A click selects a page, Shift+click selects the whole range up to the last clicked page. “All”, “None” and “Invert” help with large selections.
* **Export** – creates a new PDF with only the selected pages, in their original order.
* **Export and delete** – also removes these pages from the original. Both files are written completely and checked for the correct number of pages first; only then is the original replaced. If you cancel or an error occurs before that, everything stays as it was.
* **Really removed** – deleted pages do not stay hidden in the file. Bookmarks, links and form fields that lead to them are cleaned up, so the pages no longer take up space either.
* **Preserved on the pages you keep** – links between them, bookmarks, form fields, comments, layers, accessibility tags, page labels and document properties. Attached files stay in the original only.
* **Output folder** of your choice, by default the folder of the input PDF. Existing files are never overwritten.
* **Progress** – percentage, elapsed time and estimated time left in the window, the title bar and the Windows taskbar. If an export ends in the background, a notification appears.
* **Drag and drop** a PDF into the window, or use “Open with” in the file manager.
* **11 languages** – English, German, Mandarin (Simplified Chinese), Hindi, Spanish, French, Arabic, Bengali, Portuguese, Russian and Urdu. You choose the language on first start and can change it under ⋮ → “Settings”. Arabic and Urdu run from right to left.
* **Light and dark theme**, by default the same as the system.

## Installation

**Windows**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Setup.exe` | Installs for the current user, without administrator rights. Creates a Start menu entry and, if you like, a desktop shortcut and “Open with PDF Extractor” in the context menu of PDF files. Your default PDF program stays the same. |
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Portable.zip` | Unzip and start `PDFExtractor.exe`. Settings and logs stay in the program folder. |

The files are not signed with a purchased certificate. Windows SmartScreen may therefore show a warning on first start: “More info” → “Run anyway”. You can compare your download with the checksum in `SHA256SUMS.txt`.

**Linux**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` | For Debian, Ubuntu, Linux Mint and others: `sudo apt install ./PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` |
| `PDF-Extractor-Desktop-v2.0-Linux-x86_64.AppImage` | For all distributions (glibc 2.17 or later): make it executable (`chmod +x`) and start it. |

## Keyboard shortcuts

| | |
|---|---|
| Ctrl+O | Open a PDF |
| Ctrl+A / Ctrl+Shift+A | Select all pages / none |
| Ctrl+I | Invert the selection |
| Ctrl++ / Ctrl+- | Larger / smaller pages (also Ctrl+mouse wheel) |
| Ctrl+E | Export |
| Ctrl+Shift+E | Export and delete |
| Ctrl+L | Debug logs |
| Ctrl+, | Settings |

## Good to know

* PDFs that need a password to open cannot be processed. PDFs that are only protected against printing or copying can be; the results are saved without this protection.
* A digital signature becomes invalid when pages are removed, because it applies to the unchanged file.
* If another program changes the PDF while it is open, PDF Extractor reloads it before exporting and asks you to select the pages again.
* Windows cannot replace a file that is open in another program. In this case the new PDF is saved and the original stays unchanged; a message tells you so.

## Data and privacy

The program contains no network functions, no telemetry and no update check. It only stores its settings and debug logs:

| | Settings | Logs |
|---|---|---|
| Windows | `%LOCALAPPDATA%\PDF Extractor` | `…\logs` |
| Windows, portable | `data` in the program folder | `data\logs` |
| Linux | `~/.config/pdf-extractor` | `~/.local/state/pdf-extractor/logs` |

The debug log runs for the first 24 hours after the first start, then only for the first minute after each start (adjustable, or permanently). It contains file names, page numbers, times, the operating system and errors, but no contents of your PDFs; the path of your user folder is replaced by `~`. After a crash, a crash report is always saved in the same folder.

## Build it yourself

Requirements: JDK 17 or later. The packages for both systems are built on Linux and also need `curl`, `python3`, `unzip`, `nsis`, `gcc-mingw-w64-x86-64`, `squashfs-tools` and `dpkg-deb`.

```bash
./gradlew run                              # start the program from the source code
./gradlew test                             # automated tests
bash packaging/build_packages.sh           # all packages in build/packages/
bash packaging/build_packages.sh windows   # only one operating system
./gradlew screenshots                      # images in docs/images/
python3 tools/gen_strings.py               # regenerate the texts of all 11 languages
```

All texts are in `tools/strings/*.py`, each entry with all languages side by side.

## Third-party software

[Apache PDFBox](https://pdfbox.apache.org/), [PDFium](https://pdfium.googlesource.com/pdfium/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) and a reduced Java runtime from [Eclipse Temurin](https://adoptium.net/). The complete list with licenses is in [packaging/licenses](packaging/licenses/THIRD-PARTY.txt).

## License

[Apache License 2.0](LICENSE)
