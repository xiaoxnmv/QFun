package me.yxp.qfun.ui.designsystem.components.primitives

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Authentic iOS UISlider with 4dp track, 26dp crisp white knob, step snapping,
 * default tick marker, and subtle haptic feedback.
 */
@Composable
fun QFunSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    stepSize: Float? = null,
    defaultMarkerValue: Float? = null,
    enabled: Boolean = true,
    activeColor: Color = QFunTheme.colors.accent
) {
    val colors = QFunTheme.colors
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val thumbSize = 26.dp
    val trackHeight = 4.dp
    val thumbSizePx = with(density) { thumbSize.toPx() }

    val span = (valueRange.endInclusive - valueRange.start).coerceAtLeast(0.0001f)
    val clampedValue = value.coerceIn(valueRange.start, valueRange.endInclusive)
    val fraction = ((clampedValue - valueRange.start) / span).coerceIn(0f, 1f)

    val latestValue by rememberUpdatedState(clampedValue)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    val latestStep by rememberUpdatedState(stepSize)
    var isDragging by remember { mutableStateOf(false) }

    val thumbScale by animateFloatAsState(
        targetValue = if (isDragging) 1.08f else 1.0f,
        animationSpec = QFunMotion.fastTween(),
        label = "sliderThumbScale"
    )
    val trackColor = if (colors.isDark) Color(0x3D767680) else Color(0x24787880)
    val markerColor = if (colors.isDark) Color.White.copy(alpha = 0.42f) else Color.Black.copy(alpha = 0.22f)

    fun emitFromFraction(rawFraction: Float) {
        val rawValue = valueRange.start + rawFraction.coerceIn(0f, 1f) * span
        val step = latestStep
        val next = if (step != null && step > 0f) {
            val steps = ((rawValue - valueRange.start) / step).roundToInt()
            (valueRange.start + steps * step).coerceIn(valueRange.start, valueRange.endInclusive)
        } else {
            rawValue.coerceIn(valueRange.start, valueRange.endInclusive)
        }
        if (abs(next - latestValue) > 0.0001f) {
            if (step != null && step > 0f) {
                QFunHaptics.tick(haptic)
            }
            latestOnValueChange(next)
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .alpha(if (enabled) 1f else 0.45f),
        contentAlignment = Alignment.CenterStart
    ) {
        val usablePx = (constraints.maxWidth.toFloat() - thumbSizePx).coerceAtLeast(1f)
        val thumbOffsetPx = (usablePx * fraction).roundToInt()

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(34.dp)
                .then(
                    if (enabled) {
                        Modifier
                            .pointerInput(valueRange, usablePx) {
                                detectTapGestures { offset ->
                                    emitFromFraction((offset.x - thumbSizePx / 2f) / usablePx)
                                }
                            }
                            .pointerInput(valueRange, usablePx) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        isDragging = true
                                        emitFromFraction((offset.x - thumbSizePx / 2f) / usablePx)
                                    },
                                    onDragEnd = { isDragging = false },
                                    onDragCancel = { isDragging = false },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        emitFromFraction((change.position.x - thumbSizePx / 2f) / usablePx)
                                    }
                                )
                            }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.CenterStart
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = thumbSize / 2)
                    .height(trackHeight)
                    .clip(QFunTheme.shapes.pill)
                    .background(trackColor)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(trackHeight)
                        .clip(QFunTheme.shapes.pill)
                        .background(activeColor)
                )
            }

            if (defaultMarkerValue != null &&
                defaultMarkerValue in valueRange.start..valueRange.endInclusive
            ) {
                val markerFraction = ((defaultMarkerValue - valueRange.start) / span).coerceIn(0f, 1f)
                val markerOffsetPx = (thumbSizePx / 2f + usablePx * markerFraction - with(density) { 2.dp.toPx() }).roundToInt()
                Box(
                    modifier = Modifier
                        .offset { IntOffset(markerOffsetPx, 0) }
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(markerColor)
                )
            }

            Box(
                modifier = Modifier
                    .offset { IntOffset(thumbOffsetPx, 0) }
                    .graphicsLayer {
                        scaleX = thumbScale
                        scaleY = thumbScale
                    }
                    .size(thumbSize)
                    .shadow(
                        elevation = if (colors.isDark) 3.dp else 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.16f),
                        spotColor = Color.Black.copy(alpha = 0.18f)
                    )
                    .clip(CircleShape)
                    .background(Color.White)
                    .border(0.5.dp, Color.Black.copy(alpha = 0.06f), CircleShape)
            )
        }
    }
}
