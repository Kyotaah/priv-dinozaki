package com.kyotaah.dinozaki.island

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.setValue
import androidx.compose.foundation.gestures.detectTapGestures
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
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.data.IslandSettings
import com.kyotaah.dinozaki.data.QuickAction
import com.kyotaah.dinozaki.data.SettingsRepo
import kotlin.math.abs

private const val COLUMNS = 3

/** Saved as width*10+height (each 1..3); anything else, including older saves, means 1×1. */
internal fun quickSpan(code: Int?): Pair<Int, Int> {
    val c = code ?: return 1 to 1
    val w = c / 10
    val h = c % 10
    return if (w in 1..COLUMNS && h in 1..COLUMNS) w to h else 1 to 1
}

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
            tr("Нажмите кнопку, чтобы выбрать её: тяните, чтобы переместить; уголок — размер до 3×3", "Tap a button to select it: drag to move, the corner resizes up to 3×3"),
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

private class Placed(val action: QuickAction, val col: Int, val row: Int, val w: Int, val h: Int)

/** First-fit packing in list order: each button takes the first free spot where its w×h block fits. */
private fun packTiles(tiles: List<QuickAction>, sizes: Map<String, Int>): Pair<List<Placed>, Int> {
    val occupied = ArrayList<BooleanArray>()
    fun ensure(rows: Int) { while (occupied.size < rows) occupied += BooleanArray(COLUMNS) }
    val placed = ArrayList<Placed>()
    for (a in tiles) {
        val (w, h) = quickSpan(sizes[a.name])
        var r = 0
        search@ while (true) {
            ensure(r + h)
            for (c in 0..COLUMNS - w) {
                var free = true
                for (dr in 0 until h) for (dc in 0 until w) if (occupied[r + dr][c + dc]) free = false
                if (free) {
                    for (dr in 0 until h) for (dc in 0 until w) occupied[r + dr][c + dc] = true
                    placed += Placed(a, c, r, w, h)
                    break@search
                }
            }
            r++
        }
    }
    return placed to occupied.indexOfLast { row -> row.any { it } } + 1
}

/** Three-column control grid; each button can be 1×1 up to 3×3 cells, horizontally and vertically. */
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
    val base = if (compact) 36.dp else 42.dp
    val (placed, rows) = packTiles(tiles, s.quickSizes)
    var selected by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf<String?>(null) }
    if (!editing && selected != null) selected = null
    val density = androidx.compose.ui.platform.LocalDensity.current

    fun reorder(a: QuickAction, targetIndex: Int) {
        val list = tiles.toMutableList()
        val from = list.indexOf(a)
        val to = targetIndex.coerceIn(0, list.lastIndex)
        if (from < 0 || from == to) return
        list.add(to, list.removeAt(from))
        SettingsRepo.update {
            copy(quickActions = (if (QuickAction.TIMER in quickActions) listOf(QuickAction.TIMER) else emptyList()) + list)
        }
    }
    fun resize(a: QuickAction, w: Int, h: Int) {
        val next = w.coerceIn(1, COLUMNS) * 10 + h.coerceIn(1, COLUMNS)
        val old = s.quickSizes[a.name]?.takeIf { it in 11..33 } ?: 11
        if (next != old) SettingsRepo.update { copy(quickSizes = quickSizes + (a.name to next)) }
    }
    fun remove(a: QuickAction) {
        selected = null
        SettingsRepo.update { copy(quickActions = quickActions.filterNot { it == a }, quickSizes = quickSizes - a.name) }
    }

    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cellW = (maxWidth - spacing * (COLUMNS - 1)) / COLUMNS
        val stepX = with(density) { (cellW + spacing).toPx() }
        val stepY = with(density) { (base + spacing).toPx() }
        Box(Modifier.fillMaxWidth().height(base * rows + spacing * (rows - 1).coerceAtLeast(0))) {
            placed.forEach { p ->
                androidx.compose.runtime.key(p.action) {
                    val isSelected = editing && selected == p.action.name
                    EditableTile(
                        action = p.action, context = context, compact = compact, editing = editing, selected = isSelected,
                        dimmed = editing && selected != null && !isSelected,
                        x = cellW * p.col + spacing * p.col, y = base * p.row + spacing * p.row,
                        width = cellW * p.w + spacing * (p.w - 1), height = base * p.h + spacing * (p.h - 1),
                        cols = p.w, rowsSpan = p.h,
                        stepX = stepX, stepY = stepY,
                        onSelect = { selected = p.action.name },
                        onDrop = { cx, cy ->
                            // Dropped over another button: take its place in the order.
                            val dropCol = (cx / stepX).toInt().coerceIn(0, COLUMNS - 1)
                            val dropRow = (cy / stepY).toInt().coerceAtLeast(0)
                            val hit = placed.firstOrNull { o ->
                                o.action != p.action && dropCol in o.col until o.col + o.w && dropRow in o.row until o.row + o.h
                            }
                            when {
                                hit != null -> reorder(p.action, tiles.indexOf(hit.action))
                                dropRow > placed.maxOf { it.row + it.h - 1 } -> reorder(p.action, tiles.lastIndex)
                                dropRow < 1 && dropCol == 0 -> reorder(p.action, 0)
                            }
                        },
                        onResize = { w, h -> resize(p.action, w, h) },
                        onRemove = { remove(p.action) },
                    )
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
    selected: Boolean,
    dimmed: Boolean,
    x: androidx.compose.ui.unit.Dp,
    y: androidx.compose.ui.unit.Dp,
    width: androidx.compose.ui.unit.Dp,
    height: androidx.compose.ui.unit.Dp,
    cols: Int,
    rowsSpan: Int,
    stepX: Float,
    stepY: Float,
    onSelect: () -> Unit,
    onDrop: (Float, Float) -> Unit,
    onResize: (Int, Int) -> Unit,
    onRemove: () -> Unit,
) {
    val resize by rememberUpdatedState(onResize)
    val drop by rememberUpdatedState(onDrop)
    val select by rememberUpdatedState(onSelect)
    val density = androidx.compose.ui.platform.LocalDensity.current
    var dragOffset by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(Offset.Zero) }
    var preview by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf<Pair<Int, Int>?>(null) }
    // Only the chosen button rocks; the rest hold still and dim, so editing is one button at a time.
    val wobble = rememberInfiniteTransition(label = "tileWobble")
    val tilt by wobble.animateFloat(
        initialValue = -0.8f, targetValue = 0.8f,
        animationSpec = infiniteRepeatable(tween(190, delayMillis = 35), repeatMode = RepeatMode.Reverse),
        label = "tileTilt",
    )
    Box(
        Modifier
            .androidx_offset(x, y)
            .size(width, height)
            .graphicsLayer {
                rotationZ = if (selected) tilt else 0f
                translationX = dragOffset.x
                translationY = dragOffset.y
                alpha = if (dimmed) 0.55f else 1f
                val lift = if (dragOffset != Offset.Zero) 1.04f else 1f
                scaleX = lift; scaleY = lift
            },
    ) {
        QuickButton(action, context, Modifier.fillMaxSize(), compact = compact)
        if (editing) {
            if (!selected) {
                // Tap to choose which button to edit.
                Box(Modifier.fillMaxSize().pointerInput(action) {
                    detectTapGestures { select() }
                })
            } else {
                // The chosen button: drag its body to move it.
                Box(
                    Modifier.fillMaxSize()
                        .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                        .background(Color.White.copy(alpha = 0.06f), CircleShape)
                        .editDrag(action, onMove = { dragOffset = it }, onEnd = { total ->
                            val cx = with(density) { x.toPx() } + total.x + with(density) { width.toPx() } / 2f
                            val cy = with(density) { y.toPx() } + total.y + with(density) { height.toPx() } / 2f
                            dragOffset = Offset.Zero
                            if (abs(total.x) > 8f || abs(total.y) > 8f) drop(cx, cy)
                        }),
                )
                // Corner grip: drag out to span more cells, in to span fewer, in both directions at once.
                Box(
                    Modifier.align(Alignment.BottomEnd).size(40.dp)
                        .editDrag(action, onMove = { d ->
                            val w = (cols + kotlin.math.round(d.x / stepX).toInt()).coerceIn(1, COLUMNS)
                            val h = (rowsSpan + kotlin.math.round(d.y / stepY).toInt()).coerceIn(1, COLUMNS)
                            preview = w to h
                        }, onEnd = { _ ->
                            preview?.let { (w, h) -> resize(w, h) }
                            preview = null
                        })
                        .drawBehind { drawGrip() },
                )
                // Size read-out while resizing.
                preview?.let { (w, h) ->
                    Box(Modifier.align(Alignment.Center).clip(CircleShape).background(Color(0xCC000000)).padding(horizontal = 8.dp, vertical = 3.dp)) {
                        Text("$w×$h", color = Color.White, fontSize = 12.sp)
                    }
                }
                Box(
                    Modifier.align(Alignment.TopStart).size(23.dp).clip(CircleShape)
                        .background(Color(0xB31C2028)).border(1.dp, Color.White.copy(alpha = 0.48f), CircleShape)
                        .clickable(onClick = onRemove),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.size(width = 9.dp, height = 1.6.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.96f)))
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGrip() {
    val curve = androidx.compose.ui.graphics.Path().apply {
        moveTo(size.width - 3.dp.toPx(), size.height - 18.dp.toPx())
        cubicTo(
            size.width - 3.dp.toPx(), size.height - 7.dp.toPx(),
            size.width - 7.dp.toPx(), size.height - 3.dp.toPx(),
            size.width - 18.dp.toPx(), size.height - 3.dp.toPx(),
        )
    }
    drawPath(curve, Color.White.copy(alpha = 0.24f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(8.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
    drawPath(curve, Color.White.copy(alpha = 0.68f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(1.2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round))
}

private fun Modifier.androidx_offset(x: androidx.compose.ui.unit.Dp, y: androidx.compose.ui.unit.Dp): Modifier =
    this.then(Modifier.offset(x, y))

/** Reports the running displacement of a finger, consuming it first so the card never scrolls or swipes. */
private fun Modifier.editDrag(key: Any, onMove: (Offset) -> Unit, onEnd: (Offset) -> Unit): Modifier = pointerInput(key) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        down.consume()
        var total = Offset.Zero
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            total += change.position - change.previousPosition
            change.consume()
            if (!change.pressed) break
            onMove(total)
        }
        onEnd(total)
    }
}
