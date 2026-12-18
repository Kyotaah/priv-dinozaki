package com.akira.island.island

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akira.island.core.tr
import com.akira.island.core.trf
import kotlinx.coroutines.delay
import kotlin.math.max
import kotlin.random.Random

private val ArcadeBase = Color(0xFF0B1020)
private val ArcadeSurface = Color(0xFF151D31)
private val ArcadeSurfaceLight = Color(0xFF202B43)
private val ArcadeText = Color(0xFFF5F7FF)
private val ArcadeMuted = Color(0xFF9BAAC4)
private val ArcadeMint = Color(0xFF74F0C0)
private val ArcadeBlue = Color(0xFF73A8FF)
private val ArcadeViolet = Color(0xFFB58BFF)
private val ArcadeOrange = Color(0xFFFFB36B)

/** Offline arcade designed for the expanded island's compact, touch-first layout. */
@Composable
internal fun MiniGamesPanel(onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("menu") }
    val heading = when (selected) {
        "dino" -> "DINO RUN"
        "reflex" -> "REFLEX LAB"
        "orbit" -> "ORBIT DODGE"
        "memory" -> "MEMORY GRID"
        else -> "ARCADE"
    }

    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("DINOZAKI  /  $heading", color = ArcadeMuted, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text(
                    when (selected) {
                        "dino" -> tr("Беги дальше всех", "Run as far as you can")
                        "reflex" -> tr("Проверь реакцию", "Test your reaction")
                        "orbit" -> tr("Уклоняйся и выживай", "Dodge and survive")
                        "memory" -> tr("Найди все пары", "Find every pair")
                        else -> tr("Мини-аркада", "Pocket arcade")
                    },
                    color = ArcadeText, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                )
            }
            PillButton(Ios.close, if (selected == "menu") tr("Закрыть", "Close") else tr("Назад", "Back")) {
                if (selected == "menu") onBack() else selected = "menu"
            }
        }

        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.985f)) togetherWith
                    fadeOut(tween(110))
            },
            label = "arcade-page",
        ) { page ->
            when (page) {
                "dino" -> DinoDashGame()
                "reflex" -> ReflexGame()
                "orbit" -> OrbitDodgeGame()
                "memory" -> MemoryMatchGame()
                else -> ArcadeHome(
                    onDino = { selected = "dino" },
                    onReflex = { selected = "reflex" },
                    onOrbit = { selected = "orbit" },
                    onMemory = { selected = "memory" },
                )
            }
        }
    }
}

@Composable
private fun ArcadeHome(
    onDino: () -> Unit,
    onReflex: () -> Unit,
    onOrbit: () -> Unit,
    onMemory: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF193E43), Color(0xFF26305A), Color(0xFF39295B))))
                .padding(15.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("OFFLINE • NO ADS", color = ArcadeMint, fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold, letterSpacing = 1.5.sp)
                    Text("PLAY\nYOUR BREAK.", color = Color.White, fontSize = 22.sp,
                        lineHeight = 23.sp, fontWeight = FontWeight.Black)
                    Text(tr("Четыре игры. Одно касание.", "Four games. One touch."),
                        color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                }
                ArcadeGlyph("arcade", Modifier.size(76.dp))
            }
        }

        Text(tr("ВЫБЕРИ ИГРУ", "PICK A GAME"), color = ArcadeMuted, fontSize = 9.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp,
            modifier = Modifier.padding(start = 2.dp, top = 2.dp))

        ArcadeGameCard("dino", "DINO RUN", tr("Endless runner", "Endless runner"),
            tr("Прыгай через ловушки и побей рекорд.", "Jump over traps and beat your record."),
            "01", listOf(Color(0xFF173F3D), Color(0xFF1D5D55)), onDino)
        ArcadeGameCard("reflex", "REFLEX LAB", tr("Reaction test", "Reaction test"),
            tr("Жди сигнал. Не нажимай раньше времени.", "Wait for the signal. Don't jump the gun."),
            "02", listOf(Color(0xFF263B69), Color(0xFF3F3977)), onReflex)
        ArcadeGameCard("orbit", "ORBIT DODGE", tr("Survival", "Survival"),
            tr("Меняй полосу и уворачивайся от дронов.", "Switch lanes and dodge incoming drones."),
            "03", listOf(Color(0xFF49304A), Color(0xFF783B51)), onOrbit)
        ArcadeGameCard("memory", "MEMORY GRID", tr("Brain game", "Brain game"),
            tr("Запоминай символы и собирай пары.", "Remember the symbols and match pairs."),
            "04", listOf(Color(0xFF35405C), Color(0xFF315B72)), onMemory)
    }
}

@Composable
private fun ArcadeGameCard(
    kind: String,
    title: String,
    category: String,
    description: String,
    number: String,
    colors: List<Color>,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(colors))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArcadeGlyph(kind, Modifier.size(54.dp))
        Spacer(Modifier.size(11.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text("$number  /  $category", color = Color.White.copy(alpha = 0.68f),
                fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
            Text(title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
            Text(description, color = Color.White.copy(alpha = 0.76f), fontSize = 10.sp, lineHeight = 13.sp)
        }
        Text("↗", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 7.dp))
    }
}

@Composable
private fun ArcadeGlyph(kind: String, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * 0.48f
        val glow = when (kind) {
            "dino" -> ArcadeMint
            "reflex" -> ArcadeBlue
            "orbit" -> ArcadeOrange
            "memory" -> ArcadeViolet
            else -> Color(0xFF8AE8FF)
        }
        drawCircle(glow.copy(alpha = 0.15f), radius, center)
        drawCircle(glow.copy(alpha = 0.12f), radius * 0.72f, center)
        when (kind) {
            "dino" -> {
                drawRoundRect(glow, Offset(size.width * .22f, size.height * .42f),
                    Size(size.width * .45f, size.height * .34f), CornerRadius(radius * .16f))
                drawRoundRect(glow, Offset(size.width * .48f, size.height * .23f),
                    Size(size.width * .30f, size.height * .30f), CornerRadius(radius * .13f))
                drawCircle(ArcadeBase, radius * .045f, Offset(size.width * .70f, size.height * .33f))
                drawLine(glow, Offset(size.width * .34f, size.height * .72f),
                    Offset(size.width * .31f, size.height * .84f), radius * .10f)
                drawLine(glow, Offset(size.width * .60f, size.height * .72f),
                    Offset(size.width * .64f, size.height * .84f), radius * .10f)
            }
            "reflex" -> {
                val bolt = Path().apply {
                    moveTo(size.width * .55f, size.height * .16f)
                    lineTo(size.width * .31f, size.height * .54f)
                    lineTo(size.width * .49f, size.height * .54f)
                    lineTo(size.width * .40f, size.height * .83f)
                    lineTo(size.width * .70f, size.height * .43f)
                    lineTo(size.width * .53f, size.height * .43f)
                    close()
                }
                drawPath(bolt, glow)
            }
            "orbit" -> {
                drawCircle(glow, radius * .16f, center)
                drawCircle(glow.copy(alpha = .8f), radius * .62f, center, style = Stroke(radius * .07f))
                drawCircle(Color.White, radius * .10f, Offset(size.width * .77f, size.height * .31f))
                drawCircle(glow, radius * .09f, Offset(size.width * .25f, size.height * .72f))
            }
            "memory" -> {
                drawRoundRect(glow, Offset(size.width * .20f, size.height * .25f),
                    Size(size.width * .34f, size.height * .46f), CornerRadius(radius * .12f))
                drawRoundRect(Color.White.copy(alpha = .92f), Offset(size.width * .46f, size.height * .31f),
                    Size(size.width * .34f, size.height * .46f), CornerRadius(radius * .12f))
                drawCircle(glow, radius * .08f, Offset(size.width * .63f, size.height * .53f))
            }
            else -> {
                drawCircle(glow, radius * .32f, center)
                drawCircle(Color.White, radius * .12f, center)
                drawCircle(glow, radius * .78f, center, style = Stroke(radius * .05f))
            }
        }
    }
}

@Composable
private fun GameHud(label: String, value: String, rightLabel: String, rightValue: String) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(ArcadeSurface).padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, color = ArcadeMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(value, color = ArcadeText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(rightLabel, color = ArcadeMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(rightValue, color = ArcadeMint, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun DinoDashGame() {
    var running by rememberSaveable { mutableStateOf(false) }
    var gameOver by rememberSaveable { mutableStateOf(false) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var best by rememberSaveable { mutableIntStateOf(0) }
    var jumpHeight by remember { mutableFloatStateOf(0f) }
    var jumpVelocity by remember { mutableFloatStateOf(0f) }
    var obstacleX by remember { mutableFloatStateOf(1.12f) }
    var arenaWidthDp by remember { mutableFloatStateOf(300f) }
    val density = LocalDensity.current

    fun restart() {
        score = 0
        gameOver = false
        jumpHeight = 0f
        jumpVelocity = 0f
        obstacleX = 1.12f
        running = true
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var previousFrame = 0L
        while (true) {
            var collided = false
            withFrameNanos { frame ->
                val dt = if (previousFrame == 0L) 0.016f
                    else ((frame - previousFrame) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                previousFrame = frame
                if (jumpHeight > 0f || jumpVelocity > 0f) {
                    jumpVelocity -= 1_500f * dt
                    jumpHeight = (jumpHeight + jumpVelocity * dt).coerceAtLeast(0f)
                    if (jumpHeight == 0f) jumpVelocity = 0f
                }
                val speed = (0.72f + score * 0.014f).coerceAtMost(1.35f)
                obstacleX -= speed * dt
                if (obstacleX < -0.08f) {
                    obstacleX = 1.12f
                    score += 1
                    best = max(best, score)
                }
                val hitZone = 50f / arenaWidthDp.coerceAtLeast(180f)
                if (obstacleX in (hitZone - 0.055f)..(hitZone + 0.025f) && jumpHeight < 28f) {
                    best = max(best, score)
                    gameOver = true
                    running = false
                    collided = true
                }
            }
            if (collided) break
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("DISTANCE", score.toString().padStart(3, '0'), "PERSONAL BEST", best.toString().padStart(3, '0'))
        Canvas(
            Modifier.fillMaxWidth().height(142.dp)
                .onSizeChanged { arenaWidthDp = with(density) { it.width.toDp().value } }
                .clip(RoundedCornerShape(19.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF172A42), Color(0xFF111A2C))))
                .pointerInput(Unit) { detectTapGestures {
                    when {
                        gameOver -> restart()
                        !running -> running = true
                        jumpHeight <= 0.5f -> jumpVelocity = 510f
                    }
                } },
        ) {
            val floor = size.height - 20.dp.toPx()
            val dinoX = 25.dp.toPx()
            val dinoW = 28.dp.toPx()
            val dinoH = 25.dp.toPx()
            val jump = jumpHeight.dp.toPx()
            val top = floor - dinoH - jump

            drawCircle(Color(0xFF6380A4).copy(alpha = .25f), 2.dp.toPx(), Offset(size.width * .20f, size.height * .22f))
            drawCircle(Color(0xFF6380A4).copy(alpha = .22f), 1.5.dp.toPx(), Offset(size.width * .78f, size.height * .17f))
            drawCircle(Color(0xFF6380A4).copy(alpha = .18f), 1.dp.toPx(), Offset(size.width * .88f, size.height * .31f))
            drawLine(Color(0xFF405775), Offset(0f, floor), Offset(size.width, floor), 2.dp.toPx())
            repeat(7) { i ->
                val x = ((i * 47f + score * 13f) % size.width)
                drawLine(Color(0xFF405775).copy(alpha = .45f), Offset(x, floor + 7.dp.toPx()),
                    Offset(x + 12.dp.toPx(), floor + 7.dp.toPx()), 1.dp.toPx())
            }

            drawRoundRect(ArcadeMint, Offset(dinoX, top + 7.dp.toPx()), Size(dinoW, dinoH - 7.dp.toPx()), CornerRadius(6.dp.toPx()))
            drawRoundRect(ArcadeMint, Offset(dinoX + 15.dp.toPx(), top), Size(17.dp.toPx(), 15.dp.toPx()), CornerRadius(5.dp.toPx()))
            drawCircle(ArcadeBase, 1.8.dp.toPx(), Offset(dinoX + 27.dp.toPx(), top + 5.dp.toPx()))
            drawLine(ArcadeMint, Offset(dinoX + 7.dp.toPx(), floor - 1.dp.toPx()),
                Offset(dinoX + 5.dp.toPx(), floor + 1.dp.toPx()), 3.dp.toPx())
            drawLine(ArcadeMint, Offset(dinoX + 21.dp.toPx(), floor - 1.dp.toPx()),
                Offset(dinoX + 23.dp.toPx(), floor + 1.dp.toPx()), 3.dp.toPx())

            val cactusX = size.width * obstacleX
            val cactusTop = floor - 30.dp.toPx()
            drawRoundRect(ArcadeOrange, Offset(cactusX, cactusTop), Size(12.dp.toPx(), 30.dp.toPx()), CornerRadius(4.dp.toPx()))
            drawRoundRect(ArcadeOrange, Offset(cactusX - 6.dp.toPx(), cactusTop + 11.dp.toPx()),
                Size(8.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx()))
            drawRoundRect(ArcadeOrange, Offset(cactusX + 8.dp.toPx(), cactusTop + 17.dp.toPx()),
                Size(8.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx()))
        }
        Text(
            when {
                gameOver -> tr("Поймал препятствие. Коснись поля, чтобы перезапустить.", "You hit an obstacle. Tap the arena to retry.")
                running -> tr("Коснись поля, чтобы прыгнуть.", "Tap the arena to jump.")
                else -> tr("Коснись поля, чтобы начать забег.", "Tap the arena to start running.")
            },
            color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (gameOver) PillButton(Ios.play, tr("Повторить забег", "Run again"), modifier = Modifier.fillMaxWidth(), bg = Color(0xFF1D554D)) {
            restart()
        }
    }
}

@Composable
private fun ReflexGame() {
    // 0 ready, 1 waiting, 2 go, 3 false start, 4 result.
    var phase by rememberSaveable { mutableIntStateOf(0) }
    var round by rememberSaveable { mutableIntStateOf(0) }
    var reaction by rememberSaveable { mutableIntStateOf(0) }
    var best by rememberSaveable { mutableIntStateOf(0) }
    var signalAt by rememberSaveable { mutableLongStateOf(0L) }

    LaunchedEffect(phase, round) {
        if (phase == 1) {
            delay(Random.nextLong(1_250L, 3_250L))
            signalAt = SystemClock.elapsedRealtime()
            phase = 2
        }
    }

    val panelColors = when (phase) {
        1 -> listOf(Color(0xFF5B2B3D), Color(0xFF351B32))
        2 -> listOf(Color(0xFF17634D), Color(0xFF103E43))
        3 -> listOf(Color(0xFF5B2B3D), Color(0xFF351B32))
        4 -> listOf(Color(0xFF263B69), Color(0xFF26305A))
        else -> listOf(Color(0xFF25314A), Color(0xFF19243B))
    }
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("LAST RESULT", if (reaction > 0) "$reaction ms" else "—",
            "BEST REACTION", if (best > 0) "$best ms" else "—")
        Box(
            Modifier.fillMaxWidth().height(154.dp).clip(RoundedCornerShape(20.dp))
                .background(Brush.linearGradient(panelColors))
                .clickable {
                    when (phase) {
                        0, 3, 4 -> { round += 1; phase = 1 }
                        1 -> phase = 3
                        2 -> {
                            reaction = (SystemClock.elapsedRealtime() - signalAt).toInt().coerceAtLeast(1)
                            if (best == 0 || reaction < best) best = reaction
                            phase = 4
                        }
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    when (phase) {
                        1 -> tr("НЕ ЖМИ!", "DON'T TAP!")
                        2 -> tr("ЖМИ СЕЙЧАС!", "TAP NOW!")
                        3 -> tr("РАННИЙ СТАРТ", "FALSE START")
                        4 -> tr("ХОРОШАЯ РЕАКЦИЯ", "NICE REACTION")
                        else -> tr("ГОТОВ?", "READY?")
                    },
                    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = .5.sp,
                )
                Text(
                    when (phase) {
                        1 -> tr("Жди зелёный сигнал", "Wait for the green signal")
                        2 -> tr("Коснись экрана!", "Hit the screen!")
                        3 -> tr("Слишком рано. Попробуй ещё.", "Too early. Try again.")
                        4 -> "$reaction ms"
                        else -> tr("Коснись, чтобы начать", "Tap to begin")
                    },
                    color = Color.White.copy(alpha = .76f), fontSize = 11.sp,
                )
                if (phase == 4) Text(
                    when {
                        reaction < 180 -> tr("МОЛНИЯ", "LIGHTNING")
                        reaction < 260 -> tr("БЫСТРО!", "FAST!")
                        reaction < 360 -> tr("НЕПЛОХО", "NICE")
                        else -> tr("ЕЩЁ РАЗ?", "ONE MORE?")
                    }, color = ArcadeMint, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        Text(tr("Нажми только после смены цвета. Раннее нажатие сбрасывает раунд.",
            "Tap only after the panel turns green. An early tap resets the round."),
            color = ArcadeMuted, fontSize = 10.sp, lineHeight = 14.sp)
        PillButton(Ios.play, tr("Новый раунд", "New round"), modifier = Modifier.fillMaxWidth(), bg = Color(0xFF293C63)) {
            round += 1
            phase = 1
        }
    }
}

@Composable
private fun OrbitDodgeGame() {
    var running by rememberSaveable { mutableStateOf(false) }
    var gameOver by rememberSaveable { mutableStateOf(false) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var best by rememberSaveable { mutableIntStateOf(0) }
    var lane by remember { mutableIntStateOf(1) }
    var hazardLane by remember { mutableIntStateOf(1) }
    var hazardY by remember { mutableFloatStateOf(-0.18f) }

    fun restart() {
        score = 0
        lane = 1
        hazardLane = Random.nextInt(0, 3)
        hazardY = -0.18f
        gameOver = false
        running = true
    }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        var previous = 0L
        while (true) {
            var hit = false
            withFrameNanos { frame ->
                val dt = if (previous == 0L) 0.016f
                    else ((frame - previous) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                previous = frame
                hazardY += (0.58f + score * 0.018f).coerceAtMost(1.25f) * dt
                if (hazardY > 1.08f) {
                    hazardY = -0.20f
                    hazardLane = Random.nextInt(0, 3)
                    score += 1
                    best = max(best, score)
                }
                if (hazardLane == lane && hazardY > 0.72f && hazardY < 0.92f) {
                    gameOver = true
                    running = false
                    best = max(best, score)
                    hit = true
                }
            }
            if (hit) break
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("SECTORS CLEARED", score.toString().padStart(2, '0'), "BEST RUN", best.toString().padStart(2, '0'))
        Canvas(
            Modifier.fillMaxWidth().height(148.dp).clip(RoundedCornerShape(19.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF211D3D), Color(0xFF11182D))))
                .pointerInput(running, gameOver) {
                    detectTapGestures { point ->
                        if (!running) restart()
                        else lane = (lane + if (point.x < size.width / 2f) -1 else 1).coerceIn(0, 2)
                    }
                },
        ) {
            val laneWidth = size.width / 3f
            for (i in 1..2) {
                val x = laneWidth * i
                drawLine(Color(0xFF59628B).copy(alpha = .4f), Offset(x, 8.dp.toPx()),
                    Offset(x, size.height - 8.dp.toPx()), 1.dp.toPx())
            }
            repeat(9) { i ->
                val y = ((i * 25f + score * 9f) % size.height)
                drawLine(Color(0xFF6974A1).copy(alpha = .20f), Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
            val hazardCenter = Offset(laneWidth * (hazardLane + .5f), size.height * hazardY)
            drawRoundRect(Color(0xFFFF8A75), Offset(hazardCenter.x - 10.dp.toPx(), hazardCenter.y - 10.dp.toPx()),
                Size(20.dp.toPx(), 20.dp.toPx()), CornerRadius(6.dp.toPx()))
            drawCircle(Color(0xFFFFD1A3), 2.dp.toPx(), hazardCenter)
            val playerCenter = Offset(laneWidth * (lane + .5f), size.height * .82f)
            drawRoundRect(ArcadeMint, Offset(playerCenter.x - 12.dp.toPx(), playerCenter.y - 9.dp.toPx()),
                Size(24.dp.toPx(), 18.dp.toPx()), CornerRadius(7.dp.toPx()))
            drawCircle(Color.White, 2.dp.toPx(), Offset(playerCenter.x, playerCenter.y))
            drawCircle(ArcadeMint.copy(alpha = .18f), 23.dp.toPx(), playerCenter, style = Stroke(2.dp.toPx()))
            if (!running && !gameOver) {
                drawRoundRect(Color.White.copy(alpha = .12f), Offset(size.width / 2f - 42.dp.toPx(), 12.dp.toPx()),
                    Size(84.dp.toPx(), 22.dp.toPx()), CornerRadius(11.dp.toPx()))
            }
        }
        Text(
            when {
                gameOver -> tr("Дрон перехватил тебя. Коснись поля, чтобы снова стартовать.", "A drone caught you. Tap the arena to restart.")
                running -> tr("Коснись слева или справа, чтобы сменить полосу.", "Tap left or right to switch lanes.")
                else -> tr("Коснись поля, чтобы начать. Не стой на пути дронов.", "Tap the arena to start. Stay clear of the drones.")
            }, color = ArcadeMuted, fontSize = 10.sp, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (gameOver) PillButton(Ios.play, tr("Ещё попытка", "Try again"), modifier = Modifier.fillMaxWidth(), bg = Color(0xFF55364D)) {
            restart()
        }
    }
}

@Composable
private fun MemoryMatchGame() {
    var round by rememberSaveable { mutableIntStateOf(0) }
    var moves by rememberSaveable { mutableIntStateOf(0) }
    var mismatch by remember { mutableIntStateOf(0) }
    val symbols = remember(round) { listOf("◆", "✦", "☾", "●").flatMap { listOf(it, it) }.shuffled() }
    val revealed = remember(round) { mutableStateListOf<Int>() }
    val matched = remember(round) { mutableStateListOf<Int>() }
    var locked by remember(round) { mutableStateOf(false) }

    LaunchedEffect(round, mismatch) {
        if (mismatch > 0) {
            delay(620)
            revealed.clear()
            locked = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        GameHud("MOVES", moves.toString().padStart(2, '0'), "MATCHED", "${matched.size / 2}/4")
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                repeat(4) { column ->
                    val index = row * 4 + column
                    val open = index in revealed || index in matched
                    Box(
                        Modifier.weight(1f).height(53.dp).clip(RoundedCornerShape(13.dp))
                            .background(
                                when {
                                    index in matched -> Color(0xFF174D48)
                                    open -> Color(0xFF2D4169)
                                    else -> ArcadeSurfaceLight
                                },
                            )
                            .clickable(enabled = !locked && index !in matched && index !in revealed) {
                                revealed.add(index)
                                if (revealed.size == 2) {
                                    moves += 1
                                    if (symbols[revealed[0]] == symbols[revealed[1]]) {
                                        matched.addAll(revealed)
                                        revealed.clear()
                                    } else {
                                        locked = true
                                        mismatch += 1
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(if (open) symbols[index] else "?", color = if (open) ArcadeMint else ArcadeMuted,
                            fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Text(
            if (matched.size == 8) trf("Победа за {0} ходов!", "Cleared in {0} moves!", moves)
            else tr("Открой две плитки и найди одинаковые символы.", "Flip two tiles and find matching symbols."),
            color = if (matched.size == 8) ArcadeMint else ArcadeMuted, fontSize = 10.sp,
        )
        PillButton(Ios.play, tr("Новая раскладка", "New layout"), modifier = Modifier.fillMaxWidth(), bg = Color(0xFF293C63)) {
            round += 1
            moves = 0
        }
    }
}
