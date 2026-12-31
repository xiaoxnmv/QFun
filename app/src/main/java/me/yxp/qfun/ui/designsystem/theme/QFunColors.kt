package me.yxp.qfun.ui.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Authentic iOS System Grouped Light Palette
val LightCanvasTop = Color(0xFFF2F2F7)
val LightCanvas = Color(0xFFF2F2F7)
val LightCanvasBottom = Color(0xFFF2F2F7)
val LightCanvasAccentTop = Color(0xFF2E8BFF)
val LightCanvasAccentMid = Color(0xFF8B5CF6)
val LightCanvasAccentBottom = Color(0xFF00C2B8)
val LightCanvasAccentWarm = Color(0xFFFF6CA0)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceSubtle = Color(0xFFE5E5EA)
val LightGlassTint = Color(0xE6F2F2F7)
val LightGlassTintStrong = Color(0xF5FFFFFF)
val LightGlassBorder = Color(0x1A000000)
val LightDivider = Color(0x3D3C3C43)
val LightTextPrimary = Color(0xFF000000)
val LightTextSecondary = Color(0xFF636366)
val LightTextTertiary = Color(0xFF8E8E93)

// Authentic iOS System Grouped Dark Palette (OLED true black canvas + elevated grouped cards)
val DarkCanvasTop = Color(0xFF000000)
val DarkCanvas = Color(0xFF000000)
val DarkCanvasBottom = Color(0xFF000000)
val DarkCanvasAccentTop = Color(0xFF1F6BFF)
val DarkCanvasAccentMid = Color(0xFF8A3FFC)
val DarkCanvasAccentBottom = Color(0xFF00D9C5)
val DarkCanvasAccentWarm = Color(0xFFE63B8C)
val DarkSurface = Color(0xFF1C1C1E)
val DarkSurfaceSubtle = Color(0xFF2C2C2E)
val DarkGlassTint = Color(0xDE161618)
val DarkGlassTintStrong = Color(0xF51C1C1E)
val DarkGlassBorder = Color(0x24FFFFFF)
val DarkDivider = Color(0x52545458)
val DarkTextPrimary = Color(0xFFFFFFFF)
val DarkTextSecondary = Color(0xFF98989F)
val DarkTextTertiary = Color(0xFF787880)

// iOS System Semantic Accents
val BrandBlueLight = Color(0xFF007AFF)
val BrandBlueDark = Color(0xFF0A84FF)
val SemanticGreenLight = Color(0xFF34C759)
val SemanticGreenDark = Color(0xFF30D158)
val SemanticOrangeLight = Color(0xFFFF9500)
val SemanticOrangeDark = Color(0xFFFF9F0A)
val SemanticRedLight = Color(0xFFFF3B30)
val SemanticRedDark = Color(0xFFFF453A)
val SemanticIndigo = Color(0xFF5856D6)
val SemanticIndigoDark = Color(0xFF5E5CE6)
val SemanticTeal = Color(0xFF00C7BE)
val SemanticCyan = Color(0xFF32ADE6)
val SemanticPink = Color(0xFFFF2D55)
val SemanticPurple = Color(0xFFAF52DE)

@Immutable
data class QFunColors(
    val canvasTop: Color,
    val canvas: Color,
    val canvasBottom: Color,
    val canvasAccentTop: Color,
    val canvasAccentBottom: Color,
    val canvasAccentMid: Color,
    val canvasAccentWarm: Color,
    val surface: Color,
    val surfaceSubtle: Color,
    val glassTint: Color,
    val glassTintStrong: Color,
    val glassBorder: Color,
    val divider: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accent: Color,
    val accentContent: Color,
    val accentContainer: Color,
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val scrim: Color,
    val isDark: Boolean
)

val LightQFunColors = QFunColors(
    canvasTop = LightCanvasTop,
    canvas = LightCanvas,
    canvasBottom = LightCanvasBottom,
    canvasAccentTop = LightCanvasAccentTop,
    canvasAccentBottom = LightCanvasAccentBottom,
    canvasAccentMid = LightCanvasAccentMid,
    canvasAccentWarm = LightCanvasAccentWarm,
    surface = LightSurface,
    surfaceSubtle = LightSurfaceSubtle,
    glassTint = LightGlassTint,
    glassTintStrong = LightGlassTintStrong,
    glassBorder = LightGlassBorder,
    divider = LightDivider,
    textPrimary = LightTextPrimary,
    textSecondary = LightTextSecondary,
    textTertiary = LightTextTertiary,
    accent = BrandBlueLight,
    accentContent = BrandBlueLight,
    accentContainer = BrandBlueLight.copy(alpha = 0.12f),
    success = SemanticGreenLight,
    successContainer = SemanticGreenLight.copy(alpha = 0.14f),
    warning = SemanticOrangeLight,
    warningContainer = SemanticOrangeLight.copy(alpha = 0.14f),
    danger = SemanticRedLight,
    dangerContainer = SemanticRedLight.copy(alpha = 0.12f),
    scrim = Color.Black.copy(alpha = 0.28f),
    isDark = false
)

val DarkQFunColors = QFunColors(
    canvasTop = DarkCanvasTop,
    canvas = DarkCanvas,
    canvasBottom = DarkCanvasBottom,
    canvasAccentTop = DarkCanvasAccentTop,
    canvasAccentBottom = DarkCanvasAccentBottom,
    canvasAccentMid = DarkCanvasAccentMid,
    canvasAccentWarm = DarkCanvasAccentWarm,
    surface = DarkSurface,
    surfaceSubtle = DarkSurfaceSubtle,
    glassTint = DarkGlassTint,
    glassTintStrong = DarkGlassTintStrong,
    glassBorder = DarkGlassBorder,
    divider = DarkDivider,
    textPrimary = DarkTextPrimary,
    textSecondary = DarkTextSecondary,
    textTertiary = DarkTextTertiary,
    accent = BrandBlueDark,
    accentContent = Color(0xFF66B2FF),
    accentContainer = BrandBlueDark.copy(alpha = 0.22f),
    success = SemanticGreenDark,
    successContainer = SemanticGreenDark.copy(alpha = 0.22f),
    warning = SemanticOrangeDark,
    warningContainer = SemanticOrangeDark.copy(alpha = 0.22f),
    danger = SemanticRedDark,
    dangerContainer = SemanticRedDark.copy(alpha = 0.22f),
    scrim = Color.Black.copy(alpha = 0.50f),
    isDark = true
)
