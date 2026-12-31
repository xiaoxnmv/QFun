package me.yxp.qfun.ui.feature.config.overlays

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.yxp.qfun.conf.DrawerConfig
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.lists.SelectionRow
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCountPill
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.templates.ConfigSheetScaffold

private val DRAWER_OPTIONS: List<Pair<String, String>> = listOf(
    "d_album" to "相册",
    "d_favorite" to "收藏",
    "d_document" to "文件",
    "d_qqwallet" to "钱包",
    "d_vip_identity" to "会员中心",
    "d_decoration" to "个性装扮",
    "d_vip_card" to "免流量"
)

private val ALL_DRAWER_IDS: Set<String> = DRAWER_OPTIONS.map { it.first }.toSet()

@Composable
fun SettingMeDrawerConfigSheet(
    currentConfig: DrawerConfig,
    onSave: (DrawerConfig) -> Unit,
    onDismiss: () -> Unit
) {
    var hiddenIds by remember(currentConfig) { mutableStateOf(currentConfig.hiddenIds) }
    val selectedCount = hiddenIds.count { it in ALL_DRAWER_IDS }

    ConfigSheetScaffold(
        title = "侧边栏精简",
        onDismiss = onDismiss,
        onSave = { onSave(DrawerConfig(hiddenIds)) }
    ) {
        QFunSection(
            title = "勾选 = 隐藏该入口",
            footer = "修改后重启宿主生效",
            trailingHeader = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedCount > 0) {
                        QFunCompactButton(
                            text = "清空",
                            onClick = { hiddenIds = hiddenIds - ALL_DRAWER_IDS },
                            tone = QFunTone.Neutral
                        )
                    }
                    QFunCountPill(
                        text = "$selectedCount/${ALL_DRAWER_IDS.size}",
                        active = selectedCount > 0
                    )
                }
            }
        ) {
            DRAWER_OPTIONS.forEachIndexed { index, (id, label) ->
                if (index > 0) QFunDivider(startIndent = 16.dp)
                SelectionRow(
                    title = label,
                    subtitle = id,
                    isSelected = id in hiddenIds,
                    roleType = Role.Checkbox,
                    onClick = {
                        val next = hiddenIds.toMutableSet()
                        if (!next.remove(id)) next.add(id)
                        hiddenIds = next
                    }
                )
            }
        }
    }
}
