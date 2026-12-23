package io.github.pdfextractor.ui

import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import io.github.pdfextractor.Txt

/** Übersetzter Text in der Oberflächensprache. */
internal fun tr(id: String, vararg args: Any?): String = Txt.get(id, *args)

/** Pfade und Dateinamen als eigene Leserichtung einbetten – nötig in Arabisch/Urdu. */
internal fun iso(s: String) = Txt.iso(s)

/** Nebentext in gedämpfter Farbe. */
@Composable
internal fun Hint(text: String, modifier: Modifier = Modifier) =
    Text(text, modifier, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

/** Beschriftung mit Schalter; die ganze Zeile ist anklickbar. */
@Composable
internal fun SwitchRow(title: String, hint: String?, checked: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
            .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (hint != null) Hint(hint)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = null, enabled = enabled,
            // Auch während eines Laufs soll „an“ als „an“ erkennbar bleiben
            colors = SwitchDefaults.colors(disabledCheckedTrackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.38f))
        )
    }
}

/** Liste mit Bildlaufleiste. */
@Composable
internal fun ScrollList(modifier: Modifier, state: LazyListState = rememberLazyListState(), content: LazyListScope.() -> Unit) {
    Box(modifier) {
        LazyColumn(Modifier.fillMaxWidth().padding(end = 12.dp), state = state, content = content)
        // Die Leiste richtet sich nach der Liste, nicht umgekehrt: Kurze Listen bleiben kurz
        Box(Modifier.matchParentSize()) { VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight()) }
    }
}
