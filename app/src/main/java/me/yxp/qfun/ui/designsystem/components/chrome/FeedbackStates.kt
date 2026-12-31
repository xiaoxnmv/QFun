package me.yxp.qfun.ui.designsystem.components.chrome

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import me.yxp.qfun.ui.designsystem.components.primitives.QFunButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunButtonStyle
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSpinner
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import kotlin.math.roundToInt

@Composable
fun QFunEmptyState(
    message: String,
    modifier: Modifier = Modifier,
    iconRes: Int? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    Column(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (onAction != null && actionLabel == null) {
                    Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onAction
                    )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (iconRes != null) {
            Box(
                modifier = Modifier
                    .size(60.dp)
                    .clip(CircleShape)
                    .background(if (colors.isDark) Color(0xFF1C1C1E) else Color(0xFFE5E5EA)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(iconRes),
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                    tint = colors.textTertiary
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }
        Text(
            text = message,
            style = typography.titleSmall,
            color = colors.textSecondary,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            QFunButton(
                text = actionLabel,
                onClick = onAction,
                style = QFunButtonStyle.Secondary
            )
        }
    }
}

@Composable
fun QFunLoadingState(
    modifier: Modifier = Modifier,
    message: String = ""
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val pillShape = QFunTheme.shapes.pill
    val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .shadow(
                    elevation = 4.dp,
                    shape = pillShape,
                    ambientColor = Color.Black.copy(alpha = 0.06f),
                    spotColor = Color.Black.copy(alpha = 0.08f)
                )
                .clip(pillShape)
                .background(colors.surface)
                .border(0.5.dp, borderColor, pillShape)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            QFunSpinner(size = 20.dp, strokeWidth = 2.4.dp, color = colors.textSecondary)
            if (message.isNotEmpty()) {
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = message,
                    style = typography.bodyMedium,
                    color = colors.textPrimary
                )
            }
        }
    }
}

@Composable
fun QFunPullRefreshBox(
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    indicatorTopOffset: Dp = 0.dp,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val colors = QFunTheme.colors

    val thresholdPx = with(density) { 60.dp.toPx() }
    val maxOffsetPx = with(density) { 128.dp.toPx() }

    val state = remember(thresholdPx, maxOffsetPx) {
        PullRefreshState(
            scope = scope,
            onRefresh = onRefresh,
            threshold = thresholdPx,
            maxOffset = maxOffsetPx
        )
    }

    LaunchedEffect(isRefreshing) {
        state.setRefreshing(isRefreshing)
    }

    val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.06f)

    Box(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(state.connection)
    ) {
        content()

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = indicatorTopOffset)
                .offset {
                    IntOffset(0, (state.offsetY.value - 42.dp.toPx()).roundToInt())
                }
                .graphicsLayer {
                    val progress = (state.offsetY.value / thresholdPx).coerceIn(0f, 1f)
                    alpha = if (isRefreshing) 1f else progress
                }
                .size(36.dp)
                .shadow(
                    elevation = 4.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = 0.10f),
                    spotColor = Color.Black.copy(alpha = 0.12f)
                )
                .clip(CircleShape)
                .background(colors.surface)
                .border(0.5.dp, borderColor, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isRefreshing) {
                QFunSpinner(size = 18.dp, strokeWidth = 2.2.dp, color = colors.textSecondary)
            } else {
                CircularProgressIndicator(
                    progress = { (state.offsetY.value / thresholdPx).coerceIn(0f, 1f) },
                    modifier = Modifier.size(18.dp),
                    color = colors.accent,
                    strokeWidth = 2.2.dp,
                    trackColor = colors.divider
                )
            }
        }
    }
}

private class PullRefreshState(
    private val scope: CoroutineScope,
    private val onRefresh: () -> Unit,
    private val threshold: Float,
    private val maxOffset: Float
) {
    val offsetY = Animatable(0f)
    private var refreshing = false

    fun setRefreshing(value: Boolean) {
        refreshing = value
        if (!value && offsetY.value > 0f) {
            scope.launch { offsetY.animateTo(0f) }
        }
    }

    val connection = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
            return if (source == NestedScrollSource.UserInput && available.y < 0f && offsetY.value > 0f) {
                val next = (offsetY.value + available.y).coerceAtLeast(0f)
                val consumed = next - offsetY.value
                scope.launch { offsetY.snapTo(next) }
                Offset(0f, consumed)
            } else {
                Offset.Zero
            }
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource
        ): Offset {
            return if (source == NestedScrollSource.UserInput && available.y > 0f && !refreshing) {
                val next = (offsetY.value + available.y * 0.5f).coerceAtMost(maxOffset)
                scope.launch { offsetY.snapTo(next) }
                Offset(0f, available.y)
            } else {
                Offset.Zero
            }
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            val hadOffset = offsetY.value > 0f
            if (offsetY.value >= threshold) {
                onRefresh()
                offsetY.animateTo(threshold)
            } else if (offsetY.value > 0f) {
                offsetY.animateTo(0f)
            }
            return if (hadOffset) available else Velocity.Zero
        }
    }
}
