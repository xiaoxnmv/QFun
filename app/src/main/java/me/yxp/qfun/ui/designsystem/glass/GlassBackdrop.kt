package me.yxp.qfun.ui.designsystem.glass

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.UiMotionSpeed
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class QFunBackdropStyle {
    WALLPAPER,
    AURORA,
    CUSTOM
}

@Immutable
data class QFunBackdropConfig(
    val style: QFunBackdropStyle = QFunBackdropStyle.WALLPAPER,
    val customImage: ImageBitmap? = null,
    val version: Int = 0
)

val LocalQFunBackdropConfig = staticCompositionLocalOf { QFunBackdropConfig() }

/**
 * True when the screen renders on the clean authentic iOS System Grouped canvas
 * (#F2F2F7 light / #000000 dark). False when rendering over Aurora or a custom photo.
 */
val LocalIsGroupedCanvas = staticCompositionLocalOf { true }

/**
 * Screen-level Backdrop sampled strictly by Layer 2 overlay chrome (floating bars,
 * and in-window or host GlassDialog/GlassBottomSheet).
 * Defaults to null on scrolling pages when [QFunBackdropContainer.captureContentBackdrop]
 * is false so 120Hz scrolling incurs zero full-screen offscreen layer recapture.
 */
val LocalQFunBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/**
 * Optional ambient Layer 0 backdrop when user selects Aurora or Custom wallpaper with
 * backdrop capture enabled. Null on the default solid iOS System Grouped canvas.
 */
val LocalAmbientBackdrop = staticCompositionLocalOf<Backdrop?> { null }

@Composable
fun QFunBackdropContainer(
    modifier: Modifier = Modifier,
    ambientBackground: Boolean = true,
    captureContentBackdrop: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
    overlay: @Composable BoxScope.() -> Unit = {}
) {
    val colors = QFunTheme.colors
    val style = QFunTheme.style
    val config = LocalQFunBackdropConfig.current
    val capability = GlassCapability.current

    val effectiveStyle = when {
        !ambientBackground -> QFunBackdropStyle.WALLPAPER
        config.style == QFunBackdropStyle.CUSTOM && config.customImage == null -> QFunBackdropStyle.WALLPAPER
        else -> config.style
    }
    val isGroupedCanvas = effectiveStyle == QFunBackdropStyle.WALLPAPER
    val useAmbientCapture = !isGroupedCanvas && capability.usesBackdropCapture && captureContentBackdrop
    val useContentCapture = captureContentBackdrop && capability.usesBackdropCapture

    val ambientBackdrop = if (useAmbientCapture) rememberLayerBackdrop() else null
    val contentBackdrop = if (useContentCapture) rememberLayerBackdrop() else null
    val overlayBackdrop = when {
        ambientBackdrop != null && contentBackdrop != null -> rememberCombinedBackdrop(ambientBackdrop, contentBackdrop)
        contentBackdrop != null -> contentBackdrop
        ambientBackdrop != null -> ambientBackdrop
        else -> null
    }

    // Never run infinite animations on the default iOS grouped canvas or when motion is off.
    val animateAurora = effectiveStyle == QFunBackdropStyle.AURORA &&
        style.motionSpeed != UiMotionSpeed.Off
    val phase = if (animateAurora) {
        val transition = rememberInfiniteTransition(label = "spatialAurora")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 20_000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "auroraPhase"
        ).value
    } else {
        0f
    }

    val ambientLayerModifier = if (ambientBackdrop != null) {
        Modifier.fillMaxSize().layerBackdrop(ambientBackdrop)
    } else {
        Modifier.fillMaxSize()
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Layer 0: Clean authentic iOS System Grouped canvas by default (zero bitmap/shader cost)
        when (effectiveStyle) {
            QFunBackdropStyle.WALLPAPER -> {
                Box(
                    modifier = ambientLayerModifier.drawBehind {
                        drawRect(color = colors.canvas)
                    }
                )
            }

            QFunBackdropStyle.AURORA -> {
                val baseTop = if (colors.isDark) Color(0xFF070C1B) else Color(0xFFD5E4FA)
                val baseMid = if (colors.isDark) Color(0xFF0A0F22) else Color(0xFFE2E0FA)
                val baseBot = if (colors.isDark) Color(0xFF050A16) else Color(0xFFD0EEF6)
                Box(
                    modifier = ambientLayerModifier.drawBehind {
                        if (size.minDimension <= 0f) return@drawBehind
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(baseTop, baseMid, baseBot)
                            )
                        )
                        drawSpatialAtmosphere(
                            phase = phase,
                            topOrb = colors.canvasAccentTop,
                            midOrb = colors.canvasAccentMid,
                            bottomOrb = colors.canvasAccentBottom,
                            warmOrb = colors.canvasAccentWarm,
                            isDark = colors.isDark
                        )
                    }
                )
            }

            QFunBackdropStyle.CUSTOM -> {
                Box(modifier = ambientLayerModifier) {
                    val image = config.customImage
                    if (image != null) {
                        Image(
                            bitmap = image,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .drawBehind {
                                    if (size.minDimension <= 0f) return@drawBehind
                                    drawRect(
                                        brush = if (colors.isDark) {
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(0xFF000000).copy(alpha = 0.50f),
                                                    Color(0xFF000000).copy(alpha = 0.34f),
                                                    Color(0xFF000000).copy(alpha = 0.42f)
                                                )
                                            )
                                        } else {
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(0xFFF2F2F7).copy(alpha = 0.36f),
                                                    Color(0xFFF2F2F7).copy(alpha = 0.22f),
                                                    Color(0xFFF2F2F7).copy(alpha = 0.30f)
                                                )
                                            )
                                        }
                                    )
                                }
                        )
                    }
                }
            }
        }

        // Layer 1: Scrollable page content.
        // Zero offscreen layerBackdrop capture by default for 120Hz silky scrolling.
        val contentLayerModifier = if (contentBackdrop != null) {
            Modifier.fillMaxSize().layerBackdrop(contentBackdrop)
        } else {
            Modifier.fillMaxSize()
        }
        CompositionLocalProvider(
            LocalIsGroupedCanvas provides isGroupedCanvas,
            LocalAmbientBackdrop provides ambientBackdrop,
            LocalQFunBackdrop provides null
        ) {
            Box(modifier = contentLayerModifier) {
                content()
            }
        }

        // Layer 2: Fixed navigation chrome, floating tab bar, FABs, and overlays.
        CompositionLocalProvider(
            LocalIsGroupedCanvas provides isGroupedCanvas,
            LocalAmbientBackdrop provides ambientBackdrop,
            LocalQFunBackdrop provides overlayBackdrop
        ) {
            overlay()
        }
    }
}

private fun DrawScope.drawSpatialAtmosphere(
    phase: Float,
    topOrb: Color,
    midOrb: Color,
    bottomOrb: Color,
    warmOrb: Color,
    isDark: Boolean
) {
    val w = size.width
    val h = size.height
    val maxDim = size.maxDimension
    if (maxDim <= 0f || w <= 0f || h <= 0f) return

    val r1 = maxDim * 0.48f
    val c1 = Offset(w * (0.24f + 0.10f * cos(phase)), h * (0.14f + 0.05f * sin(phase)))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                topOrb.copy(alpha = if (isDark) 0.56f else 0.46f),
                topOrb.copy(alpha = if (isDark) 0.16f else 0.12f),
                Color.Transparent
            ),
            center = c1,
            radius = r1
        ),
        radius = r1,
        center = c1
    )

    val r2 = maxDim * 0.44f
    val c2 = Offset(w * (0.78f + 0.08f * sin(phase * 0.85f)), h * (0.44f + 0.06f * cos(phase * 0.85f)))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                midOrb.copy(alpha = if (isDark) 0.48f else 0.42f),
                midOrb.copy(alpha = if (isDark) 0.14f else 0.10f),
                Color.Transparent
            ),
            center = c2,
            radius = r2
        ),
        radius = r2,
        center = c2
    )

    val r3 = maxDim * 0.46f
    val c3 = Offset(w * (0.26f + 0.12f * sin(phase + 1.5f)), h * (0.78f + 0.05f * cos(phase + 1.5f)))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                bottomOrb.copy(alpha = if (isDark) 0.44f else 0.40f),
                bottomOrb.copy(alpha = if (isDark) 0.12f else 0.10f),
                Color.Transparent
            ),
            center = c3,
            radius = r3
        ),
        radius = r3,
        center = c3
    )

    val r4 = maxDim * 0.34f
    val c4 = Offset(w * (0.76f + 0.07f * cos(phase + 2.4f)), h * (0.18f + 0.06f * sin(phase + 2.4f)))
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(warmOrb.copy(alpha = if (isDark) 0.24f else 0.20f), Color.Transparent),
            center = c4,
            radius = r4
        ),
        radius = r4,
        center = c4
    )

    val driftY1 = h * 0.03f * sin(phase)
    val driftY2 = h * 0.035f * cos(phase * 0.9f + 1.2f)
    val primaryRibbon = Path().apply {
        moveTo(-w * 0.18f, h * 0.32f + driftY1)
        cubicTo(
            w * 0.22f, h * 0.14f - driftY2,
            w * 0.62f, h * 0.56f + driftY1,
            w * 1.18f, h * 0.30f - driftY1
        )
    }
    drawPath(
        path = primaryRibbon,
        brush = Brush.linearGradient(
            colors = listOf(
                topOrb.copy(alpha = 0f),
                (if (isDark) Color(0xFF70C2FF) else Color.White).copy(alpha = if (isDark) 0.22f else 0.30f),
                midOrb.copy(alpha = if (isDark) 0.24f else 0.28f),
                bottomOrb.copy(alpha = 0f)
            ),
            start = Offset(0f, h * 0.2f),
            end = Offset(w, h * 0.55f)
        ),
        style = Stroke(width = w * 0.10f, cap = StrokeCap.Round)
    )
}
