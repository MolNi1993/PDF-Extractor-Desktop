<p align="center">
  <img src="docs/icon.png" width="112" alt="PDF Extractor Desktop 图标">
</p>

<h1 align="center">PDF Extractor Desktop</h1>

<p align="center">
  <b>将 PDF 中选定的页面另存为新的 PDF，或直接从原文件中移出 – 适用于 Windows 和 Linux</b><br>
  页面总览 · 导出并删除 · 保留链接和书签 · 11 种界面语言 · 离线
</p>

<p align="center">
  <a href="LICENSE"><img alt="许可证：Apache-2.0" src="https://img.shields.io/badge/License-Apache--2.0-blue"></a>
  <img alt="Windows 10/11 x64" src="https://img.shields.io/badge/Windows-10%20%7C%2011%20x64-0078D4">
  <img alt="Linux x86-64" src="https://img.shields.io/badge/Linux-x86--64-FCC624">
  <a href="../../releases/latest"><img alt="版本 2.0" src="https://img.shields.io/badge/Version-2.0-success"></a>
  <img alt="无需联网" src="https://img.shields.io/badge/Internet-not%20required-lightgrey">
</p>

<p align="center">
  <a href="README.md">English</a> ·
  <a href="README.fr.md">Français</a> ·
  <a href="README.de.md">Deutsch</a> ·
  <a href="README.ru.md">Русский</a> ·
  <b>中文</b> ·
  <a href="README.hi.md">हिन्दी</a>
</p>

---

PDF Extractor 以缩略图显示 PDF 的每一页。单击所需页面，即可将其另存为新的 PDF，也可以一步将其从原文件中移出。一切都在您的电脑上完成，本程序从不连接互联网。

这是 Android 应用 [PDF Extractor](https://github.com/MolNi1993/PDF-Extractor) 的桌面版。

**下载：**安装程序、便携版、AppImage 和 `.deb` 软件包位于 [Releases 页面](../../releases/latest)。需要 Windows 10 或 11（64 位）或 64 位 Linux 发行版（x86-64）。无需安装 Java。

<table align="center">
<tr>
<td align="center"><img src="docs/images/zh/3_pages.png" width="410" alt="页面总览与选择"><br><sub>页面总览与选择</sub></td>
<td align="center"><img src="docs/images/zh/4_running.png" width="410" alt="进度和剩余时间"><br><sub>进度和剩余时间</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/zh/5_delete.png" width="410" alt="导出并删除"><br><sub>导出并删除</sub></td>
<td align="center"><img src="docs/images/zh/6_finished.png" width="410" alt="结果（深色主题）"><br><sub>结果（深色主题）</sub></td>
</tr>
<tr>
<td align="center"><img src="docs/images/zh/2_start.png" width="410" alt="开始使用"><br><sub>开始使用</sub></td>
<td align="center"><img src="docs/images/zh/1_language.png" width="410" alt="首次启动：选择语言"><br><sub>首次启动：选择语言</sub></td>
</tr>
</table>

## 功能

* **页面总览** – 每页显示为缩略图，共八种大小，从极小到可直接阅读。单击选择一页，Shift+单击选择到上次单击页面的整个范围。“全部”“无”和“反选”便于处理大量页面。
* **导出** – 创建只包含所选页面的新 PDF，页面保持原有顺序。
* **导出并删除** – 同时从原文件中删除这些页面。两个文件都先完整写入并核对页数，然后才替换原文件。在此之前取消或出错，一切保持原样。
* **真正删除** – 被删除的页面不会隐藏在文件中。指向这些页面的书签、链接和表单字段会被清理，因此这些页面也不再占用空间。
* **保留页面上的内容** – 页面之间的链接、书签、表单字段、注释、图层、无障碍标签、页码标签和文档属性都会保留。附加的文件只留在原文件中。
* **输出文件夹**可自由选择，默认为输入 PDF 所在的文件夹。绝不会覆盖已有文件。
* **进度** – 在窗口、标题栏和 Windows 任务栏中显示百分比、已用时间和预计剩余时间。导出在后台完成时会显示通知。
* **拖放** – 将 PDF 拖入窗口，或在文件管理器中使用“打开方式”。
* **11 种语言** – 英语、德语、普通话（简体中文）、印地语、西班牙语、法语、阿拉伯语、孟加拉语、葡萄牙语、俄语和乌尔都语。首次启动时选择语言，之后可在 ⋮ → “设置”中更改。阿拉伯语和乌尔都语从右向左显示。
* **浅色和深色主题**，默认跟随系统。

## 安装

**Windows**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Setup.exe` | 为当前用户安装，无需管理员权限。会创建开始菜单项，并可选择创建桌面快捷方式以及在 PDF 文件的右键菜单中添加“用 PDF Extractor 打开”。默认的 PDF 程序保持不变。 |
| `PDF-Extractor-Desktop-v2.0-Windows-x64-Portable.zip` | 解压后运行 `PDFExtractor.exe`。设置和日志保存在程序文件夹中。 |

这些文件没有使用付费证书签名，因此首次启动时 Windows SmartScreen 可能会发出警告：“更多信息” → “仍要运行”。您可以用 `SHA256SUMS.txt` 中的校验和核对下载的文件。

**Linux**

| | |
|---|---|
| `PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` | 适用于 Debian、Ubuntu、Linux Mint 等： `sudo apt install ./PDF-Extractor-Desktop-v2.0-Linux-amd64.deb` |
| `PDF-Extractor-Desktop-v2.0-Linux-x86_64.AppImage` | 适用于所有发行版（glibc 2.17 或更高版本）：设为可执行（`chmod +x`）后启动。 |

## 键盘快捷键

| | |
|---|---|
| Ctrl+O | 打开 PDF |
| Ctrl+A / Ctrl+Shift+A | 选择所有页面 / 取消选择 |
| Ctrl+I | 反选 |
| Ctrl++ / Ctrl+- | 放大 / 缩小页面（也可用 Ctrl+鼠标滚轮） |
| Ctrl+E | 导出 |
| Ctrl+Shift+E | 导出并删除 |
| Ctrl+L | 调试日志 |
| Ctrl+, | 设置 |

## 须知

* 需要密码才能打开的 PDF 无法处理。仅限制打印或复制的 PDF 可以处理；结果保存时不再带有这种保护。
* 删除页面后数字签名会失效，因为签名只对未更改的文件有效。
* 如果其他程序更改了已打开的 PDF，PDF Extractor 会在导出前重新加载，并请您重新选择页面。
* Windows 无法替换正在其他程序中打开的文件。此时新的 PDF 会保存，原文件保持不变，并会显示提示。

## 数据与隐私

本程序没有网络功能、遥测或更新检查，只保存自身的设置和调试日志：

| | 设置 | 日志 |
|---|---|---|
| Windows | `%LOCALAPPDATA%\PDF Extractor` | `…\logs` |
| Windows 便携版 | 程序文件夹中的 `data` | `data\logs` |
| Linux | `~/.config/pdf-extractor` | `~/.local/state/pdf-extractor/logs` |

调试日志在首次启动后的 24 小时内启用，之后仅在每次启动后的第一分钟内启用（时长可调，也可始终启用）。日志包含文件名、页码、时间、操作系统和错误，但不包含 PDF 的内容；用户文件夹的路径会替换为 `~`。程序崩溃后，始终会在同一文件夹中保存崩溃报告。

## 自行构建

需要 JDK 17 或更高版本。两个系统的软件包都在 Linux 上构建，另需 `curl`、`python3`、`unzip`、`nsis`、`gcc-mingw-w64-x86-64`、`squashfs-tools` 和 `dpkg-deb`。

```bash
./gradlew run                              # 从源代码启动程序
./gradlew test                             # 自动测试
bash packaging/build_packages.sh           # 所有软件包位于 build/packages/
bash packaging/build_packages.sh windows   # 仅构建一个操作系统
./gradlew screenshots                      # 图片位于 docs/images/
python3 tools/gen_strings.py               # 重新生成全部 11 种语言的文本
```

所有文本都在 `tools/strings/*.py` 中，每个条目并列包含所有语言。

## 第三方软件

[Apache PDFBox](https://pdfbox.apache.org/), [PDFium](https://pdfium.googlesource.com/pdfium/), [Compose Multiplatform](https://github.com/JetBrains/compose-multiplatform), [FileKit](https://github.com/vinceglb/FileKit), [JNA](https://github.com/java-native-access/jna) 以及精简的 [Eclipse Temurin](https://adoptium.net/) Java 运行时。完整列表及许可证见 [packaging/licenses](packaging/licenses/THIRD-PARTY.txt)。

## 许可证

[Apache License 2.0](LICENSE)
