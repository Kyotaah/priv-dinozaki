package com.kyotaah.drizaki.island

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyotaah.drizaki.core.tr

private class ArcadeEntry(
    val id: String,
    val title: String,
    val tagline: String,
    val accent: Color,
    val colors: List<Color>,
    val lowerIsBetter: Boolean = false,
    val unit: String = "",
)

private fun arcadeEntries() = listOf(
    ArcadeEntry("dino", "DINO RUN", tr("Прыгай и собирай монеты", "Jump, double-jump, grab coins"), ArcadeMint,
        listOf(Color(0xFF173F3D), Color(0xFF1D5D55))),
    ArcadeEntry("orbit", "ORBIT DODGE", tr("Дроны, кристаллы, комбо", "Drones, gems and combos"), ArcadeOrange,
        listOf(Color(0xFF49304A), Color(0xFF783B51))),
    ArcadeEntry("snake", "NEON SNAKE", tr("Свайпай и расти", "Swipe, eat, grow"), ArcadeBlue,
        listOf(Color(0xFF18385A), Color(0xFF1E4E6D))),
    ArcadeEntry("stack", "STACK UP", tr("Ставь блоки ровно", "Drop blocks dead-on"), ArcadeViolet,
        listOf(Color(0xFF3A2D66), Color(0xFF52317A))),
    ArcadeEntry("pop", "BUBBLE POP", tr("30 секунд хаоса", "30 seconds of chaos"), ArcadePink,
        listOf(Color(0xFF5A2B45), Color(0xFF7A3550))),
    ArcadeEntry("reflex", "REFLEX LAB", tr("5 раундов реакции", "Five rounds of reaction"), ArcadeGold,
        listOf(Color(0xFF3D3A22), Color(0xFF5A4A24)), lowerIsBetter = true, unit = " ms"),
    ArcadeEntry("memory", "MEMORY GRID", tr("3 уровня пар", "Three levels of pairs"), Color(0xFF8AE8FF),
        listOf(Color(0xFF1F3C55), Color(0xFF2A5775))),
)

/** Offline arcade designed for the expanded island's compact, touch-first layout. */
@Composable
internal fun MiniGamesPanel(onBack: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf("menu") }
    val entry = arcadeEntries().firstOrNull { it.id == selected }

    Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text("DYNAMIC RIZAKI  /  ${entry?.title ?: "ARCADE"}", color = ArcadeMuted, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                Text(entry?.tagline ?: tr("Мини-аркада", "Pocket arcade"),
                    color = ArcadeText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
            PillButton(Ios.close, if (selected == "menu") tr("Закрыть", "Close") else tr("Назад", "Back")) {
                if (selected == "menu") onBack() else selected = "menu"
            }
        }

        AnimatedContent(
            targetState = selected,
            transitionSpec = {
                (fadeIn(tween(180)) + scaleIn(tween(180), initialScale = 0.985f)) togetherWith fadeOut(tween(110))
            },
            label = "arcade-page",
        ) { page ->
            when (page) {
                "dino" -> DinoRunGame()
                "orbit" -> OrbitDodgeGame()
                "snake" -> SnakeGame()
                "stack" -> StackGame()
                "pop" -> BubblePopGame()
                "reflex" -> ReflexGame()
                "memory" -> MemoryGame()
                else -> ArcadeHome { selected = it }
            }
        }
    }
}

@Composable
private fun ArcadeHome(onPick: (String) -> Unit) {
    val entries = arcadeEntries()
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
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
                    Text(tr("Семь игр. Одно касание.", "Seven games. One touch."),
                        color = Color.White.copy(alpha = 0.72f), fontSize = 11.sp)
                }
                ArcadeGlyph("arcade", ArcadeMint, Modifier.size(76.dp))
            }
        }
        Text(tr("ВЫБЕРИ ИГРУ", "PICK A GAME"), color = ArcadeMuted, fontSize = 9.sp,
            fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp, modifier = Modifier.padding(start = 2.dp, top = 2.dp))
        entries.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                pair.forEach { e -> ArcadeTile(e, Modifier.weight(1f)) { onPick(e.id) } }
                if (pair.size == 1) Box(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ArcadeTile(e: ArcadeEntry, modifier: Modifier, onClick: () -> Unit) {
    val best = rememberBest(e.id, e.lowerIsBetter)
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(e.colors))
            .clickable(onClick = onClick).padding(11.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ArcadeGlyph(e.id, e.accent, Modifier.size(42.dp))
            Box(Modifier.weight(1f))
            if (best.value > 0) Text("★ ${best.value}${e.unit}", color = e.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
        }
        Text(e.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
        Text(e.tagline, color = Color.White.copy(alpha = 0.72f), fontSize = 10.sp, lineHeight = 12.sp)
    }
}

@Composable
internal fun ArcadeGlyph(kind: String, glow: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val center = Offset(w / 2f, h / 2f)
        val radius = size.minDimension * 0.48f
        drawCircle(glow.copy(alpha = 0.15f), radius, center)
        drawCircle(glow.copy(alpha = 0.12f), radius * 0.72f, center)
        when (kind) {
            "dino" -> {
                drawRoundRect(glow, Offset(w * .22f, h * .42f), Size(w * .45f, h * .34f), CornerRadius(radius * .16f))
                drawRoundRect(glow, Offset(w * .48f, h * .23f), Size(w * .30f, h * .30f), CornerRadius(radius * .13f))
                drawCircle(ArcadeBase, radius * .045f, Offset(w * .70f, h * .33f))
                drawLine(glow, Offset(w * .34f, h * .72f), Offset(w * .31f, h * .84f), radius * .10f)
                drawLine(glow, Offset(w * .60f, h * .72f), Offset(w * .64f, h * .84f), radius * .10f)
            }
            "reflex" -> {
                val bolt = Path().apply {
                    moveTo(w * .55f, h * .16f); lineTo(w * .31f, h * .54f); lineTo(w * .49f, h * .54f)
                    lineTo(w * .40f, h * .83f); lineTo(w * .70f, h * .43f); lineTo(w * .53f, h * .43f); close()
                }
                drawPath(bolt, glow)
            }
            "orbit" -> {
                drawCircle(glow, radius * .16f, center)
                drawCircle(glow.copy(alpha = .8f), radius * .62f, center, style = Stroke(radius * .07f))
                drawCircle(Color.White, radius * .10f, Offset(w * .77f, h * .31f))
                drawCircle(glow, radius * .09f, Offset(w * .25f, h * .72f))
            }
            "memory" -> {
                drawRoundRect(glow, Offset(w * .20f, h * .25f), Size(w * .34f, h * .46f), CornerRadius(radius * .12f))
                drawRoundRect(Color.White.copy(alpha = .92f), Offset(w * .46f, h * .31f), Size(w * .34f, h * .46f), CornerRadius(radius * .12f))
                drawCircle(glow, radius * .08f, Offset(w * .63f, h * .53f))
            }
            "snake" -> {
                val body = Path().apply {
                    moveTo(w * .22f, h * .70f); lineTo(w * .22f, h * .42f); lineTo(w * .52f, h * .42f)
                    lineTo(w * .52f, h * .62f); lineTo(w * .76f, h * .62f)
                }
                drawPath(body, glow, style = Stroke(radius * .20f, cap = androidx.compose.ui.graphics.StrokeCap.Round,
                    join = androidx.compose.ui.graphics.StrokeJoin.Round))
                drawCircle(Color.White, radius * .09f, Offset(w * .76f, h * .62f))
            }
            "stack" -> {
                drawRoundRect(glow, Offset(w * .24f, h * .66f), Size(w * .52f, h * .13f), CornerRadius(radius * .05f))
                drawRoundRect(glow.copy(alpha = .8f), Offset(w * .30f, h * .50f), Size(w * .42f, h * .13f), CornerRadius(radius * .05f))
                drawRoundRect(Color.White, Offset(w * .36f, h * .34f), Size(w * .32f, h * .13f), CornerRadius(radius * .05f))
            }
            "pop" -> {
                drawCircle(glow, radius * .36f, Offset(w * .42f, h * .56f))
                drawCircle(glow.copy(alpha = .75f), radius * .24f, Offset(w * .68f, h * .38f))
                drawCircle(Color.White.copy(alpha = .8f), radius * .08f, Offset(w * .34f, h * .46f))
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
internal fun GameHud(label: String, value: String, rightLabel: String, rightValue: String, accent: Color = ArcadeMint) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(ArcadeSurface)
            .padding(horizontal = 13.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(label, color = ArcadeMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(value, color = ArcadeText, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
        }
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(rightLabel, color = ArcadeMuted, fontSize = 8.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Text(rightValue, color = accent, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Centered title/subtitle shown over an arena before a run and after it ends. */
@Composable
internal fun ArenaOverlay(visible: Boolean, title: String, subtitle: String, accent: Color = ArcadeMint, badge: String? = null) {
    if (!visible) return
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (badge != null) Text(badge, color = ArcadeGold, fontSize = 10.sp, fontWeight = FontWeight.Black, letterSpacing = 1.4.sp)
        Text(title, color = accent, fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 0.5.sp)
        Text(subtitle, color = Color.White.copy(alpha = 0.78f), fontSize = 11.sp, lineHeight = 14.sp,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}
