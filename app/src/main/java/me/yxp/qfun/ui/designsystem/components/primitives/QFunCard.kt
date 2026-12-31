package me.yxp.qfun.ui.designsystem.components.primitives

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import me.yxp.qfun.ui.designsystem.components.overlay.LocalInGlassOverlay
import me.yxp.qfun.ui.designsystem.glass.GlassTier
import me.yxp.qfun.ui.designsystem.glass.QFunGlassSurface
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress

/**
 * Lightweight native iOS Inset Grouped card surface (zero offscreen shader or blur cost).
 * Automatically switches to a recessed tonal container when nested inside dialogs or sheets.
 */
@Composable
fun QFunCard(
    modifier: Modifier = Modifier,
    shape: Shape = QFunTheme.shapes.card,
    animateContentSize: Boolean = false,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val inOverlay = LocalInGlassOverlay.current
    val sizingModifier = modifier.then(
        if (animateContentSize) {
            Modifier
                .heightIn(min = 40.dp)
                .animateContentSize(animationSpec = QFunMotion.sizeSpring())
        } else {
            Modifier
        }
    )

    if (inOverlay) {
        val colors = QFunTheme.colors
        val fillColor = if (colors.isDark) {
            Color(0xFF2C2C2E)
        } else {
            Color.White
        }
        val borderColor = if (colors.isDark) {
            Color.White.copy(alpha = 0.08f)
        } else {
            Color.Black.copy(alpha = 0.06f)
        }

        Box(
            modifier = sizingModifier
                .then(
                    if (onClick != null && enabled) {
                        Modifier.qfunSpatialPress(
                            enabled = true,
                            pressedScale = 0.98f,
                            shape = shape
                        )
                    } else {
                        Modifier
                    }
                )
                .clip(shape)
                .background(fillColor)
                .border(0.5.dp, borderColor, shape)
                .then(
                    if (onClick != null) {
                        Modifier.clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick
                        )
                    } else {
                        Modifier
                    }
                ),
            propagateMinConstraints = true,
            content = content
        )
    } else {
        QFunGlassSurface(
            tier = GlassTier.Panel,
            modifier = sizingModifier,
            shape = shape,
            onClick = onClick,
            enabled = enabled,
            pressedScale = 0.98f,
            content = content
        )
    }
}

/**
 * Highlighted iOS overview/status card (zero offscreen layer overhead).
 */
@Composable
fun QFunStatusCard(
    modifier: Modifier = Modifier,
    shape: Shape = QFunTheme.shapes.cardLarge,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    QFunGlassSurface(
        tier = GlassTier.StatusCard,
        modifier = modifier,
        shape = shape,
        onClick = onClick,
        enabled = enabled,
        pressedScale = 0.975f,
        content = content
    )
}
