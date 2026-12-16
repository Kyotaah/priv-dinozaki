package com.akira.island.ui

import android.app.Activity
import android.content.res.Resources
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

@Immutable
internal data class UiPalette(
    val Bg: Color,
    val Card: Color,
    val CardBorder: Color,
    val IconBg: Color,
    val Primary: Color,
    val OnPrimary: Color,
    val Text: Color,
    val Sub: Color,
    val Divider: Color,
    val Nav: Color,
    val Outline: Color,
    val InactiveTrack: Color,
    val ValueBg: Color,
    val PreviewStart: Color,
    val PreviewEnd: Color,
    val PreviewLight: Color,
    val PreviewBorder: Color,
    val isLight: Boolean,
)

private val DefaultPalette = UiPalette(
    Bg = Color(0xFF080B12),
    Card = Color(0xFF111723),
    CardBorder = Color(0xFF263247),
    IconBg = Color(0xFF1B2638),
    Primary = Color(0xFF70DDEB),
    OnPrimary = Color(0xFF07171B),
    Text = Color(0xFFF1F6FF),
    Sub = Color(0xFFA0AEC3),
    Divider = Color(0xFF253247),
    Nav = Color(0xFF0E1521),
    Outline = Color(0xFF758AA5),
    InactiveTrack = Color(0xFF46566D),
    ValueBg = Color(0xFF202D43),
    PreviewStart = Color(0xFF1C344B),
    PreviewEnd = Color(0xFF151D2B),
    PreviewLight = Color(0xFF3C7084),
    PreviewBorder = Color(0xFF426F82),
    isLight = false,
)

private val LocalPalette = staticCompositionLocalOf { DefaultPalette }

internal val Ui: UiPalette
    @Composable get() = LocalPalette.current

@Composable
internal fun Activity.AppSystemBars() {
    val light = Ui.isLight
    SideEffect {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = light
            isAppearanceLightNavigationBars = light
        }
    }
}

/** Цвета значков у пунктов настроек — как в «Настройках» iPhone: у каждой категории свой. */
object Tile {
    val Blue = Color(0xFF68B9FF)
    val Green = Color(0xFF68E2B1)
    val Orange = Color(0xFFFFB978)
    val Red = Color(0xFFFF788D)
    val Purple = Color(0xFFB49AFF)
    val Pink = Color(0xFFFF94CF)
    val Teal = Color(0xFF68DED2)
    val Indigo = Color(0xFF9692FF)
    val Yellow = Color(0xFFF5D477)
    val Gray = Color(0xFF9BAAC0)
    val Battery = Color(0xFF8DE0B4)
    val Connection = Color(0xFF91C9FF)
    val Music = Color(0xFFE8A9F0)
    val Time = Color(0xFFF4C58D)
    val Device = Color(0xFF80DCE8)
}

private val DefaultScheme = darkColorScheme(
    primary = DefaultPalette.Primary,
    onPrimary = DefaultPalette.OnPrimary,
    secondary = DefaultPalette.Primary,
    background = DefaultPalette.Bg,
    onBackground = DefaultPalette.Text,
    surface = DefaultPalette.Card,
    onSurface = DefaultPalette.Text,
    surfaceVariant = DefaultPalette.IconBg,
    onSurfaceVariant = DefaultPalette.Sub,
    surfaceContainerHigh = DefaultPalette.Card,
    outline = DefaultPalette.Outline,
    outlineVariant = DefaultPalette.CardBorder,
)

private fun ColorScheme.appPalette(dark: Boolean) = UiPalette(
    Bg = background,
    Card = surfaceContainer,
    CardBorder = outlineVariant,
    IconBg = surfaceContainerHighest,
    Primary = primary,
    OnPrimary = onPrimary,
    Text = onSurface,
    Sub = onSurfaceVariant,
    Divider = outlineVariant,
    Nav = surfaceContainerHigh,
    Outline = outline,
    InactiveTrack = lerp(surfaceVariant, outline, 0.36f),
    ValueBg = secondaryContainer,
    PreviewStart = lerp(surfaceContainer, primaryContainer, 0.48f),
    PreviewEnd = surfaceContainerHigh,
    PreviewLight = primaryContainer.copy(alpha = 0.72f),
    PreviewBorder = outlineVariant,
    isLight = !dark,
)

/** Settings follow Android's palette. The independent island window uses its own styling. */
@Composable
fun IslandTheme(followSystem: Boolean = false, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val dark = isSystemInDarkTheme()
    val systemScheme = remember(context, configuration, dark, followSystem) {
        if (followSystem && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } catch (_: Resources.NotFoundException) {
                null
            }
        } else null
    }
    val palette = remember(systemScheme, dark) { systemScheme?.appPalette(dark) ?: DefaultPalette }
    CompositionLocalProvider(LocalPalette provides palette) {
        MaterialTheme(
            colorScheme = systemScheme ?: DefaultScheme,
            typography = InterTypography,
            shapes = Shapes(
                small = RoundedCornerShape(10.dp),
                medium = RoundedCornerShape(14.dp),
                large = RoundedCornerShape(20.dp),
                extraLarge = RoundedCornerShape(22.dp),
            ),
            content = content,
        )
    }
}
