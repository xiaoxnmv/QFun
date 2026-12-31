package me.yxp.qfun.conf

import kotlinx.serialization.Serializable

/**
 * Runtime snapshot of a tab observed in QQ's emoticon panel bottom bar.
 * Pure Kotlin model with zero Compose or Android UI dependencies.
 */
@Serializable
data class DiscoveredEmoticonTab(
    val key: String,
    val displayName: String,
    val rawType: String,
    val epId: String = "",
    val source: String = SOURCE_LEGACY
) {
    companion object {
        const val SOURCE_LEGACY = "legacy"
        const val SOURCE_ES = "es"
        const val SOURCE_BOTH = "both"
    }
}

/**
 * Configuration for [me.yxp.qfun.hook.purify.EmoticonPanelCustom].
 * Pure Kotlin data model with zero Compose or Android UI dependencies.
 * All fields keep safe defaults to preserve backwards compatibility.
 */
@Serializable
data class EmoticonPanelConfig(
    val disabledKeys: Set<String> = emptySet(),
    val disabledKeywords: String = "",
    val discoveredTabs: List<DiscoveredEmoticonTab> = emptyList()
)

/**
 * Metadata describing a built-in common emoticon panel tab option.
 */
data class EmoticonTabPreset(
    val key: String,
    val title: String,
    val subtitle: String,
    val aliases: List<String> = emptyList()
)

/**
 * Shared canonical keys and grouped presets for both legacy EmoticonMainPanel
 * and QQ 9.5.5+ ES emoticon panel.
 */
object EmoticonPanelPresets {

    const val KEY_SEARCH = "official:search"
    const val KEY_YELLOW_FACE = "official:yellow_face"
    const val KEY_SUPER_EMOJI = "official:super_emoji"
    const val KEY_MAGIC = "official:magic"
    const val KEY_FAVORITE = "official:favorite"
    const val KEY_HOT_PIC = "official:hot_pic"
    const val KEY_RECOMMEND = "official:recommend"
    const val KEY_MALL_ENTRY = "official:mall_entry"
    const val KEY_ALL_MALL_PACKAGES = "group:mall_packages"
    const val KEY_CAMERA = "official:camera"
    const val KEY_AI_EMOJI = "official:ai_emoji"
    const val KEY_ZPLAN = "official:zplan"
    const val KEY_CMSHOW = "official:cmshow"
    const val KEY_QQSHOW_AVATAR = "official:qqshow_avatar"
    const val KEY_SETTING_ENTRY = "official:setting_entry"

    const val MAX_DISCOVERED_TABS = 200

    val GROUPS: List<Pair<String, List<EmoticonTabPreset>>> = listOf(
        "核心入口与黄脸" to listOf(
            EmoticonTabPreset(
                key = KEY_SEARCH,
                title = "表情搜索 / 热搜入口",
                subtitle = "底栏放大镜搜索与热搜入口",
                aliases = listOf("搜索", "表情搜索", "热搜", "放大镜")
            ),
            EmoticonTabPreset(
                key = KEY_YELLOW_FACE,
                title = "QQ 黄脸表情",
                subtitle = "系统 / 经典小黄脸与基础表情",
                aliases = listOf("黄脸", "经典表情", "小黄脸", "系统表情", "emoji")
            ),
            EmoticonTabPreset(
                key = KEY_FAVORITE,
                title = "收藏表情",
                subtitle = "红心收藏夹表情面板",
                aliases = listOf("收藏", "红心", "收藏表情")
            )
        ),
        "互动 / 超级 / 魔法表情" to listOf(
            EmoticonTabPreset(
                key = KEY_SUPER_EMOJI,
                title = "超级表情 / 互动表情",
                subtitle = "超级表情与动态互动表情（AniSticker）",
                aliases = listOf("超级表情", "互动表情", "互动", "anisticker")
            ),
            EmoticonTabPreset(
                key = KEY_MAGIC,
                title = "魔法表情",
                subtitle = "魔法 / 互动特效表情面板",
                aliases = listOf("魔法表情", "魔法", "互动表情")
            ),
            EmoticonTabPreset(
                key = KEY_CMSHOW,
                title = "厘米秀表情",
                subtitle = "厘米秀动作表情面板",
                aliases = listOf("厘米秀")
            ),
            EmoticonTabPreset(
                key = KEY_ZPLAN,
                title = "超级 QQ 秀 / ZPlan",
                subtitle = "ZPlan 虚拟形象动作表情",
                aliases = listOf("zplan", "超级qq秀", "虚拟形象", "厘米秀")
            ),
            EmoticonTabPreset(
                key = KEY_QQSHOW_AVATAR,
                title = "AI 虚拟形象表情",
                subtitle = "虚拟形象 / AI 形象动作表情",
                aliases = listOf("虚拟形象", "qq秀", "ai形象")
            )
        ),
        "商城 / 动图 / AI 与其他" to listOf(
            EmoticonTabPreset(
                key = KEY_HOT_PIC,
                title = "动图 / 斗图 / 热图",
                subtitle = "热图面板、动图与斗图推荐",
                aliases = listOf("热图", "动图", "斗图", "贴纸")
            ),
            EmoticonTabPreset(
                key = KEY_RECOMMEND,
                title = "推荐表情",
                subtitle = "表情推荐页（新版 QQ 可能已默认隐藏）",
                aliases = listOf("推荐", "推荐表情")
            ),
            EmoticonTabPreset(
                key = KEY_AI_EMOJI,
                title = "AI 表情",
                subtitle = "AI 生成表情面板",
                aliases = listOf("ai", "ai表情", "aigc")
            ),
            EmoticonTabPreset(
                key = KEY_CAMERA,
                title = "自拍 / 相机表情",
                subtitle = "自拍与相机表情面板",
                aliases = listOf("自拍", "相机", "自拍表情")
            ),
            EmoticonTabPreset(
                key = KEY_MALL_ENTRY,
                title = "表情商城入口",
                subtitle = "底栏商城「+」号入口",
                aliases = listOf("商城入口", "表情商城", "商城")
            ),
            EmoticonTabPreset(
                key = KEY_ALL_MALL_PACKAGES,
                title = "所有商城表情包 / 贴纸",
                subtitle = "一键隐藏全部已下载的大/小商城表情包与贴纸",
                aliases = listOf("商城表情包", "表情包", "贴纸")
            ),
            EmoticonTabPreset(
                key = KEY_SETTING_ENTRY,
                title = "表情管理设置入口",
                subtitle = "底栏表情管理齿轮入口",
                aliases = listOf("设置入口", "表情管理", "表情设置")
            )
        )
    )

    val ALL_PRESETS: List<EmoticonTabPreset> = GROUPS.flatMap { it.second }

    val PRESET_BY_KEY: Map<String, EmoticonTabPreset> = ALL_PRESETS.associateBy { it.key }

    val ALL_PRESET_KEYS: Set<String> = PRESET_BY_KEY.keys

    fun mergeDiscoveredTabs(
        primary: List<DiscoveredEmoticonTab>,
        secondary: List<DiscoveredEmoticonTab>
    ): List<DiscoveredEmoticonTab> {
        if (secondary.isEmpty()) return primary.take(MAX_DISCOVERED_TABS)
        val merged = LinkedHashMap<String, DiscoveredEmoticonTab>(primary.size + secondary.size)
        primary.forEach { merged[it.key] = it }
        secondary.forEach { incoming ->
            val current = merged[incoming.key]
            if (current == null) {
                merged[incoming.key] = incoming
            } else {
                val bestName = when {
                    current.displayName.isBlank() || current.displayName == current.key -> incoming.displayName
                    incoming.displayName.isNotBlank() &&
                        !incoming.displayName.startsWith("type=") &&
                        current.displayName.startsWith("type=") -> incoming.displayName
                    else -> current.displayName
                }
                val bestSource = if (current.source != incoming.source) {
                    DiscoveredEmoticonTab.SOURCE_BOTH
                } else {
                    current.source
                }
                val bestRawType = if (current.rawType.contains(incoming.rawType)) {
                    current.rawType
                } else if (bestSource == DiscoveredEmoticonTab.SOURCE_BOTH) {
                    "${current.rawType} / ${incoming.rawType}"
                } else {
                    current.rawType.ifBlank { incoming.rawType }
                }
                val bestEpId = current.epId.ifBlank { incoming.epId }
                merged[incoming.key] = current.copy(
                    displayName = bestName,
                    rawType = bestRawType,
                    epId = bestEpId,
                    source = bestSource
                )
            }
        }
        return merged.values.toList().take(MAX_DISCOVERED_TABS)
    }
}
