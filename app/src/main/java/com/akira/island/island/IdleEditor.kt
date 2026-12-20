package com.akira.island.island

import android.content.Context
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.tr
import com.akira.island.data.IslandSettings
import com.akira.island.data.QuickAction
import com.akira.island.data.SettingsRepo
import kotlin.math.abs

private const val WIDE = 1
private const val TALL = 2

/** The pen above the idle card's buttons: edit mode lets every button be resized and moved. */
@Composable
internal fun QuickEditBar(editing: Boolean, customized: Boolean, onEditing: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (editing) {
            Text(tr("Тяните кнопку, чтобы переместить; уголок — размер", "Drag a button to move it; the corner resizes"),
                color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp, modifier = Modifier.weight(1f))
            if (customized) Text(tr("Сброс", "Reset"), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp,
                modifier = Modifier.clip(CircleShape).clickable {
                    SettingsRepo.update { copy(quickSizes = emptyMap()) }
                }.padding(horizontal = 10.dp, vertical = 6.dp))
        } else Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(30.dp).clip(CircleShape)
                .background(if (editing) Color.White else Color.White.copy(alpha = 0.14f))
                .clickable { onEditing(!editing) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (editing) Icons.Rounded.Check else Icons.Rounded.Edit,
                if (editing) tr("Готово", "Done") else tr("Изменить", "Edit"),
                tint = if (editing) Color.Black else Color.White, modifier = Modifier.size(16.dp))
        }
    }
}

/** Quick buttons as a two-column grid: a button can be double width and/or double height, like in a control centre. */
@Composable
internal fun QuickGrid(s: IslandSettings, actions: List<QuickAction>, context: Context, spacing: androidx.compose.ui.unit.Dp,
    compact: Boolean, editing: Boolean) {
    val tiles = actions.filter { it != QuickAction.TIMER }
    if (tiles.isEmpty()) return
    val sizes = s.quickSizes
    fun code(a: QuickAction) = sizes[a.name] ?: 0
    val rows = ArrayList<List<QuickAction>>()
    var current = ArrayList<QuickAction>()
    var used = 0
    for (a in tiles) {
        val span = if (code(a) and WIDE != 0) 2 else 1
        if (used + span > 2) { rows += current; current = ArrayList(); used = 0 }
        current += a; used += span
    }
    if (current.isNotEmpty()) rows += current
    val base = if (compact) 36.dp else 42.dp

    fun move(a: QuickAction, by: Int) {
        val list = tiles.toMutableList()
        val from = list.indexOf(a)
        val to = (from + by).coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        list.add(to, list.removeAt(from))
        SettingsRepo.update { copy(quickActions = (if (QuickAction.TIMER in quickActions) listOf(QuickAction.TIMER) else emptyList()) + list) }
    }
    fun resize(a: QuickAction, wide: Boolean?, tall: Boolean?) {
        val old = code(a)
        var c = old
        if (wide != null) c = if (wide) c or WIDE else c and WIDE.inv()
        if (tall != null) c = if (tall) c or TALL else c and TALL.inv()
        if (c != old) SettingsRepo.update { copy(quickSizes = quickSizes + (a.name to c)) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        rows.forEach { row ->
            val tall = row.any { code(it) and TALL != 0 }
            val rowHeight = if (tall) base * 2 + spacing else base
            Row(Modifier.height(rowHeight), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { a ->
                    val wide = code(a) and WIDE != 0
                    Box(Modifier.weight(if (wide) 2f else 1f).height(rowHeight)) {
                        EditableTile(a, context, compact, editing, rowHeight,
                            onMove = { move(a, it) }, onResize = { w, t -> resize(a, w, t) })
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableTile(a: QuickAction, context: Context, compact: Boolean, editing: Boolean,
    height: androidx.compose.ui.unit.Dp, onMove: (Int) -> Unit, onResize: (Boolean?, Boolean?) -> Unit) {
    val move by rememberUpdatedState(onMove)
    val resize by rememberUpdatedState(onResize)
    val wiggle = rememberInfiniteTransition(label = "wiggle").animateFloat(
        -1.1f, 1.1f, infiniteRepeatable(tween(130), RepeatMode.Reverse), label = "wiggleAngle")
    val step = with(LocalDensity.current) { 56.dp.toPx() }
    Box(Modifier.fillMaxWidth().height(height).graphicsLayer { if (editing) rotationZ = wiggle.value }) {
        QuickButton(a, context, Modifier.matchParentSize(), compact = compact)
        if (editing) {
            // Covers the button so a tap does not trigger it; dragging moves it to another place in the grid.
            Box(Modifier.matchParentSize().pointerInput(a) {
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDragEnd = {
                        when {
                            abs(dx) >= abs(dy) && abs(dx) > step -> move(if (dx > 0) 1 else -1)
                            abs(dy) > abs(dx) && abs(dy) > step * 0.7f -> move(if (dy > 0) 2 else -2)
                        }
                    },
                ) { change, drag -> change.consume(); dx += drag.x; dy += drag.y }
            }.background(Color.White.copy(alpha = 0.06f), CircleShape))
            // The corner handle resizes: drag out for bigger, in for smaller, on either axis.
            Box(
                Modifier.align(Alignment.BottomEnd).padding(2.dp).size(22.dp).clip(CircleShape)
                    .background(Color.White).pointerInput(a) {
                        var dx = 0f
                        var dy = 0f
                        detectDragGestures(onDragStart = { dx = 0f; dy = 0f }, onDragEnd = {
                            val wide = if (abs(dx) > 28.dp.toPx()) dx > 0 else null
                            val tall = if (abs(dy) > 22.dp.toPx()) dy > 0 else null
                            if (wide != null || tall != null) resize(wide, tall)
                        }) { change, drag -> change.consume(); dx += drag.x; dy += drag.y }
                    },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Rounded.OpenInFull, null, tint = Color.Black, modifier = Modifier.size(12.dp)) }
        }
    }
}
