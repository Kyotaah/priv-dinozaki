package com.kyotaah.dinozaki.island

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.dinozaki.core.tr
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

// ───────────────────────────── DINO RUN ─────────────────────────────

private class Obstacle(var x: Float, val w: Float, val h: Float, val bird: Boolean, val lift: Float)
private class Coin(var x: Float, val y: Float, var taken: Boolean = false)

private class DinoWorld {
    var y = 0f
    var vy = 0f
    var jumps = 0
    var speed = 190f
    var distance = 0f
    var coins = 0
    var untilSpawn = 120f
    var time = 0f
    var shake = 0f
    var run = 0f
    val obstacles = ArrayList<Obstacle>()
    val coinList = ArrayList<Coin>()
    val sparks = Sparks()

    fun reset() {
        y = 0f; vy = 0f; jumps = 0; speed = 190f; distance = 0f; coins = 0
        untilSpawn = 120f; time = 0f; shake = 0f; run = 0f
        obstacles.clear(); coinList.clear(); sparks.clear()
    }

    val score get() = (distance / 10f).toInt() + coins * 5
}

private const val DINO_X = 30f
private const val DINO_W = 24f
private const val DINO_H = 26f

@Composable
internal fun DinoRunGame() {
    val best = rememberBest("dino")
    val haptic = rememberHaptic()
    val world = remember { DinoWorld() }
    var running by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    var fx by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var hudScore by remember { mutableIntStateOf(0) }
    var width by remember { mutableFloatStateOf(300f) }
    val density = LocalDensity.current

    LaunchedEffect(over) { if (over) { delay(1100); fx = false } }

    fun start() {
        world.reset()
        running = true; over = false; fx = true; newBest = false
    }

    fun die() {
        running = false; over = true
        world.shake = 0.45f
        world.sparks.burst(DINO_X + 12f, world.y + 14f, 26, ArcadeMint, speed = 170f)
        newBest = best.submit(world.score)
        haptic()
    }

    GameLoop(running || fx) { dt ->
        world.sparks.step(dt)
        world.shake = max(0f, world.shake - dt)
        if (running) {
            world.time += dt
            world.speed = min(190f + world.distance * 0.011f, 430f)
            world.distance += world.speed * dt
            world.run += dt * world.speed / 26f
            if (world.y > 0f || world.vy > 0f) {
                world.vy -= 1750f * dt
                world.y += world.vy * dt
                if (world.y <= 0f) {
                    world.y = 0f; world.vy = 0f; world.jumps = 0
                    world.sparks.burst(DINO_X + 12f, 0f, 5, Color(0xFF8FA6C4), speed = 50f, size = 1.8f, life = 0.35f)
                }
            }
            world.untilSpawn -= world.speed * dt
            if (world.untilSpawn <= 0f) {
                val startX = width + 24f
                if (Random.nextFloat() < 0.26f && world.distance > 700f) {
                    world.obstacles += Obstacle(startX, 26f, 14f, true, 17f + Random.nextInt(0, 3) * 6f)
                } else {
                    val n = Random.nextInt(1, 4)
                    world.obstacles += Obstacle(startX, 11f * n + 3f * (n - 1), 22f + Random.nextInt(0, 15), false, 0f)
                }
                if (Random.nextFloat() < 0.6f) {
                    for (i in 0..2) world.coinList += Coin(startX + 4f + i * 22f, 44f + if (i == 1) 12f else 0f)
                }
                world.untilSpawn = Random.nextInt(190, 340) * (0.85f + world.speed / 700f)
            }
            val step = world.speed * dt
            world.obstacles.forEach { it.x -= step }
            world.coinList.forEach { it.x -= step }
            world.obstacles.removeAll { it.x < -50f }
            world.coinList.removeAll { it.x < -20f || it.taken }
            val left = DINO_X + 4f
            val right = DINO_X + DINO_W - 4f
            val bottom = world.y + 2f
            val top = world.y + DINO_H - 3f
            for (o in world.obstacles) {
                val oBottom = if (o.bird) o.lift else 0f
                if (right > o.x + 2f && left < o.x + o.w - 2f && top > oBottom && bottom < oBottom + o.h - 2f) { die(); break }
            }
            if (running) for (c in world.coinList) {
                val dx = c.x - (DINO_X + DINO_W / 2f)
                val dy = c.y - (world.y + DINO_H / 2f)
                if (dx * dx + dy * dy < 17f * 17f) {
                    c.taken = true; world.coins += 1
                    world.sparks.burst(c.x, c.y, 8, ArcadeGold, speed = 90f, size = 1.8f, life = 0.4f)
                }
            }
        }
        hudScore = world.score
        tick++
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("SCORE", hudScore.toString().padStart(3, '0'), "BEST", best.value.toString().padStart(3, '0'))
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(19.dp))
                .onSizeChanged { width = with(density) { it.width.toDp().value } }
                .pointerInput(Unit) {
                    detectTapGestures {
                        if (!running) start()
                        else if (world.jumps < 2) {
                            world.vy = if (world.jumps == 0) 560f else 470f
                            world.y = max(world.y, 0.5f)
                            world.sparks.burst(DINO_X + 12f, world.y, 6, Color(0xFFBFD3EE), speed = 60f, size = 1.6f, life = 0.3f)
                            world.jumps++
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                tick
                val d = this.density
                val night = (sin(world.distance / 2600f) * 0.5f + 0.5f)
                drawRect(Brush.verticalGradient(listOf(
                    lerpColor(Color(0xFF28466B), Color(0xFF0E1530), night),
                    lerpColor(Color(0xFF16253F), Color(0xFF101A2C), night),
                )))
                if (night > 0.25f) {
                    for (i in 0 until 14) {
                        val sx = ((i * 71f + 13f) % width)
                        val sy = ((i * 37f + 9f) % 70f)
                        drawCircle(Color.White.copy(alpha = (night - 0.2f) * 0.8f), (0.8f + (i % 3) * 0.4f) * d, Offset(sx * d, sy * d))
                    }
                    drawCircle(Color(0xFFFFF3C4).copy(alpha = night), 9f * d, Offset(size.width * 0.8f, 28f * d))
                }
                val floorY = size.height - 22f * d
                for (layer in 0..1) {
                    val hill = Path()
                    val par = if (layer == 0) 0.12f else 0.28f
                    val amp = if (layer == 0) 22f else 14f
                    hill.moveTo(0f, floorY)
                    var px = 0f
                    while (px <= size.width + 16f * d) {
                        val wx = px / d + world.distance * par
                        hill.lineTo(px, floorY - (amp + sin(wx / 46f + layer * 2f) * amp * 0.55f + 6f) * d)
                        px += 14f * d
                    }
                    hill.lineTo(size.width + 16f * d, floorY); hill.close()
                    drawPath(hill, lerpColor(Color(0xFF2A4566), Color(0xFF16213A), night).copy(alpha = if (layer == 0) 0.55f else 0.85f))
                }
                translate(
                    if (world.shake > 0f) (Random.nextFloat() - 0.5f) * world.shake * 22f * d else 0f,
                    if (world.shake > 0f) (Random.nextFloat() - 0.5f) * world.shake * 22f * d else 0f,
                ) {
                    drawRect(Color(0xFF223652), Offset(0f, floorY), Size(size.width, 22f * d))
                    drawLine(Color(0xFF4C6A91), Offset(0f, floorY), Offset(size.width, floorY), 2f * d)
                    for (i in 0 until 9) {
                        val gx = ((i * 52f - world.distance) % (width + 40f) + width + 40f) % (width + 40f)
                        drawLine(Color(0xFF4C6A91).copy(alpha = 0.5f), Offset(gx * d, floorY + 9f * d), Offset((gx + 12f) * d, floorY + 9f * d), 1.2f * d)
                    }
                    for (c in world.coinList) {
                        val bob = sin(world.time * 6f + c.x * 0.05f) * 2f
                        val cx = c.x * d; val cy = floorY - (c.y + bob) * d
                        drawCircle(ArcadeGold.copy(alpha = 0.22f), 11f * d, Offset(cx, cy))
                        drawCircle(ArcadeGold, 6f * d, Offset(cx, cy))
                        drawCircle(Color(0xFFFFF1B8), 2.4f * d, Offset(cx - 1.5f * d, cy - 1.5f * d))
                    }
                    for (o in world.obstacles) {
                        if (o.bird) {
                            val bx = o.x * d; val by = floorY - (o.lift + o.h) * d
                            val flap = sin(world.time * 18f) * 6f
                            drawRoundRect(ArcadePink, Offset(bx, by + 3f * d), Size(o.w * d, 9f * d), CornerRadius(5f * d))
                            val wing = Path().apply {
                                moveTo(bx + 8f * d, by + 5f * d); lineTo(bx + 15f * d, by + (5f - flap) * d); lineTo(bx + 20f * d, by + 6f * d); close()
                            }
                            drawPath(wing, Color(0xFFFFB0CE))
                            drawCircle(ArcadeBase, 1.4f * d, Offset(bx + 4f * d, by + 6.5f * d))
                        } else {
                            val cx = o.x * d; val cy = floorY - o.h * d
                            drawRoundRect(ArcadeOrange, Offset(cx, cy), Size(o.w * d, o.h * d), CornerRadius(4f * d))
                            drawRoundRect(Color(0xFFFFD2A1), Offset(cx + 2f * d, cy + 3f * d), Size(2f * d, (o.h - 8f) * d), CornerRadius(1f * d))
                            if (o.w > 20f) drawRoundRect(ArcadeOrange, Offset(cx - 4f * d, cy + 9f * d), Size(7f * d, 5f * d), CornerRadius(2.5f * d))
                        }
                    }
                    val dx = DINO_X * d
                    val top = floorY - (world.y + DINO_H) * d
                    val stride = if (world.y > 0.5f) 0f else sin(world.run * 3.1416f)
                    drawRoundRect(ArcadeMint, Offset(dx, top + 8f * d), Size(DINO_W * d, (DINO_H - 8f) * d), CornerRadius(7f * d))
                    drawRoundRect(ArcadeMint, Offset(dx + 12f * d, top), Size(16f * d, 15f * d), CornerRadius(6f * d))
                    drawCircle(ArcadeBase, 1.8f * d, Offset(dx + 23f * d, top + 5f * d))
                    drawCircle(Color.White, 0.7f * d, Offset(dx + 23.5f * d, top + 4.5f * d))
                    val tail = Path().apply {
                        moveTo(dx + 1f * d, top + 12f * d); lineTo(dx - 8f * d, top + (14f + stride * 2f) * d); lineTo(dx + 2f * d, top + 19f * d); close()
                    }
                    drawPath(tail, ArcadeMint)
                    drawLine(ArcadeMint, Offset(dx + 7f * d, top + (DINO_H - 2f) * d), Offset((dx + (6f + stride * 4f) * d), floorY + 1f * d), 3.2f * d)
                    drawLine(ArcadeMint, Offset(dx + 17f * d, top + (DINO_H - 2f) * d), Offset((dx + (18f - stride * 4f) * d), floorY + 1f * d), 3.2f * d)
                    world.sparks.draw(this)
                }
            }
            ArenaOverlay(
                visible = !running,
                title = if (over) tr("СТОЛКНОВЕНИЕ", "WIPEOUT") else "DINO RUN",
                subtitle = if (over) tr("Счёт ${world.score}. Коснись, чтобы бежать снова.", "Score ${world.score}. Tap to run again.")
                    else tr("Коснись, чтобы бежать. Двойной прыжок в воздухе!", "Tap to run. Tap again mid-air to double jump!"),
                badge = if (over && newBest) tr("НОВЫЙ РЕКОРД", "NEW BEST") else null,
            )
        }
        Text(tr("Монеты дают +5. Птицы летят низко: прыгай над ними.", "Coins are +5. Birds fly low: jump over them."),
            color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// ───────────────────────────── ORBIT DODGE ─────────────────────────────

private class Faller(val lane: Int, var y: Float, val gem: Boolean, var done: Boolean = false)

private class OrbitWorld {
    var lanePos = 1f
    var lane = 1
    val items = ArrayList<Faller>()
    var spawnIn = 0.7f
    var score = 0
    var combo = 1
    var lives = 3
    var invul = 0f
    var t = 0f
    var flash = 0f
    var scroll = 0f
    val sparks = Sparks()

    fun reset() {
        lanePos = 1f; lane = 1; items.clear(); spawnIn = 0.7f; score = 0; combo = 1
        lives = 3; invul = 0f; t = 0f; flash = 0f; scroll = 0f; sparks.clear()
    }
}

@Composable
internal fun OrbitDodgeGame() {
    val best = rememberBest("orbit")
    val haptic = rememberHaptic()
    val world = remember { OrbitWorld() }
    var running by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    var fx by remember { mutableStateOf(false) }
    var newBest by remember { mutableStateOf(false) }
    var tick by remember { mutableIntStateOf(0) }
    var hudScore by remember { mutableIntStateOf(0) }
    var hudLives by remember { mutableIntStateOf(3) }
    var hudCombo by remember { mutableIntStateOf(1) }
    val density = LocalDensity.current

    LaunchedEffect(over) { if (over) { delay(900); fx = false } }

    fun start() {
        world.reset(); running = true; over = false; fx = true; newBest = false
    }

    GameLoop(running || fx) { dt ->
        world.sparks.step(dt, gravity = 120f)
        world.flash = max(0f, world.flash - dt * 2.2f)
        world.scroll += dt * 90f
        if (running) {
            world.t += dt
            world.invul = max(0f, world.invul - dt)
            world.lanePos += (world.lane - world.lanePos) * min(1f, dt * 15f)
            val speed = min(0.5f + world.t * 0.012f, 1.15f)
            world.spawnIn -= dt
            if (world.spawnIn <= 0f) {
                val lane = Random.nextInt(0, 3)
                val gem = Random.nextFloat() < 0.3f
                world.items += Faller(lane, -0.12f, gem)
                if (!gem && world.t > 14f && Random.nextFloat() < 0.35f) {
                    world.items += Faller((lane + Random.nextInt(1, 3)) % 3, -0.12f, false)
                }
                world.spawnIn = max(0.34f, 0.88f - world.t * 0.011f) * (0.8f + Random.nextFloat() * 0.4f)
            }
            val h = 150f
            for (item in world.items) {
                item.y += speed * dt
                val hit = abs(world.lanePos - item.lane) < 0.55f && item.y in 0.72f..0.9f && !item.done
                if (hit) {
                    item.done = true
                    if (item.gem) {
                        world.score += 2 * world.combo
                        world.combo = min(world.combo + 1, 9)
                        world.sparks.burst(laneX(item.lane), h * 0.82f, 12, ArcadeGold, speed = 110f, size = 1.8f)
                    } else if (world.invul <= 0f) {
                        world.lives -= 1
                        world.combo = 1
                        world.invul = 1.3f
                        world.flash = 1f
                        world.sparks.burst(laneX(item.lane), h * 0.82f, 18, ArcadeRed, speed = 150f)
                        haptic()
                        if (world.lives <= 0) {
                            running = false; over = true
                            newBest = best.submit(world.score)
                        }
                    }
                } else if (item.y > 1.0f && !item.done) {
                    item.done = true
                    if (!item.gem) world.score += 1
                }
            }
            world.items.removeAll { it.y > 1.15f }
        }
        hudScore = world.score; hudLives = world.lives; hudCombo = world.combo
        tick++
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("SCORE", hudScore.toString().padStart(2, '0'), "LIVES  /  COMBO",
            "♥".repeat(max(hudLives, 0)) + (if (hudCombo > 1) "   x$hudCombo" else ""), accent = ArcadeOrange)
        Box(
            Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(19.dp))
                .onSizeChanged { arenaWidthDp = with(density) { it.width.toDp().value } }
                .background(Brush.verticalGradient(listOf(Color(0xFF241E45), Color(0xFF11182D))))
                .pointerInput(running) {
                    detectTapGestures { point ->
                        if (!running) start()
                        else world.lane = (world.lane + if (point.x < size.width / 2f) -1 else 1).coerceIn(0, 2)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Canvas(Modifier.fillMaxSize()) {
                tick
                val d = this.density
                val laneW = size.width / 3f
                for (i in 0 until 16) {
                    val sx = (i * 61f % (size.width / d)) * d
                    val sy = ((i * 29f + world.scroll * (0.4f + (i % 3) * 0.3f)) % 160f) * d
                    drawCircle(Color.White.copy(alpha = 0.14f + (i % 3) * 0.07f), (0.7f + (i % 2)) * d, Offset(sx, sy))
                }
                for (i in 1..2) drawLine(Color(0xFF59628B).copy(alpha = .35f), Offset(laneW * i, 6f * d), Offset(laneW * i, size.height - 6f * d), 1f * d)
                for (item in world.items) {
                    val cx = laneW * (item.lane + 0.5f)
                    val cy = size.height * item.y
                    if (item.gem) {
                        val gem = Path().apply {
                            moveTo(cx, cy - 11f * d); lineTo(cx + 8f * d, cy); lineTo(cx, cy + 11f * d); lineTo(cx - 8f * d, cy); close()
                        }
                        drawCircle(ArcadeGold.copy(alpha = 0.18f), 17f * d, Offset(cx, cy))
                        drawPath(gem, ArcadeGold)
                        drawPath(Path().apply { moveTo(cx, cy - 11f * d); lineTo(cx + 3f * d, cy); lineTo(cx, cy + 3f * d); lineTo(cx - 3f * d, cy); close() }, Color(0xFFFFF4C4))
                    } else {
                        drawCircle(ArcadeRed.copy(alpha = 0.16f), 17f * d, Offset(cx, cy))
                        drawRoundRect(ArcadeRed, Offset(cx - 10f * d, cy - 10f * d), Size(20f * d, 20f * d), CornerRadius(6f * d))
                        drawCircle(Color(0xFFFFD1A3), 2.2f * d, Offset(cx, cy))
                    }
                }
                val px = laneW * (world.lanePos + 0.5f)
                val py = size.height * 0.82f
                val blink = world.invul > 0f && ((world.invul * 12f).toInt() % 2 == 0)
                if (!blink) {
                    drawCircle(ArcadeMint.copy(alpha = 0.16f), 21f * d, Offset(px, py))
                    val ship = Path().apply {
                        moveTo(px, py - 14f * d); lineTo(px + 11f * d, py + 10f * d); lineTo(px, py + 5f * d); lineTo(px - 11f * d, py + 10f * d); close()
                    }
                    drawPath(ship, ArcadeMint)
                    val flame = (6f + sin(world.t * 40f) * 3f) * d
                    drawLine(ArcadeOrange, Offset(px, py + 7f * d), Offset(px, py + 7f * d + flame), 3f * d)
                }
                world.sparks.draw(this)
                if (world.flash > 0f) drawRect(ArcadeRed.copy(alpha = world.flash * 0.28f))
            }
            ArenaOverlay(
                visible = !running,
                title = if (over) tr("КОРАБЛЬ ПОТЕРЯН", "SHIP LOST") else "ORBIT DODGE",
                subtitle = if (over) tr("Счёт ${world.score}. Коснись, чтобы лететь снова.", "Score ${world.score}. Tap to fly again.")
                    else tr("Коснись слева или справа, чтобы сменить полосу. Лови кристаллы!", "Tap left or right to switch lanes. Catch the gems!"),
                accent = ArcadeOrange,
                badge = if (over && newBest) tr("НОВЫЙ РЕКОРД", "NEW BEST") else null,
            )
        }
        Text(tr("3 жизни. Кристаллы растят комбо: чем выше, тем больше очков.", "Three lives. Gems build a combo: the higher it is, the more they score."),
            color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

// Lane centres in dp for confetti; the arena is split in thirds of its measured width, approximated from a 300dp card.
private var arenaWidthDp = 300f
private fun laneX(lane: Int) = arenaWidthDp / 3f * (lane + 0.5f)
