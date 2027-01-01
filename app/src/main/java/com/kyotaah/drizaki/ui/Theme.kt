package com.kyotaah.drizaki.ui

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.foundation.LocalIndication
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.kyotaah.drizaki.data.SettingsRepo
import com.kyotaah.drizaki.data.UiThemePreset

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

// iOS Settings look: pure black canvas, flat #1C1C1E grouped cards, hairline separators, system blue.
private val NeonPalette = UiPalette(
    Bg = Color(0xFF000000),
    Card = Color(0xFF1C1C1E),
    CardBorder = Color(0xFF2C2C2E),
    IconBg = Color(0xFF2C2C2E),
    Primary = Color(0xFF0A84FF),
    OnPrimary = Color(0xFFFFFFFF),
    Text = Color(0xFFFFFFFF),
    Sub = Color(0xFF98989F),
    Divider = Color(0xFF38383A),
    Nav = Color(0xFF161618),
    Outline = Color(0xFF636366),
    InactiveTrack = Color(0xFF39393D),
    ValueBg = Color(0xFF2C2C2E),
    PreviewStart = Color(0xFF1C2A3C),
    PreviewEnd = Color(0xFF111821),
    PreviewLight = Color(0xFF2F5C8C),
    PreviewBorder = Color(0xFF3A6A9E),
    isLight = false,
)

// iOS semantic light tokens: grouped #F2F2F7, cards #FFFFFF, label #000, secondary label 60%, tint #007AFF.
private val LightPalette = UiPalette(
    Bg = Color(0xFFF2F2F7),
    Card = Color(0xFFFFFFFF),
    CardBorder = Color(0xFFE5E5EA),
    IconBg = Color(0xFFE5E5EA),
    Primary = Color(0xFF007AFF),
    OnPrimary = Color(0xFFFFFFFF),
    Text = Color(0xFF000000),
    Sub = Color(0x993C3C43),
    Divider = Color(0x4A3C3C43),
    Nav = Color(0xFFF9F9F9),
    Outline = Color(0xFFC7C7CC),
    InactiveTrack = Color(0xFFE9E9EA),
    ValueBg = Color(0xFFE5E5EA),
    PreviewStart = Color(0xFFDCE8F7),
    PreviewEnd = Color(0xFFC9D9EE),
    PreviewLight = Color(0xFF8FB6E6),
    PreviewBorder = Color(0xFFA8C4E6),
    isLight = true,
)

private fun paletteFor(theme: UiThemePreset): UiPalette = when (theme) {
    UiThemePreset.NEON -> NeonPalette
    UiThemePreset.LIGHT -> LightPalette
    UiThemePreset.OBSIDIAN -> NeonPalette.copy(
        Bg = Color(0xFF000000),
        Card = Color(0xFF080B10),
        CardBorder = Color(0xFF1D2835),
        IconBg = Color(0xFF111923),
        Nav = Color(0xFF05070A),
        PreviewStart = Color(0xFF101923),
        PreviewEnd = Color(0xFF080B10),
    )
    UiThemePreset.VIOLET -> NeonPalette.copy(
        Primary = Color(0xFFB49AFF),
        OnPrimary = Color(0xFF180F2A),
        IconBg = Color(0xFF272039),
        ValueBg = Color(0xFF2C2342),
        PreviewStart = Color(0xFF34244C),
        PreviewLight = Color(0xFF7254A5),
        PreviewBorder = Color(0xFF765E9B),
    )
    UiThemePreset.MINT -> NeonPalette.copy(
        Primary = Color(0xFF68E2B1),
        OnPrimary = Color(0xFF071B13),
        IconBg = Color(0xFF1A302B),
        ValueBg = Color(0xFF1D3A31),
        PreviewStart = Color(0xFF1A4138),
        PreviewLight = Color(0xFF438B73),
        PreviewBorder = Color(0xFF4B8C78),
    )
    UiThemePreset.AMBER -> NeonPalette.copy(
        Primary = Color(0xFFFFC37A),
        OnPrimary = Color(0xFF241506),
        IconBg = Color(0xFF342719),
        ValueBg = Color(0xFF41301C),
        PreviewStart = Color(0xFF49321D),
        PreviewLight = Color(0xFF986B3B),
        PreviewBorder = Color(0xFF9A744A),
    )
}

private val LocalPalette = staticCompositionLocalOf { NeonPalette }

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

private fun UiPalette.toColorScheme(): ColorScheme =
    (if (isLight) lightColorScheme() else darkColorScheme()).copy(
    primary = Primary,
    onPrimary = OnPrimary,
    secondary = Primary,
    background = Bg,
    onBackground = Text,
    surface = Card,
    onSurface = Text,
    surfaceVariant = IconBg,
    onSurfaceVariant = Sub,
    surfaceContainer = Card,
    surfaceContainerHigh = Card,
    surfaceContainerHighest = IconBg,
    secondaryContainer = ValueBg,
    outline = Outline,
    outlineVariant = CardBorder,
    )

/** The app's saved Dynamic Rizaki theme never changes the independently rendered island surface. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
@Suppress("UNUSED_PARAMETER")
fun IslandTheme(followSystem: Boolean = false, content: @Composable () -> Unit) {
    val settings by SettingsRepo.state.collectAsState()
    val palette = remember(settings.uiTheme) { paletteFor(settings.uiTheme) }
    val scheme = remember(palette) { palette.toColorScheme() }
    CompositionLocalProvider(
        LocalPalette provides palette,
        LocalIndication provides IosIndication,
        LocalRippleConfiguration provides null,
    ) {
        MaterialTheme(
            colorScheme = scheme,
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
