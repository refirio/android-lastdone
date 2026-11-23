package org.refirio.lastdone.ui.home

import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.min
import kotlinx.coroutines.delay

internal class HomeDragGesture(private val listState: LazyListState, private val viewModel: HomeViewModel) {
    var activeId by mutableStateOf<String?>(null)
        private set
    private var pointerY by mutableFloatStateOf(0f)
    private var grabOffset = 0f
    private var rowHeight = 0

    fun Modifier.reorderOnLongPress(): Modifier = pointerInput(this@HomeDragGesture) {
        detectDragGesturesAfterLongPress(
            onDragStart = { position ->
                val row = listState.layoutInfo.visibleItemsInfo.firstOrNull {
                    it.key is String && position.y >= it.offset && position.y < it.offset + it.size
                }
                val id = row?.key as? String
                if (row != null && id != null && viewModel.beginDrag(id)) {
                    pointerY = position.y
                    grabOffset = position.y - row.offset
                    rowHeight = row.size
                    activeId = id
                }
            },
            onDrag = { change, amount ->
                if (activeId != null) {
                    change.consume()
                    pointerY += amount.y
                    updateTarget()
                }
            },
            onDragEnd = {
                if (activeId != null) viewModel.finishDrag()
                clear()
            },
            onDragCancel = {
                viewModel.cancelDrag()
                clear()
            },
        )
    }

    fun clear() {
        activeId = null
    }

    fun translation(id: String): Float {
        if (id != activeId) return 0f
        val row = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == id } ?: return 0f
        return pointerY - grabOffset - row.offset
    }

    suspend fun autoScroll(edgeSize: Float, maxSpeed: Float) {
        var previous = System.nanoTime()
        while (activeId != null) {
            delay(16)
            val now = System.nanoTime()
            if (activeId == null) break
            val layout = listState.layoutInfo
            val zone = min(edgeSize, (layout.viewportEndOffset - layout.viewportStartOffset) / 2f)
            if (zone <= 0f) continue
            val top = (layout.viewportStartOffset + zone - pointerY).coerceIn(0f, zone)
            val bottom = (pointerY - layout.viewportEndOffset + zone).coerceIn(0f, zone)
            val seconds = ((now - previous) / 1_000_000_000f).coerceAtMost(0.05f)
            previous = now
            val distance = (bottom - top) / zone * maxSpeed * seconds
            if (distance != 0f) {
                if ((distance > 0 && listState.canScrollForward) ||
                    (distance < 0 && listState.canScrollBackward)
                ) {
                    listState.scrollBy(distance)
                }
                updateTarget()
            }
        }
    }

    private fun updateTarget() {
        val id = activeId ?: return
        val layout = listState.layoutInfo
        val center = (pointerY - grabOffset + rowHeight / 2f)
            .coerceIn(layout.viewportStartOffset.toFloat(), maxOf(layout.viewportStartOffset, layout.viewportEndOffset - 1).toFloat())
        val rows = layout.visibleItemsInfo.filter { it.key is String }
        val current = rows.firstOrNull { it.key == id }
        val target = rows.firstOrNull { center >= it.offset && center < it.offset + it.size }
            ?: rows.lastOrNull()?.takeIf { !listState.canScrollForward && center >= it.offset + it.size }
            ?: rows.firstOrNull()?.takeIf { !listState.canScrollBackward && center < it.offset }
            ?: return
        if (target.key == id) return
        // Cross the target's midpoint before displacing it.
        val targetMidpoint = target.offset + target.size / 2f
        if (current == null || (target.index > current.index && center >= targetMidpoint) ||
            (target.index < current.index && center <= targetMidpoint)
        ) {
            viewModel.moveDrag(target.key as String)
        }
    }
}
