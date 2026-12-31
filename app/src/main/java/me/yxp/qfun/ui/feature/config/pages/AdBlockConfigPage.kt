package me.yxp.qfun.ui.feature.config.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import me.yxp.qfun.conf.AdConfig
import me.yxp.qfun.ui.designsystem.components.lists.QFunSection
import me.yxp.qfun.ui.designsystem.components.lists.SelectionRow
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCompactButton
import me.yxp.qfun.ui.designsystem.components.primitives.QFunCountPill
import me.yxp.qfun.ui.designsystem.components.primitives.QFunDivider
import me.yxp.qfun.ui.designsystem.components.primitives.QFunTone
import me.yxp.qfun.ui.designsystem.components.templates.ConfigPageScaffold

@Immutable
private data class AdSlotOption(
    val key: String,
    val title: String,
    val desc: String
)

private val AD_SLOT_GROUPS: List<Pair<String, List<AdSlotOption>>> = listOf(
    "信息流与动态" to listOf(
        AdSlotOption(
            AdConfig.QZONE_FEED,
            "QQ空间信息流广告",
            "空间/好友动态/空友爱看里插入的广告条目（新旧两套信息流都覆盖）"
        ),
        AdSlotOption(
            AdConfig.QZONE_RECOMMEND_AD,
            "空友爱看推荐流广告",
            "「空友爱看」推荐流自己拉取的预加载广告（独立链路，与其他广告位互不影响）"
        ),
        AdSlotOption(
            AdConfig.LEBA_SHOPPING,
            "动态购物红点广告",
            "动态页购物入口的广告红点"
        )
    ),
    "通用广告与加载" to listOf(
        AdSlotOption(
            AdConfig.GDT_NATIVE,
            "原生广告（GDT 总闸）",
            "拦截广告请求，其他页面里的信息流广告一并受影响"
        ),
        AdSlotOption(
            AdConfig.GDT_BANNER,
            "横幅广告",
            "各处横幅广告位"
        ),
        AdSlotOption(
            AdConfig.LOADING_AD,
            "开屏 / 加载页广告",
            "启动与加载时展示的广告"
        ),
        AdSlotOption(
            AdConfig.GDT_PRELOAD,
            "广告预加载",
            "提前拉取并缓存广告，关掉可减少广告相关流量"
        )
    )
)

private val ALL_AD_KEYS: Set<String> = AD_SLOT_GROUPS
    .flatMap { (_, slots) -> slots.map(AdSlotOption::key) }
    .toSet()

@Composable
fun AdBlockConfigPage(
    currentConfig: AdConfig,
    onSave: (AdConfig) -> Unit,
    onBack: () -> Unit
) {
    var blocked by remember(currentConfig) { mutableStateOf(currentConfig.blocked) }
    val selectedCount = blocked.count { it in ALL_AD_KEYS }

    fun toggle(key: String) {
        val next = blocked.toMutableSet()
        if (!next.remove(key)) next.add(key)
        blocked = next
    }

    ConfigPageScaffold(
        title = "广告净化",
        onBack = onBack,
        onSave = { onSave(AdConfig(blocked)) }
    ) {
        AD_SLOT_GROUPS.forEachIndexed { groupIndex, (groupTitle, slots) ->
            QFunSection(
                title = groupTitle,
                footer = if (groupIndex == AD_SLOT_GROUPS.lastIndex) {
                    "勾选即屏蔽对应位置的广告，修改后重启宿主生效"
                } else {
                    null
                },
                trailingHeader = if (groupIndex == 0) {
                    {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QFunCompactButton(
                                text = if (selectedCount == ALL_AD_KEYS.size) "清空" else "全选",
                                onClick = {
                                    blocked = if (selectedCount == ALL_AD_KEYS.size) {
                                        blocked - ALL_AD_KEYS
                                    } else {
                                        blocked + ALL_AD_KEYS
                                    }
                                },
                                tone = QFunTone.Neutral
                            )
                            QFunCountPill(
                                text = "$selectedCount/${ALL_AD_KEYS.size}",
                                active = selectedCount > 0
                            )
                        }
                    }
                } else {
                    null
                }
            ) {
                slots.forEachIndexed { index, slot ->
                    if (index > 0) QFunDivider(startIndent = 16.dp)
                    SelectionRow(
                        title = slot.title,
                        subtitle = slot.desc,
                        isSelected = slot.key in blocked,
                        roleType = Role.Checkbox,
                        onClick = { toggle(slot.key) }
                    )
                }
            }
        }
    }
}
