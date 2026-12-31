package me.yxp.qfun.ui.designsystem.components.lists

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.components.overlay.LocalInGlassOverlay
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCard
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunSwitch
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTextField
import me.yxp.qfun.ui.designsystem.glass.LocalIsGroupedCanvas
import me.yxp.qfun.ui.designsystem.theme.QFunHaptics
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunRowGleam

/**
 * Position of a lazily recycled row inside an iOS Inset Grouped section.
 */
enum class QFunGroupedPosition {
    Single,
    First,
    Middle,
    Last
}

fun groupedPositionOf(index: Int, count: Int): QFunGroupedPosition = when {
    count <= 1 -> QFunGroupedPosition.Single
    index == 0 -> QFunGroupedPosition.First
    index == count - 1 -> QFunGroupedPosition.Last
    else -> QFunGroupedPosition.Middle
}

@Composable
fun qfunGroupedRowShape(position: QFunGroupedPosition): Shape {
    val shapes = QFunTheme.shapes
    val r = shapes.cardCornerDp
    return when (position) {
        QFunGroupedPosition.Single -> shapes.card
        QFunGroupedPosition.First -> shapes.uneven(r, r, 0.dp, 0.dp)
        QFunGroupedPosition.Middle -> androidx.compose.ui.graphics.RectangleShape
        QFunGroupedPosition.Last -> shapes.uneven(0.dp, 0.dp, r, r)
    }
}

/**
 * Seamless zero-offscreen iOS Inset Grouped container for an individually recycled LazyColumn row.
 */
@Composable
fun QFunGroupedRowContainer(
    position: QFunGroupedPosition,
    modifier: Modifier = Modifier,
    showBottomDivider: Boolean = position == QFunGroupedPosition.First || position == QFunGroupedPosition.Middle,
    dividerStartIndent: Dp = 16.dp,
    content: @Composable () -> Unit
) {
    val colors = QFunTheme.colors
    val isGroupedCanvas = LocalIsGroupedCanvas.current
    val shape = qfunGroupedRowShape(position)
    val fillColor = when {
        isGroupedCanvas -> colors.surface
        colors.isDark -> colors.surface.copy(alpha = 0.84f)
        else -> colors.surface.copy(alpha = 0.90f)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fillColor)
    ) {
        content()
        if (showBottomDivider) {
            QFunDivider(startIndent = dividerStartIndent)
        }
    }
}

/**
 * Emits a seamless iOS Inset Grouped card whose rows are individually recycled in LazyColumn.
 */
fun <T> LazyListScope.iosGroupedItems(
    items: List<T>,
    key: (Int, T) -> Any,
    contentType: Any = "grouped_row",
    dividerStartIndent: Dp = 16.dp,
    itemContent: @Composable (index: Int, item: T, position: QFunGroupedPosition) -> Unit
) {
    val count = items.size
    itemsIndexed(
        items = items,
        key = key,
        contentType = { _, _ -> contentType }
    ) { index, item ->
        val position = groupedPositionOf(index, count)
        QFunGroupedRowContainer(
            position = position,
            dividerStartIndent = dividerStartIndent
        ) {
            itemContent(index, item, position)
        }
    }
}

/**
 * Authentic iOS Inset Grouped section header label.
 */
@Composable
fun QFunSectionHeader(
    title: String?,
    modifier: Modifier = Modifier,
    trailingHeader: (@Composable () -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val inOverlay = LocalInGlassOverlay.current
    val textHorizontalPadding = if (inOverlay) 4.dp else 16.dp

    if (!title.isNullOrEmpty() || trailingHeader != null) {
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(start = textHorizontalPadding, bottom = 6.dp, end = textHorizontalPadding),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!title.isNullOrEmpty()) {
                Text(
                    text = title,
                    style = typography.labelMedium.copy(
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Normal,
                        letterSpacing = 0.sp
                    ),
                    color = colors.textSecondary
                )
            } else {
                Spacer(modifier = Modifier.width(1.dp))
            }
            if (trailingHeader != null) {
                trailingHeader()
            }
        }
    }
}

/**
 * Authentic iOS Inset Grouped section footer note.
 */
@Composable
fun QFunSectionFooter(
    footer: String,
    modifier: Modifier = Modifier
) {
    val inOverlay = LocalInGlassOverlay.current
    val textHorizontalPadding = if (inOverlay) 4.dp else 16.dp
    Text(
        text = footer,
        style = QFunTheme.typography.bodySmall,
        color = QFunTheme.colors.textSecondary,
        modifier = modifier.padding(start = textHorizontalPadding, top = 6.dp, end = textHorizontalPadding)
    )
}

/**
 * Authentic iOS Inset Grouped section card with optional header/footer.
 */
@Composable
fun QFunSection(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    trailingHeader: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = QFunTheme.shapes.card
    Column(modifier = modifier.fillMaxWidth()) {
        QFunSectionHeader(title = title, trailingHeader = trailingHeader)
        QFunCard(
            modifier = Modifier.fillMaxWidth(),
            shape = shape
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(shape),
                content = content
            )
        }
        if (!footer.isNullOrEmpty()) {
            QFunSectionFooter(footer = footer)
        }
    }
}

@Composable
fun SettingRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leadingIcon: Painter? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    SettingRowContent(
        title = AnnotatedString(title),
        subtitle = subtitle?.let { AnnotatedString(it) },
        modifier = modifier,
        leadingIcon = leadingIcon,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        onClick = onClick,
        enabled = enabled
    )
}

@Composable
fun SettingRow(
    title: AnnotatedString,
    modifier: Modifier = Modifier,
    subtitle: AnnotatedString? = null,
    leadingIcon: Painter? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    trailingContent: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true
) {
    SettingRowContent(
        title = title,
        subtitle = subtitle,
        modifier = modifier,
        leadingIcon = leadingIcon,
        leadingContent = leadingContent,
        trailingContent = trailingContent,
        onClick = onClick,
        enabled = enabled
    )
}

@Composable
private fun SettingRowContent(
    title: AnnotatedString,
    subtitle: AnnotatedString?,
    modifier: Modifier,
    leadingIcon: Painter?,
    leadingContent: (@Composable () -> Unit)?,
    trailingContent: (@Composable () -> Unit)?,
    onClick: (() -> Unit)?,
    enabled: Boolean
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .then(
                if (onClick != null) {
                    Modifier
                        .qfunRowGleam(enabled = enabled)
                        .clickable(
                            enabled = enabled,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onClick
                        )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingContent != null) {
            leadingContent()
            Spacer(modifier = Modifier.width(14.dp))
        } else if (leadingIcon != null) {
            Icon(
                painter = leadingIcon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = colors.accent
            )
            Spacer(modifier = Modifier.width(14.dp))
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.titleSmall,
                color = colors.textPrimary
            )
            if (subtitle != null && subtitle.text.isNotEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        if (trailingContent != null) {
            Spacer(modifier = Modifier.width(12.dp))
            trailingContent()
        }
    }
}

@Composable
fun SwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: Painter? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true
) {
    val haptic = LocalHapticFeedback.current
    SettingRow(
        title = title,
        subtitle = description,
        leadingIcon = icon,
        leadingContent = leadingContent,
        modifier = modifier,
        enabled = enabled,
        onClick = {
            if (enabled) {
                QFunHaptics.tick(haptic)
                onCheckedChange(!checked)
            }
        },
        trailingContent = {
            QFunSwitch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    )
}

@Composable
fun ActionRow(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String? = null,
    valueText: String? = null,
    countBadge: String? = null,
    countActive: Boolean = false,
    icon: Painter? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    trailingContent: (@Composable () -> Unit)? = null
) {
    val colors = QFunTheme.colors
    SettingRow(
        title = title,
        subtitle = description,
        leadingIcon = icon,
        leadingContent = leadingContent,
        modifier = modifier,
        enabled = enabled,
        onClick = onClick,
        trailingContent = trailingContent ?: {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (!countBadge.isNullOrEmpty()) {
                    Text(
                        text = countBadge,
                        style = QFunTheme.typography.bodyMedium.copy(
                            fontWeight = if (countActive) FontWeight.Medium else FontWeight.Normal,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (countActive) colors.accentContent else colors.textSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else if (!valueText.isNullOrEmpty()) {
                    Text(
                        text = valueText,
                        style = QFunTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                ChevronRightIcon()
            }
        }
    )
}

/**
 * Authentic iOS Inset Grouped feature row with status badges, sliders config button,
 * vertical hairline divider, and green iOS UISwitch.
 */
@Composable
fun GroupedFeatureRow(
    title: AnnotatedString,
    subtitle: AnnotatedString?,
    isChecked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    isAvailable: Boolean = true,
    isNeedRestart: Boolean = false,
    isConfigurable: Boolean = false,
    onConfigClick: (() -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val haptic = LocalHapticFeedback.current
    val alpha by animateFloatAsState(
        targetValue = if (isAvailable) 1f else 0.45f,
        animationSpec = QFunMotion.fastTween(),
        label = "featureRowAlpha"
    )

    val clickableConfig = isAvailable && isConfigurable && onConfigClick != null

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(
                if (!isConfigurable && isAvailable) {
                    Modifier
                        .qfunRowGleam(enabled = true)
                        .clickable(
                            enabled = true,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                QFunHaptics.tick(haptic)
                                onCheckedChange(!isChecked)
                            }
                        )
                } else {
                    Modifier
                }
            ),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (isConfigurable) {
                        Modifier
                            .qfunRowGleam(enabled = isAvailable)
                            .clickable(
                                enabled = isAvailable,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    if (clickableConfig) {
                                        onConfigClick()
                                    } else {
                                        QFunHaptics.tick(haptic)
                                        onCheckedChange(!isChecked)
                                    }
                                }
                            )
                    } else {
                        Modifier
                    }
                )
                .padding(start = 16.dp, top = 11.dp, bottom = 11.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = title,
                        style = typography.titleSmall.copy(
                            fontWeight = if (isChecked && isAvailable) FontWeight.Medium else FontWeight.Normal
                        ),
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .alpha(alpha)
                    )
                    if (!isAvailable) {
                        FeatureStatusBadge(
                            iconRes = R.drawable.ic_logo_unchecked,
                            label = "不可用",
                            tint = if (colors.isDark) Color(0xFFFF6961) else Color(0xFFD93025),
                            container = if (colors.isDark) Color(0x2EFF453A) else Color(0x16FF3B30)
                        )
                    } else if (isNeedRestart) {
                        FeatureStatusBadge(
                            iconRes = R.drawable.ic_dex_refresh,
                            label = "需重启",
                            tint = if (colors.isDark) Color(0xFFFFB340) else Color(0xFFC25E00),
                            container = if (colors.isDark) Color(0x2EFF9F0A) else Color(0x18FF9500)
                        )
                    }
                }
                if (subtitle != null && subtitle.text.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.alpha(alpha)
                    )
                }
            }

            if (isConfigurable) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .alpha(alpha)
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(colors.accent.copy(alpha = if (colors.isDark) 0.20f else 0.10f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_sliders),
                        contentDescription = "配置",
                        modifier = Modifier.size(15.dp),
                        tint = if (!isAvailable) colors.textTertiary else colors.accentContent
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .alpha(alpha)
                        .width(0.5.dp)
                        .height(20.dp)
                        .background(colors.divider)
                )
            }
        }

        Box(
            modifier = Modifier
                .alpha(alpha)
                .padding(start = 4.dp, end = 16.dp, top = 9.dp, bottom = 9.dp),
            contentAlignment = Alignment.Center
        ) {
            QFunSwitch(
                checked = isChecked,
                onCheckedChange = { if (isAvailable) onCheckedChange(it) },
                enabled = isAvailable
            )
        }
    }
}

@Composable
private fun FeatureStatusBadge(
    @DrawableRes iconRes: Int,
    label: String,
    tint: Color,
    container: Color
) {
    val shape = QFunTheme.shapes.scaled(5.dp)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(container)
            .padding(horizontal = 5.dp, vertical = 1.5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(10.dp)
        )
        Text(
            text = label,
            color = tint,
            fontSize = 10.5.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@Composable
fun SelectionRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    roleType: Role = Role.RadioButton,
    subtitleContent: (@Composable () -> Unit)? = null
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val haptic = LocalHapticFeedback.current
    val circleFill by animateColorAsState(
        targetValue = if (isSelected) colors.accent else Color.Transparent,
        animationSpec = QFunMotion.fastTween(),
        label = "selectionCircleFill"
    )
    val circleBorder by animateColorAsState(
        targetValue = if (isSelected) colors.accent else colors.textTertiary.copy(alpha = 0.55f),
        animationSpec = QFunMotion.fastTween(),
        label = "selectionCircleBorder"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .semantics {
                role = roleType
                selected = isSelected
            }
            .qfunRowGleam(enabled = true)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {
                    QFunHaptics.tick(haptic)
                    onClick()
                }
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = typography.titleSmall.copy(
                    fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                ),
                color = colors.textPrimary
            )
            if (subtitleContent != null) {
                Spacer(modifier = Modifier.height(4.dp))
                subtitleContent()
            } else if (!subtitle.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))
        if (roleType == Role.RadioButton) {
            if (isSelected) {
                CheckmarkIcon(tint = colors.accentContent, modifier = Modifier.size(16.dp))
            } else {
                Spacer(modifier = Modifier.size(16.dp))
            }
        } else {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(circleFill)
                    .border(1.4.dp, circleBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    CheckmarkIcon(tint = Color.White, modifier = Modifier.size(12.dp))
                }
            }
        }
    }
}

@Composable
fun InputRow(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    supportingText: String? = null,
    isError: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    onDone: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        QFunTextField(
            value = value,
            onValueChange = onValueChange,
            label = title,
            hint = placeholder,
            supportingText = supportingText,
            isError = isError,
            singleLine = singleLine,
            keyboardType = keyboardType,
            imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default,
            onImeAction = onDone
        )
    }
}

@Composable
fun ChevronRightIcon(
    tint: Color? = null,
    modifier: Modifier = Modifier
) {
    val isDark = QFunTheme.colors.isDark
    val resolvedTint = tint ?: if (isDark) Color(0xFF636366) else Color(0xFFC7C7CC)
    Icon(
        painter = painterResource(R.drawable.ic_chevron_right),
        contentDescription = null,
        tint = resolvedTint,
        modifier = modifier.size(13.dp)
    )
}

@Composable
fun CheckmarkIcon(
    tint: Color = QFunTheme.colors.accent,
    modifier: Modifier = Modifier
) {
    Icon(
        painter = painterResource(R.drawable.ic_check),
        contentDescription = null,
        tint = tint,
        modifier = modifier.size(14.dp)
    )
}
