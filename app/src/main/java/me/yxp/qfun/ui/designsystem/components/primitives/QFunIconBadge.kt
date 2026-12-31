package me.yxp.qfun.ui.designsystem.components.primitives

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.theme.QFunTheme

enum class QFunBadgeGlyph {
    Chat,
    Message,
    Group,
    Purify,
    File,
    Device,
    Social,
    Ui,
    Other,
    Palette,
    Import,
    Export,
    Dex,
    Log,
    Heart,
    Script,
    Floating,
    Docs,
    StorageMedia,
    StorageDecor,
    StorageFeed,
    StorageWeb,
    StorageSystem,
    LauncherIcon
}

/**
 * Authentic iOS Settings filled rounded-rectangle icon badge (continuous squircle + crisp white glyph).
 */
@Composable
fun QFunSquircleBadge(
    glyph: QFunBadgeGlyph,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    tint: Color? = null
) {
    val resolvedTint = tint ?: badgeColorFor(glyph)
    QFunDrawableBadge(
        iconRes = iconResForGlyph(glyph),
        modifier = modifier,
        size = size,
        tint = resolvedTint
    )
}

/**
 * Authentic iOS Settings filled squircle badge wrapping a white linear vector drawable.
 */
@Composable
fun QFunDrawableBadge(
    @DrawableRes iconRes: Int,
    modifier: Modifier = Modifier,
    size: Dp = 30.dp,
    tint: Color? = null
) {
    val colors = QFunTheme.colors
    val shape = QFunTheme.shapes.scaled(size * 0.24f)
    val bgColor = tint ?: defaultBadgeColorForRes(iconRes, colors.isDark)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(bgColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.60f)
        )
    }
}

fun badgeGlyphForCategory(category: String): QFunBadgeGlyph = when {
    category.contains("聊天") -> QFunBadgeGlyph.Chat
    category.contains("消息") -> QFunBadgeGlyph.Message
    category.contains("群") -> QFunBadgeGlyph.Group
    category.contains("净化") -> QFunBadgeGlyph.Purify
    category.contains("文件") -> QFunBadgeGlyph.File
    category.contains("设备") -> QFunBadgeGlyph.Device
    category.contains("社交") -> QFunBadgeGlyph.Social
    category.contains("界面") -> QFunBadgeGlyph.Ui
    else -> QFunBadgeGlyph.Other
}

private fun badgeColorFor(glyph: QFunBadgeGlyph): Color = when (glyph) {
    QFunBadgeGlyph.Chat -> Color(0xFF007AFF)
    QFunBadgeGlyph.Message -> Color(0xFF34C759)
    QFunBadgeGlyph.Group -> Color(0xFF5856D6)
    QFunBadgeGlyph.Purify -> Color(0xFF32ADE6)
    QFunBadgeGlyph.File -> Color(0xFFFF9500)
    QFunBadgeGlyph.Device -> Color(0xFF8E8E93)
    QFunBadgeGlyph.Social -> Color(0xFFFF2D55)
    QFunBadgeGlyph.Ui -> Color(0xFFAF52DE)
    QFunBadgeGlyph.Other -> Color(0xFF636366)
    QFunBadgeGlyph.Palette -> Color(0xFFAF52DE)
    QFunBadgeGlyph.Import -> Color(0xFF007AFF)
    QFunBadgeGlyph.Export -> Color(0xFF30B0C7)
    QFunBadgeGlyph.Dex -> Color(0xFFFF9500)
    QFunBadgeGlyph.Log -> Color(0xFF007AFF)
    QFunBadgeGlyph.Heart -> Color(0xFFFF2D55)
    QFunBadgeGlyph.Script -> Color(0xFF00C7BE)
    QFunBadgeGlyph.Floating -> Color(0xFF5856D6)
    QFunBadgeGlyph.Docs -> Color(0xFF007AFF)
    QFunBadgeGlyph.StorageMedia -> Color(0xFF007AFF)
    QFunBadgeGlyph.StorageDecor -> Color(0xFFAF52DE)
    QFunBadgeGlyph.StorageFeed -> Color(0xFFFF9500)
    QFunBadgeGlyph.StorageWeb -> Color(0xFF00C7BE)
    QFunBadgeGlyph.StorageSystem -> Color(0xFF8E8E93)
    QFunBadgeGlyph.LauncherIcon -> Color(0xFF007AFF)
}

private fun defaultBadgeColorForRes(@DrawableRes iconRes: Int, isDark: Boolean): Color = when (iconRes) {
    R.drawable.ic_logo_telegram -> Color(0xFF229ED9)
    R.drawable.ic_logo_github -> if (isDark) Color(0xFF3A3A3C) else Color(0xFF24292F)
    R.drawable.ic_logo_qq -> Color(0xFF12B7F5)
    R.drawable.ic_file_export -> Color(0xFF007AFF)
    R.drawable.ic_file_import -> Color(0xFF34C759)
    R.drawable.ic_dex_refresh -> Color(0xFFFF9500)
    R.drawable.ic_script_entry -> Color(0xFF00C7BE)
    R.drawable.ic_glyph_docs -> Color(0xFF5856D6)
    else -> if (isDark) Color(0xFF48484A) else Color(0xFF8E8E93)
}

@DrawableRes
private fun iconResForGlyph(glyph: QFunBadgeGlyph): Int = when (glyph) {
    QFunBadgeGlyph.Chat -> R.drawable.ic_glyph_chat
    QFunBadgeGlyph.Message -> R.drawable.ic_glyph_message
    QFunBadgeGlyph.Group -> R.drawable.ic_glyph_group
    QFunBadgeGlyph.Purify -> R.drawable.ic_glyph_purify
    QFunBadgeGlyph.File -> R.drawable.ic_glyph_file
    QFunBadgeGlyph.Device -> R.drawable.ic_glyph_device
    QFunBadgeGlyph.Social -> R.drawable.ic_glyph_social
    QFunBadgeGlyph.Ui -> R.drawable.ic_glyph_ui
    QFunBadgeGlyph.Other -> R.drawable.ic_glyph_other
    QFunBadgeGlyph.Palette -> R.drawable.ic_glyph_palette
    QFunBadgeGlyph.Import -> R.drawable.ic_file_import
    QFunBadgeGlyph.Export -> R.drawable.ic_file_export
    QFunBadgeGlyph.Dex -> R.drawable.ic_dex_refresh
    QFunBadgeGlyph.Log -> R.drawable.ic_update_log
    QFunBadgeGlyph.Heart -> R.drawable.ic_logo_donate
    QFunBadgeGlyph.Script -> R.drawable.ic_script_entry
    QFunBadgeGlyph.Floating -> R.drawable.ic_glyph_floating
    QFunBadgeGlyph.Docs -> R.drawable.ic_glyph_docs
    QFunBadgeGlyph.StorageMedia -> R.drawable.ic_glyph_media
    QFunBadgeGlyph.StorageDecor -> R.drawable.ic_glyph_decor
    QFunBadgeGlyph.StorageFeed -> R.drawable.ic_glyph_feed
    QFunBadgeGlyph.StorageWeb -> R.drawable.ic_glyph_web
    QFunBadgeGlyph.StorageSystem -> R.drawable.ic_glyph_system
    QFunBadgeGlyph.LauncherIcon -> R.drawable.ic_glyph_launcher
}
