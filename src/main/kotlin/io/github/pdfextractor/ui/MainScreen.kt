package io.github.pdfextractor.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.draganddrop.dragAndDropTarget
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draganddrop.DragAndDropEvent
import androidx.compose.ui.draganddrop.DragAndDropTarget
import androidx.compose.ui.draganddrop.DragData
import androidx.compose.ui.draganddrop.dragData
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pdfextractor.AppDirs
import io.github.pdfextractor.AppInfo
import io.github.pdfextractor.AppLanguage
import io.github.pdfextractor.DebugLog
import io.github.pdfextractor.DesktopIntegration
import io.github.pdfextractor.Extractor
import io.github.pdfextractor.JobBus
import io.github.pdfextractor.JobState
import io.github.pdfextractor.ThemeMode
import io.github.pdfextractor.TimeFmt
import io.github.pdfextractor.Txt
import io.github.pdfextractor.brief
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URI

/** Verbindung zwischen Fensterrahmen (Tastatur, Schließen, zweiter Programmstart) und Inhalt. */
class WindowLink {
    /** Tastenkürzel mit Strg; true = verarbeitet. */
    var onShortcut: (key: Key, shift: Boolean) -> Boolean = { _, _ -> false }
    /** Nimmt Dateien von außen an („Öffnen mit“, zweiter Programmstart); null = gerade nicht möglich. */
    var sink: ((List<File>) -> Unit)? = null
        set(v) { field = v; if (v != null && waiting.isNotEmpty()) { val w = waiting; waiting = emptyList(); v(w) } }
    private var waiting: List<File> = emptyList()

    /** Dateien öffnen – während der Sprachwahl oder eines Exports warten sie, bis es weitergeht. */
    fun open(files: List<File>) { if (files.isNotEmpty()) sink?.invoke(files) ?: run { waiting = files } }
    /** Schließen des Fensters: fragt nach, solange ein Export läuft. */
    var requestExit: () -> Unit = {}
}

/** Fenster, die sich über dem Hauptfenster öffnen. */
enum class Overlay { NONE, SETTINGS, LOGS, ABOUT, DELETE, EXIT, EXITING }

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun MainScreen(
    ex: Extractor, pickers: Pickers, link: WindowLink, theme: ThemeMode, onTheme: (ThemeMode) -> Unit, onExit: () -> Unit, onLanguage: (String) -> Unit,
    /** Nur für Kontrollbilder. */
    startWith: Overlay = Overlay.NONE
) {
    val scope = rememberCoroutineScope()
    val job by JobBus.state.collectAsState()
    val running = job is JobState.Running
    val snackbar = remember { SnackbarHostState() }
    var overlay by remember { mutableStateOf(startWith) }
    var logToView by remember { mutableStateOf<File?>(null) }
    var pickerOpen by remember { mutableStateOf(false) }
    val ready = ex.source != null && !running && !ex.loading

    fun snack(text: String) = scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(text) }

    /** Immer nur ein Dialog des Betriebssystems zur selben Zeit. */
    fun pick(block: suspend () -> Unit) {
        if (pickerOpen) return
        pickerOpen = true
        scope.launch { try { block() } finally { pickerOpen = false } }
    }
    fun openPdf() { if (!running) pick { pickers.file()?.let { ex.open(listOf(it)) } } }
    fun chooseFolder() { if (!running) pick { pickers.folder(tr("output_folder"), ex.outDir ?: ex.source?.file?.parentFile)?.let(ex::chooseOutDir) } }
    fun saveLog(f: File) = pick {
        val target = pickers.save(f.name) ?: return@pick
        val r = withContext(Dispatchers.IO) { runCatching { f.copyTo(target, overwrite = true) } }
        snack(r.fold({ tr("log_saved") }, { tr("error_generic", it.brief()) }))
    }
    fun exportAndDelete() {
        if (!ex.canExport) return
        if (ex.selected.size >= (ex.source?.pageCount ?: 0)) ex.message = tr("err_delete_all") else overlay = Overlay.DELETE
    }

    // ---- Fenster ----
    val anyDialog = overlay != Overlay.NONE || logToView != null || ex.message != null || (!running && job != JobState.Idle)
    val shortcut by rememberUpdatedState<(Key, Boolean) -> Boolean> { key, shift ->
        if (anyDialog) false else when (key) {
            Key.O -> { openPdf(); true }
            Key.A -> { if (ready) if (shift) ex.clearSelection() else ex.selectAll(); true }
            Key.I -> { if (ready) ex.invertSelection(); true }
            Key.E -> { if (shift) exportAndDelete() else ex.export(false); true }
            Key.Plus, Key.Equals, Key.NumPadAdd -> { ex.zoom(1); true }
            Key.Minus, Key.NumPadSubtract -> { ex.zoom(-1); true }
            Key.L -> { overlay = Overlay.LOGS; true }
            Key.Comma -> { overlay = Overlay.SETTINGS; true }
            else -> false
        }
    }
    DisposableEffect(link) {
        link.onShortcut = { k, s -> shortcut(k, s) }
        link.requestExit = { if (JobBus.state.value is JobState.Running) { if (overlay != Overlay.EXITING) overlay = Overlay.EXIT } else onExit() }
        onDispose { link.onShortcut = { _, _ -> false }; link.sink = null; link.requestExit = onExit }
    }
    LaunchedEffect(link, running) { link.sink = if (running) null else { files -> JobBus.state.value = JobState.Idle; ex.open(files) } }
    LaunchedEffect(running) { if (!running && job != JobState.Idle) ex.onJobEnded(job) }

    // ================= Aufbau =================
    var hover by remember { mutableStateOf(false) }
    val currentRunning by rememberUpdatedState(running)
    val target = remember {
        object : DragAndDropTarget {
            override fun onEntered(event: DragAndDropEvent) { hover = true }
            override fun onExited(event: DragAndDropEvent) { hover = false }
            override fun onEnded(event: DragAndDropEvent) { hover = false }
            override fun onDrop(event: DragAndDropEvent): Boolean {
                hover = false
                val files = (event.dragData() as? DragData.FilesList)?.readFiles()?.mapNotNull { runCatching { File(URI(it)) }.getOrNull() }.orEmpty()
                if (files.isEmpty() || currentRunning) return false
                ex.open(files)
                return true
            }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().dragAndDropTarget(shouldStartDragAndDrop = { !currentRunning && it.dragData() is DragData.FilesList }, target = target)
    ) {
        val wide = maxWidth >= 900.dp
        Surface(color = MaterialTheme.colorScheme.background) { Column(Modifier.fillMaxSize()) {
            TopBar { closeMenu ->
                @Composable
                fun entry(text: String, icon: ImageVector, action: () -> Unit) =
                    DropdownMenuItem(text = { Text(text) }, leadingIcon = { Icon(icon, null) }, onClick = { closeMenu(); action() })
                entry(tr("settings_title"), Icons.Default.Settings) { overlay = Overlay.SETTINGS }
                HorizontalDivider()
                entry(tr("menu_logs"), AppIcons.Log) { overlay = Overlay.LOGS }
                entry(tr("menu_log_folder"), AppIcons.Folder) { DesktopIntegration.open(DebugLog.folder) }
                HorizontalDivider()
                entry(tr("menu_about"), Icons.Default.Info) { overlay = Overlay.ABOUT }
            }
            Toolbar(ex, ready, running, onOpen = ::openPdf, onQuit = { link.requestExit() })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                when {
                    ex.source != null -> PageGrid(ex, enabled = !running && !ex.loading, modifier = Modifier.fillMaxSize())
                    !ex.loading -> EmptyState()
                }
                if (ex.loading) CircularProgressIndicator(Modifier.align(Alignment.Center))
                SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter))
            }
            BottomPanel(ex, job, wide, onPickFolder = ::chooseFolder, onExport = { ex.export(false) }, onExportDelete = ::exportAndDelete)
        } }
        if (hover) DropOverlay()
    }

    // ================= Dialoge =================
    val close = { overlay = Overlay.NONE }
    when (overlay) {
        Overlay.NONE -> {}
        Overlay.SETTINGS -> SettingsDialog(
            theme, onTheme, onDismiss = close, onLanguage = { if (it != AppLanguage.code) { close(); onLanguage(it) } }, onLogs = { overlay = Overlay.LOGS }
        )
        Overlay.LOGS -> LogListDialog(
            onDismiss = close, onView = { close(); logToView = it }, onSave = ::saveLog, onFolder = { DesktopIntegration.open(DebugLog.folder) }
        )
        Overlay.DELETE -> ConfirmDialog(
            tr("confirm_delete_title"), tr("confirm_delete_text", ex.selected.size, iso(ex.source?.name.orEmpty())), tr("export_and_delete"), tr("cancel"), close
        ) { ex.export(true) }
        Overlay.EXIT -> ConfirmDialog(tr("quit_title"), tr("quit_text"), tr("quit"), tr("keep_running"), close) {
            ex.cancel()
            overlay = Overlay.EXITING
        }
        Overlay.EXITING -> {
            AlertDialog(onDismissRequest = {}, title = { Text(tr("exit_wait_title")) }, text = { LinearProgressIndicator(Modifier.fillMaxWidth()) }, confirmButton = {})
            LaunchedEffect(Unit) {
                val deadline = System.currentTimeMillis() + 15_000
                while (JobBus.state.value is JobState.Running && System.currentTimeMillis() < deadline) delay(100)
                onExit()
            }
        }
        Overlay.ABOUT -> {
            val licenses = remember { AppDirs.programDir?.let { File(it, "licenses") }?.takeIf { it.isDirectory } }
            AlertDialog(
                onDismissRequest = close,
                title = { Text(iso("${AppInfo.NAME} ${AppInfo.version}")) },
                text = { Text(tr("app_tagline") + "\n\n" + tr("offline_note")) },
                confirmButton = { DefaultButton(tr("ok"), close) },
                dismissButton = licenses?.let { { TextButton(onClick = { DesktopIntegration.open(it) }) { Text(tr("btn_licenses")) } } }
            )
        }
    }
    logToView?.let { f ->
        LogViewerDialog(f, onDismiss = { logToView = null }, onFolder = { DesktopIntegration.open(DebugLog.folder) }, onSave = { saveLog(f) })
    }
    if (overlay != Overlay.EXITING) JobEndDialog(job) { JobBus.state.value = JobState.Idle }
    ex.message?.let { MessageDialog(tr("notice"), it) { ex.message = null } }
}

@Composable
private fun JobEndDialog(job: JobState, onDismiss: () -> Unit) {
    when (job) {
        is JobState.Done -> AlertDialog(
            onDismissRequest = onDismiss, title = { Text(tr("done")) }, text = { SelectionContainer { Text(job.message) } },
            confirmButton = { DefaultButton(tr("ok"), onDismiss) },
            dismissButton = {
                TextButton(onClick = { DesktopIntegration.open(job.file) }) { Text(tr("btn_open_file")) }
                TextButton(onClick = { DesktopIntegration.open(job.file.parentFile) }) { Text(tr("btn_open_folder")) }
            }
        )
        is JobState.Failed -> MessageDialog(tr("error"), job.message + "\n\n" + tr("error_see_log"), onDismiss)
        JobState.Cancelled -> MessageDialog(tr("cancelled"), tr("cancelled_text"), onDismiss)
        JobState.Idle, is JobState.Running -> {}
    }
}

// ================= Kopf =================

@Composable
private fun TopBar(menu: @Composable (close: () -> Unit) -> Unit) {
    var open by remember { mutableStateOf(false) }
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.red < 0.5f
    Surface(color = if (dark) scheme.primaryContainer else scheme.primary, contentColor = if (dark) scheme.onPrimaryContainer else scheme.onPrimary) {
        Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(AppInfo.NAME, Modifier.weight(1f), fontSize = 19.sp, maxLines = 1)
            Box {
                IconButton(onClick = { open = true }) { Icon(Icons.Default.MoreVert, tr("menu"), tint = LocalContentColor.current) }
                DropdownMenu(expanded = open, onDismissRequest = { open = false }) { menu { open = false } }
            }
        }
    }
}

/** Hauptschaltflächen, Dateiname mit Seitenzahl und Auswahl-Knöpfe. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Toolbar(ex: Extractor, ready: Boolean, running: Boolean, onOpen: () -> Unit, onQuit: () -> Unit) {
    val src = ex.source
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onOpen, enabled = !running) { ButtonContent(AppIcons.Open, tr("open_pdf")) }
            OutlinedButton(onClick = { ex.reset() }, enabled = !running) { ButtonContent(AppIcons.Reset, tr("reset")) }
            OutlinedButton(onClick = onQuit) { ButtonContent(AppIcons.Power, tr("quit")) }
            if (src != null) {
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val pad = PaddingValues(horizontal = 12.dp)
                    TextButton(onClick = { ex.selectAll() }, enabled = ready, contentPadding = pad) { Text(tr("all")) }
                    TextButton(onClick = { ex.clearSelection() }, enabled = ready, contentPadding = pad) { Text(tr("none")) }
                    TextButton(onClick = { ex.invertSelection() }, enabled = ready, contentPadding = pad) { Text(tr("invert")) }
                    IconButton(onClick = { ex.zoom(-1) }, enabled = ex.thumbSize > 0) { Icon(AppIcons.ZoomOut, tr("thumbs_smaller")) }
                    IconButton(onClick = { ex.zoom(1) }, enabled = ex.thumbSize < Extractor.THUMB_SIZES.lastIndex) { Icon(AppIcons.ZoomIn, tr("thumbs_larger")) }
                }
            }
        }
        if (src != null) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    iso(src.name), Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.MiddleEllipsis
                )
                Text("  ·  " + tr("pages_selected", src.pageCount, ex.selected.size), style = MaterialTheme.typography.bodyMedium, maxLines = 1)
            }
            Hint(tr("grid_hint"))
        }
    }
}

@Composable
private fun RowScope.ButtonContent(icon: ImageVector, text: String) {
    Icon(icon, null, Modifier.size(18.dp))
    Spacer(Modifier.width(8.dp))
    Text(text, maxLines = 1)
}

// ================= Mitte =================

@Composable
private fun EmptyState() {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface,
            modifier = Modifier.widthIn(max = 720.dp).fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
        ) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("howto_title"), style = MaterialTheme.typography.titleMedium)
                listOf("howto_1", "howto_2", "howto_3", "howto_4").forEach { Text(tr(it)) }
            }
        }
        Hint(tr("offline_note"), Modifier.widthIn(max = 720.dp))
    }
}

@Composable
private fun DropOverlay() {
    val c = MaterialTheme.colorScheme
    Box(Modifier.fillMaxSize().background(c.background.copy(alpha = 0.88f)).padding(24.dp).border(3.dp, c.primary, RoundedCornerShape(20.dp)), Alignment.Center) {
        Text(tr("drop_hint"), style = MaterialTheme.typography.headlineSmall, color = c.primary)
    }
}

// ================= Fuß: Ausgabeordner, Export, Fortschritt =================

@Composable
private fun BottomPanel(
    ex: Extractor, job: JobState, wide: Boolean, onPickFolder: () -> Unit, onExport: () -> Unit, onExportDelete: () -> Unit
) {
    val running = job is JobState.Running
    val output: @Composable (Modifier) -> Unit = { m ->
        Row(m, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f, fill = false)) {
                Text(tr("output_folder"), style = MaterialTheme.typography.labelSmall)
                Text(ex.outputLabel(), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(6.dp))
            TextButton(onClick = onPickFolder, enabled = !running) { Text(tr("choose")) }
            if (ex.outDir != null) TextButton(onClick = { ex.chooseOutDir(null) }, enabled = !running) { Text(tr("standard")) }
        }
    }
    val actions: @Composable (Modifier) -> Unit = { m ->
        if (job is JobState.Running) ProgressBlock(job, m) { ex.cancel() }
        else Row(m, horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End)) {
            val b = if (wide) Modifier else Modifier.weight(1f)
            Button(onClick = onExport, enabled = ex.canExport, modifier = b.heightIn(min = 44.dp)) { Text(tr("export"), textAlign = TextAlign.Center) }
            Button(
                onClick = onExportDelete, enabled = ex.canExport, modifier = b.heightIn(min = 44.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary, contentColor = MaterialTheme.colorScheme.onTertiary)
            ) { Text(tr("export_and_delete"), textAlign = TextAlign.Center, maxLines = 2) }
        }
    }
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
        if (wide) Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            output(Modifier.weight(1f))
            Spacer(Modifier.width(20.dp))
            actions(if (running) Modifier.weight(1.1f) else Modifier)
        } else Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            output(Modifier.fillMaxWidth())
            actions(Modifier.fillMaxWidth())
        }
    }
}

/** Fortschrittsleiste mit Prozent, vergangener Zeit und geschätzter Restzeit. */
@Composable
private fun ProgressBlock(job: JobState.Running, modifier: Modifier, onCancel: () -> Unit) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(job.startedAt) { while (true) { now = System.currentTimeMillis(); delay(500) } }
    val elapsed = (now - job.startedAt).coerceAtLeast(0)
    val rest = TimeFmt.remaining(job.fraction, elapsed)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(job.message, style = MaterialTheme.typography.bodySmall, maxLines = 1)
        val percent = tr("percent", (job.fraction * 100).toInt())
        LinearProgressIndicator(progress = { job.fraction }, modifier = Modifier.fillMaxWidth().semantics { contentDescription = percent })
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(percent, fontWeight = FontWeight.Bold)
            Text(
                "   " + tr("elapsed", Txt.num(TimeFmt.format(elapsed))) + "  ·  " +
                    (rest?.let { tr("remaining", Txt.num(TimeFmt.format(it))) } ?: tr("remaining_calc")),
                Modifier.weight(1f), style = MaterialTheme.typography.bodySmall
            )
            OutlinedButton(onClick = onCancel) { Text(tr("cancel")) }
        }
    }
}
