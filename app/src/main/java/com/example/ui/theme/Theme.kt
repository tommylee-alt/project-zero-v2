package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.game.data.UiThemeId

@Immutable
data class TacticalPalette(
    val id: UiThemeId,
    val primary: Color,
    val primaryBright: Color,
    val primaryDark: Color,
    val secondary: Color,
    val panelBg: Color,
    val panelBgElevated: Color,
    val panelBorder: Color,
    val backdrop: Color,
    val textPrimary: Color = TextPrimary,
    val textSecondary: Color = TextSecondary,
    val danger: Color = AlertRed,
    val health: Color = HealthGreen,
    val shield: Color = ShieldBlue,
    val gold: Color = VictoryGold,
)

fun paletteForTheme(themeId: UiThemeId): TacticalPalette = when (themeId) {
    UiThemeId.SCI_FI_DEFAULT -> TacticalPalette(
        id = themeId,
        primary = Color(0xFFFF6A00),
        primaryBright = Color(0xFFFF9233),
        primaryDark = Color(0xFFB33E00),
        secondary = Color(0xFF38BDF8),
        panelBg = Color(0xCC0D1522),
        panelBgElevated = Color(0xE6152236),
        panelBorder = Color(0xFF364B68),
        backdrop = Color(0xFF070B12),
    )
    UiThemeId.NEON_CYBER -> TacticalPalette(
        id = themeId,
        primary = Color(0xFFFF2A85),
        primaryBright = Color(0xFFFF6BAA),
        primaryDark = Color(0xFFA6004B),
        secondary = Color(0xFF00E5FF),
        panelBg = Color(0xCC110B22),
        panelBgElevated = Color(0xE61B1235),
        panelBorder = Color(0xFF4C3575),
        backdrop = Color(0xFF090512),
    )
    UiThemeId.MILITARY_ELITE -> TacticalPalette(
        id = themeId,
        primary = Color(0xFFE59A23),
        primaryBright = Color(0xFFF6B94D),
        primaryDark = Color(0xFF9C620C),
        secondary = Color(0xFF8AB169),
        panelBg = Color(0xCC101710),
        panelBgElevated = Color(0xE61A251A),
        panelBorder = Color(0xFF41543D),
        backdrop = Color(0xFF080D08),
    )
    UiThemeId.DARK_TECH -> TacticalPalette(
        id = themeId,
        primary = Color(0xFFEF233C),
        primaryBright = Color(0xFFFF5A6E),
        primaryDark = Color(0xFF990F22),
        secondary = Color(0xFF94A3B8),
        panelBg = Color(0xCC0C0E12),
        panelBgElevated = Color(0xE6161920),
        panelBorder = Color(0xFF3E4552),
        backdrop = Color(0xFF050608),
    )
    UiThemeId.FROZEN_STRIKE -> TacticalPalette(
        id = themeId,
        primary = Color(0xFF0EA5E9),
        primaryBright = Color(0xFF7DD3FC),
        primaryDark = Color(0xFF0369A1),
        secondary = Color(0xFFE0F2FE),
        panelBg = Color(0xCC0A1624),
        panelBgElevated = Color(0xE613263B),
        panelBorder = Color(0xFF386085),
        backdrop = Color(0xFF060E18),
    )
}

val LocalTacticalPalette = staticCompositionLocalOf { paletteForTheme(UiThemeId.SCI_FI_DEFAULT) }

@Composable
fun ProjectZeroTheme(
    themeId: UiThemeId = UiThemeId.SCI_FI_DEFAULT,
    content: @Composable () -> Unit,
) {
    val palette = paletteForTheme(themeId)
    val colorScheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = Color(0xFF090D14),
        primaryContainer = palette.primaryDark,
        onPrimaryContainer = TextPrimary,
        secondary = palette.secondary,
        onSecondary = Color(0xFF07111A),
        background = palette.backdrop,
        onBackground = TextPrimary,
        surface = palette.panelBgElevated,
        onSurface = TextPrimary,
        surfaceVariant = palette.panelBg,
        onSurfaceVariant = TextSecondary,
        outline = palette.panelBorder,
        error = AlertRed,
    )

    CompositionLocalProvider(LocalTacticalPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content,
        )
    }
}
