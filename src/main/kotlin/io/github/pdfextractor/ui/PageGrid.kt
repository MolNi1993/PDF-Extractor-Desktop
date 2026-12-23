package io.github.pdfextractor.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.VerticalScrollbar
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.rememberScrollbarAdapter
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.pdfextractor.Extractor
import kotlinx.coroutines.delay

/** Breite zu Höhe einer Kachel, etwas schmaler als ein A4-Blatt (wie in der Android-App). */
private const val CELL_RATIO = 0.72f

/** Seitenübersicht: Klick markiert, Umschalt+Klick (oder langer Druck) markiert einen Bereich, Strg+Mausrad ändert die Größe. */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun PageGrid(ex: Extractor, enabled: Boolean, modifier: Modifier = Modifier) {
    val state = remember(ex.source?.file) { LazyGridState() }
    val count = ex.source?.pageCount ?: 0
    Box(
        modifier.onPointerEvent(PointerEventType.Scroll, PointerEventPass.Initial) { e ->
            if (!e.keyboardModifiers.isCtrlPressed) return@onPointerEvent
            val dy = e.changes.first().scrollDelta.y
            if (dy != 0f) ex.zoom(if (dy < 0) 1 else -1)
            e.changes.forEach { it.consume() }
        }
    ) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(Extractor.THUMB_SIZES[ex.thumbSize].dp), state = state, modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 20.dp, top = 6.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(count, key = { it }) { i -> PageCell(ex, i, i in ex.selected, enabled) }
        }
        VerticalScrollbar(rememberScrollbarAdapter(state), Modifier.align(Alignment.CenterEnd).fillMaxHeight().padding(end = 4.dp))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PageCell(ex: Extractor, index: Int, selected: Boolean, enabled: Boolean) {
    var image by remember(ex.docVersion) { mutableStateOf(ex.images[index]) }
    var width by remember { mutableIntStateOf(0) }
    val renderer = ex.renderer
    LaunchedEffect(ex.docVersion, renderer, width) {
        if (renderer == null || width == 0) return@LaunchedEffect
        // In Stufen zeichnen, damit nicht jede kleine Größenänderung des Fensters alle Seiten neu berechnet
        val w = (width + 63) / 64 * 64
        val h = (w / CELL_RATIO).toInt()
        val old = image
        if (old != null) {
            if (maxOf(old.width / w.toFloat(), old.height / h.toFloat()) in 0.98f..1.8f) return@LaunchedEffect
            delay(150)
        }
        renderer.render(index, w, h)?.let { ex.images[index] = it; image = it }
    }
    val scheme = MaterialTheme.colorScheme
    val accent = if (scheme.background.red < 0.5f) Color(0xFF5C6BE0) else scheme.primary // auf weißem Papier gut sichtbar
    val label = tr("page_n", index + 1)
    val keys = LocalWindowInfo.current
    Box(
        Modifier.aspectRatio(CELL_RATIO).clip(RoundedCornerShape(5.dp)).background(Color.White)
            .border(if (selected) 4.dp else 1.dp, if (selected) accent else Color(0xFFB0B4C0), RoundedCornerShape(5.dp))
            .onSizeChanged { width = it.width }
            .semantics { contentDescription = label; this.selected = selected }
            .combinedClickable(
                enabled = enabled,
                onClick = { if (keys.keyboardModifiers.isShiftPressed) ex.selectRangeTo(index) else ex.toggle(index) },
                onLongClick = { ex.selectRangeTo(index) }
            )
    ) {
        image?.let { Image(it, null, Modifier.fillMaxSize().padding(2.dp), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium) }
        if (selected) Box(Modifier.fillMaxSize().background(accent.copy(alpha = 0.18f)))
        Box(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(RoundedCornerShape(6.dp)).background(Color(0xCC555555))
                .padding(horizontal = 9.dp, vertical = 1.dp)
        ) { Text("${index + 1}", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
        if (selected) Box(
            Modifier.align(Alignment.TopStart).padding(8.dp).size(24.dp).clip(CircleShape).background(accent), contentAlignment = Alignment.Center
        ) { Icon(Icons.Default.Check, null, Modifier.size(17.dp), tint = Color.White) }
    }
}
