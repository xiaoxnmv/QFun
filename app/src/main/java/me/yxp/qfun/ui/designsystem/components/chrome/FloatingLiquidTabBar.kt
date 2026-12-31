package me.yxp.qfun.ui.designsystem.components.chrome

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.catalog.components.LiquidBottomTab
import com.kyant.backdrop.catalog.components.LiquidBottomTabs
import me.yxp.qfun.R
import me.yxp.qfun.ui.designsystem.glass.GlassCapability
import me.yxp.qfun.ui.designsystem.glass.LocalQFunBackdrop
import me.yxp.qfun.ui.designsystem.theme.QFunMotion
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress
import kotlin.math.roundToInt

/**
 * Floating iOS capsule tab switcher:
 * - Zero offscreen overhead by default with spring-damped sliding indicator pill.
 * - Preserves the kyant0 [LiquidBottomTabs] branch when an explicit Layer 2 [backdrop] is provided.
 */
@Composable
fun FloatingLiquidTabBar(
    options: List<String>,
    selectedIndex: Int,
    onOptionSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    backdrop: Backdrop? = LocalQFunBackdrop.current
) {
    if (options.isEmpty()) return
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val isDark = colors.isDark
    val supportsLiquidTabs = GlassCapability.current.usesOpticalRefraction
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)

    Box(
        modifier = modifier.width(236.dp),
        contentAlignment = Alignment.Center
    ) {
        if (backdrop != null && supportsLiquidTabs) {
            LiquidBottomTabs(
                selectedTabIndex = { safeIndex },
                onTabSelected = onOptionSelected,
                backdrop = backdrop,
                tabsCount = options.size.coerceAtLeast(1),
                isDarkTheme = isDark
            ) {
                options.forEachIndexed { index, title ->
                    LiquidBottomTab(
                        onClick = { onOptionSelected(index) },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Text(
                            text = title,
                            style = typography.labelLarge,
                            color = colors.textPrimary.copy(alpha = 0.88f)
                        )
                    }
                }
            }
        } else {
            val capsuleShape = QFunTheme.shapes.pill
            val barFill = if (isDark) Color(0xE81C1C1E) else Color(0xF0FFFFFF)
            val barBorder = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
            val pillFill = if (isDark) Color.White.copy(alpha = 0.14f) else colors.accent.copy(alpha = 0.11f)
            val density = LocalDensity.current
            val indicatorPos = remember { Animatable(safeIndex.toFloat()) }

            LaunchedEffect(safeIndex, options.size) {
                val target = safeIndex.toFloat()
                if (indicatorPos.value != target) {
                    if (QFunMotion.durationScale <= 0f) {
                        indicatorPos.snapTo(target)
                    } else {
                        indicatorPos.animateTo(
                            targetValue = target,
                            animationSpec = spring(dampingRatio = 0.84f, stiffness = 460f)
                        )
                    }
                }
            }

            BoxWithConstraints(
                modifier = Modifier
                    .width(236.dp)
                    .height(50.dp)
                    .shadow(
                        elevation = if (isDark) 12.dp else 10.dp,
                        shape = capsuleShape,
                        ambientColor = Color.Black.copy(alpha = if (isDark) 0.30f else 0.10f),
                        spotColor = Color.Black.copy(alpha = if (isDark) 0.34f else 0.12f)
                    )
                    .clip(capsuleShape)
                    .background(barFill)
                    .border(0.5.dp, barBorder, capsuleShape)
                    .padding(4.dp)
            ) {
                val tabWidth = maxWidth / options.size
                val tabWidthPx = with(density) { tabWidth.toPx() }

                Box(
                    modifier = Modifier
                        .offset { IntOffset((indicatorPos.value * tabWidthPx).roundToInt(), 0) }
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(capsuleShape)
                        .background(pillFill)
                )

                Row(modifier = Modifier.fillMaxSize()) {
                    options.forEachIndexed { index, title ->
                        val selected = index == safeIndex
                        val textColor by animateColorAsState(
                            targetValue = if (selected) colors.accentContent else colors.textSecondary,
                            animationSpec = QFunMotion.fastTween(),
                            label = "iosTabText"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(capsuleShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onOptionSelected(index) }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = title,
                                style = typography.labelLarge.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = textColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ScrollToTopFab(
    visible: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = QFunTheme.colors
    val isDark = colors.isDark
    val fill = if (isDark) Color(0xE82C2C2E) else Color(0xF0FFFFFF)
    val border = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(QFunMotion.standardTween()) + scaleIn(
            initialScale = 0.85f,
            animationSpec = QFunMotion.iosSpring(dampingRatio = 0.80f, stiffness = 460f)
        ),
        exit = fadeOut(QFunMotion.fastTween()) + scaleOut(
            targetScale = 0.85f,
            animationSpec = QFunMotion.fastTween()
        ),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .qfunSpatialPress(enabled = true, pressedScale = 0.90f, shape = CircleShape)
                .shadow(
                    elevation = 8.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = if (isDark) 0.28f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (isDark) 0.32f else 0.12f)
                )
                .clip(CircleShape)
                .background(fill)
                .border(0.5.dp, border, CircleShape)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onClick
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_up),
                contentDescription = "回到顶部",
                modifier = Modifier.size(19.dp),
                tint = colors.accentContent
            )
        }
    }
}
