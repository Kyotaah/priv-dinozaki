package com.akira.island.island

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.tr
import com.akira.island.data.IslandSettings
import com.akira.island.data.QuickAction
import com.akira.island.data.SettingsRepo
import kotlin.math.abs

private const val WIDE = 1
private const val TALL = 2

/** Compact edit toggle placed in the idle card's upper-right corner, above the battery. */
@Composable
internal fun QuickEditButton(editing: Boolean, customized: Boolean, onEditing: (Boolean) -> Unit) {
    Box(
        Modifier.size(32.dp).clip(CircleShape)
            .background(if (editing) Color.White else Color.White.copy(alpha = 0.14f))
            .clickable { onEditing(!editing) },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (editing) Icons.Rounded.Check else Icons.Rounded.Edit,
            if (editing) tr("Готово", "Done") else tr("Изменить", "Edit"),
            tint = if (editing) Color.Black else Color.White,
            modifier = Modifier.size(17.dp),
        )
    }
}

/** Editing instructions and reset action sit beside the grid, not beside the battery. */
@Composable
internal fun QuickEditTools(customized: Boolean) {
    Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            tr("Тяните кнопку, чтобы переместить; уголок — размер", "Drag a button to move it; the corner resizes"),
            color = Color.White.copy(alpha = 0.68f),
            fontSize = 12.sp,
            modifier = Modifier.weight(1f),
        )
        if (customized) {
            Text(
                tr("Сброс", "Reset"),
                color = Color.White.copy(alpha = 0.88f),
                fontSize = 13.sp,
                modifier = Modifier.clip(CircleShape).clickable {
                    SettingsRepo.update { copy(quickSizes = emptyMap()) }
                }.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

/**
 * Collects an edit drag on the Initial pass and consumes it before parent scroll/swipe handlers.
 * Returning the total displacement makes the handle hit target stable even while the card scrolls.
 */
private fun Modifier.consumeEditDrag(key: Any, onEnd: (Offset) -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        down.consume()
        var total = Offset.Zero
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            val delta = change.position - change.previousPosition
            total += delta
            change.consume()
            if (!change.pressed) break
        }
        onEnd(total)
    }
}

/** Two-column control grid; each tile can become double-width or double-height. */
@Composable
internal fun QuickGrid(
    s: IslandSettings,
    actions: List<QuickAction>,
    context: Context,
    spacing: androidx.compose.ui.unit.Dp,
    compact: Boolean,
    editing: Boolean,
) {
    val tiles = actions.filter { it != QuickAction.TIMER }
    if (tiles.isEmpty()) return
    val sizes = s.quickSizes
    fun code(a: QuickAction) = sizes[a.name] ?: 0
    val rows = ArrayList<List<QuickAction>>()
    var current = ArrayList<QuickAction>()
    var used = 0
    for (a in tiles) {
        val span = if (code(a) and WIDE != 0) 2 else 1
        if (used + span > 2) {
            rows += current
            current = ArrayList()
            used = 0
        }
        current += a
        used += span
    }
    if (current.isNotEmpty()) rows += current
    val base = if (compact) 36.dp else 42.dp

    fun move(a: QuickAction, by: Int) {
        val list = tiles.toMutableList()
        val from = list.indexOf(a)
        if (from < 0) return
        val to = (from + by).coerceIn(0, list.lastIndex)
        if (from == to) return
        list.add(to, list.removeAt(from))
        SettingsRepo.update {
            copy(quickActions = (if (QuickAction.TIMER in quickActions) listOf(QuickAction.TIMER) else emptyList()) + list)
        }
    }

    fun resize(a: QuickAction, wide: Boolean?, tall: Boolean?) {
        val old = code(a)
        var next = old
        if (wide != null) next = if (wide) next or WIDE else next and WIDE.inv()
        if (tall != null) next = if (tall) next or TALL else next and TALL.inv()
        if (next != old) SettingsRepo.update { copy(quickSizes = quickSizes + (a.name to next)) }
    }

    fun remove(a: QuickAction) {
        SettingsRepo.update {
            copy(
                quickActions = quickActions.filterNot { it == a },
                quickSizes = quickSizes - a.name,
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        rows.forEach { row ->
            val tall = row.any { code(it) and TALL != 0 }
            val rowHeight = if (tall) base * 2 + spacing else base
            Row(Modifier.height(rowHeight), horizontalArrangement = Arrangement.spacedBy(spacing)) {
                row.forEach { action ->
                    val wide = code(action) and WIDE != 0
                    Box(Modifier.weight(if (wide) 2f else 1f).height(rowHeight)) {
                        EditableTile(
                            action, context, compact, editing, rowHeight,
                            onMove = { move(action, it) },
                            onResize = { width, height -> resize(action, width, height) },
                            onRemove = { remove(action) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableTile(
    action: QuickAction,
    context: Context,
    compact: Boolean,
    editing: Boolean,
    height: androidx.compose.ui.unit.Dp,
    onMove: (Int) -> Unit,
    onResize: (Boolean?, Boolean?) -> Unit,
    onRemove: () -> Unit,
) {
    val move by rememberUpdatedState(onMove)
    val resize by rememberUpdatedState(onResize)
    val moveThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 36.dp.toPx() }
    val resizeThreshold = with(androidx.compose.ui.platform.LocalDensity.current) { 14.dp.toPx() }
    // iOS-style edit mode: each tile gently rocks independently while it remains directly draggable.
    val wobble = rememberInfiniteTransition(label = "tileWobble")
    val tilt by wobble.animateFloat(
        initialValue = -0.65f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(190, delayMillis = 35), repeatMode = RepeatMode.Reverse),
        label = "tileTilt",
    )

    Box(Modifier.fillMaxWidth().height(height).graphicsLayer { rotationZ = if (editing) tilt else 0f }) {
        QuickButton(action, context, Modifier.matchParentSize(), compact = compact)
        if (editing) {
            // The tile surface is a reorder drag target; the resize handle is a separate top hit target.
            Box(
                Modifier.matchParentSize()
                    .consumeEditDrag(action) { delta ->
                        when {
                            abs(delta.x) >= abs(delta.y) && abs(delta.x) > moveThreshold ->
                                move(if (delta.x > 0f) 1 else -1)
                            abs(delta.y) > moveThreshold * 0.8f ->
                                move(if (delta.y > 0f) 2 else -2)
                        }
                    }
                    .background(Color.White.copy(alpha = 0.055f), CircleShape),
            )
            // iOS Control Center-style corner grip: a compact curved glass sweep.
            // Keep its full transparent hit target so the resize gesture remains easy to grab.
            Box(
                Modifier.align(Alignment.BottomEnd).size(36.dp)
                    .consumeEditDrag(action) { delta ->
                        val width = if (abs(delta.x) > resizeThreshold) delta.x > 0f else null
                        val tall = if (abs(delta.y) > resizeThreshold) delta.y > 0f else null
                        if (width != null || tall != null) resize(width, tall)
                    }
                    .drawBehind {
                        val curve = androidx.compose.ui.graphics.Path().apply {
                            moveTo(size.width - 3.dp.toPx(), size.height - 18.dp.toPx())
                            cubicTo(
                                size.width - 3.dp.toPx(), size.height - 7.dp.toPx(),
                                size.width - 7.dp.toPx(), size.height - 3.dp.toPx(),
                                size.width - 18.dp.toPx(), size.height - 3.dp.toPx(),
                            )
                        }
                        drawPath(
                            curve,
                            Color.White.copy(alpha = 0.24f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 8.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            ),
                        )
                        drawPath(
                            curve,
                            Color.White.copy(alpha = 0.68f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 1.2.dp.toPx(),
                                cap = androidx.compose.ui.graphics.StrokeCap.Round,
                            ),
                        )
                    },
            )
            // Small translucent minus badge at the upper-left, matching the iOS remove affordance.
            Box(
                Modifier.align(Alignment.TopStart)
                    .size(23.dp)
                    .clip(CircleShape)
                    .background(Color(0xB31C2028))
                    .border(1.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(width = 9.dp, height = 1.6.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.96f)),
                )
            }
        }
    }
}
