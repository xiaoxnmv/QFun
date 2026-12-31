package me.yxp.qfun.ui.designsystem.components.primitives

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress

enum class QFunButtonStyle {
    Primary,
    Secondary,
    Success,
    Danger,
    DangerFilled,
    Ghost
}

@Composable
fun QFunButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: QFunButtonStyle = QFunButtonStyle.Primary,
    enabled: Boolean = true,
    shape: Shape = QFunTheme.shapes.button,
    minHeight: Dp = 48.dp,
    leadingIcon: (@Composable () -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val isDark = colors.isDark

    val bgColor: Color
    val contentColor: Color
    when (style) {
        QFunButtonStyle.Primary -> {
            bgColor = colors.accent
            contentColor = Color.White
        }

        QFunButtonStyle.DangerFilled -> {
            bgColor = colors.danger
            contentColor = Color.White
        }

        QFunButtonStyle.Secondary -> {
            bgColor = if (isDark) Color(0x3D767680) else Color(0x1F767680)
            contentColor = colors.textPrimary
        }

        QFunButtonStyle.Success -> {
            bgColor = colors.success.copy(alpha = if (isDark) 0.24f else 0.14f)
            contentColor = if (isDark) Color(0xFF4CE074) else Color(0xFF1F8F3D)
        }

        QFunButtonStyle.Danger -> {
            bgColor = colors.danger.copy(alpha = if (isDark) 0.24f else 0.13f)
            contentColor = if (isDark) Color(0xFFFF6961) else colors.danger
        }

        QFunButtonStyle.Ghost -> {
            bgColor = Color.Transparent
            contentColor = colors.accentContent
        }
    }

    Box(
        modifier = modifier
            .qfunSpatialPress(enabled = enabled, pressedScale = 0.97f, shape = shape)
            .alpha(if (enabled) 1f else 0.42f)
            .heightIn(min = minHeight)
            .clip(shape)
            .background(bgColor)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = text,
                style = typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

enum class QFunTone {
    Accent,
    Success,
    Danger,
    Neutral
}

@Composable
fun QFunCompactButton(
    text: String,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    tone: QFunTone = QFunTone.Accent,
    enabled: Boolean = onClick != null,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val isDark = colors.isDark
    val shape = QFunTheme.shapes.pill
    val tintAlpha = if (isDark) 0.24f else 0.12f

    val (bgColor, fgColor) = when (tone) {
        QFunTone.Accent -> colors.accent.copy(alpha = tintAlpha) to colors.accentContent
        QFunTone.Success -> colors.success.copy(alpha = tintAlpha) to (if (isDark) Color(0xFF4CE074) else Color(0xFF1F8F3D))
        QFunTone.Danger -> colors.danger.copy(alpha = tintAlpha) to (if (isDark) Color(0xFFFF6961) else colors.danger)
        QFunTone.Neutral -> (if (isDark) Color(0x3D767680) else Color(0x1F767680)) to colors.textSecondary
    }

    Box(
        modifier = modifier
            .qfunSpatialPress(enabled = enabled && onClick != null, pressedScale = 0.94f, shape = shape)
            .alpha(if (enabled) 1f else 0.45f)
            .heightIn(min = 30.dp)
            .clip(shape)
            .background(bgColor)
            .then(
                if (onClick != null && enabled) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClick
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 13.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (leadingIcon != null) {
                leadingIcon()
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(
                text = text,
                style = typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = fgColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
