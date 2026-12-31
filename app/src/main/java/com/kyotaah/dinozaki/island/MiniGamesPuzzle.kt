package com.kyotaah.dinozaki.island

import android.os.SystemClock
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.dinozaki.core.tr
import com.kyotaah.dinozaki.core.trf
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

// ───────────────────────────── NEON SNAKE ─────────────────────────────

private class SnakeWorld {
    val xs = ArrayList<Int>()
    val ys = ArrayList<Int>()
    var dx = 1
    var dy = 0
    var queuedX = 1
    var queuedY = 0
    var foodX = 0
    var foodY = 0
    var goldX = -1
    var goldY = -1
    var goldLeft = 0f
    var acc = 0f
    var apples = 0
    var score = 0
    var grow = 0
    var time = 0f
    var cols = 18
    val rows = 9
    val sparks = Sparks()

    fun occupied(x: Int, y: Int) = xs.indices.any { xs[it] == x && ys[it] == y }

    fun placeFood(): Pair<Int, Int> {
        repeat(60) {
            val x = Random.nextInt(cols); val y = Random.nextInt(rows)
            if (!occupied(x, y) && !(x == goldX && y == goldY)) return x to y
        }
        return 0 to 0
    }

    fun reset(columns: Int) {
        cols = columns.coerceAtLeast(8)
        xs.clear(); ys.clear()
        val sy = rows / 2
        for (i in 0..2) { xs += 2 - i + 1; ys += sy }
        // Head is the last element.
        xs.reverse(); ys.reverse()
        dx = 1; dy = 0; queuedX = 1; queuedY = 0
        goldX = -1; goldY = -1; goldLeft = 0f; acc = 0f; apples = 0; score = 0; grow = 0; time = 0f
        sparks.clear()
        val f = placeFood(); foodX = f.first; foodY = f.second
    }
}

@Composable
internal fun SnakeGame() {
    val best = rememberBest("snake")
    val haptic = rememberHaptic()
    val world = remember { SnakeWorld() }
    var running by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    var fx by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var hudScore by remember { mutableIntStateOf(0) }
    var widthDp by remember { mutableFloatStateOf(300f) }
    val density = LocalDensity.current
    val cell = 150f / world.rows

    LaunchedEffect(over) { if (over) { delay(900); fx = false } }

    fun start() {
        world.reset((widthDp / cell).toInt())
        running = true; over = false; fx = true; newBest = false
    }

    fun steer(x: Int, y: Int) {
        // No instant U-turns: compare with the direction actually taken last step.
        if (x == -world.dx && y == -world.dy) return
        world.queuedX = x; world.queuedY = y
    }

    GameLoop(running || fx) { dt ->
        world.sparks.step(dt, gravity = 80f)
        if (running) {
            world.time += dt
            world.goldLeft = max(0f, world.goldLeft - dt)
            if (world.goldLeft == 0f) { world.goldX = -1; world.goldY = -1 }
            world.acc += dt
            val interval = max(0.072f, 0.17f - world.apples * 0.0035f)
            while (world.acc >= interval && running) {
                world.acc -= interval
                world.dx = world.queuedX; world.dy = world.queuedY
                val hx = world.xs.last() + world.dx
                val hy = world.ys.last() + world.dy
                val tailFree = if (world.grow == 0) 1 else 0
                var hitSelf = false
                for (i in tailFree until world.xs.size) if (world.xs[i] == hx && world.ys[i] == hy) hitSelf = true
                if (hx < 0 || hy < 0 || hx >= world.cols || hy >= world.rows || hitSelf) {
                    running = false; over = true
                    world.sparks.burst((world.xs.last() + 0.5f) * cell + (widthDp - world.cols * cell) / 2f, (world.ys.last() + 0.5f) * cell, 22, ArcadeBlue, speed = 150f)
                    newBest = best.submit(world.score)
                    haptic()
                    break
                }
                world.xs += hx; world.ys += hy
                if (world.grow > 0) world.grow-- else { world.xs.removeAt(0); world.ys.removeAt(0) }
                val ox = (widthDp - world.cols * cell) / 2f
                if (hx == world.foodX && hy == world.foodY) {
                    world.score += 1; world.apples += 1; world.grow += 1
                    world.sparks.burst(ox + (hx + 0.5f) * cell, (hy + 0.5f) * cell, 10, ArcadePink, speed = 100f, size = 1.8f)
                    val f = world.placeFood(); world.foodX = f.first; world.foodY = f.second
                    if (world.apples % 5 == 0) {
                        val g = world.placeFood(); world.goldX = g.first; world.goldY = g.second; world.goldLeft = 6f
                    }
                } else if (hx == world.goldX && hy == world.goldY) {
                    world.score += 5; world.grow += 2
                    world.sparks.burst(ox + (hx + 0.5f) * cell, (hy + 0.5f) * cell, 16, ArcadeGold, speed = 130f)
                    world.goldX = -1; world.goldY = -1; world.goldLeft = 0f
                    haptic()
                }
            }
        }
        hudScore = world.score
        tick++
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("SCORE", hudScore.toString().padStart(2, '0'), "BEST", best.value.toString().padStart(2, '0'), accent = ArcadeBlue)
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(19.dp))
                .onSizeChanged { widthDp = with(density) { it.width.toDp().value } }
                .background(Brush.verticalGradient(listOf(Color(0xFF12253D), Color(0xFF0D1626))))
                .pointerInput(running) { detectTapGestures { if (!running) start() } }
                .pointerInput(Unit) {
                    var accX = 0f
                    var accY = 0f
                    detectDragGestures(onDragStart = { accX = 0f; accY = 0f }) { change, amount ->
                        change.consume()
                        accX += amount.x; accY += amount.y
                        val need = 14.dp.toPx()
                        if (abs(accX) > need || abs(accY) > need) {
                            if (abs(accX) > abs(accY)) steer(if (accX > 0) 1 else -1, 0) else steer(0, if (accY > 0) 1 else -1)
                            accX = 0f; accY = 0f
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                tick
                val d = this.density
                val c = cell * d
                val ox = (size.width - world.cols * c) / 2f
                for (gx in 0 until world.cols) for (gy in 0 until world.rows) {
                    if ((gx + gy) % 2 == 0) drawRect(Color.White.copy(alpha = 0.025f), Offset(ox + gx * c, gy * c), Size(c, c))
                }
                val pulse = 0.5f + 0.5f * kotlin.math.sin(world.time * 8f)
                // Apple
                val fx0 = ox + (world.foodX + 0.5f) * c
                val fy0 = (world.foodY + 0.5f) * c
                drawCircle(ArcadePink.copy(alpha = 0.18f + 0.1f * pulse), c * 0.8f, Offset(fx0, fy0))
                drawCircle(ArcadePink, c * 0.33f, Offset(fx0, fy0))
                drawCircle(Color.White.copy(alpha = 0.7f), c * 0.09f, Offset(fx0 - c * 0.1f, fy0 - c * 0.1f))
                if (world.goldX >= 0) {
                    val gx0 = ox + (world.goldX + 0.5f) * c
                    val gy0 = (world.goldY + 0.5f) * c
                    drawCircle(ArcadeGold.copy(alpha = 0.22f + 0.2f * pulse), c * 0.95f, Offset(gx0, gy0))
                    drawCircle(ArcadeGold, c * 0.36f, Offset(gx0, gy0))
                    drawArc(Color.White.copy(alpha = 0.8f), -90f, 360f * (world.goldLeft / 6f), false,
                        Offset(gx0 - c * 0.52f, gy0 - c * 0.52f), Size(c * 1.04f, c * 1.04f), style = androidx.compose.ui.graphics.drawscope.Stroke(1.6f * d))
                }
                val n = world.xs.size
                for (i in 0 until n) {
                    val t = i / max(1f, (n - 1).toFloat())
                    val color = lerpColor(Color(0xFF2B6F9C), ArcadeBlue, t)
                    val inset = c * (0.12f - 0.05f * t)
                    drawRoundRect(color, Offset(ox + world.xs[i] * c + inset, world.ys[i] * c + inset),
                        Size(c - 2 * inset, c - 2 * inset), CornerRadius(c * 0.32f))
                }
                if (n > 0) {
                    val hx = ox + (world.xs[n - 1] + 0.5f) * c
                    val hy = (world.ys[n - 1] + 0.5f) * c
                    drawCircle(ArcadeBlue.copy(alpha = 0.22f), c * 0.9f, Offset(hx, hy))
                    val ex = world.dy * c * 0.2f
                    val ey = world.dx * c * 0.2f
                    val fwdX = world.dx * c * 0.14f
                    val fwdY = world.dy * c * 0.14f
                    drawCircle(Color.White, c * 0.12f, Offset(hx + fwdX + ex, hy + fwdY + ey))
                    drawCircle(Color.White, c * 0.12f, Offset(hx + fwdX - ex, hy + fwdY - ey))
                }
                world.sparks.draw(this)
            }
            ArenaOverlay(
                visible = !running,
                title = if (over) tr("ИГРА ОКОНЧЕНА", "GAME OVER") else "NEON SNAKE",
                subtitle = if (over) tr("Счёт ${world.score}. Коснись, чтобы сыграть ещё.", "Score ${world.score}. Tap to play again.")
                    else tr("Коснись, чтобы начать. Свайпай, чтобы повернуть.", "Tap to start. Swipe to turn."),
                accent = ArcadeBlue,
                badge = if (over && newBest) tr("НОВЫЙ РЕКОРД", "NEW BEST") else null,
            )
        }
        Text(tr("Золотой плод даёт +5, но исчезает через 6 секунд.", "The golden fruit is worth +5 but fades after 6 seconds."),
            color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ───────────────────────────── STACK UP ─────────────────────────────

private class Layer(val x: Float, val w: Float)
private class Debris(var x: Float, val w: Float, var y: Float, var vy: Float, val color: Color)

private class StackWorld {
    val layers = ArrayList<Layer>()
    val debris = ArrayList<Debris>()
    var x = 0f
    var w = 110f
    var dir = 1f
    var camera = 0f
    var streak = 0
    var time = 0f
    var perfectFlash = 0f
    val sparks = Sparks()

    fun reset(width: Float) {
        layers.clear(); debris.clear(); sparks.clear()
        w = 110f
        layers += Layer((width - w) / 2f, w)
        x = 0f; dir = 1f; camera = 0f; streak = 0; time = 0f; perfectFlash = 0f
    }

    val score get() = layers.size - 1
}

private const val LAYER_H = 15f

private fun layerColor(i: Int) = Color.hsv(((i * 13) % 360).toFloat(), 0.55f, 0.97f)

@Composable
internal fun StackGame() {
    val best = rememberBest("stack")
    val haptic = rememberHaptic()
    val world = remember { StackWorld() }
    var running by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    var fx by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var hudScore by remember { mutableIntStateOf(0) }
    var hudStreak by remember { mutableIntStateOf(0) }
    var widthDp by remember { mutableFloatStateOf(300f) }
    val density = LocalDensity.current

    LaunchedEffect(over) { if (over) { delay(1200); fx = false } }

    fun start() {
        world.reset(widthDp)
        running = true; over = false; fx = true; newBest = false
    }

    fun drop() {
        val top = world.layers.last()
        val left = max(world.x, top.x)
        val right = min(world.x + world.w, top.x + top.w)
        val index = world.layers.size
        val baseY = 150f - 10f - index * LAYER_H
        if (right - left <= 0f) {
            world.debris += Debris(world.x, world.w, baseY, 0f, layerColor(index))
            running = false; over = true
            newBest = best.submit(world.score)
            haptic()
            return
        }
        if (abs(world.x - top.x) < 4.5f) {
            world.streak += 1
            world.perfectFlash = 1f
            val newW = if (world.streak >= 3) min(world.w + 4f, 110f) else world.w
            val nx = if (world.streak >= 3) top.x - (newW - top.w) / 2f else top.x
            world.layers += Layer(nx, newW)
            world.w = newW
            world.sparks.burst(top.x + top.w / 2f, baseY, 14, Color.White, speed = 110f, size = 1.7f, life = 0.5f)
            haptic()
        } else {
            world.streak = 0
            if (world.x < top.x) world.debris += Debris(world.x, left - world.x, baseY, 0f, layerColor(index))
            if (world.x + world.w > top.x + top.w) world.debris += Debris(right, world.x + world.w - right, baseY, 0f, layerColor(index))
            world.layers += Layer(left, right - left)
            world.w = right - left
        }
        world.x = if (world.dir > 0) 0f else widthDp - world.w
    }

    GameLoop(running || fx) { dt ->
        world.sparks.step(dt)
        world.perfectFlash = max(0f, world.perfectFlash - dt * 3f)
        world.time += dt
        val targetCam = max(0f, (world.layers.size - 6) * LAYER_H)
        world.camera += (targetCam - world.camera) * min(1f, dt * 6f)
        val it = world.debris.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.vy += 520f * dt; d.y += d.vy * dt
            if (d.y > 260f + world.camera) it.remove()
        }
        if (running) {
            val speed = min(120f + world.score * 7f, 320f)
            world.x += world.dir * speed * dt
            if (world.x + world.w > widthDp) { world.x = widthDp - world.w; world.dir = -1f }
            if (world.x < 0f) { world.x = 0f; world.dir = 1f }
        }
        hudScore = world.score; hudStreak = world.streak
        tick++
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("HEIGHT", hudScore.toString().padStart(2, '0'), "BEST  /  PERFECTS",
            "${best.value}" + if (hudStreak > 0) "   ✦$hudStreak" else "", accent = ArcadeViolet)
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(19.dp))
                .onSizeChanged { widthDp = with(density) { it.width.toDp().value } }
                .background(Brush.verticalGradient(listOf(Color(0xFF2A2152), Color(0xFF131A33))))
                .pointerInput(running) { detectTapGestures { if (!running) start() else drop() } },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                tick
                val d = this.density
                for (i in 0 until 12) {
                    val sx = (i * 67f + 20f) % widthDp
                    val sy = ((i * 41f + 7f - world.camera * 0.2f) % 150f + 150f) % 150f
                    drawCircle(Color.White.copy(alpha = 0.16f), (0.8f + (i % 3) * 0.4f) * d, Offset(sx * d, sy * d))
                }
                fun rect(x: Float, w: Float, yTop: Float, color: Color) {
                    drawRoundRect(color, Offset(x * d, yTop * d), Size(w * d, (LAYER_H - 1.5f) * d), CornerRadius(3f * d))
                }
                for (i in world.layers.indices) {
                    val l = world.layers[i]
                    val y = 150f - 10f - (i + 1) * LAYER_H + world.camera
                    if (y > -LAYER_H && y < 160f) {
                        rect(l.x, l.w, y, layerColor(i))
                        drawRect(Color.White.copy(alpha = 0.16f), Offset(l.x * d, y * d), Size(l.w * d, 2.2f * d))
                    }
                }
                if (running) {
                    val i = world.layers.size
                    val y = 150f - 10f - (i + 1) * LAYER_H + world.camera
                    drawRoundRect(layerColor(i).copy(alpha = 0.22f), Offset((world.x - 3f) * d, (y - 3f) * d),
                        Size((world.w + 6f) * d, (LAYER_H + 4f) * d), CornerRadius(5f * d))
                    rect(world.x, world.w, y, layerColor(i))
                }
                for (db in world.debris) {
                    drawRoundRect(db.color.copy(alpha = 0.8f), Offset(db.x * d, (db.y + world.camera - LAYER_H) * d),
                        Size(db.w * d, (LAYER_H - 1.5f) * d), CornerRadius(3f * d))
                }
                if (world.perfectFlash > 0f) drawRect(Color.White.copy(alpha = world.perfectFlash * 0.12f))
                world.sparks.draw(this)
            }
            ArenaOverlay(
                visible = !running,
                title = if (over) tr("БАШНЯ УПАЛА", "TOWER DOWN") else "STACK UP",
                subtitle = if (over) tr("Высота ${world.score}. Коснись, чтобы построить снова.", "Height ${world.score}. Tap to rebuild.")
                    else tr("Коснись, чтобы бросить блок. Попади ровно, чтобы получить идеал.", "Tap to drop the block. Land it dead-on for a perfect."),
                accent = ArcadeViolet,
                badge = if (over && newBest) tr("НОВЫЙ РЕКОРД", "NEW BEST") else null,
            )
        }
        Text(tr("Три идеала подряд расширяют блок.", "Three perfects in a row grow the block back."),
            color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ───────────────────────────── BUBBLE POP ─────────────────────────────

private class Bubble(val x: Float, val y: Float, val r: Float, val life: Float, val kind: Int, var age: Float = 0f)

private class PopWorld {
    val bubbles = ArrayList<Bubble>()
    var timeLeft = 30f
    var elapsed = 0f
    var score = 0
    var combo = 0
    var spawnIn = 0.3f
    var flash = 0f
    var shake = 0f
    val sparks = Sparks()

    fun reset() {
        bubbles.clear(); timeLeft = 30f; elapsed = 0f; score = 0; combo = 0; spawnIn = 0.3f; flash = 0f; shake = 0f; sparks.clear()
    }
}

@Composable
internal fun BubblePopGame() {
    val best = rememberBest("pop")
    val haptic = rememberHaptic()
    val world = remember { PopWorld() }
    var running by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    var fx by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var hudScore by remember { mutableIntStateOf(0) }
    var hudTime by remember { mutableIntStateOf(300) }
    var hudCombo by remember { mutableIntStateOf(0) }
    var widthDp by remember { mutableFloatStateOf(300f) }
    val density = LocalDensity.current

    LaunchedEffect(over) { if (over) { delay(900); fx = false } }

    fun start() {
        world.reset(); running = true; over = false; fx = true; newBest = false
    }

    fun tap(xDp: Float, yDp: Float) {
        for (i in world.bubbles.indices.reversed()) {
            val b = world.bubbles[i]
            val scale = min(1f, b.age * 8f)
            val dx = xDp - b.x; val dy = yDp - b.y
            val reach = b.r * scale + 7f
            if (dx * dx + dy * dy <= reach * reach) {
                world.bubbles.removeAt(i)
                when (b.kind) {
                    1 -> {
                        world.score += 5; world.combo += 1
                        world.sparks.burst(b.x, b.y, 16, ArcadeGold, speed = 130f)
                    }
                    2 -> {
                        world.score = max(0, world.score - 3); world.combo = 0
                        world.flash = 1f; world.shake = 0.3f
                        world.sparks.burst(b.x, b.y, 18, ArcadeRed, speed = 150f)
                        haptic()
                    }
                    else -> {
                        world.combo += 1
                        world.score += 1 + world.combo / 5
                        world.sparks.burst(b.x, b.y, 9, ArcadePink, speed = 100f, size = 1.8f)
                    }
                }
                return
            }
        }
        world.combo = 0
    }

    GameLoop(running || fx) { dt ->
        world.sparks.step(dt, gravity = 140f)
        world.flash = max(0f, world.flash - dt * 2.5f)
        world.shake = max(0f, world.shake - dt)
        if (running) {
            world.timeLeft -= dt
            world.elapsed += dt
            world.spawnIn -= dt
            if (world.spawnIn <= 0f) {
                val roll = Random.nextFloat()
                val kind = when {
                    roll < 0.09f -> 1
                    roll < 0.20f && world.elapsed > 5f -> 2
                    else -> 0
                }
                val r = when (kind) { 1 -> 14f; 2 -> 18f; else -> 16f + Random.nextFloat() * 10f }
                val life = when (kind) { 1 -> 1.15f; 2 -> 2.2f; else -> 1.5f + Random.nextFloat() * 0.8f }
                world.bubbles += Bubble(r + 6f + Random.nextFloat() * (widthDp - 2 * r - 12f), r + 8f + Random.nextFloat() * (150f - 2 * r - 16f), r, life, kind)
                world.spawnIn = max(0.26f, 0.7f - world.elapsed * 0.014f) * (0.75f + Random.nextFloat() * 0.5f)
            }
            val it = world.bubbles.iterator()
            while (it.hasNext()) {
                val b = it.next()
                b.age += dt
                if (b.age >= b.life) {
                    it.remove()
                    if (b.kind == 0) world.combo = 0
                }
            }
            if (world.timeLeft <= 0f) {
                world.timeLeft = 0f
                running = false; over = true
                world.bubbles.clear()
                newBest = best.submit(world.score)
                haptic()
            }
        }
        hudScore = world.score; hudTime = (world.timeLeft * 10f).toInt(); hudCombo = world.combo
        tick++
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("SCORE", hudScore.toString().padStart(2, '0'), "TIME  /  COMBO",
            "${hudTime / 10}.${hudTime % 10}s" + if (hudCombo >= 3) "   x$hudCombo" else "", accent = ArcadePink)
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(19.dp))
                .onSizeChanged { widthDp = with(density) { it.width.toDp().value } }
                .background(Brush.verticalGradient(listOf(Color(0xFF2B1B3F), Color(0xFF141328))))
                .pointerInput(running) {
                    detectTapGestures { p ->
                        if (!running) start() else tap(p.x / density.density, p.y / density.density)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                tick
                val d = this.density
                for (b in world.bubbles) {
                    val scale = min(1f, b.age * 8f)
                    val remaining = 1f - b.age / b.life
                    val base = when (b.kind) { 1 -> ArcadeGold; 2 -> ArcadeRed; else -> lerpColor(ArcadePink, ArcadeBlue, (b.x / widthDp).coerceIn(0f, 1f)) }
                    val c = Offset(b.x * d, b.y * d)
                    val rr = b.r * d * scale
                    val wobble = 1f + 0.04f * kotlin.math.sin(world.elapsed * 7f + b.x)
                    drawCircle(base.copy(alpha = 0.16f), rr * 1.35f, c)
                    drawCircle(Brush.radialGradient(listOf(base.copy(alpha = 0.95f), base.copy(alpha = 0.55f)), c, rr * wobble), rr * wobble, c)
                    drawCircle(Color.White.copy(alpha = 0.55f), rr * 0.2f, Offset(c.x - rr * 0.32f, c.y - rr * 0.34f))
                    drawArc(Color.White.copy(alpha = 0.75f), -90f, 360f * remaining, false,
                        Offset(c.x - rr - 3f * d, c.y - rr - 3f * d), Size((rr + 3f * d) * 2f, (rr + 3f * d) * 2f),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(1.6f * d))
                    if (b.kind == 2) {
                        drawLine(Color.White, Offset(c.x - rr * 0.35f, c.y - rr * 0.35f), Offset(c.x + rr * 0.35f, c.y + rr * 0.35f), 2.2f * d)
                        drawLine(Color.White, Offset(c.x + rr * 0.35f, c.y - rr * 0.35f), Offset(c.x - rr * 0.35f, c.y + rr * 0.35f), 2.2f * d)
                    }
                }
                world.sparks.draw(this)
                if (world.flash > 0f) drawRect(ArcadeRed.copy(alpha = world.flash * 0.26f))
                // Time bar
                drawRoundRect(Color.White.copy(alpha = 0.10f), Offset(10f * d, size.height - 7f * d), Size(size.width - 20f * d, 3f * d), CornerRadius(1.5f * d))
                drawRoundRect(ArcadePink, Offset(10f * d, size.height - 7f * d), Size((size.width - 20f * d) * (world.timeLeft / 30f).coerceIn(0f, 1f), 3f * d), CornerRadius(1.5f * d))
            }
            ArenaOverlay(
                visible = !running,
                title = if (over) tr("ВРЕМЯ ВЫШЛО", "TIME'S UP") else "BUBBLE POP",
                subtitle = if (over) tr("Счёт ${world.score}. Коснись, чтобы сыграть ещё.", "Score ${world.score}. Tap to go again.")
                    else tr("Лопай пузыри за 30 секунд. Бомб не трогай!", "Pop bubbles for 30 seconds. Don't touch the bombs!"),
                accent = ArcadePink,
                badge = if (over && newBest) tr("НОВЫЙ РЕКОРД", "NEW BEST") else null,
            )
        }
        Text(tr("Золотые дают +5. Промах или упущенный пузырь сбрасывает комбо.", "Gold ones are +5. A miss or a missed bubble resets your combo."),
            color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ───────────────────────────── REFLEX LAB ─────────────────────────────

@Composable
internal fun ReflexGame() {
    val best = rememberBest("reflex", lowerIsBetter = true)
    val haptic = rememberHaptic()
    // 0 ready, 1 waiting, 2 go, 3 false start, 4 round result, 5 final.
    var phase by remember { mutableIntStateOf(0) }
    var waitKey by remember { mutableIntStateOf(0) }
    var signalAt by remember { mutableStateOf(0L) }
    var reaction by remember { mutableIntStateOf(0) }
    var newBest by remember { mutableStateOf(false) }
    val times = remember { mutableStateListOf<Int>() }

    LaunchedEffect(phase, waitKey) {
        if (phase == 1) {
            delay(Random.nextLong(1_250L, 3_600L))
            signalAt = SystemClock.elapsedRealtime()
            phase = 2
            haptic()
        }
    }

    val target = when (phase) {
        1 -> Color(0xFF5B2B3D)
        2 -> Color(0xFF17754F)
        3 -> Color(0xFF6A2A2A)
        4, 5 -> Color(0xFF2B3F73)
        else -> Color(0xFF25314A)
    }
    val panel by animateColorAsState(target, tween(160), label = "reflex")
    val average = if (times.isNotEmpty()) times.sum() / times.size else 0

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("ROUND", "${min(times.size + if (phase in 1..3) 1 else 0, 5)}/5",
            "BEST AVERAGE", if (best.value > 0) "${best.value} ms" else "—", accent = ArcadeGold)
        Box(
            Modifier.fillMaxWidth().height(154.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(listOf(panel, panel.copy(alpha = 0.78f))))
                .clickable {
                    when (phase) {
                        0, 3, 5 -> {
                            if (phase != 3) times.clear()
                            newBest = false
                            phase = 1; waitKey++
                        }
                        1 -> phase = 3
                        2 -> {
                            reaction = (SystemClock.elapsedRealtime() - signalAt).toInt().coerceAtLeast(1)
                            times += reaction
                            if (times.size >= 5) {
                                newBest = best.submit(times.sum() / times.size)
                                phase = 5
                            } else phase = 4
                        }
                        4 -> { phase = 1; waitKey++ }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                if (phase == 5 && newBest) Text(tr("НОВЫЙ РЕКОРД", "NEW BEST"), color = ArcadeGold, fontSize = 10.sp,
                    fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
                Text(
                    when (phase) {
                        1 -> tr("НЕ ЖМИ!", "DON'T TAP!")
                        2 -> tr("ЖМИ СЕЙЧАС!", "TAP NOW!")
                        3 -> tr("РАННИЙ СТАРТ", "FALSE START")
                        4 -> "$reaction ms"
                        5 -> "$average ms"
                        else -> tr("ГОТОВ?", "READY?")
                    },
                    color = Color.White, fontSize = if (phase == 4 || phase == 5) 30.sp else 22.sp,
                    fontWeight = FontWeight.Black, letterSpacing = .5.sp,
                )
                Text(
                    when (phase) {
                        1 -> tr("Жди зелёный сигнал", "Wait for the green signal")
                        2 -> tr("Коснись экрана!", "Hit the screen!")
                        3 -> tr("Слишком рано. Коснись, чтобы повторить раунд.", "Too early. Tap to redo this round.")
                        4 -> when {
                            reaction < 180 -> tr("МОЛНИЯ", "LIGHTNING")
                            reaction < 260 -> tr("БЫСТРО!", "FAST!")
                            reaction < 360 -> tr("НЕПЛОХО", "NICE")
                            else -> tr("РАЗМИНАЙСЯ", "WARM UP")
                        } + tr("  ·  коснись, чтобы продолжить", "  ·  tap to continue")
                        5 -> when {
                            average < 200 -> tr("Ранг: МОЛНИЯ", "Rank: LIGHTNING")
                            average < 250 -> tr("Ранг: БЫСТРЫЙ", "Rank: FAST")
                            average < 320 -> tr("Ранг: ОСТРЫЙ", "Rank: SHARP")
                            average < 420 -> tr("Ранг: РАЗМИНКА", "Rank: WARMING UP")
                            else -> tr("Ранг: СОННЫЙ", "Rank: SLEEPY")
                        } + tr("  ·  коснись для новой серии", "  ·  tap for a new set")
                        else -> tr("5 раундов. Коснись, чтобы начать", "Five rounds. Tap to begin")
                    },
                    color = Color.White.copy(alpha = .8f), fontSize = 11.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                    for (i in 0 until 5) {
                        Box(
                            Modifier.size(if (i < times.size) 9.dp else 7.dp).clip(CircleShape)
                                .background(if (i < times.size) ArcadeGold else Color.White.copy(alpha = 0.22f)),
                        )
                    }
                }
            }
        }
        if (times.isNotEmpty()) Text(times.joinToString("  ·  ") { "$it ms" }, color = ArcadeMuted, fontSize = 10.sp,
            textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        else Text(tr("Нажимай только после смены цвета. Раннее нажатие повторяет раунд.", "Tap only after the panel turns green. An early tap redoes the round."),
            color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ───────────────────────────── MEMORY GRID ─────────────────────────────

private val MemorySymbols = listOf(
    "◆" to ArcadeMint, "✦" to ArcadeGold, "☾" to ArcadeBlue, "●" to ArcadePink,
    "▲" to ArcadeOrange, "♥" to ArcadeRed, "★" to ArcadeViolet, "✿" to Color(0xFF8AE8FF),
)
private val MemoryPairs = listOf(4, 6, 8)

@Composable
private fun MemoryCard(glyph: String, color: Color, open: Boolean, matched: Boolean, enabled: Boolean, height: androidx.compose.ui.unit.Dp,
                       modifier: Modifier, onClick: () -> Unit) {
    val rotation by animateFloatAsState(if (open || matched) 180f else 0f, tween(260), label = "flip")
    val pop by animateFloatAsState(if (matched) 1f else 0f, spring(dampingRatio = 0.4f, stiffness = 500f), label = "pop")
    val face = rotation > 90f
    Box(
        modifier.height(height)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = 14f * density
                val s = 1f + 0.07f * pop
                scaleX = s; scaleY = s
            }
            .clip(RoundedCornerShape(13.dp))
            .background(
                when {
                    matched -> Brush.linearGradient(listOf(color.copy(alpha = 0.34f), color.copy(alpha = 0.16f)))
                    face -> Brush.linearGradient(listOf(Color(0xFF2D4169), Color(0xFF263657)))
                    else -> Brush.linearGradient(listOf(ArcadeSurfaceLight, Color(0xFF1A2438)))
                },
            )
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (face) Text(glyph, color = color, fontSize = 24.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.graphicsLayer { rotationY = 180f })
        else Text("?", color = ArcadeMuted, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun MemoryGame() {
    val best = rememberBest("memory")
    val haptic = rememberHaptic()
    var level by remember { mutableIntStateOf(0) }
    var round by remember { mutableIntStateOf(0) }
    var moves by remember { mutableIntStateOf(0) }
    var score by remember { mutableIntStateOf(0) }
    var streak by remember { mutableIntStateOf(0) }
    var mismatch by remember { mutableIntStateOf(0) }
    var newBest by remember { mutableStateOf(false) }
    val pairs = MemoryPairs[level]
    val deck = remember(level, round) { MemorySymbols.shuffled().take(pairs).flatMap { listOf(it, it) }.shuffled() }
    val revealed = remember(level, round) { mutableStateListOf<Int>() }
    val matched = remember(level, round) { mutableStateListOf<Int>() }
    var locked by remember(level, round) { mutableStateOf(false) }
    val won = matched.size == deck.size

    LaunchedEffect(level, round, mismatch) {
        if (mismatch > 0) {
            delay(640)
            revealed.clear()
            locked = false
        }
    }
    LaunchedEffect(won) {
        if (won) {
            score += 20 * (level + 1) + max(0, 30 - moves) 
            newBest = best.submit(score)
        }
    }

    val rows = pairs * 2 / 4
    val cardHeight = when (rows) { 2 -> 56.dp; 3 -> 48.dp; else -> 38.dp }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GameHud("LEVEL ${level + 1}/3  ·  MOVES", moves.toString().padStart(2, '0'), "SCORE  /  BEST",
            "$score  /  ${best.value}", accent = Color(0xFF8AE8FF))
        for (row in 0 until rows) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (column in 0 until 4) {
                    val index = row * 4 + column
                    val symbol = deck[index]
                    MemoryCard(
                        glyph = symbol.first, color = symbol.second,
                        open = index in revealed, matched = index in matched,
                        enabled = !locked && !won && index !in matched && index !in revealed,
                        height = cardHeight, modifier = Modifier.weight(1f),
                    ) {
                        revealed.add(index)
                        if (revealed.size == 2) {
                            moves += 1
                            if (deck[revealed[0]].first == deck[revealed[1]].first) {
                                streak += 1
                                score += 10 + streak * 5
                                matched.addAll(revealed)
                                revealed.clear()
                                haptic()
                            } else {
                                streak = 0
                                locked = true
                                mismatch += 1
                            }
                        }
                    }
                }
            }
        }
        Text(
            when {
                won && level < MemoryPairs.lastIndex -> trf("Уровень пройден за {0} ходов!", "Level cleared in {0} moves!", moves)
                won -> trf("Всё пройдено! Счёт {0}.", "All cleared! Score {0}.", score) + if (newBest) tr("  НОВЫЙ РЕКОРД", "  NEW BEST") else ""
                streak >= 2 -> trf("Серия x{0}! Очки растут.", "Streak x{0}! Points are climbing.", streak)
                else -> tr("Открой две плитки и найди одинаковые символы.", "Flip two tiles and find matching symbols.")
            },
            color = if (won || streak >= 2) ArcadeMint else ArcadeMuted, fontSize = 10.sp,
            fontWeight = if (won) FontWeight.Bold else FontWeight.Normal,
        )
        PillButton(Ios.play,
            when {
                won && level < MemoryPairs.lastIndex -> tr("Следующий уровень", "Next level")
                won -> tr("Играть заново", "Play again")
                else -> tr("Новая раскладка", "New layout")
            },
            modifier = Modifier.fillMaxWidth(), bg = Color(0xFF293C63)) {
            when {
                won && level < MemoryPairs.lastIndex -> { level += 1; moves = 0 }
                won -> { level = 0; score = 0; moves = 0; streak = 0 }
                else -> { moves = 0; streak = 0 }
            }
            round += 1
        }
    }
}
