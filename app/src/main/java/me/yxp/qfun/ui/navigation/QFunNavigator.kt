package me.yxp.qfun.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedRectangle
import kotlinx.coroutines.launch
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme

enum class NavDirection {
    Push,
    Pop,
    Replace
}

/**
 * Lightweight type-safe back-stack navigator with authentic iOS push/pop parallax
 * transitions and interactive left-edge swipe-back gesture.
 */
@Stable
class QFunNavigator<R : Any>(initialRoute: R) {
    private val stack = mutableStateListOf(initialRoute)

    var lastDirection: NavDirection by mutableStateOf(NavDirection.Push)
        private set

    val current: R
        get() = stack.last()

    val depth: Int
        get() = stack.size

    val canPop: Boolean
        get() = stack.size > 1

    fun navigate(route: R) {
        if (stack.lastOrNull() == route) return
        lastDirection = NavDirection.Push
        stack.add(route)
    }

    fun pop(): Boolean {
        if (stack.size <= 1) return false
        lastDirection = NavDirection.Pop
        stack.removeAt(stack.lastIndex)
        return true
    }

    fun replace(route: R) {
        if (stack.lastOrNull() == route) return
        lastDirection = NavDirection.Replace
        if (stack.isNotEmpty()) {
            stack[stack.lastIndex] = route
        } else {
            stack.add(route)
        }
    }

    fun popToRoot() {
        if (stack.size <= 1) return
        lastDirection = NavDirection.Pop
        while (stack.size > 1) {
            stack.removeAt(stack.lastIndex)
        }
    }
}

@Composable
fun <R : Any> rememberQFunNavigator(initialRoute: R): QFunNavigator<R> =
    remember(initialRoute) { QFunNavigator(initialRoute) }

@Composable
fun <R : Any> QFunNavHost(
    navigator: QFunNavigator<R>,
    modifier: Modifier = Modifier,
    handleBackPress: Boolean = true,
    enableEdgeSwipeBack: Boolean = true,
    content: @Composable (R) -> Unit
) {
    if (handleBackPress) {
        BackHandler(enabled = navigator.canPop) {
            navigator.pop()
        }
    }

    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val dragOffsetPx = remember { Animatable(0f) }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val widthPx = with(density) { maxWidth.toPx().coerceAtLeast(1f) }
        val popThresholdPx = widthPx * 0.28f
        val swipeFraction = (dragOffsetPx.value / widthPx).coerceIn(0f, 1f)
        val cornerRadius = (20f * swipeFraction).dp

        if (swipeFraction > 0.005f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.20f * (1f - swipeFraction)))
            )
        }

        AnimatedContent(
            targetState = navigator.current,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = dragOffsetPx.value
                }
                .then(
                    if (cornerRadius > 0.dp) {
                        Modifier.clip(RoundedRectangle(cornerRadius, QFunTheme.shapes.style))
                    } else {
                        Modifier
                    }
                ),
            transitionSpec = {
                when (navigator.lastDirection) {
                    NavDirection.Push -> ContentTransform(
                        targetContentEnter = slideInHorizontally(QFunMotion.emphasizedTween()) { it },
                        initialContentExit = slideOutHorizontally(QFunMotion.emphasizedTween()) {
                            -(it * 0.28f).toInt()
                        } + fadeOut(
                            animationSpec = QFunMotion.emphasizedTween(),
                            targetAlpha = 0.85f
                        ),
                        targetContentZIndex = 1f
                    )

                    NavDirection.Pop -> ContentTransform(
                        targetContentEnter = slideInHorizontally(QFunMotion.emphasizedTween()) {
                            -(it * 0.28f).toInt()
                        } + fadeIn(
                            animationSpec = QFunMotion.emphasizedTween(),
                            initialAlpha = 0.85f
                        ),
                        initialContentExit = slideOutHorizontally(QFunMotion.emphasizedTween()) { it },
                        targetContentZIndex = 0f
                    )

                    NavDirection.Replace -> {
                        fadeIn(QFunMotion.standardTween()) togetherWith fadeOut(QFunMotion.fastTween())
                    }
                }
            },
            label = "qfunNavHost"
        ) { route ->
            content(route)
        }

        if (enableEdgeSwipeBack && navigator.canPop) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(24.dp)
                    .fillMaxHeight()
                    .pointerInput(navigator.depth, widthPx) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { change, dragAmount ->
                                val next = (dragOffsetPx.value + dragAmount).coerceAtLeast(0f)
                                if (dragAmount > 0f || dragOffsetPx.value > 0f) {
                                    change.consume()
                                    scope.launch { dragOffsetPx.snapTo(next) }
                                }
                            },
                            onDragEnd = {
                                if (dragOffsetPx.value > popThresholdPx) {
                                    QFunHaptics.tick(haptic)
                                    scope.launch {
                                        dragOffsetPx.snapTo(0f)
                                        navigator.pop()
                                    }
                                } else {
                                    scope.launch {
                                        dragOffsetPx.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.82f, stiffness = 460f)
                                        )
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch {
                                    dragOffsetPx.animateTo(
                                        0f,
                                        spring(dampingRatio = 0.82f, stiffness = 460f)
                                    )
                                }
                            }
                        )
                    }
            )
        }
    }
}
