package me.yxp.qfun.ui.designsystem.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.IntSize
import kotlin.math.roundToInt

object QFunMotion {
    const val Fast = 150
    const val Standard = 250
    const val Emphasized = 340

    @Volatile
    var durationScale: Float = 1.0f

    // Authentic iOS UIKit / CoreAnimation deceleration curve
    val SilkEasing: Easing = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1.0f)
    val StandardEasing: Easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f)

    private fun scaledMillis(base: Int): Int =
        if (durationScale <= 0f) 0 else (base * durationScale).roundToInt().coerceAtLeast(16)

    private fun scaledDelay(delayMillis: Int): Int =
        if (durationScale <= 0f) 0 else (delayMillis * durationScale).roundToInt()

    fun <T> fastTween(delayMillis: Int = 0): TweenSpec<T> =
        tween(
            durationMillis = scaledMillis(Fast),
            delayMillis = scaledDelay(delayMillis),
            easing = StandardEasing
        )

    fun <T> standardTween(delayMillis: Int = 0): TweenSpec<T> =
        tween(
            durationMillis = scaledMillis(Standard),
            delayMillis = scaledDelay(delayMillis),
            easing = SilkEasing
        )

    fun <T> emphasizedTween(delayMillis: Int = 0): TweenSpec<T> =
        tween(
            durationMillis = scaledMillis(Emphasized),
            delayMillis = scaledDelay(delayMillis),
            easing = StandardEasing
        )

    fun <T> iosSpring(
        dampingRatio: Float = 0.82f,
        stiffness: Float = 420f
    ): FiniteAnimationSpec<T> =
        if (durationScale <= 0f) {
            snap()
        } else {
            spring(
                dampingRatio = dampingRatio,
                stiffness = stiffness / durationScale.coerceIn(0.5f, 1.5f)
            )
        }

    fun sizeSpring(): FiniteAnimationSpec<IntSize> =
        if (durationScale <= 0f) {
            snap()
        } else {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessMediumLow / durationScale.coerceIn(0.5f, 1.5f),
                visibilityThreshold = IntSize(2, 2)
            )
        }
}
