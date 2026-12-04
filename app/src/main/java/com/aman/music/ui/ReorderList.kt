package com.aman.music.ui

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.zIndex
import com.aman.music.data.Song
import com.aman.music.ui.theme.LocalReduceMotion

/**
 * LazyColumn with drag-and-drop reordering through a handle ([row] receives the handle Modifier).
 * The order changes on screen while dragging; [onMove] is called once with the final (from, to) when the finger lifts.
 * No auto-scroll while dragging: for long lists use the Move up / Move down menu items.
 */
@Composable
fun <T : Any> ReorderableList(
    items: List<T>, key: (T) -> Any, onMove: (Int, Int) -> Unit, modifier: Modifier = Modifier,
    header: LazyListScope.() -> Unit = {},
    row: @Composable (item: T, index: Int, handle: Modifier, dragging: Boolean) -> Unit
) {
    val reduce = LocalReduceMotion.current
    val state = rememberLazyListState()
    val local = remember(items) { items.toMutableStateList() }
    var dragKey by remember { mutableStateOf<Any?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var startIndex by remember { mutableIntStateOf(-1) }
    var staleOffset by remember { mutableStateOf<Int?>(null) }

    fun finish() {
        val k = dragKey
        val end = if (k == null) -1 else local.indexOfFirst { key(it) == k }
        if (startIndex >= 0 && end >= 0 && end != startIndex) onMove(startIndex, end)
        dragKey = null; dragOffset = 0f; startIndex = -1; staleOffset = null
    }
    fun dragBy(dy: Float) {
        val k = dragKey ?: return
        dragOffset += dy
        val infos = state.layoutInfo.visibleItemsInfo
        val cur = infos.firstOrNull { it.key == k } ?: return
        if (cur.offset == staleOffset) return            // layout has not caught up with the last swap yet
        staleOffset = null
        val centre = cur.offset + dragOffset + cur.size / 2f
        val target = infos.firstOrNull { it.key != k && centre >= it.offset && centre <= it.offset + it.size } ?: return
        val from = local.indexOfFirst { key(it) == k }
        val to = local.indexOfFirst { key(it) == target.key }
        if (from < 0 || to < 0) return                   // header rows are not drop targets
        local.add(to, local.removeAt(from))
        dragOffset += (cur.offset - target.offset)       // keep the dragged row under the finger
        staleOffset = cur.offset
    }

    LazyColumn(modifier, state) {
        header()
        itemsIndexed(local, key = { _, x -> key(x) }) { i, item ->
            val k = key(item)
            val dragging = dragKey == k
            val handle = Modifier.pointerInput(k, local) {
                detectDragGestures(
                    onDragStart = { dragKey = k; dragOffset = 0f; staleOffset = null; startIndex = local.indexOfFirst { key(it) == k } },
                    onDragEnd = { finish() }, onDragCancel = { finish() },
                    onDrag = { change, amount -> change.consume(); dragBy(amount.y) }
                )
            }
            Box(
                if (dragging) Modifier.zIndex(1f).graphicsLayer { translationY = dragOffset }
                else if (reduce) Modifier else Modifier.animateItem()
            ) { row(item, i, handle, dragging) }
        }
    }
}

/** Playlist contents: drag handle plus Move up / Move down / Remove in the song menu. */
@Composable
fun ReorderableSongList(
    songs: List<Song>, currentId: String?, onMove: (Int, Int) -> Unit, removeFromList: (Song) -> Unit,
    header: LazyListScope.() -> Unit
) {
    val a = LocalActions.current
    ReorderableList(songs, key = { it.id }, onMove = onMove, modifier = Modifier.fillMaxSize(), header = header) { s, i, handle, _ ->
        SongRow(
            s, s.id.toString() == currentId, { a.play(songs, i) }, { removeFromList(s) }, handle,
            if (i > 0) ({ onMove(i, i - 1) }) else null,
            if (i < songs.lastIndex) ({ onMove(i, i + 1) }) else null
        )
    }
}
