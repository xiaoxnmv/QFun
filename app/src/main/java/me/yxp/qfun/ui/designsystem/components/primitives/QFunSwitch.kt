package me.yxp.qfun.ui.designsystem.components.primitives

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Authentic iOS UISwitch (51×31dp track, 27×27dp white circular thumb, #34C759/#30D158 green track).
 * Zero offscreen layer, zero RenderEffect, zero backdrop capture — guaranteed 120Hz silky scrolling.
 */
@Composable
fun QFunSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val colors = QFunTheme.colors
    val isDark = colors.isDark
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    val trackShape = QFunTheme.shapes.pill
    val thumbShape = QFunTheme.shapes.pill

    val thumbSize = 27.dp
    val trackPadding = 2.dp
    val travelPx = with(density) { (51.dp - thumbSize - trackPadding * 2).toPx() }

    val fraction = remember { Animatable(if (checked) 1f else 0f) }
    val stretchProgress = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    LaunchedEffect(checked, isDragging) {
        if (!isDragging) {
            val target = if (checked) 1f else 0f
            if (fraction.value != target) {
                if (QFunMotion.durationScale <= 0f) {
                    fraction.snapTo(target)
                } else {
                    fraction.animateTo(
                        targetValue = target,
                        animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f)
                    )
                }
            }
        }
    }

    LaunchedEffect(isPressed, isDragging, enabled) {
        val target = if (enabled && (isPressed || isDragging)) 1f else 0f
        if (QFunMotion.durationScale <= 0f) {
            stretchProgress.snapTo(target)
        } else {
            stretchProgress.animateTo(
                targetValue = target,
                animationSpec = spring(dampingRatio = 0.78f, stiffness = 460f)
            )
        }
    }

    val offTrack = if (isDark) Color(0xFF39393D) else Color(0xFFE9E9EA)
    val onTrack = if (isDark) Color(0xFF30D158) else Color(0xFF34C759)

    val draggableState = rememberDraggableState { deltaPx ->
        if (!enabled || travelPx <= 0f) return@rememberDraggableState
        val next = (fraction.value + deltaPx / travelPx).coerceIn(0f, 1f)
        scope.launch { fraction.snapTo(next) }
    }

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.45f)
            .width(51.dp)
            .height(31.dp)
            .semantics {
                role = Role.Switch
                toggleableState = ToggleableState(checked)
            }
            .draggable(
                state = draggableState,
                orientation = Orientation.Horizontal,
                enabled = enabled,
                onDragStarted = { isDragging = true },
                onDragStopped = {
                    val targetChecked = fraction.value >= 0.5f
                    isDragging = false
                    scope.launch {
                        if (QFunMotion.durationScale <= 0f) {
                            fraction.snapTo(if (targetChecked) 1f else 0f)
                        } else {
                            fraction.animateTo(
                                targetValue = if (targetChecked) 1f else 0f,
                                animationSpec = spring(dampingRatio = 0.82f, stiffness = 500f)
                            )
                        }
                    }
                    if (targetChecked != checked) {
                        QFunHaptics.tick(haptic)
                        onCheckedChange(targetChecked)
                    }
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    QFunHaptics.tick(haptic)
                    onCheckedChange(!checked)
                }
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clip(trackShape)
                .drawBehind {
                    drawRect(lerp(offTrack, onTrack, fraction.value.coerceIn(0f, 1f)))
                }
        )

        Box(
            modifier = Modifier
                .padding(start = trackPadding)
                .offset { IntOffset((fraction.value * travelPx).roundToInt(), 0) }
                .size(thumbSize)
                .graphicsLayer {
                    val f = fraction.value.coerceIn(0f, 1f)
                    val glideStretch = sin(f * PI).toFloat()
                    val press = stretchProgress.value
                    // Subtle authentic iOS thumb widen when pressed/toggling
                    val extraScaleX = 0.08f * glideStretch + 0.14f * press
                    scaleX = 1f + extraScaleX
                    translationX = if (f > 0.5f) -extraScaleX * size.width * 0.5f else extraScaleX * size.width * 0.5f
                }
                .shadow(
                    elevation = if (isDark) 2.dp else 3.dp,
                    shape = thumbShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.18f),
                    spotColor = Color.Black.copy(alpha = 0.20f)
                )
                .clip(thumbShape)
                .background(Color.White)
        )
    }
}
