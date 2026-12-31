package me.yxp.qfun.ui.designsystem.glass

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangularShape
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress

@Composable
private fun resolveBackdropForTier(tier: GlassTier, explicit: Backdrop?): Backdrop? =
    explicit ?: when (tier) {
        // Layer 1 scrolling cards never sample live backdrops to preserve silky 120Hz performance.
        GlassTier.Panel, GlassTier.StatusCard -> null
        GlassTier.TopBar, GlassTier.FloatingBar, GlassTier.Overlay -> LocalQFunBackdrop.current
    }

@Composable
private fun Modifier.iosCardSurface(
    tier: GlassTier,
    shape: Shape
): Modifier {
    val colors = QFunTheme.colors
    val isGroupedCanvas = LocalIsGroupedCanvas.current
    val fillColor = when {
        isGroupedCanvas -> colors.surface
        colors.isDark -> colors.surface.copy(alpha = if (tier == GlassTier.StatusCard) 0.88f else 0.84f)
        else -> colors.surface.copy(alpha = if (tier == GlassTier.StatusCard) 0.94f else 0.90f)
    }
    val borderColor = when {
        isGroupedCanvas && !colors.isDark -> Color.Black.copy(alpha = 0.04f)
        isGroupedCanvas && colors.isDark -> Color.White.copy(alpha = 0.08f)
        colors.isDark -> Color.White.copy(alpha = 0.14f)
        else -> Color.White.copy(alpha = 0.72f)
    }
    return this
        .clip(shape)
        .background(fillColor)
        .border(0.5.dp, borderColor, shape)
}

@Composable
private fun Modifier.iosChromeFallbackSurface(
    tier: GlassTier,
    shape: Shape,
    spec: GlassSpec
): Modifier {
    val colors = QFunTheme.colors
    val isOverlay = tier == GlassTier.Overlay
    val fillColor = when {
        isOverlay && colors.isDark -> Color(0xFF1C1C1E)
        isOverlay -> Color(0xFFFBFBFD)
        colors.isDark -> Color(0xE61C1C1E)
        else -> Color(0xEEFFFFFF)
    }
    val borderColor = if (colors.isDark) {
        Color.White.copy(alpha = if (isOverlay) 0.14f else 0.12f)
    } else {
        Color.Black.copy(alpha = if (isOverlay) 0.08f else 0.07f)
    }
    val elevation = when (tier) {
        GlassTier.Overlay -> if (colors.isDark) 24.dp else 20.dp
        GlassTier.FloatingBar -> if (colors.isDark) 12.dp else 10.dp
        else -> 4.dp
    }
    return this
        .shadow(
            elevation = elevation,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = spec.shadowAlpha * 0.75f),
            spotColor = Color.Black.copy(alpha = spec.shadowAlpha)
        )
        .clip(shape)
        .background(fillColor)
        .border(0.5.dp, borderColor, shape)
}

/**
 * Unified surface modifier:
 * - Layer 1 scrolling cards ([GlassTier.Panel], [GlassTier.StatusCard]) ALWAYS render as
 *   zero-offscreen-overhead native iOS grouped surfaces for 120Hz silky scrolling.
 * - Fixed Layer 2 chrome & host overlays ([GlassTier.TopBar], [GlassTier.FloatingBar],
 *   [GlassTier.Overlay]) use lightweight frosted/optical glass ONLY when an explicit or
 *   Layer 2 backdrop (e.g. host PixelCopy dialog backdrop) is provided; otherwise they
 *   fall back to crisp translucent iOS surfaces with zero GPU shader cost.
 */
fun Modifier.qfunGlass(
    tier: GlassTier,
    shape: Shape,
    backdrop: Backdrop? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null
): Modifier = composed {
    if (tier == GlassTier.Panel || tier == GlassTier.StatusCard) {
        return@composed this
            .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
            .iosCardSurface(tier = tier, shape = shape)
    }

    val colors = QFunTheme.colors
    val style = QFunTheme.style
    val spec = remember(tier, colors, style) { GlassTokens.specFor(tier, colors, style) }
    val resolvedBackdrop = resolveBackdropForTier(tier, backdrop)
    val capability = GlassCapability.current

    if (!capability.usesBackdropCapture || resolvedBackdrop == null) {
        return@composed this
            .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
            .iosChromeFallbackSurface(tier = tier, shape = shape, spec = spec)
    }

    val supportsLensShape = shape is CornerBasedShape || shape is RoundedRectangularShape
    val useDirectional = spec.useDirectionalHighlight && (shape is Capsule || shape == CircleShape)

    when {
        capability.usesOpticalRefraction -> {
            this.drawBackdrop(
                backdrop = resolvedBackdrop,
                shape = { shape },
                effects = {
                    colorControls(
                        brightness = spec.brightness,
                        contrast = spec.contrast,
                        saturation = spec.saturation
                    )
                    if (spec.blurRadius > 0.dp) {
                        blur(spec.blurRadius.toPx())
                    }
                    if (supportsLensShape && spec.lensHeight > 0.dp && spec.lensAmount > 0.dp) {
                        lens(
                            refractionHeight = spec.lensHeight.toPx(),
                            refractionAmount = spec.lensAmount.toPx(),
                            depthEffect = spec.useDepthEffect,
                            chromaticAberration = false
                        )
                    }
                },
                highlight = {
                    Highlight(
                        width = spec.highlightWidth,
                        alpha = spec.highlightAlpha,
                        style = if (useDirectional) {
                            HighlightStyle.Default(
                                color = spec.highlightColor,
                                angle = 45f,
                                falloff = spec.highlightFalloff
                            )
                        } else {
                            HighlightStyle.Plain(color = spec.highlightColor)
                        }
                    )
                },
                shadow = {
                    if (spec.shadowElevation > 0.dp) {
                        Shadow(
                            radius = spec.shadowElevation,
                            offset = DpOffset(0.dp, spec.shadowElevation / 5f),
                            color = spec.shadowColor.copy(alpha = spec.shadowAlpha),
                            alpha = 1f
                        )
                    } else {
                        null
                    }
                },
                innerShadow = null,
                layerBlock = layerBlock,
                onDrawSurface = { drawRect(spec.surfaceTint) }
            )
        }

        capability.usesBlurOnly -> {
            this
                .then(
                    if (spec.shadowElevation > 0.dp) {
                        Modifier.shadow(
                            elevation = spec.shadowElevation,
                            shape = shape,
                            ambientColor = spec.shadowColor.copy(alpha = spec.shadowAlpha * 0.7f),
                            spotColor = spec.shadowColor.copy(alpha = spec.shadowAlpha)
                        )
                    } else {
                        Modifier
                    }
                )
                .drawBackdrop(
                    backdrop = resolvedBackdrop,
                    shape = { shape },
                    effects = {
                        if (spec.blurOnlyRadius > 0.dp) {
                            blur(spec.blurOnlyRadius.toPx())
                        }
                    },
                    layerBlock = layerBlock,
                    onDrawSurface = { drawRect(spec.blurOnlySurfaceTint) }
                )
                .clip(shape)
                .border(0.5.dp, spec.fallbackBorderColor, shape)
        }

        else -> {
            this
                .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
                .iosChromeFallbackSurface(tier = tier, shape = shape, spec = spec)
        }
    }
}

/**
 * Lightweight native iOS surface container.
 * - For [GlassTier.Panel] and [GlassTier.StatusCard]: zero offscreen layers, zero
 *   onGloballyPositioned observers, zero node recreation — safe inside 120Hz LazyColumns.
 * - For Layer 2 chrome/overlays with a live backdrop (e.g. QQ host PixelCopy dialogs):
 *   applies frosted/optical glass cleanly.
 */
@Composable
fun QFunGlassSurface(
    tier: GlassTier,
    modifier: Modifier = Modifier,
    shape: Shape = QFunTheme.shapes.card,
    backdrop: Backdrop? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
    content: @Composable BoxScope.() -> Unit
) {
    val isScrollingCardTier = tier == GlassTier.Panel || tier == GlassTier.StatusCard
    val resolvedBackdrop = if (isScrollingCardTier) null else resolveBackdropForTier(tier, backdrop)
    val capability = GlassCapability.current
    val useLiveGlass = !isScrollingCardTier && capability.usesBackdropCapture && resolvedBackdrop != null

    val pressModifier = if (onClick != null && enabled) {
        Modifier.qfunSpatialPress(
            enabled = true,
            pressedScale = pressedScale,
            shape = shape
        )
    } else {
        Modifier
    }
    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            enabled = enabled,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    if (isScrollingCardTier || !useLiveGlass) {
        val colors = QFunTheme.colors
        val style = QFunTheme.style
        val surfaceModifier = if (isScrollingCardTier) {
            Modifier.iosCardSurface(tier = tier, shape = shape)
        } else {
            val spec = remember(tier, colors, style) { GlassTokens.specFor(tier, colors, style) }
            Modifier.iosChromeFallbackSurface(tier = tier, shape = shape, spec = spec)
        }

        Box(
            modifier = modifier
                .then(pressModifier)
                .then(surfaceModifier)
                .then(clickModifier),
            propagateMinConstraints = true,
            content = content
        )
    } else {
        Box(
            modifier = modifier
                .then(pressModifier)
                .then(clickModifier)
        ) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .qfunGlass(tier = tier, shape = shape, backdrop = resolvedBackdrop)
            )
            Box(
                modifier = Modifier.clip(shape),
                propagateMinConstraints = true,
                content = content
            )
        }
    }
}
