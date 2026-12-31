package me.yxp.qfun.ui.designsystem.theme

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.PointerInputModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Zero-composition-overhead Modifier.Node press feedback for buttons, cards, and capsules.
 * - No Modifier.composed, no idle animation coroutines, no per-item State allocations.
 * - Gentle iOS spring scale compression + subtle highlight tint clipped strictly via [shape].
 */
fun Modifier.qfunSpatialPress(
    enabled: Boolean = true,
    pressedScale: Float = 0.965f,
    shape: Shape = RectangleShape,
    gleamColor: Color = Color.Unspecified
): Modifier = if (!enabled) {
    this
} else {
    this then SpatialPressElement(
        pressedScale = pressedScale,
        shape = shape,
        gleamColor = gleamColor
    )
}

private data class SpatialPressElement(
    val pressedScale: Float,
    val shape: Shape,
    val gleamColor: Color
) : ModifierNodeElement<SpatialPressNode>() {
    override fun create() = SpatialPressNode(pressedScale, shape, gleamColor)

    override fun update(node: SpatialPressNode) {
        node.pressedScale = pressedScale
        node.shape = shape
        node.gleamColor = gleamColor
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "qfunSpatialPress"
        properties["pressedScale"] = pressedScale
        properties["shape"] = shape
    }
}

private class SpatialPressNode(
    var pressedScale: Float,
    var shape: Shape,
    var gleamColor: Color
) : Modifier.Node(),
    PointerInputModifierNode,
    LayoutModifierNode,
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {

    private var activePointerId: PointerId? = null
    private var totalMove = 0f
    private val scaleAnim = Animatable(1f)
    private val highlightAnim = Animatable(0f)
    private var animJob: Job? = null

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize
    ) {
        if (pass != PointerEventPass.Main) return
        val changes = pointerEvent.changes
        val activeId = activePointerId
        if (activeId == null) {
            val down = changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: return
            activePointerId = down.id
            totalMove = 0f
            animatePressed(true)
        } else {
            val change = changes.firstOrNull { it.id == activeId }
            if (change == null || change.changedToUpIgnoreConsumed() || !change.pressed) {
                activePointerId = null
                animatePressed(false)
            } else {
                totalMove += change.positionChange().getDistance()
                val slop = currentValueOf(LocalViewConfiguration).touchSlop
                if (totalMove > slop) {
                    activePointerId = null
                    animatePressed(false)
                }
            }
        }
    }

    override fun onCancelPointerInput() {
        activePointerId = null
        animatePressed(false)
    }

    override fun onDetach() {
        animJob?.cancel()
        animJob = null
        activePointerId = null
    }

    private fun animatePressed(pressed: Boolean) {
        if (!isAttached) return
        animJob?.cancel()
        val scaleTarget = if (pressed) pressedScale else 1f
        val highlightTarget = if (pressed) 1f else 0f
        animJob = coroutineScope.launch {
            launch {
                if (QFunMotion.durationScale <= 0f) {
                    scaleAnim.snapTo(scaleTarget)
                } else {
                    scaleAnim.animateTo(
                        targetValue = scaleTarget,
                        animationSpec = if (pressed) {
                            tween(durationMillis = 80)
                        } else {
                            spring(dampingRatio = 0.76f, stiffness = 480f)
                        }
                    )
                }
            }
            launch {
                if (QFunMotion.durationScale <= 0f) {
                    highlightAnim.snapTo(highlightTarget)
                } else {
                    highlightAnim.animateTo(
                        targetValue = highlightTarget,
                        animationSpec = tween(durationMillis = if (pressed) 60 else 180)
                    )
                }
            }
        }
    }

    override fun MeasureScope.measure(
        measurable: Measurable,
        constraints: Constraints
    ): MeasureResult {
        val placeable = measurable.measure(constraints)
        return layout(placeable.width, placeable.height) {
            placeable.placeWithLayer(0, 0) {
                val s = scaleAnim.value
                scaleX = s
                scaleY = s
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val alphaFactor = highlightAnim.value
        if (alphaFactor > 0.005f && size.minDimension > 0f) {
            val isDark = currentValueOf(LocalQFunColors).isDark
            val overlayColor = if (gleamColor != Color.Unspecified) {
                gleamColor.copy(alpha = (if (isDark) 0.14f else 0.10f) * alphaFactor)
            } else if (isDark) {
                Color.White.copy(alpha = 0.10f * alphaFactor)
            } else {
                Color.Black.copy(alpha = 0.055f * alphaFactor)
            }
            val outline = shape.createOutline(size, layoutDirection, this)
            drawOutline(outline = outline, color = overlayColor)
        }
    }
}

/**
 * Authentic iOS UITableViewCell press highlight implemented via zero-overhead Modifier.Node.
 * - Zero Modifier.composed, zero idle coroutine, zero ClipPath shader cost during 120Hz scrolling.
 * - Crisp instant highlight wash that cancels cleanly when scrolling past touchSlop.
 */
fun Modifier.qfunRowGleam(
    enabled: Boolean = true,
    gleamColor: Color = Color.Unspecified
): Modifier = if (!enabled) {
    this
} else {
    this then RowPressHighlightElement(gleamColor = gleamColor)
}

private data class RowPressHighlightElement(
    val gleamColor: Color
) : ModifierNodeElement<RowPressHighlightNode>() {
    override fun create() = RowPressHighlightNode(gleamColor)

    override fun update(node: RowPressHighlightNode) {
        node.gleamColor = gleamColor
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "qfunRowGleam"
    }
}

private class RowPressHighlightNode(
    var gleamColor: Color
) : Modifier.Node(),
    PointerInputModifierNode,
    DrawModifierNode,
    CompositionLocalConsumerModifierNode {

    private var activePointerId: PointerId? = null
    private var totalMove = 0f
    private var highlightAlpha = 0f
    private var fadeJob: Job? = null

    override fun onPointerEvent(
        pointerEvent: PointerEvent,
        pass: PointerEventPass,
        bounds: IntSize
    ) {
        if (pass != PointerEventPass.Main) return
        val changes = pointerEvent.changes
        val activeId = activePointerId
        if (activeId == null) {
            val down = changes.firstOrNull { it.changedToDownIgnoreConsumed() } ?: return
            activePointerId = down.id
            totalMove = 0f
            fadeJob?.cancel()
            highlightAlpha = 1f
            invalidateDraw()
        } else {
            val change = changes.firstOrNull { it.id == activeId }
            if (change == null || change.changedToUpIgnoreConsumed() || !change.pressed) {
                activePointerId = null
                fadeOut()
            } else {
                totalMove += change.positionChange().getDistance()
                val slop = currentValueOf(LocalViewConfiguration).touchSlop
                if (totalMove > slop) {
                    activePointerId = null
                    fadeJob?.cancel()
                    highlightAlpha = 0f
                    invalidateDraw()
                }
            }
        }
    }

    override fun onCancelPointerInput() {
        activePointerId = null
        fadeJob?.cancel()
        highlightAlpha = 0f
        invalidateDraw()
    }

    override fun onDetach() {
        fadeJob?.cancel()
        fadeJob = null
        activePointerId = null
        highlightAlpha = 0f
    }

    private fun fadeOut() {
        if (!isAttached) return
        fadeJob?.cancel()
        if (QFunMotion.durationScale <= 0f) {
            highlightAlpha = 0f
            invalidateDraw()
            return
        }
        val anim = Animatable(highlightAlpha)
        fadeJob = coroutineScope.launch {
            anim.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 190)
            ) {
                highlightAlpha = value
                invalidateDraw()
            }
        }
    }

    override fun ContentDrawScope.draw() {
        if (highlightAlpha > 0.005f && size.minDimension > 0f) {
            val isDark = currentValueOf(LocalQFunColors).isDark
            val tint = if (gleamColor != Color.Unspecified) {
                gleamColor
            } else if (isDark) {
                Color.White
            } else {
                Color(0xFF3C3C43)
            }
            val maxAlpha = if (isDark) 0.11f else 0.075f
            drawRect(color = tint.copy(alpha = maxAlpha * highlightAlpha))
        }
        drawContent()
    }
}

object QFunHaptics {
    fun tick(haptic: HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }

    fun confirm(haptic: HapticFeedback) {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
}
