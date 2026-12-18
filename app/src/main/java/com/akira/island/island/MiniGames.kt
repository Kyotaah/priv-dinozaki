package com.akira.island.island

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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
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

private val GamePanel = Color(0xFF151C27)
private val GameTile = Color(0xFF222D3C)
private val GameMint = Color(0xFF80E3B5)
private val GameText = Color(0xFFF4F7FC)
private val GameMuted = Color(0xFF9EADBF)

/** Small offline games rendered directly inside the expanded island. */
@Composable
internal fun MiniGamesPanel(onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("menu") }
    val heading = when (selected) {
        "dino" -> tr("Dino Dash", "Dino Dash")
        "tap" -> tr("Tap Rush", "Tap Rush")
        "memory" -> tr("Пары", "Memory Match")
        else -> tr("Мини-игры", "Mini games")
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                heading,
                color = GameText,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f),
            )
            PillButton(
                Ios.close,
                if (selected == "menu") tr("Закрыть", "Close") else tr("Игры", "Games"),
            ) {
                if (selected == "menu") onBack() else selected = "menu"
            }
        }

        when (selected) {
            "dino" -> DinoDashGame()
            "tap" -> TapRushGame()
            "memory" -> MemoryMatchGame()
            else -> {
                Text(
                    tr("Офлайн-игры прямо в острове", "Offline games, right inside the island"),
                    color = GameMuted,
                    fontSize = 12.sp,
                )
                MiniGameTile("🦖", "Dino Dash", tr("Прыгай через препятствия. Без интернета.", "Jump over obstacles. No internet needed.")) {
                    selected = "dino"
                }
                MiniGameTile("⚡", "Tap Rush", tr("Проверь скорость нажатий за 10 секунд.", "Test your tapping speed in 10 seconds.")) {
                    selected = "tap"
                }
                MiniGameTile("🧠", tr("Пары", "Memory Match"), tr("Найди все одинаковые символы.", "Find every matching pair.")) {
                    selected = "memory"
                }
            }
        }
    }
}

@Composable
private fun MiniGameTile(symbol: String, title: String, description: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .background(GameTile)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(symbol, fontSize = 25.sp)
        Spacer(Modifier.size(11.dp))
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = GameText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(description, color = GameMuted, fontSize = 11.sp, lineHeight = 14.sp)
        }
        Text("›", color = GameMint, fontSize = 25.sp)
    }
}

/** Original endless-runner game with a custom Dinozaki-style character and obstacles. */
@Composable
private fun DinoDashGame() {
    var running by rememberSaveable { mutableStateOf(false) }
    var gameOver by rememberSaveable { mutableStateOf(false) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var best by rememberSaveable { mutableIntStateOf(0) }
    val jumpHeight = remember { mutableFloatStateOf(0f) }
    val jumpVelocity = remember { mutableFloatStateOf(0f) }
    val obstacleX = remember { mutableFloatStateOf(1.12f) }
    val arenaWidthDp = remember { mutableFloatStateOf(300f) }
    val density = LocalDensity.current

    val onArenaTap by rememberUpdatedState(newValue = {
        when {
            gameOver -> {
                score = 0
                gameOver = false
                jumpHeight.floatValue = 0f
                jumpVelocity.floatValue = 0f
                obstacleX.floatValue = 1.12f
                running = true
            }
            !running -> running = true
            jumpHeight.floatValue <= 0.5f -> jumpVelocity.floatValue = 500f
        }
    })

    LaunchedEffect(running, arenaWidthDp.floatValue) {
        if (!running) return@LaunchedEffect
        var previousFrame = 0L
        while (true) {
            var collided = false
            withFrameNanos { frame ->
                val dt = if (previousFrame == 0L) 0.016f
                    else ((frame - previousFrame) / 1_000_000_000f).coerceIn(0.001f, 0.04f)
                previousFrame = frame

                if (jumpHeight.floatValue > 0f || jumpVelocity.floatValue > 0f) {
                    jumpVelocity.floatValue -= 1_500f * dt
                    jumpHeight.floatValue = (jumpHeight.floatValue + jumpVelocity.floatValue * dt).coerceAtLeast(0f)
                    if (jumpHeight.floatValue == 0f) jumpVelocity.floatValue = 0f
                }

                val speed = (0.68f + score * 0.012f).coerceAtMost(1.25f)
                val nextObstacle = obstacleX.floatValue - speed * dt
                if (nextObstacle < -0.08f) {
                    obstacleX.floatValue = 1.12f
                    score += 1
                    best = max(best, score)
                } else {
                    obstacleX.floatValue = nextObstacle
                }

                val hitZone = 50f / arenaWidthDp.floatValue.coerceAtLeast(180f)
                if (obstacleX.floatValue in (hitZone - 0.06f)..hitZone && jumpHeight.floatValue < 27f) {
                    best = max(best, score)
                    gameOver = true
                    running = false
                    collided = true
                }
            }
            if (collided) break
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(trf("СЧЁТ  {0}", "SCORE  {0}", score), color = GameText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Text(trf("РЕКОРД  {0}", "BEST  {0}", best), color = GameMuted, fontSize = 11.sp)
        }
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(108.dp)
                .onSizeChanged { arenaWidthDp.floatValue = with(density) { it.width.toDp().value } }
                .clip(RoundedCornerShape(16.dp))
                .background(GamePanel)
                .pointerInput(Unit) { detectTapGestures { onArenaTap() } },
        ) {
                val floor = size.height - 15.dp.toPx()
                val dinoX = 25.dp.toPx()
                val dinoWidth = 25.dp.toPx()
                val dinoHeight = 23.dp.toPx()
                val jump = jumpHeight.floatValue.dp.toPx()
                val dinoTop = floor - dinoHeight - jump

                drawLine(
                    color = Color(0xFF526476),
                    start = Offset(0f, floor),
                    end = Offset(size.width, floor),
                    strokeWidth = 1.5.dp.toPx(),
                )
                drawCircle(Color(0xFF344354), radius = 2.dp.toPx(), center = Offset(size.width * 0.72f, 18.dp.toPx()))
                drawCircle(Color(0xFF344354), radius = 1.3.dp.toPx(), center = Offset(size.width * 0.82f, 27.dp.toPx()))

                drawRoundRect(
                    color = GameMint,
                    topLeft = Offset(dinoX, dinoTop),
                    size = Size(dinoWidth, dinoHeight),
                    cornerRadius = CornerRadius(5.dp.toPx()),
                )
                drawRoundRect(
                    color = GameMint,
                    topLeft = Offset(dinoX + 14.dp.toPx(), dinoTop - 8.dp.toPx()),
                    size = Size(14.dp.toPx(), 13.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx()),
                )
                drawCircle(
                    color = Color(0xFF17212B),
                    radius = 1.7.dp.toPx(),
                    center = Offset(dinoX + 23.dp.toPx(), dinoTop - 3.dp.toPx()),
                )
                drawLine(
                    color = GameMint,
                    start = Offset(dinoX + 7.dp.toPx(), floor - 1.dp.toPx()),
                    end = Offset(dinoX + 5.dp.toPx(), floor + 1.dp.toPx()),
                    strokeWidth = 3.dp.toPx(),
                )
                drawLine(
                    color = GameMint,
                    start = Offset(dinoX + 19.dp.toPx(), floor - 1.dp.toPx()),
                    end = Offset(dinoX + 21.dp.toPx(), floor + 1.dp.toPx()),
                    strokeWidth = 3.dp.toPx(),
                )

                val cactusX = size.width * obstacleX.floatValue
                val cactusTop = floor - 28.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF7FD39D),
                    topLeft = Offset(cactusX, cactusTop),
                    size = Size(11.dp.toPx(), 28.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx()),
                )
                drawRoundRect(
                    color = Color(0xFF7FD39D),
                    topLeft = Offset(cactusX - 5.dp.toPx(), cactusTop + 10.dp.toPx()),
                    size = Size(7.dp.toPx(), 5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx()),
                )
                if (!running && !gameOver) {
                    // The arena stays static until the player starts it, keeping idle rendering cheap.
                    drawCircle(Color.White.copy(alpha = 0.12f), radius = 3.dp.toPx(), center = Offset(size.width - 18.dp.toPx(), floor - 11.dp.toPx()))
                }
        }
        Text(
            when {
                gameOver -> tr("Столкновение! Коснись поля или нажми «Заново».", "Game over! Tap the arena or press Restart.")
                running -> tr("Коснись поля, чтобы прыгнуть.", "Tap the arena to jump.")
                else -> tr("Коснись поля, чтобы начать.", "Tap the arena to start.")
            },
            color = GameMuted,
            fontSize = 11.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        if (gameOver) {
            PillButton(Ios.play, tr("Заново", "Restart"), modifier = Modifier.fillMaxWidth()) {
                score = 0
                gameOver = false
                jumpHeight.floatValue = 0f
                jumpVelocity.floatValue = 0f
                obstacleX.floatValue = 1.12f
                running = true
            }
        }
    }
}

@Composable
private fun TapRushGame() {
    var running by rememberSaveable { mutableStateOf(false) }
    var remaining by rememberSaveable { mutableIntStateOf(10) }
    var score by rememberSaveable { mutableIntStateOf(0) }
    var best by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(running) {
        if (!running) return@LaunchedEffect
        while (remaining > 0) {
            delay(1_000)
            remaining = (remaining - 1).coerceAtLeast(0)
        }
        best = max(best, score)
        running = false
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(108.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (running) Color(0xFF164D45) else GamePanel)
            .clickable {
                if (!running) {
                    score = 0
                    remaining = 10
                    running = true
                } else {
                    score += 1
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                when {
                    running -> tr("НАЖИМАЙ!", "TAP!")
                    remaining == 0 -> tr("ВРЕМЯ!", "TIME!")
                    else -> tr("НАЖМИ, ЧТОБЫ СТАРТОВАТЬ", "TAP TO START")
                },
                color = GameText,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (running) trf("Осталось {0} сек. · {1} нажатий", "{0}s left · {1} taps", remaining, score)
                else trf("Результат: {0} · Рекорд: {1}", "Score: {0} · Best: {1}", score, best),
                color = GameMuted,
                fontSize = 11.sp,
            )
        }
    }
    Text(tr("Нажимай на большую область как можно быстрее.", "Tap the large area as quickly as you can."), color = GameMuted, fontSize = 11.sp)
}

@Composable
private fun MemoryMatchGame() {
    var round by rememberSaveable { mutableIntStateOf(0) }
    var moves by rememberSaveable { mutableIntStateOf(0) }
    var mismatch by remember { mutableIntStateOf(0) }
    val symbols = remember(round) { listOf("🦖", "⭐", "🌙", "🍀").flatMap { listOf(it, it) }.shuffled() }
    val revealed = remember(round) { mutableStateListOf<Int>() }
    val matched = remember(round) { mutableStateListOf<Int>() }
    var locked by remember(round) { mutableStateOf(false) }

    LaunchedEffect(round, mismatch) {
        if (mismatch > 0) {
            delay(650)
            revealed.clear()
            locked = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(trf("ХОДЫ: {0}", "MOVES: {0}", moves), color = GameText, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(trf("ПАРЫ: {0}/4", "PAIRS: {0}/4", matched.size / 2), color = GameMuted, fontSize = 11.sp)
        }
        repeat(2) { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                repeat(4) { column ->
                    val index = row * 4 + column
                    val isOpen = index in revealed || index in matched
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(43.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(if (isOpen) Color(0xFF294C4A) else GameTile)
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
                        Text(if (isOpen) symbols[index] else "?", color = GameText, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        Text(
            if (matched.size == 8) trf("Готово за {0} ходов!", "Completed in {0} moves!", moves)
            else tr("Открой две карточки и найди совпадения.", "Flip two cards and find the matching pairs."),
            color = if (matched.size == 8) GameMint else GameMuted,
            fontSize = 11.sp,
        )
        PillButton(Ios.play, tr("Новая игра", "New game"), modifier = Modifier.fillMaxWidth()) {
            round += 1
            moves = 0
        }
    }
}
