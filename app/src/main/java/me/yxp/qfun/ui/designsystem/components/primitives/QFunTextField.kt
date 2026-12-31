package me.yxp.qfun.ui.designsystem.components.primitives

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.collectLatest
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme

/**
 * Clean authentic iOS recessed rounded text field:
 * - Zero InteractiveHighlight or shader overhead.
 * - Soft #767680 fill, crisp accent focus border, smooth error shake, clear button, tabular counter.
 */
@Composable
fun QFunTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    hint: String = "",
    supportingText: String? = null,
    isError: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true,
    clearable: Boolean = false,
    maxLength: Int? = null,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Default,
    onImeAction: (() -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val isDark = colors.isDark
    val typography = QFunTheme.typography
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val shape = QFunTheme.shapes.input
    val focusRequester = remember { FocusRequester() }

    val state = rememberTextFieldState(initialText = value)
    val latestOnValueChange by rememberUpdatedState(onValueChange)
    var isFocused by remember { mutableStateOf(false) }

    val shakeOffset = remember { Animatable(0f) }
    var wasError by remember { mutableStateOf(isError) }

    LaunchedEffect(value) {
        if (state.text.toString() != value) {
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }

    LaunchedEffect(state, maxLength) {
        snapshotFlow { state.text.toString() }.collectLatest { current ->
            val clamped = if (maxLength != null && current.length > maxLength) {
                val trimmed = current.take(maxLength)
                state.setTextAndPlaceCursorAtEnd(trimmed)
                trimmed
            } else {
                current
            }
            if (clamped != value) {
                latestOnValueChange(clamped)
            }
        }
    }

    LaunchedEffect(isError) {
        if (isError && !wasError) {
            QFunHaptics.confirm(haptic)
            val peaks = listOf(-8f, 8f, -4f, 4f, 0f)
            for (dpPeak in peaks) {
                val px = with(density) { dpPeak.dp.toPx() }
                shakeOffset.animateTo(px, tween(durationMillis = 50))
            }
        }
        wasError = isError
    }

    val hasLabel = !label.isNullOrEmpty()
    val hasText = state.text.isNotEmpty()
    val fillColor by animateColorAsState(
        targetValue = when {
            isDark && isFocused -> Color(0xFF2C2C2E)
            isDark -> Color(0x2E767680)
            isFocused -> Color(0x16767680)
            else -> Color(0x1F767680)
        },
        animationSpec = QFunMotion.fastTween(),
        label = "textFieldFill"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isError -> colors.danger
            isFocused -> colors.accent
            else -> Color.Transparent
        },
        animationSpec = QFunMotion.fastTween(),
        label = "textFieldBorder"
    )
    val labelColor by animateColorAsState(
        targetValue = when {
            isError -> if (isDark) Color(0xFFFF6961) else colors.danger
            isFocused -> colors.accentContent
            else -> colors.textSecondary
        },
        animationSpec = QFunMotion.fastTween(),
        label = "textFieldLabelColor"
    )
    val showCounter = maxLength != null && (isFocused || hasText)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer { translationX = shakeOffset.value }
    ) {
        if (hasLabel) {
            Text(
                text = label,
                style = typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = labelColor,
                maxLines = 1,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(shape)
                .background(fillColor)
                .border(
                    width = if (isFocused || isError) 1.4.dp else 0.dp,
                    color = borderColor,
                    shape = shape
                )
                .clickable(
                    enabled = enabled,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { focusRequester.requestFocus() }
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (leadingContent != null) {
                    leadingContent()
                    Spacer(modifier = Modifier.width(8.dp))
                }

                BasicTextField(
                    state = state,
                    enabled = enabled,
                    modifier = Modifier
                        .weight(1f)
                        .focusRequester(focusRequester)
                        .onFocusChanged { isFocused = it.isFocused },
                    textStyle = typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    lineLimits = if (singleLine) {
                        TextFieldLineLimits.SingleLine
                    } else {
                        TextFieldLineLimits.MultiLine(minHeightInLines = 2, maxHeightInLines = 6)
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = keyboardType,
                        imeAction = imeAction
                    ),
                    onKeyboardAction = onImeAction?.let { action ->
                        KeyboardActionHandler { action() }
                    },
                    decorator = { innerTextField ->
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (hint.isNotEmpty() && state.text.isEmpty()) {
                                Text(
                                    text = hint,
                                    style = typography.bodyLarge,
                                    color = colors.textTertiary,
                                    maxLines = 1
                                )
                            }
                            innerTextField()
                        }
                    }
                )

                if (clearable && enabled) {
                    ClearFieldButton(
                        visible = hasText,
                        isDark = isDark,
                        onClear = {
                            QFunHaptics.tick(haptic)
                            onValueChange("")
                        }
                    )
                }

                if (trailingContent != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    trailingContent()
                }
            }
        }

        Spacer(modifier = Modifier.height(0.dp))
        TextFieldFooter(
            supportingText = supportingText,
            isError = isError,
            showCounter = showCounter,
            textLength = state.text.length,
            maxLength = maxLength
        )
    }
}

@Composable
private fun ClearFieldButton(
    visible: Boolean,
    isDark: Boolean,
    onClear: () -> Unit
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(QFunMotion.fastTween()) + scaleIn(
            initialScale = 0.72f,
            animationSpec = spring(dampingRatio = 0.70f, stiffness = 500f)
        ),
        exit = fadeOut(QFunMotion.fastTween()) + scaleOut(targetScale = 0.72f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color(0xFF636366) else Color(0xFF8E8E93))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onClear
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = "清除",
                    tint = Color.White,
                    modifier = Modifier.size(9.dp)
                )
            }
        }
    }
}

@Composable
private fun TextFieldFooter(
    supportingText: String?,
    isError: Boolean,
    showCounter: Boolean,
    textLength: Int,
    maxLength: Int?
) {
    val colors = QFunTheme.colors
    val isDark = colors.isDark
    val typography = QFunTheme.typography

    AnimatedVisibility(
        visible = !supportingText.isNullOrEmpty() || showCounter,
        enter = expandVertically(spring(dampingRatio = 0.80f, stiffness = 420f)) + fadeIn(),
        exit = shrinkVertically() + fadeOut()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = supportingText.orEmpty(),
                style = typography.bodySmall.copy(fontSize = 12.sp),
                color = if (isError) {
                    if (isDark) Color(0xFFFF6961) else colors.danger
                } else {
                    colors.textSecondary
                },
                modifier = Modifier.weight(1f)
            )
            if (showCounter && maxLength != null) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "$textLength/$maxLength",
                    style = typography.labelSmall.copy(fontSize = 11.5.sp),
                    color = if (textLength >= maxLength) colors.warning else colors.textTertiary,
                    maxLines = 1
                )
            }
        }
    }
}
