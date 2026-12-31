package me.yxp.qfun.ui.feature.hostui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import me.yxp.qfun.ui.designsystem.components.overlay.QFunSheetSurface
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.theme.QFunTheme
import me.yxp.qfun.ui.designsystem.theme.qfunRowGleam
import me.yxp.qfun.ui.designsystem.theme.qfunSpatialPress
import me.yxp.qfun.ui.host.HostUiBridge
import me.yxp.qfun.ui.host.TroopManagementParams

@Immutable
private data class TroopActionButton(
    val label: String,
    val color: Color,
    val bgColor: Color,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
internal fun TroopManagementSheetContent(
    activity: Activity,
    params: TroopManagementParams,
    onDismiss: () -> Unit
) {
    val colors = QFunTheme.colors
    val typography = QFunTheme.typography
    val context = LocalContext.current
    val accentText = colors.accentContent
    val successText = if (colors.isDark) Color(0xFF4CE074) else Color(0xFF1F8F3D)
    val dangerText = if (colors.isDark) Color(0xFFFF6961) else colors.danger
    val headerFill = if (colors.isDark) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)
    val headerBorder = if (colors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)

    fun invokeAndClose(action: () -> Unit) {
        onDismiss()
        action()
    }

    val memberActions = remember(activity, params, accentText, colors.accentContainer, onDismiss) {
        listOf(
            TroopActionButton("撤回消息", accentText, colors.accentContainer) {
                invokeAndClose(params.onRecall)
            },
            TroopActionButton("设置禁言", accentText, colors.accentContainer) {
                HostUiBridge.showMuteDurationInput(context = activity) { seconds ->
                    invokeAndClose { params.onSetMute(seconds) }
                }
            },
            TroopActionButton("解除禁言", accentText, colors.accentContainer) {
                invokeAndClose(params.onCancelMute)
            },
            TroopActionButton("改群昵称", accentText, colors.accentContainer) {
                HostUiBridge.showTextInput(
                    context = activity,
                    title = "设置群昵称",
                    label = "群昵称",
                    hint = "请输入群昵称",
                    initialValue = params.memberNick
                ) { card ->
                    invokeAndClose { params.onSetCard(card) }
                }
            }
        )
    }

    val ownerActions = remember(activity, params, accentText, successText, colors.textSecondary, headerFill, onDismiss) {
        listOf(
            TroopActionButton("设置头衔", accentText, headerFill, enabled = params.isOwner) {
                HostUiBridge.showTextInput(
                    context = activity,
                    title = "设置头衔",
                    label = "专属头衔",
                    hint = "请输入头衔"
                ) { title ->
                    invokeAndClose { params.onSetTitle(title) }
                }
            },
            TroopActionButton("设置管理", successText, headerFill, enabled = params.isOwner) {
                invokeAndClose(params.onSetAdmin)
            },
            TroopActionButton("取消管理", colors.textSecondary, headerFill, enabled = params.isOwner) {
                invokeAndClose(params.onCancelAdmin)
            }
        )
    }

    val dangerActions = remember(params, dangerText, successText, colors.dangerContainer, colors.successContainer, onDismiss) {
        listOf(
            TroopActionButton("踢出此人", dangerText, colors.dangerContainer) {
                invokeAndClose(params.onKick)
            },
            TroopActionButton("黑踢此人", dangerText, colors.dangerContainer) {
                invokeAndClose(params.onKickBlock)
            },
            TroopActionButton("全体禁言", dangerText, colors.dangerContainer) {
                invokeAndClose(params.onMuteAll)
            },
            TroopActionButton("全体解禁", successText, colors.successContainer) {
                invokeAndClose(params.onUnmuteAll)
            }
        )
    }

    QFunSheetSurface(title = "群成员管理") {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(QFunTheme.shapes.card)
                .background(headerFill)
                .border(0.5.dp, headerBorder, QFunTheme.shapes.card)
                .qfunRowGleam()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = { copyText(context, params.memberUin, "已复制 QQ 号") }
                )
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(
                    text = params.memberNick.ifEmpty { params.memberUin },
                    style = typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "QQ ${params.memberUin}",
                    style = typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.textSecondary,
                    maxLines = 1
                )
            }
            QFunCompactButton(
                text = "主页",
                onClick = { invokeAndClose(params.onEnterProfile) },
                tone = QFunTone.Accent
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        ActionButtonGrid(items = memberActions, columns = 2)
        Spacer(modifier = Modifier.height(10.dp))
        ActionButtonGrid(items = ownerActions, columns = 3)
        Spacer(modifier = Modifier.height(14.dp))
        QFunDivider()
        Spacer(modifier = Modifier.height(14.dp))
        ActionButtonGrid(items = dangerActions, columns = 2)
    }
}

@Composable
private fun ActionButtonGrid(
    items: List<TroopActionButton>,
    columns: Int
) {
    val shape = QFunTheme.shapes.button
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowItems.forEach { item ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .alpha(if (item.enabled) 1f else 0.36f)
                            .qfunSpatialPress(enabled = item.enabled, pressedScale = 0.96f, shape = shape)
                            .clip(shape)
                            .background(item.bgColor)
                            .clickable(
                                enabled = item.enabled,
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = item.onClick
                            )
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = item.label,
                            style = QFunTheme.typography.labelLarge,
                            color = item.color,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

private fun copyText(context: Context, text: String, toastMessage: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("QFun", text))
    Toast.makeText(context, toastMessage, Toast.LENGTH_SHORT).show()
}
