package me.yxp.qfun.ui.designsystem.components.chrome

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.glass.LocalIsGroupedCanvas
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress

/**
 * Computes scroll collapse progress (0f at top -> 1f when Large Title scrolls into NavBar).
 * Consumers MUST pass `{ state.value }` into draw/layout lambdas instead of delegating at composition time.
 */
@Composable
fun rememberCollapseProgress(listState: LazyListState): State<Float> {
    val thresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    return remember(listState, thresholdPx) {
        derivedStateOf {
            when {
                listState.firstVisibleItemIndex > 0 -> 1f
                else -> (listState.firstVisibleItemScrollOffset / thresholdPx).coerceIn(0f, 1f)
            }
        }
    }
}

@Composable
fun rememberCollapseProgress(gridState: LazyGridState): State<Float> {
    val thresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    return remember(gridState, thresholdPx) {
        derivedStateOf {
            when {
                gridState.firstVisibleItemIndex > 0 -> 1f
                else -> (gridState.firstVisibleItemScrollOffset / thresholdPx).coerceIn(0f, 1f)
            }
        }
    }
}

@Composable
fun rememberCollapseProgress(scrollState: ScrollState): State<Float> {
    val thresholdPx = with(LocalDensity.current) { 44.dp.toPx() }
    return remember(scrollState, thresholdPx) {
        derivedStateOf {
            (scrollState.value / thresholdPx).coerceIn(0f, 1f)
        }
    }
}

/**
 * Authentic iOS 44dp collapsible navigation bar:
 * - Reads [collapseProgressProvider] exclusively in drawBehind / graphicsLayer so scrolling
 *   causes ZERO recompositions of the navbar or host screen.
 * - Full-width translucent bar + crisp 0.5dp bottom hairline separator fading in smoothly on scroll.
 */
@Composable
fun QFunCollapsibleNavBar(
    title: String,
    collapseProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    showBackButton: Boolean = false,
    onBackClick: () -> Unit = {},
    searchQuery: String = "",
    onSearchQueryChange: ((String) -> Unit)? = null,
    isSearchExpanded: Boolean = false,
    onSearchExpandedChange: ((Boolean) -> Unit)? = null,
    searchHint: String = "搜索...",
    actions: (@Composable RowScope.() -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val isGroupedCanvas = LocalIsGroupedCanvas.current
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val searchEnabled = onSearchQueryChange != null && onSearchExpandedChange != null

    val barSurfaceColor = when {
        isGroupedCanvas && colors.isDark -> Color(0xEB121214)
        isGroupedCanvas -> Color(0xF0F7F7FA)
        colors.isDark -> Color(0xE0141418)
        else -> Color(0xE8F7F7FA)
    }
    val dividerColor = colors.divider

    Box(
        modifier = modifier
            .fillMaxWidth()
            .drawBehind {
                val p = if (isSearchExpanded && searchEnabled) {
                    1f
                } else {
                    collapseProgressProvider().coerceIn(0f, 1f)
                }
                val bgAlpha = (p / 0.65f).coerceIn(0f, 1f)
                if (bgAlpha > 0.005f) {
                    drawRect(color = barSurfaceColor.copy(alpha = barSurfaceColor.alpha * bgAlpha))
                }
                val lineAlpha = ((p - 0.55f) / 0.45f).coerceIn(0f, 1f)
                if (lineAlpha > 0.005f) {
                    val strokePx = 0.5.dp.toPx()
                    val y = size.height - strokePx * 0.5f
                    drawLine(
                        color = dividerColor.copy(alpha = dividerColor.alpha * lineAlpha),
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = strokePx
                    )
                }
            }
            .statusBarsPadding()
            .height(44.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isSearchExpanded && searchEnabled,
            transitionSpec = {
                (fadeIn(tween(160, easing = QFunMotion.SilkEasing)) +
                    scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.86f, stiffness = 500f))) togetherWith
                    (fadeOut(tween(110, easing = QFunMotion.StandardEasing)) +
                        scaleOut(targetScale = 0.97f, animationSpec = tween(110))) using
                    SizeTransform(clip = false)
            },
            label = "navBarSearchExpand"
        ) { expanded ->
            if (expanded && searchEnabled) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    IosSearchCapsule(
                        query = searchQuery,
                        onQueryChange = onSearchQueryChange,
                        hint = searchHint,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "取消",
                        style = typography.bodyLarge.copy(fontWeight = FontWeight.Normal),
                        color = colors.accentContent,
                        modifier = Modifier
                            .qfunSpatialPress(pressedScale = 0.94f, shape = QFunTheme.shapes.small)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    QFunHaptics.tick(haptic)
                                    focusManager.clearFocus()
                                    onSearchQueryChange("")
                                    onSearchExpandedChange(false)
                                }
                            )
                            .padding(vertical = 6.dp, horizontal = 2.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 12.dp)
                ) {
                    if (showBackButton) {
                        Row(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .qfunSpatialPress(pressedScale = 0.92f, shape = QFunTheme.shapes.pill)
                                .clip(QFunTheme.shapes.pill)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        QFunHaptics.tick(haptic)
                                        onBackClick()
                                    }
                                )
                                .padding(horizontal = 6.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_chevron_left),
                                contentDescription = "返回",
                                tint = colors.accentContent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Text(
                                text = "返回",
                                style = typography.bodyLarge.copy(fontSize = 16.sp),
                                color = colors.accentContent,
                                maxLines = 1
                            )
                        }
                    }

                    Text(
                        text = title,
                        style = typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 72.dp)
                            .graphicsLayer {
                                val p = collapseProgressProvider().coerceIn(0f, 1f)
                                alpha = ((p - 0.50f) / 0.50f).coerceIn(0f, 1f)
                                translationY = (1f - p) * 5.dp.toPx()
                            }
                    )

                    if (searchEnabled || actions != null) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterEnd),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (searchEnabled) {
                                QFunGlassCircleAction(
                                    onClick = {
                                        QFunHaptics.tick(haptic)
                                        onSearchExpandedChange(true)
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            painter = painterResource(R.drawable.ic_search),
                                            contentDescription = "搜索",
                                            tint = colors.accentContent,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        if (searchQuery.isNotEmpty()) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(colors.accent)
                                            )
                                        }
                                    }
                                }
                            }
                            if (actions != null) {
                                actions()
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IosSearchCapsule(
    query: String,
    onQueryChange: (String) -> Unit,
    hint: String,
    modifier: Modifier = Modifier
) {
    val colors = QFunTheme.colors
    val isDark = colors.isDark
    val typography = QFunTheme.typography
    val focusManager = LocalFocusManager.current
    val focusRequester = remember { FocusRequester() }
    val state = rememberTextFieldState(initialText = query)
    val latestOnQueryChange by rememberUpdatedState(onQueryChange)

    val capsuleShape = QFunTheme.shapes.pill
    val fillColor = if (isDark) Color(0x3D767680) else Color(0x1F767680)

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    LaunchedEffect(query) {
        if (state.text.toString() != query) {
            state.setTextAndPlaceCursorAtEnd(query)
        }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collectLatest { current ->
            if (current != query) {
                latestOnQueryChange(current)
            }
        }
    }

    Row(
        modifier = modifier
            .height(34.dp)
            .clip(capsuleShape)
            .background(fillColor)
            .padding(horizontal = 11.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            tint = colors.textTertiary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        BasicTextField(
            state = state,
            modifier = Modifier
                .weight(1f)
                .focusRequester(focusRequester),
            textStyle = typography.bodyMedium.copy(
                fontSize = 15.sp,
                color = colors.textPrimary
            ),
            cursorBrush = SolidColor(colors.accent),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = KeyboardActionHandler { focusManager.clearFocus() },
            decorator = { innerTextField ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty()) {
                        Text(
                            text = hint,
                            style = typography.bodyMedium.copy(fontSize = 15.sp),
                            color = colors.textTertiary,
                            maxLines = 1
                        )
                    }
                    innerTextField()
                }
            }
        )
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(QFunMotion.fastTween()) + scaleIn(initialScale = 0.75f),
            exit = fadeOut(QFunMotion.fastTween()) + scaleOut(targetScale = 0.75f)
        ) {
            Box(
                modifier = Modifier
                    .size(17.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF636366) else Color(0xFF8E8E93))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { onQueryChange("") }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "清除搜索",
                    tint = Color.White,
                    modifier = Modifier.size(9.dp)
                )
            }
        }
    }
}

/**
 * Clean minimal iOS navigation bar action button (36dp touch target, zero offscreen shadow cost).
 */
@Composable
fun QFunGlassCircleAction(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val isGroupedCanvas = LocalIsGroupedCanvas.current
    val colors = QFunTheme.colors
    val bgColor = if (isGroupedCanvas) {
        Color.Transparent
    } else if (colors.isDark) {
        Color.Black.copy(alpha = 0.28f)
    } else {
        Color.White.copy(alpha = 0.56f)
    }

    Box(
        modifier = modifier
            .size(36.dp)
            .qfunSpatialPress(enabled = true, pressedScale = 0.88f, shape = CircleShape)
            .clip(CircleShape)
            .background(bgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * Authentic iOS Large Title header (34sp Bold).
 * Reads [collapseProgressProvider] exclusively in graphicsLayer so scroll frames never recompose.
 */
@Composable
fun QFunLargeTitleHeader(
    title: String,
    collapseProgressProvider: () -> Float,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    badgeText: String? = null
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 6.dp)
            .graphicsLayer {
                val clamped = collapseProgressProvider().coerceIn(0f, 1f)
                alpha = (1f - clamped * 1.55f).coerceIn(0f, 1f)
                translationY = -4.dp.toPx() * clamped
            }
    ) {
        Row(
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = typography.displayLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            if (!badgeText.isNullOrEmpty()) {
                Text(
                    text = badgeText,
                    style = typography.bodyMedium.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.textSecondary,
                    maxLines = 1,
                    modifier = Modifier.padding(bottom = 5.dp)
                )
            }
        }
        if (!subtitle.isNullOrEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = typography.bodySmall,
                color = colors.textSecondary
            )
        }
    }
}
