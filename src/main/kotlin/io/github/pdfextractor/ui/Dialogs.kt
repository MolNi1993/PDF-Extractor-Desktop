package io.github.pdfextractor.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import io.github.pdfextractor.AppInfo
import io.github.pdfextractor.AppLanguage
import io.github.pdfextractor.DebugLog
import io.github.pdfextractor.LogPolicy
import io.github.pdfextractor.Prefs
import io.github.pdfextractor.ThemeMode
import io.github.pdfextractor.brief
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.text.DateFormat
import java.util.Date

/** Bestätigungsknopf, der sofort den Fokus hat: Die Eingabetaste schließt den Hinweis. */
@Composable
internal fun DefaultButton(text: String, onClick: () -> Unit) {
    val focus = remember { FocusRequester() }
    TextButton(onClick = onClick, modifier = Modifier.focusRequester(focus)) { Text(text) }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
}

/** Hinweis mit einem Knopf. */
@Composable
internal fun MessageDialog(title: String, text: String, onDismiss: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, title = { Text(title) },
    text = { Text(text, Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) },
    confirmButton = { DefaultButton(tr("ok"), onDismiss) }
)

/** Rückfrage mit zwei Knöpfen. */
@Composable
internal fun ConfirmDialog(title: String?, text: String, yes: String, no: String, onDismiss: () -> Unit, onYes: () -> Unit) = AlertDialog(
    onDismissRequest = onDismiss, title = title?.let { { Text(it) } }, text = { Text(text) },
    confirmButton = { TextButton(onClick = { onDismiss(); onYes() }) { Text(yes) } },
    dismissButton = { TextButton(onClick = onDismiss) { Text(no) } }
)

// ================= Einstellungen =================

/** Einstellungen: Sprache (Liste standardmäßig eingeklappt), Farbschema und Debug-Protokoll. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingsDialog(
    theme: ThemeMode, onTheme: (ThemeMode) -> Unit, onDismiss: () -> Unit, onLanguage: (String) -> Unit, onLogs: () -> Unit
) {
    val current = AppLanguage.code
    var open by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(16.dp).widthIn(max = 600.dp).fillMaxWidth()
        ) {
            Column(Modifier.padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 12.dp)) {
                Text(tr("settings_title"), style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(8.dp))
                Box(Modifier.weight(1f, fill = false)) {
                    Column(Modifier.verticalScroll(scroll).padding(end = 14.dp)) {
                        // ---- Sprache ----
                        Row(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                .clickable(onClickLabel = tr(if (open) "settings_language_collapse" else "settings_language_expand")) { open = !open }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(tr("settings_language"), style = MaterialTheme.typography.titleMedium)
                                Text(tr("settings_language_header", iso(AppLanguage.nativeNames.getValue(current))), style = MaterialTheme.typography.bodyMedium)
                            }
                            Icon(
                                Icons.Default.KeyboardArrowDown, tr(if (open) "settings_language_collapse" else "settings_language_expand"),
                                Modifier.rotate(if (open) 180f else 0f)
                            )
                        }
                        AnimatedVisibility(open) { Column { LanguageOptions(current, onLanguage) } }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        // ---- Farbschema ----
                        Text(tr("theme_title"), style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(ThemeMode.SYSTEM to "theme_system", ThemeMode.LIGHT to "theme_light", ThemeMode.DARK to "theme_dark").forEach { (m, label) ->
                                FilterChip(selected = theme == m, onClick = { onTheme(m) }, label = { Text(tr(label)) })
                            }
                        }
                        HorizontalDivider(Modifier.padding(vertical = 10.dp))
                        // ---- Debug-Protokoll ----
                        LogSettings()
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = onLogs, modifier = Modifier.fillMaxWidth()) {
                            Icon(AppIcons.Log, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(tr("settings_log_open"))
                        }
                    }
                    VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.matchParentSize().wrapContentWidth(Alignment.End))
                }
                TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text(tr("close")) }
            }
        }
    }
}

@Composable
private fun LogSettings() {
    var manual by remember { mutableStateOf(DebugLog.manual) }
    var permanent by remember { mutableStateOf(Prefs.logPermanent) }
    var minutes by remember { mutableStateOf(Prefs.logMinutes.toString()) }
    var status by remember { mutableStateOf(logStatus()) }
    val valid = minutes.trim().toIntOrNull()?.let { it in LogPolicy.MIN_MINUTES..LogPolicy.MAX_MINUTES } == true
    LaunchedEffect(manual, permanent, minutes) { while (true) { status = logStatus(); delay(1_000) } }

    Text(tr("settings_log"), style = MaterialTheme.typography.titleMedium)
    Hint(tr("settings_log_rule"))
    Spacer(Modifier.height(6.dp))
    Text(status, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
    Spacer(Modifier.height(6.dp))
    SwitchRow(tr("settings_log_manual"), tr("settings_log_manual_hint"), manual) { manual = it; DebugLog.activate(it) }
    Spacer(Modifier.height(6.dp))
    OutlinedTextField(
        value = minutes, enabled = !permanent, singleLine = true, isError = !valid, modifier = Modifier.fillMaxWidth(),
        onValueChange = { t ->
            minutes = t
            t.trim().toIntOrNull()?.takeIf { it in LogPolicy.MIN_MINUTES..LogPolicy.MAX_MINUTES && it != Prefs.logMinutes }?.let {
                Prefs.logMinutes = it
                DebugLog.line("Logging minutes after start: $it")
            }
        },
        label = { Text(tr("settings_log_minutes")) },
        supportingText = { Text(tr(if (valid) "settings_log_minutes_hint" else "settings_log_minutes_invalid")) }
    )
    SwitchRow(tr("settings_log_permanent"), null, permanent) {
        permanent = it
        Prefs.logPermanent = it
        DebugLog.line("Permanent logging: $it")
    }
}

private fun logStatus(): String {
    val st = DebugLog.status()
    return when {
        !st.active -> tr("settings_log_status_inactive")
        st.reason == LogPolicy.Reason.PERMANENT -> tr("settings_log_status_permanent")
        st.reason == LogPolicy.Reason.MANUAL -> tr("settings_log_status_manual")
        else -> {
            val until = Date(st.until)
            val day = DateFormat.getDateInstance(DateFormat.SHORT, AppLanguage.locale)
            val time = DateFormat.getTimeInstance(DateFormat.SHORT, AppLanguage.locale).format(until)
            val sameDay = day.format(until) == day.format(Date())
            tr("settings_log_status_active_until", iso(if (sameDay) time else day.format(until) + " " + time))
        }
    }
}

/** Die 11 Sprachen, jede mit ihrem eigenen Namen. */
@Composable
internal fun LanguageOptions(current: String, onPick: (String) -> Unit) {
    AppLanguage.ordered.forEach { code ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 38.dp).clip(RoundedCornerShape(8.dp))
                .selectable(selected = code == current, onClick = { onPick(code) }, role = Role.RadioButton).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RadioButton(selected = code == current, onClick = null)
            Spacer(Modifier.width(12.dp))
            Text(
                AppLanguage.nativeNames.getValue(code), style = MaterialTheme.typography.bodyLarge,
                fontWeight = if (code == current) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

// ================= Sprachwahl beim ersten Start =================

@Composable
fun LanguageScreen(current: String, onPick: (String) -> Unit, onContinue: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column(
            Modifier.fillMaxSize().wrapContentWidth().widthIn(max = 560.dp).padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Extract, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                Spacer(Modifier.width(12.dp))
                Text(AppInfo.NAME, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
            }
            Spacer(Modifier.height(12.dp))
            Text(tr("lang_pick_title"), style = MaterialTheme.typography.titleLarge)
            Hint(tr("lang_pick_hint"))
            Spacer(Modifier.height(12.dp))
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow, shape = RoundedCornerShape(20.dp),
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth()
            ) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(12.dp)) { LanguageOptions(current, onPick) }
            }
            Spacer(Modifier.height(14.dp))
            Button(onClick = onContinue, modifier = Modifier.fillMaxWidth().height(48.dp)) { Text(tr("lang_pick_continue")) }
        }
    }
}

// ================= Protokolle =================

private fun sizeText(bytes: Long): String = String.format(AppLanguage.locale, "%.1f KB", bytes / 1024.0)

/** Liste der Debug-Protokolle: anzeigen, speichern, löschen. */
@Composable
internal fun LogListDialog(onDismiss: () -> Unit, onView: (File) -> Unit, onSave: (File) -> Unit, onFolder: () -> Unit) {
    var files by remember { mutableStateOf(DebugLog.listLogs()) }
    var confirmAll by remember { mutableStateOf(false) }
    val fmt = remember { DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, AppLanguage.locale) }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.padding(16.dp).widthIn(max = 720.dp).fillMaxWidth()
        ) {
            Column(Modifier.padding(20.dp)) {
                Text(tr("menu_logs"), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (files.isEmpty()) Text(tr("log_empty"), style = MaterialTheme.typography.bodyMedium)
                else ScrollList(Modifier.weight(1f, fill = false).heightIn(max = 460.dp)) {
                    items(files, key = { it.name }) { f ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(iso(f.name), style = MaterialTheme.typography.bodyMedium)
                                Hint(iso(fmt.format(Date(f.lastModified()))) + "  ·  " + iso(sizeText(f.length())))
                            }
                            TextButton(onClick = { onView(f) }) { Text(tr("log_view")) }
                            TextButton(onClick = { onSave(f) }) { Text(tr("log_save")) }
                            TextButton(onClick = { DebugLog.delete(f); files = DebugLog.listLogs() }) { Text(tr("log_delete")) }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = files.isNotEmpty(), onClick = { confirmAll = true }) { Text(tr("log_delete_all")) }
                    TextButton(onClick = onFolder) { Text(tr("menu_log_folder")) }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = onDismiss) { Text(tr("close")) }
                }
            }
        }
    }
    if (confirmAll) ConfirmDialog(null, tr("log_delete_all_confirm"), tr("log_delete"), tr("cancel"), { confirmAll = false }) {
        DebugLog.deleteAll()
        files = DebugLog.listLogs()
    }
}

@Composable
internal fun LogViewerDialog(file: File, onDismiss: () -> Unit, onFolder: () -> Unit, onSave: () -> Unit) {
    var text by remember(file) { mutableStateOf("") }
    LaunchedEffect(file) {
        text = withContext(Dispatchers.IO) {
            runCatching {
                val len = file.length()
                val max = 400_000L
                if (len <= max) file.readText()
                else tr("log_truncated") + "\n\n" + file.inputStream().use { it.skip(len - max); it.readBytes().decodeToString() }
            }.getOrElse { tr("log_read_error", iso(it.brief())) }
        }
    }
    val scroll = rememberScrollState()
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(0.88f).fillMaxHeight(0.9f)
        ) {
            Column(Modifier.padding(16.dp)) {
                Text(iso(file.name), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLowest, shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) {
                    // Protokolle sind englisch und stehen auch in Arabisch und Urdu links
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box {
                            SelectionContainer {
                                Text(
                                    text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 17.sp,
                                    modifier = Modifier.fillMaxSize().verticalScroll(scroll).padding(10.dp)
                                )
                            }
                            VerticalScrollbar(rememberScrollbarAdapter(scroll), Modifier.align(Alignment.CenterEnd).fillMaxHeight())
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row {
                    TextButton(onClick = onFolder) { Text(tr("log_show_in_folder")) }
                    TextButton(onClick = onSave) { Text(tr("log_save")) }
                    Spacer(Modifier.weight(1f))
                    Button(onClick = onDismiss) { Text(tr("close")) }
                }
            }
        }
    }
}
