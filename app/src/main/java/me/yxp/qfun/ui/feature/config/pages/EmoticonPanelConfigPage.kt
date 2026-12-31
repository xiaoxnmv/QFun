package me.yxp.qfun.ui.feature.config.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import me.yxp.qfun.conf.EmoticonPanelConfig
import me.yxp.qfun.conf.EmoticonPanelPresets
import me.yxp.qfun.hook.purify.EmoticonPanelRules
import me.yxp.qfun.ui.designsystem.components.lists.InputRow
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.lists.SwitchRow
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCountPill
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.templates.ConfigPageScaffold
import me.yxp.qfun.ui.designsystem.theme.QFunTheme

@Composable
fun EmoticonPanelConfigPage(
    currentConfig: EmoticonPanelConfig,
    onSave: (EmoticonPanelConfig) -> Unit,
    onBack: () -> Unit
) {
    val colors = QFunTheme.colors
    var disabledKeys by remember(currentConfig) { mutableStateOf(currentConfig.disabledKeys) }
    var disabledKeywords by remember(currentConfig) { mutableStateOf(currentConfig.disabledKeywords) }
    var discoveredTabs by remember(currentConfig) { mutableStateOf(currentConfig.discoveredTabs) }
    var clearedDiscovered by remember(currentConfig) { mutableStateOf(false) }

    val parsedKeywords = remember(disabledKeywords) {
        EmoticonPanelRules.parseKeywords(disabledKeywords)
    }
    val totalRuleCount = disabledKeys.size + parsedKeywords.size
    val allMallDisabled = EmoticonPanelPresets.KEY_ALL_MALL_PACKAGES in disabledKeys
    val extraDiscovered = remember(discoveredTabs) {
        discoveredTabs
    }

    fun setDisabled(key: String, disabled: Boolean) {
        disabledKeys = if (disabled) disabledKeys + key else disabledKeys - key
    }

    fun buildConfig(): EmoticonPanelConfig {
        val mergedDiscovered = if (clearedDiscovered) {
            emptyList()
        } else {
            EmoticonPanelPresets.mergeDiscoveredTabs(currentConfig.discoveredTabs, discoveredTabs)
        }
        return EmoticonPanelConfig(
            disabledKeys = disabledKeys,
            disabledKeywords = disabledKeywords.trim(),
            discoveredTabs = mergedDiscovered
        )
    }

    ConfigPageScaffold(
        title = "表情面板底栏精简",
        saveText = "保存",
        onBack = onBack,
        onSave = { onSave(buildConfig()) }
    ) {
        EmoticonPanelPresets.GROUPS.forEachIndexed { groupIdx, (groupTitle, presets) ->
            QFunSection(
                title = if (groupIdx == 0) "$groupTitle（开关开启即禁用）" else groupTitle,
                trailingHeader = if (groupIdx == 0) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (totalRuleCount > 0) {
                                QFunCompactButton(
                                    text = "清空规则",
                                    onClick = {
                                        disabledKeys = emptySet()
                                        disabledKeywords = ""
                                    },
                                    tone = QFunTone.Neutral
                                )
                            }
                            QFunCountPill(
                                text = "$totalRuleCount",
                                active = totalRuleCount > 0
                            )
                        }
                    }
                } else {
                    null
                }
            ) {
                presets.forEachIndexed { idx, preset ->
                    if (idx > 0) QFunDivider(startIndent = 16.dp)
                    SwitchRow(
                        title = preset.title,
                        description = preset.subtitle,
                        checked = preset.key in disabledKeys,
                        onCheckedChange = { checked -> setDisabled(preset.key, checked) }
                    )
                }
            }
        }

        QFunSection(
            title = "运行时已发现标签",
            footer = "打开一次 QQ 聊天界面表情面板后会自动记录实际出现的所有标签（含商城表情包与新版未知标签），开启开关即可禁用对应项。",
            trailingHeader = if (extraDiscovered.isNotEmpty()) {
                {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        QFunCompactButton(
                            text = "清空记录",
                            onClick = {
                                discoveredTabs = emptyList()
                                clearedDiscovered = true
                            },
                            tone = QFunTone.Neutral
                        )
                        QFunCountPill(
                            text = "${extraDiscovered.size}",
                            active = extraDiscovered.any { it.key in disabledKeys }
                        )
                    }
                }
            } else {
                null
            }
        ) {
            if (extraDiscovered.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Text(
                        text = "尚未记录到宿主表情面板标签",
                        style = QFunTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "先在 QQ 中打开任意聊天的表情面板，返回此处即可勾选任意已出现标签。",
                        style = QFunTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            } else {
                extraDiscovered.forEachIndexed { idx, tab ->
                    if (idx > 0) QFunDivider(startIndent = 16.dp)
                    val isMallPkg = tab.key.startsWith("pkg:")
                    val extraNote = if (isMallPkg && allMallDisabled) " · 已被全部商城规则隐藏" else ""
                    SwitchRow(
                        title = tab.displayName,
                        description = "${tab.rawType} · ${tab.key}$extraNote",
                        checked = tab.key in disabledKeys,
                        onCheckedChange = { checked -> setDisabled(tab.key, checked) }
                    )
                }
            }
        }

        QFunSection(
            title = "自定义名称 / 关键词过滤",
            footer = buildString {
                if (parsedKeywords.isNotEmpty()) {
                    append("当前已解析 ${parsedKeywords.size} 个关键词：${parsedKeywords.joinToString("、")}。")
                    append('\n')
                }
                append("多个名称或关键词用英文或中文逗号隔开，忽略大小写包含匹配。防白屏兜底：若所有标签均被禁用，会自动保留 1 个可见标签；默认激活标签被禁用时自动回退到剩余可见的第一个标签。")
            }
        ) {
            InputRow(
                title = "禁用关键词",
                value = disabledKeywords,
                onValueChange = { disabledKeywords = it },
                placeholder = "例如：热搜, 互动表情, 斗图, 贴纸",
                singleLine = false
            )
        }
    }
}
