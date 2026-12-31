package me.yxp.qfun.ui.designsystem.components.primitives

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import kotlin.math.roundToInt

/**
 * Authentic iOS UISegmentedControl with spring-damped sliding thumb and drag support.
 * Zero offscreen backdrop or shader allocation — silky 120Hz inside lists and forms.
 */
@Composable
fun QFunSegmentedControl(
    options: List<String>,
    selectedIndex: Int,
    onSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    embedded: Boolean = false
) {
    if (options.isEmpty()) return
    val colors = QFunTheme.colors
    val isDark = colors.isDark
    val typography = QFunTheme.typography
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)

    val trackShape = QFunTheme.shapes.scaled(if (embedded) 9.dp else 10.dp)
    val thumbShape = QFunTheme.shapes.scaled(if (embedded) 7.dp else 8.dp)
    val trackColor = if (isDark) Color(0x3D767680) else Color(0x1F767680)
    val thumbFill = if (isDark) Color(0xFF636366) else Color.White

    val thumbPos = remember { Animatable(safeIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragTarget by remember { mutableFloatStateOf(safeIndex.toFloat()) }

    LaunchedEffect(safeIndex, options.size) {
        val clamped = safeIndex.coerceIn(0, options.lastIndex)
        if (!isDragging && thumbPos.value != clamped.toFloat()) {
            if (QFunMotion.durationScale <= 0f) {
                thumbPos.snapTo(clamped.toFloat())
            } else {
                thumbPos.animateTo(
                    targetValue = clamped.toFloat(),
                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 480f)
                )
            }
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(if (embedded) 34.dp else 36.dp)
            .clip(trackShape)
            .background(trackColor)
            .padding(2.dp)
    ) {
        val segmentWidth = maxWidth / options.size
        val segmentWidthPx = with(density) { segmentWidth.toPx() }
        val draggableState = rememberDraggableState { deltaPx ->
            if (segmentWidthPx <= 0f || options.size <= 1) return@rememberDraggableState
            val next = (dragTarget + deltaPx / segmentWidthPx).coerceIn(0f, options.lastIndex.toFloat())
            dragTarget = next
            scope.launch { thumbPos.snapTo(next) }
        }

        Box(
            modifier = Modifier
                .offset { IntOffset((thumbPos.value * segmentWidthPx).roundToInt(), 0) }
                .width(segmentWidth)
                .fillMaxHeight()
                .shadow(
                    elevation = if (isDark) 1.dp else 2.dp,
                    shape = thumbShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.12f),
                    spotColor = Color.Black.copy(alpha = 0.14f)
                )
                .clip(thumbShape)
                .background(thumbFill)
        )

        Row(
            modifier = Modifier
                .fillMaxSize()
                .draggable(
                    state = draggableState,
                    orientation = Orientation.Horizontal,
                    enabled = options.size > 1,
                    onDragStarted = {
                        isDragging = true
                        dragTarget = thumbPos.value
                    },
                    onDragStopped = { velocityPx ->
                        isDragging = false
                        val velocityFraction = if (segmentWidthPx > 0f) velocityPx / segmentWidthPx else 0f
                        val bias = (velocityFraction * 0.06f).coerceIn(-0.45f, 0.45f)
                        val target = (dragTarget + bias).roundToInt().coerceIn(0, options.lastIndex)
                        dragTarget = target.toFloat()
                        scope.launch {
                            if (QFunMotion.durationScale <= 0f) {
                                thumbPos.snapTo(target.toFloat())
                            } else {
                                thumbPos.animateTo(
                                    targetValue = target.toFloat(),
                                    animationSpec = spring(dampingRatio = 0.84f, stiffness = 480f)
                                )
                            }
                        }
                        if (target != safeIndex) {
                            QFunHaptics.tick(haptic)
                            onSelected(target)
                        }
                    }
                )
        ) {
            options.forEachIndexed { index, label ->
                val isSelected = index == safeIndex
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) colors.textPrimary else colors.textSecondary,
                    animationSpec = QFunMotion.fastTween(),
                    label = "segmentLabelColor"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(thumbShape)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                if (index != safeIndex) {
                                    QFunHaptics.tick(haptic)
                                    onSelected(index)
                                }
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        style = typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = labelColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
