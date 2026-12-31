package me.yxp.qfun.ui.feature.config.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.yxp.qfun.conf.MenuConfig
import me.yxp.qfun.ui.designsystem.components.lists.InputRow
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.primitives.QFunChip
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCountPill
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.templates.ConfigPageScaffold

private val MENU_GROUPS: List<Pair<String, List<String>>> = listOf(
    "基础消息" to listOf(
        "复制", "复制文本", "引用", "转发", "转发文本", "收藏", "删除", "撤回",
        "多选", "部分选中", "全选", "收起文字", "编辑", "设为精华", "提醒",
        "设为待办", "群待办", "消息信息", "跳转到来源", "区域选择"
    ),
    "媒体与工具" to listOf(
        "保存", "截图", "转群相册", "存微云", "发给电脑", "翻译", "朗读",
        "转文字", "听筒播放", "静音播放", "原速", "倍速播放",
        "添加表情", "存表情", "表情", "相关表情",
        "搜索复制文本", "联网搜索复制", "联网搜索收藏", "联网搜索转发", "联网搜索选词", "联网搜索问Q宝"
    ),
    "AI 与互动" to listOf(
        "问小Q", "问Q宝", "由元宝提供", "冒泡泡", "发QQ秀", "做同款",
        "+1", "复读", "跟读", "跟拍", "接龙", "跳转装扮",
        "点赞", "点踩", "举报", "调试"
    )
)

@Composable
fun MessageMenuConfigPage(
    currentConfig: MenuConfig,
    onSave: (MenuConfig) -> Unit,
    onBack: () -> Unit
) {
    var hiddenNames by remember(currentConfig) { mutableStateOf(currentConfig.hiddenNames) }
    var hiddenKeys by remember(currentConfig) { mutableStateOf(currentConfig.hiddenKeys) }
    val selectedTokens = remember(hiddenNames) {
        hiddenNames.split(',').map(String::trim).filter(String::isNotEmpty).toSet()
    }
    val totalSelected = selectedTokens.size + hiddenKeys.size

    fun toggleName(name: String) {
        val list = hiddenNames.split(',').map(String::trim).filter(String::isNotEmpty).toMutableList()
        if (name in list) list.removeAll { it == name } else list.add(name)
        hiddenNames = list.joinToString(",")
    }

    ConfigPageScaffold(
        title = "长按菜单精简",
        onBack = onBack,
        onSave = { onSave(MenuConfig(hiddenNames = hiddenNames, hiddenKeys = hiddenKeys)) }
    ) {
        MENU_GROUPS.forEachIndexed { groupIdx, (groupTitle, names) ->
            QFunSection(
                title = groupTitle,
                trailingHeader = if (groupIdx == 0) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (totalSelected > 0) {
                                QFunCompactButton(
                                    text = "清空",
                                    onClick = {
                                        hiddenNames = ""
                                        hiddenKeys = emptySet()
                                    },
                                    tone = QFunTone.Neutral
                                )
                            }
                            QFunCountPill(
                                text = "$totalSelected",
                                active = totalSelected > 0
                            )
                        }
                    }
                } else {
                    null
                }
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    names.forEach { name ->
                        QFunChip(
                            text = name,
                            selected = name in selectedTokens,
                            onClick = { toggleName(name) }
                        )
                    }
                }
            }
        }

        if (hiddenKeys.isNotEmpty()) {
            QFunSection(
                title = "按标识隐藏（兼容旧规则）",
                footer = "点击已保留的旧版 MenuItem 标识可移除",
                trailingHeader = {
                    QFunCompactButton(
                        text = "清空标识",
                        onClick = { hiddenKeys = emptySet() },
                        tone = QFunTone.Neutral
                    )
                }
            ) {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    hiddenKeys.sorted().forEach { key ->
                        QFunChip(
                            text = key,
                            selected = true,
                            onClick = { hiddenKeys = hiddenKeys - key }
                        )
                    }
                }
            }
        }

        QFunSection(
            title = "自定义规则",
            footer = "多个名称用英文逗号分隔，模块自身添加的功能不受影响"
        ) {
            InputRow(
                title = "按钮名称",
                value = hiddenNames,
                onValueChange = { hiddenNames = it },
                placeholder = "转发,收藏,撤回",
                singleLine = false
            )
        }
    }
}
