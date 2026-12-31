package me.yxp.qfun.ui.designsystem.components.lists

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.components.primitives.QFunBadgeGlyph
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSegmentedControl
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSquircleBadge
import me.yxp.qfun.ui.designsystem.glass.GlassCapability
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress
import me.yxp.qfun.utils.ui.BackgroundHelper
import me.yxp.qfun.utils.ui.ThemeHelper

/**
 * Shared iOS appearance & background gallery card used across Home, SettingsTools,
 * and PluginManage.
 */
@Composable
fun QFunAppearanceSection(
    themeMode: Int,
    autoThemeLabel: String,
    onThemeModeSelect: (Int) -> Unit,
    backgroundMode: Int,
    customBgPreview: ImageBitmap?,
    onBackgroundModeSelect: (Int) -> Unit,
    onPickCustomBackground: () -> Unit,
    modifier: Modifier = Modifier,
    sectionTitle: String = "外观",
    onOpenUiTuning: (() -> Unit)? = null,
    extraTopContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val haptic = LocalHapticFeedback.current
    val themeOptions = remember(autoThemeLabel) { listOf(autoThemeLabel, "浅色", "深色") }

    QFunSection(
        title = sectionTitle,
        modifier = modifier
    ) {
        if (extraTopContent != null) {
            extraTopContent()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "主题模式",
                style = QFunTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            QFunSegmentedControl(
                options = themeOptions,
                selectedIndex = when (themeMode) {
                    ThemeHelper.MODE_LIGHT -> 1
                    ThemeHelper.MODE_DARK -> 2
                    else -> 0
                },
                embedded = true,
                onSelected = { idx ->
                    val mode = when (idx) {
                        1 -> ThemeHelper.MODE_LIGHT
                        2 -> ThemeHelper.MODE_DARK
                        else -> ThemeHelper.MODE_AUTO
                    }
                    onThemeModeSelect(mode)
                }
            )
        }

        QFunDivider(startIndent = 16.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "背景风格",
                style = QFunTheme.typography.titleSmall,
                color = colors.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                BackdropPreviewTile(
                    label = "系统分组",
                    selected = backgroundMode == BackgroundHelper.MODE_WALLPAPER,
                    useDarkLabelScrim = false,
                    onClick = {
                        QFunHaptics.tick(haptic)
                        onBackgroundModeSelect(BackgroundHelper.MODE_WALLPAPER)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    // Clean mini iOS Inset Grouped preview
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(if (colors.isDark) Color(0xFF000000) else Color(0xFFF2F2F7))
                            .padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(18.dp)
                                    .clip(QFunTheme.shapes.scaled(5.dp))
                                    .background(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(26.dp)
                                    .clip(QFunTheme.shapes.scaled(5.dp))
                                    .background(if (colors.isDark) Color(0xFF1C1C1E) else Color.White)
                            )
                        }
                    }
                }

                BackdropPreviewTile(
                    label = "动态极光",
                    selected = backgroundMode == BackgroundHelper.MODE_AURORA,
                    useDarkLabelScrim = true,
                    onClick = {
                        QFunHaptics.tick(haptic)
                        onBackgroundModeSelect(BackgroundHelper.MODE_AURORA)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind {
                                val s = size
                                if (s.minDimension <= 0f) return@drawBehind
                                val baseTop = if (colors.isDark) Color(0xFF070C1B) else Color(0xFFD5E4FA)
                                val baseMid = if (colors.isDark) Color(0xFF0A0F22) else Color(0xFFE2E0FA)
                                val baseBot = if (colors.isDark) Color(0xFF050A16) else Color(0xFFD0EEF6)
                                drawRect(brush = Brush.verticalGradient(listOf(baseTop, baseMid, baseBot)))
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(colors.canvasAccentTop.copy(alpha = 0.72f), Color.Transparent),
                                        center = Offset(s.width * 0.25f, s.height * 0.22f),
                                        radius = s.maxDimension * 0.65f
                                    ),
                                    radius = s.maxDimension * 0.65f,
                                    center = Offset(s.width * 0.25f, s.height * 0.22f)
                                )
                                drawCircle(
                                    brush = Brush.radialGradient(
                                        listOf(colors.canvasAccentMid.copy(alpha = 0.64f), Color.Transparent),
                                        center = Offset(s.width * 0.80f, s.height * 0.55f),
                                        radius = s.maxDimension * 0.60f
                                    ),
                                    radius = s.maxDimension * 0.60f,
                                    center = Offset(s.width * 0.80f, s.height * 0.55f)
                                )
                            }
                    )
                }

                BackdropPreviewTile(
                    label = "自定义",
                    selected = backgroundMode == BackgroundHelper.MODE_CUSTOM,
                    useDarkLabelScrim = customBgPreview != null,
                    onClick = {
                        QFunHaptics.tick(haptic)
                        if (backgroundMode == BackgroundHelper.MODE_CUSTOM && customBgPreview != null) {
                            onPickCustomBackground()
                        } else {
                            onBackgroundModeSelect(BackgroundHelper.MODE_CUSTOM)
                        }
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    if (customBgPreview != null) {
                        Image(
                            bitmap = customBgPreview,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFE5E5EA)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_add_circle),
                                contentDescription = null,
                                tint = colors.textSecondary,
                                modifier = Modifier
                                    .padding(bottom = 16.dp)
                                    .size(22.dp)
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = backgroundMode == BackgroundHelper.MODE_CUSTOM,
            enter = expandVertically(
                animationSpec = spring(dampingRatio = 0.82f, stiffness = 440f)
            ) + fadeIn(QFunMotion.standardTween()),
            exit = shrinkVertically(QFunMotion.fastTween()) + fadeOut(QFunMotion.fastTween())
        ) {
            Column {
                QFunDivider(startIndent = 16.dp)
                ActionRow(
                    title = "更换背景图片",
                    description = if (customBgPreview != null) "已设置自定义图片" else "从相册选择一张图片",
                    onClick = onPickCustomBackground
                )
            }
        }

        if (onOpenUiTuning != null) {
            val style = QFunTheme.style
            val glassTier = GlassCapability.current
            val summary = when {
                !glassTier.usesBackdropCapture -> "已降级"
                style.isDefault -> "默认"
                else -> "已自定义"
            }
            QFunDivider(startIndent = 60.dp)
            ActionRow(
                title = "界面调校",
                leadingContent = { QFunSquircleBadge(QFunBadgeGlyph.Palette) },
                valueText = summary,
                onClick = onOpenUiTuning
            )
        }
    }
}

@Composable
private fun BackdropPreviewTile(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    useDarkLabelScrim: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = QFunTheme.colors
    val shape = QFunTheme.shapes.innerCard
    val borderColor = if (selected) colors.accent else colors.divider
    val borderWidth = if (selected) 2.dp else 0.5.dp
    val labelColor = if (useDarkLabelScrim) Color.White else colors.textPrimary

    Box(
        modifier = modifier
            .qfunSpatialPress(enabled = true, pressedScale = 0.95f, shape = shape)
            .height(92.dp)
            .clip(shape)
            .border(borderWidth, borderColor, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
    ) {
        content()

        if (useDarkLabelScrim) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.52f to Color.Transparent,
                                1f to Color.Black.copy(alpha = 0.56f)
                            )
                        )
                    }
            )
        }

        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
                    .border(1.2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                CheckmarkIcon(tint = Color.White, modifier = Modifier.size(10.dp))
            }
        }

        Text(
            text = label,
            style = QFunTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = labelColor,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 7.dp)
        )
    }
}
