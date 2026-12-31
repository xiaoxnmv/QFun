package me.yxp.qfun.hook.purify

import me.yxp.qfun.annotation.HookCategory
import me.yxp.qfun.annotation.HookItemAnnotation
import me.yxp.qfun.conf.DiscoveredEmoticonTab
import me.yxp.qfun.conf.EmoticonPanelConfig
import me.yxp.qfun.conf.EmoticonPanelPresets
import me.yxp.qfun.hook.base.BaseClickableHookItem
import me.yxp.qfun.hook.base.ConfigPresentation
import me.yxp.qfun.utils.dexkit.DexKitTask
import me.yxp.qfun.utils.hook.hookAfter
import me.yxp.qfun.utils.hook.hookBefore
import me.yxp.qfun.utils.log.LogUtils
import me.yxp.qfun.utils.qq.HostInfo
import me.yxp.qfun.utils.reflect.ClassUtils
import org.luckypray.dexkit.DexKitBridge
import java.lang.reflect.Constructor
import java.lang.reflect.Field
import java.lang.reflect.Method
import java.lang.reflect.Modifier
import java.util.Collections

/**
 * Pure Kotlin descriptor representing a single emoticon bottom-bar tab
 * across both legacy EmoticonMainPanel and QQ 9.5.5+ ES emoticon panel.
 */
data class EmoticonTabDescriptor(
    val key: String,
    val displayName: String,
    val rawType: String,
    val epId: String = "",
    val source: String = DiscoveredEmoticonTab.SOURCE_LEGACY,
    val isMallPackage: Boolean = false,
    val isSearchEntry: Boolean = false,
    val aliases: List<String> = emptyList()
) {
    fun toDiscovered(): DiscoveredEmoticonTab = DiscoveredEmoticonTab(
        key = key,
        displayName = displayName.ifBlank { rawType },
        rawType = rawType,
        epId = epId,
        source = source
    )
}

/**
 * Parsed metadata from QQ 9.5.5+ ES panel tab item `toString()`.
 */
data class ParsedEsTabItem(
    val tabType: Long,
    val kind: Int,
    val name: String,
    val marketPackKind: Int?
)

/**
 * Result of filtering bottom-bar tabs with anti-blank-screen and active-tab fallback guarantees.
 */
data class TabFilterResult<T>(
    val filtered: List<T>,
    val filteredFront: List<T>,
    val filteredBehind: List<T>,
    val fallbackTriggered: Boolean,
    val activeTabWasDisabled: Boolean,
    val resolvedActiveIndex: Int
)

/**
 * Pure Kotlin rules engine for canonical key mapping, keyword matching, tab filtering,
 * anti-blank-screen fallback, and runtime tab discovery merging.
 * Fully unit-testable on the JVM with zero Android dependencies.
 */
object EmoticonPanelRules {

    const val ES_OFFICIAL_BASE = Int.MAX_VALUE.toLong()
    const val ES_TAB_SEARCH = ES_OFFICIAL_BASE - 1L
    const val ES_TAB_YELLOW_FACE = ES_OFFICIAL_BASE - 2L
    const val ES_TAB_SUPER_EMOJI = ES_OFFICIAL_BASE - 3L
    const val ES_TAB_FAVORITE = ES_OFFICIAL_BASE - 4L
    const val ES_TAB_HOT_PIC = ES_OFFICIAL_BASE - 5L
    const val ES_TAB_AI_EMOJI = ES_OFFICIAL_BASE - 6L
    const val ES_TAB_ZPLAN = ES_OFFICIAL_BASE - 7L
    const val ES_TAB_QQSHOW_AVATAR = ES_OFFICIAL_BASE - 8L

    private const val ES_OFFICIAL_MIN_TYPE = ES_OFFICIAL_BASE - 64L

    private val KEYWORD_SPLIT_REGEX = Regex("[,，]+")
    private val LEGACY_TAB_TO_STRING_REGEX = Regex(
        """^type:(-?\d+),\s*subType:(-?\d+),\s*epId:([^,]*),\s*description:(.*)$"""
    )

    fun parseKeywords(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        raw.split(KEYWORD_SPLIT_REGEX).forEach { part ->
            val trimmed = part.trim()
            if (trimmed.isNotEmpty()) {
                seen.add(trimmed.lowercase())
            }
        }
        return seen.toList()
    }

    fun legacyCanonicalKey(type: Int, epId: String? = null): String = when (type) {
        18 -> EmoticonPanelPresets.KEY_SEARCH
        7 -> EmoticonPanelPresets.KEY_YELLOW_FACE
        19 -> EmoticonPanelPresets.KEY_SUPER_EMOJI
        4 -> EmoticonPanelPresets.KEY_FAVORITE
        12 -> EmoticonPanelPresets.KEY_HOT_PIC
        20 -> EmoticonPanelPresets.KEY_AI_EMOJI
        15 -> EmoticonPanelPresets.KEY_CMSHOW
        17 -> EmoticonPanelPresets.KEY_ZPLAN
        22 -> EmoticonPanelPresets.KEY_QQSHOW_AVATAR
        9 -> EmoticonPanelPresets.KEY_MAGIC
        8 -> EmoticonPanelPresets.KEY_RECOMMEND
        11 -> EmoticonPanelPresets.KEY_CAMERA
        13 -> EmoticonPanelPresets.KEY_MALL_ENTRY
        14 -> EmoticonPanelPresets.KEY_SETTING_ENTRY
        6, 10 -> if (!epId.isNullOrBlank()) "pkg:${epId.trim()}" else "legacy_type:$type"
        else -> "legacy_type:$type"
    }

    fun defaultDisplayNameForLegacyType(type: Int): String? = when (type) {
        18 -> "搜索表情"
        7 -> "经典表情面板"
        19 -> "超级表情"
        4 -> "收藏表情面板"
        12 -> "热图面板"
        20 -> "AI表情"
        15 -> "厘米秀"
        17 -> "厘米秀 / ZPlan"
        22 -> "虚拟形象"
        9 -> "魔法表情面板"
        8 -> "推荐面板"
        11 -> "自拍表情面板"
        13 -> "表情商城入口"
        14 -> "表情管理设置入口"
        else -> null
    }

    fun describeLegacyTab(
        type: Int,
        epId: String? = null,
        packageName: String? = null,
        hostDescription: String? = null
    ): EmoticonTabDescriptor {
        val cleanEpId = epId?.trim().orEmpty()
        val key = legacyCanonicalKey(type, cleanEpId)
        val isMall = type == 6 || type == 10
        val preset = EmoticonPanelPresets.PRESET_BY_KEY[key]
        val displayName = when {
            !packageName.isNullOrBlank() -> packageName.trim()
            !hostDescription.isNullOrBlank() && hostDescription != "unknown" -> hostDescription.trim()
            else -> defaultDisplayNameForLegacyType(type) ?: preset?.title ?: "未知标签 ($type)"
        }
        val rawType = if (isMall) "商城包·type=$type" else "type=$type"
        return EmoticonTabDescriptor(
            key = key,
            displayName = displayName,
            rawType = rawType,
            epId = cleanEpId,
            source = DiscoveredEmoticonTab.SOURCE_LEGACY,
            isMallPackage = isMall,
            isSearchEntry = type == 18,
            aliases = preset?.aliases.orEmpty()
        )
    }

    fun esCanonicalKey(
        tabType: Long,
        kind: Int,
        marketPackKind: Int?,
        officialKindOrdinal: Int? = null,
        marketKindOrdinal: Int? = null
    ): String {
        val isOfficial = when {
            officialKindOrdinal != null -> kind == officialKindOrdinal
            else -> tabType in ES_OFFICIAL_MIN_TYPE..ES_OFFICIAL_BASE && marketPackKind == null
        }
        if (isOfficial) {
            return when (tabType) {
                ES_TAB_SEARCH -> EmoticonPanelPresets.KEY_SEARCH
                ES_TAB_YELLOW_FACE -> EmoticonPanelPresets.KEY_YELLOW_FACE
                ES_TAB_SUPER_EMOJI -> EmoticonPanelPresets.KEY_SUPER_EMOJI
                ES_TAB_FAVORITE -> EmoticonPanelPresets.KEY_FAVORITE
                ES_TAB_HOT_PIC -> EmoticonPanelPresets.KEY_HOT_PIC
                ES_TAB_AI_EMOJI -> EmoticonPanelPresets.KEY_AI_EMOJI
                ES_TAB_ZPLAN -> EmoticonPanelPresets.KEY_ZPLAN
                ES_TAB_QQSHOW_AVATAR -> EmoticonPanelPresets.KEY_QQSHOW_AVATAR
                else -> "es_official:$tabType"
            }
        }
        val isMarket = when {
            marketKindOrdinal != null -> kind == marketKindOrdinal
            else -> marketPackKind != null || tabType !in ES_OFFICIAL_MIN_TYPE..ES_OFFICIAL_BASE
        }
        return if (isMarket) "pkg:$tabType" else "es_tab:$kind:$tabType"
    }

    fun describeEsTab(
        item: ParsedEsTabItem,
        officialKindOrdinal: Int? = null,
        marketKindOrdinal: Int? = null
    ): EmoticonTabDescriptor {
        val key = esCanonicalKey(
            tabType = item.tabType,
            kind = item.kind,
            marketPackKind = item.marketPackKind,
            officialKindOrdinal = officialKindOrdinal,
            marketKindOrdinal = marketKindOrdinal
        )
        val isMall = key.startsWith("pkg:")
        val preset = EmoticonPanelPresets.PRESET_BY_KEY[key]
        val displayName = item.name.trim().ifBlank {
            preset?.title ?: "ES标签 (${item.tabType})"
        }
        val rawType = if (isMall) "商城包·ES=${item.tabType}" else "ES=${item.tabType}"
        return EmoticonTabDescriptor(
            key = key,
            displayName = displayName,
            rawType = rawType,
            epId = if (isMall) item.tabType.toString() else "",
            source = DiscoveredEmoticonTab.SOURCE_ES,
            isMallPackage = isMall,
            isSearchEntry = item.tabType == ES_TAB_SEARCH,
            aliases = preset?.aliases.orEmpty()
        )
    }

    fun parseEsTabItemToString(raw: String): ParsedEsTabItem? {
        val tabTypeMarker = "tabType="
        val kindMarker = ", kind="
        val nameMarker = ", name="
        val iconMarker = ", iconUrl="
        val marketMarker = ", marketPackKind="
        val sortMarker = ", sortIndex="

        val tabTypeStart = raw.indexOf(tabTypeMarker)
        if (tabTypeStart < 0) return null
        val kindStart = raw.indexOf(kindMarker, tabTypeStart + tabTypeMarker.length)
        if (kindStart < 0) return null
        val nameStart = raw.indexOf(nameMarker, kindStart + kindMarker.length)
        if (nameStart < 0) return null
        val iconStart = raw.lastIndexOf(iconMarker)
        if (iconStart < nameStart + nameMarker.length) return null
        val marketStart = raw.indexOf(marketMarker, iconStart + iconMarker.length)
        val sortStart = if (marketStart >= 0) raw.indexOf(sortMarker, marketStart + marketMarker.length) else -1

        val tabType = raw.substring(tabTypeStart + tabTypeMarker.length, kindStart).trim().toLongOrNull()
            ?: return null
        val kind = raw.substring(kindStart + kindMarker.length, nameStart).trim().toIntOrNull()
            ?: return null
        val name = raw.substring(nameStart + nameMarker.length, iconStart)
        val marketPackKind = if (marketStart >= 0 && sortStart > marketStart) {
            raw.substring(marketStart + marketMarker.length, sortStart).trim().toIntOrNull()
        } else {
            null
        }
        return ParsedEsTabItem(
            tabType = tabType,
            kind = kind,
            name = name,
            marketPackKind = marketPackKind
        )
    }

    fun parseLegacyTabItemToString(raw: String): EmoticonTabDescriptor? {
        val match = LEGACY_TAB_TO_STRING_REGEX.matchEntire(raw.trim()) ?: return null
        val type = match.groupValues[1].toIntOrNull() ?: return null
        val epId = match.groupValues[3].takeUnless { it == "null" }?.trim().orEmpty()
        val desc = match.groupValues[4].takeUnless { it == "null" }?.trim().orEmpty()
        return describeLegacyTab(
            type = type,
            epId = epId,
            hostDescription = desc
        )
    }

    fun isDisabled(
        tab: EmoticonTabDescriptor,
        config: EmoticonPanelConfig,
        parsedKeywords: List<String> = parseKeywords(config.disabledKeywords)
    ): Boolean {
        if (tab.key in config.disabledKeys) return true
        if (tab.isMallPackage && EmoticonPanelPresets.KEY_ALL_MALL_PACKAGES in config.disabledKeys) {
            return true
        }
        if (parsedKeywords.isEmpty()) return false
        val haystacks = buildList {
            if (tab.displayName.isNotBlank()) add(tab.displayName.lowercase())
            if (tab.epId.isNotBlank()) add(tab.epId.lowercase())
            add(tab.key.lowercase())
            add(tab.rawType.lowercase())
            tab.aliases.forEach { if (it.isNotBlank()) add(it.lowercase()) }
        }
        return parsedKeywords.any { kw -> haystacks.any { it.contains(kw) } }
    }

    fun <T> filterWithFallback(
        items: List<T>,
        frontCount: Int,
        behindCount: Int,
        describe: (T) -> EmoticonTabDescriptor,
        config: EmoticonPanelConfig,
        previousActiveIndex: Int
    ): TabFilterResult<T> {
        if (items.isEmpty()) {
            return TabFilterResult(
                filtered = emptyList(),
                filteredFront = emptyList(),
                filteredBehind = emptyList(),
                fallbackTriggered = false,
                activeTabWasDisabled = false,
                resolvedActiveIndex = 0
            )
        }

        val keywords = parseKeywords(config.disabledKeywords)
        val hasRules = config.disabledKeys.isNotEmpty() || keywords.isNotEmpty()
        val safeFront = frontCount.coerceIn(0, items.size)
        val safeBehind = behindCount.coerceIn(0, items.size - safeFront)
        val middleStart = safeFront
        val middleEnd = items.size - safeBehind

        val origFront = items.subList(0, middleStart)
        val origMiddle = items.subList(middleStart, middleEnd)
        val origBehind = items.subList(middleEnd, items.size)

        if (!hasRules) {
            val firstSelectable = if (origMiddle.isNotEmpty()) middleStart else 0
            val activeValid = previousActiveIndex in middleStart until middleEnd
            val resolved = when {
                activeValid -> previousActiveIndex
                origMiddle.isNotEmpty() -> firstSelectable
                previousActiveIndex in items.indices -> previousActiveIndex
                else -> 0
            }
            return TabFilterResult(
                filtered = items.toList(),
                filteredFront = origFront.toList(),
                filteredBehind = origBehind.toList(),
                fallbackTriggered = false,
                activeTabWasDisabled = false,
                resolvedActiveIndex = resolved
            )
        }

        val descriptors = items.map(describe)
        val filteredFront = origFront.filterIndexed { idx, _ ->
            !isDisabled(descriptors[idx], config, keywords)
        }.toMutableList()
        val filteredMiddle = origMiddle.filterIndexed { idx, _ ->
            !isDisabled(descriptors[middleStart + idx], config, keywords)
        }.toMutableList()
        val filteredBehind = origBehind.filterIndexed { idx, _ ->
            !isDisabled(descriptors[middleEnd + idx], config, keywords)
        }.toMutableList()

        var fallbackTriggered = false
        if (filteredFront.isEmpty() && filteredMiddle.isEmpty() && filteredBehind.isEmpty()) {
            fallbackTriggered = true
            when {
                origMiddle.isNotEmpty() -> {
                    val classicIdx = origMiddle.indices.firstOrNull {
                        descriptors[middleStart + it].key == EmoticonPanelPresets.KEY_YELLOW_FACE
                    } ?: 0
                    filteredMiddle.add(origMiddle[classicIdx])
                }
                origBehind.isNotEmpty() -> filteredBehind.add(origBehind.first())
                else -> filteredFront.add(origFront.first())
            }
        }

        val filtered = ArrayList<T>(filteredFront.size + filteredMiddle.size + filteredBehind.size)
        filtered.addAll(filteredFront)
        filtered.addAll(filteredMiddle)
        filtered.addAll(filteredBehind)

        val selectableStart = filteredFront.size
        val selectableEnd = filtered.size - filteredBehind.size - 1
        val firstSelectable = if (selectableStart <= selectableEnd) selectableStart else 0

        val prevItem = items.getOrNull(previousActiveIndex)
        val prevKey = if (previousActiveIndex in descriptors.indices) descriptors[previousActiveIndex].key else null
        val matchedIndex = if (prevItem != null) {
            val byRef = filtered.indexOfFirst { it === prevItem }
            if (byRef >= 0) byRef else filtered.indexOfFirst { describe(it).key == prevKey }
        } else {
            -1
        }

        val activeValid = matchedIndex in selectableStart..selectableEnd
        val resolvedIndex = if (activeValid) matchedIndex else firstSelectable
        val activeDisabled = prevItem != null && !activeValid

        return TabFilterResult(
            filtered = filtered,
            filteredFront = filteredFront,
            filteredBehind = filteredBehind,
            fallbackTriggered = fallbackTriggered,
            activeTabWasDisabled = activeDisabled,
            resolvedActiveIndex = resolvedIndex
        )
    }

    fun clampLegacySelectIndex(
        candidateIndex: Int,
        listSize: Int,
        frontCount: Int,
        behindCount: Int
    ): Int {
        if (listSize <= 0) return 0
        val safeFront = frontCount.coerceIn(0, listSize)
        val safeBehind = behindCount.coerceIn(0, listSize - safeFront)
        val selectableStart = safeFront
        val selectableEnd = listSize - safeBehind - 1
        if (selectableStart <= selectableEnd) {
            return if (candidateIndex in selectableStart..selectableEnd) candidateIndex else selectableStart
        }
        return candidateIndex.coerceIn(0, listSize - 1)
    }

    fun resolveEsSelectedKey(
        currentKey: String?,
        filteredTabItems: List<ParsedEsTabItem>,
        separator: String
    ): String? {
        if (filteredTabItems.isEmpty()) return null
        val currentTabType = currentKey
            ?.substringAfterLast(separator, "")
            ?.toLongOrNull()
        val nonSearchItems = filteredTabItems.filter { it.tabType != ES_TAB_SEARCH }
        val pool = nonSearchItems.ifEmpty { filteredTabItems }
        if (currentTabType != null) {
            val stillVisible = pool.firstOrNull { it.tabType == currentTabType }
            if (stillVisible != null) {
                return currentKey
            }
        }
        val fallback = pool.first()
        return "${fallback.kind}$separator${fallback.tabType}"
    }

    fun detectKeySeparator(selectedKey: String?): String {
        if (selectedKey.isNullOrEmpty()) return "|"
        val sepChar = selectedKey.dropLastWhile(Char::isDigit).lastOrNull()
        return sepChar?.toString() ?: "|"
    }

    fun mergeNewDiscovery(
        existing: List<DiscoveredEmoticonTab>,
        observed: List<EmoticonTabDescriptor>
    ): List<DiscoveredEmoticonTab>? {
        if (observed.isEmpty()) return null
        val incoming = observed.map(EmoticonTabDescriptor::toDiscovered)
        val merged = EmoticonPanelPresets.mergeDiscoveredTabs(existing, incoming)
        return if (merged == existing) null else merged
    }
}

@HookItemAnnotation(
    "表情面板底栏精简",
    "自定义禁用聊天表情面板底栏任意标签（搜索 / 黄脸 / 互动表情 / 超级表情 / 商城包等），支持动态记录与关键词过滤",
    HookCategory.PURIFY
)
object EmoticonPanelCustom :
    BaseClickableHookItem<EmoticonPanelConfig>(EmoticonPanelConfig.serializer()),
    DexKitTask {

    override val defaultConfig = EmoticonPanelConfig()
    override val configPresentation: ConfigPresentation = ConfigPresentation.PAGE
    override val hasCustomResolver: Boolean = true
    override val customCacheKeys: Set<String>
        get() = setOf(
            KEY_SORT_PANEL_INFO_METHOD,
            KEY_FIX_SELECT_INDEX_METHOD,
            KEY_CONVERT_TAB_ITEM_METHOD,
            KEY_ADAPTER_UPDATE_DATA_METHOD,
            KEY_ES_UI_STATE_CLASS,
            KEY_ES_TAB_ITEM_CLASS,
            KEY_ES_TAB_KIND_CLASS
        )

    private const val TAB_SORT_HELPER_CLASS = "com.tencent.mobileqq.emoticonview.EmoticonPanelTabSortHelper"
    private const val BASE_PANEL_VIEW_CLASS = "com.tencent.mobileqq.emoticonview.BasePanelView"
    private const val BASE_PANEL_MODEL_CLASS = "com.tencent.mobileqq.emoticonview.BasePanelModel"
    private const val TAB_ADAPTER_CLASS = "com.tencent.mobileqq.emoticonview.EmoticonTabAdapter"
    private const val PANEL_INFO_CLASS = "com.tencent.mobileqq.emoticonview.EmotionPanelInfo"

    private const val KEY_SORT_PANEL_INFO_METHOD = "sortPanelInfoList"
    private const val KEY_FIX_SELECT_INDEX_METHOD = "fixSelectIndex"
    private const val KEY_CONVERT_TAB_ITEM_METHOD = "convertTabItem"
    private const val KEY_ADAPTER_UPDATE_DATA_METHOD = "adapterUpdateData"
    private const val KEY_ES_UI_STATE_CLASS = "esUiStateClass"
    private const val KEY_ES_TAB_ITEM_CLASS = "esTabItemClass"
    private const val KEY_ES_TAB_KIND_CLASS = "esTabKindClass"

    private val discoveryLock = Any()

    // Legacy panel targets (QQ 9.3.65 & 9.5.5)
    private var sortPanelInfoMethod: Method? = null
    private var fixSelectIndexMethod: Method? = null
    private var convertTabItemMethod: Method? = null
    private var adapterUpdateDataMethod: Method? = null
    private var basePanelModelClass: Class<*>? = null
    private var tabSortHelperClass: Class<*>? = null

    private var frontListField: Field? = null
    private var behindListField: Field? = null
    private var emotionPanelInfosField: Field? = null
    private var panelTabSortEnableField: Field? = null
    private var panelControllerField: Field? = null
    private var basePanelViewField: Field? = null
    private var lastSelectedIndexField: Field? = null
    private var oldSelectedIndexField: Field? = null

    // QQ 9.5.5+ ES panel targets (gracefully null on QQ 9.3.65)
    private var esUiStateCtor: Constructor<*>? = null
    private var esTabItemClass: Class<*>? = null
    private var esTabItemLongField: Field? = null
    private var esTabItemMarketKindField: Field? = null
    private var esOfficialKindOrdinal: Int? = null
    private var esMarketKindOrdinal: Int? = null

    @Volatile
    private var cachedPageTabLongGetter: Pair<Class<*>, Method>? = null

    override fun resolveWithBridge(bridge: DexKitBridge): Map<String, String> {
        val result = linkedMapOf<String, String>()

        bridge.findMethod {
            searchPackages("com.tencent.mobileqq.emoticonview")
            matcher {
                declaredClass(TAB_SORT_HELPER_CLASS)
                modifiers(Modifier.PUBLIC)
                returnType("java.util.List")
                paramTypes("java.util.List")
            }
        }.singleOrNull()?.let { result[KEY_SORT_PANEL_INFO_METHOD] = it.descriptor }

        bridge.findMethod {
            searchPackages("com.tencent.mobileqq.emoticonview")
            matcher {
                declaredClass(BASE_PANEL_VIEW_CLASS)
                returnType("int")
                paramTypes("int", "java.util.List")
                usingStrings("setViewPagerAdapter, panel data list is null or empty")
            }
        }.singleOrNull()?.let { result[KEY_FIX_SELECT_INDEX_METHOD] = it.descriptor }

        bridge.findMethod {
            searchPackages("com.tencent.mobileqq.emoticonview")
            matcher {
                declaredClass(BASE_PANEL_VIEW_CLASS)
                paramTypes(PANEL_INFO_CLASS)
            }
        }.filter { it.returnTypeName != "void" }.singleOrNull()
            ?.let { result[KEY_CONVERT_TAB_ITEM_METHOD] = it.descriptor }

        bridge.findMethod {
            searchPackages("com.tencent.mobileqq.emoticonview")
            matcher {
                declaredClass(TAB_ADAPTER_CLASS)
                modifiers(Modifier.PUBLIC)
                returnType("void")
                paramTypes("java.util.List")
            }
        }.singleOrNull()?.let { result[KEY_ADAPTER_UPDATE_DATA_METHOD] = it.descriptor }

        bridge.findClass {
            searchPackages("com.tencent.mobileqq.esemoticonservice")
            matcher {
                usingStrings("ESPanelUiState(tabItems=")
            }
        }.singleOrNull()?.let { result[KEY_ES_UI_STATE_CLASS] = it.descriptor }

        bridge.findClass {
            searchPackages("com.tencent.mobileqq.esemoticonservice")
            matcher {
                usingStrings("ESEmoticonTabItem(tabType=")
            }
        }.singleOrNull()?.let { result[KEY_ES_TAB_ITEM_CLASS] = it.descriptor }

        bridge.findClass {
            matcher {
                superClass("java.lang.Enum")
                usingStrings("OFFICIAL", "MARKET", "ACTION", "DYNAMIC")
            }
        }.firstOrNull { clsData ->
            runCatching {
                val cls = ClassUtils.loadClassOrNull(clsData.name) ?: return@runCatching false
                val names = cls.enumConstants?.mapNotNull { (it as? Enum<*>)?.name }?.toSet()
                names == setOf("OFFICIAL", "MARKET", "ACTION", "DYNAMIC")
            }.getOrDefault(false)
        }?.let { result[KEY_ES_TAB_KIND_CLASS] = it.descriptor }

        return result
    }

    override fun onInit(): Boolean {
        if (!HostInfo.isQQ) return false

        tabSortHelperClass = ClassUtils.loadClassOrNull(TAB_SORT_HELPER_CLASS)
        val basePanelViewClass = ClassUtils.loadClassOrNull(BASE_PANEL_VIEW_CLASS)
        val tabAdapterClass = ClassUtils.loadClassOrNull(TAB_ADAPTER_CLASS)
        val panelInfoClass = ClassUtils.loadClassOrNull(PANEL_INFO_CLASS)
        basePanelModelClass = ClassUtils.loadClassOrNull(BASE_PANEL_MODEL_CLASS)

        sortPanelInfoMethod = requireMethodOrNull(KEY_SORT_PANEL_INFO_METHOD)
            ?: tabSortHelperClass?.declaredMethods?.singleOrNull {
                Modifier.isPublic(it.modifiers) &&
                    !Modifier.isStatic(it.modifiers) &&
                    it.parameterCount == 1 &&
                    it.parameterTypes[0] == List::class.java &&
                    it.returnType == List::class.java
            }?.apply { isAccessible = true }

        fixSelectIndexMethod = requireMethodOrNull(KEY_FIX_SELECT_INDEX_METHOD)
            ?: basePanelViewClass?.declaredMethods?.singleOrNull {
                !Modifier.isStatic(it.modifiers) &&
                    it.parameterCount == 2 &&
                    it.parameterTypes[0] == Int::class.javaPrimitiveType &&
                    it.parameterTypes[1] == List::class.java &&
                    it.returnType == Int::class.javaPrimitiveType
            }?.apply { isAccessible = true }

        convertTabItemMethod = requireMethodOrNull(KEY_CONVERT_TAB_ITEM_METHOD)
            ?: if (panelInfoClass != null) {
                basePanelViewClass?.declaredMethods?.singleOrNull {
                    !Modifier.isStatic(it.modifiers) &&
                        it.parameterCount == 1 &&
                        it.parameterTypes[0] == panelInfoClass &&
                        it.returnType != Void.TYPE
                }?.apply { isAccessible = true }
            } else {
                null
            }

        adapterUpdateDataMethod = requireMethodOrNull(KEY_ADAPTER_UPDATE_DATA_METHOD)
            ?: tabAdapterClass?.declaredMethods?.singleOrNull {
                Modifier.isPublic(it.modifiers) &&
                    !Modifier.isStatic(it.modifiers) &&
                    it.parameterCount == 1 &&
                    it.parameterTypes[0] == List::class.java &&
                    it.returnType == Void.TYPE
            }?.apply { isAccessible = true }

        frontListField = findFieldAny(tabSortHelperClass, "mFrontDisSelectedDataList")
        behindListField = findFieldAny(tabSortHelperClass, "mBehindDisSelectedDataList")
        emotionPanelInfosField = findFieldAny(tabSortHelperClass, "mEmotionPanelInfos")
        panelTabSortEnableField = findFieldAny(tabSortHelperClass, "mPanelTabSortEnable")
        panelControllerField = findFieldAny(tabSortHelperClass, "mPanelController")
        basePanelViewField = findFieldAny(basePanelViewClass, "mPanelController")
        lastSelectedIndexField = findFieldAny(basePanelModelClass, "sLastSelectedSecondTabIndex")
        oldSelectedIndexField = findFieldAny(basePanelModelClass, "sOldSelectedSecondTabIndex")

        // ES panel dynamic targets (QQ 9.5.5+)
        val esUiStateClass = requireClassOrNull(KEY_ES_UI_STATE_CLASS)
        esUiStateCtor = esUiStateClass?.declaredConstructors?.singleOrNull { ctor ->
            val p = ctor.parameterTypes
            p.size == 6 &&
                p[0] == List::class.java &&
                p[1] == List::class.java &&
                p[2] == String::class.java &&
                p[3].isEnum &&
                p[4] == Boolean::class.javaPrimitiveType &&
                p[5] == Boolean::class.javaPrimitiveType
        }?.apply { isAccessible = true }

        esTabItemClass = requireClassOrNull(KEY_ES_TAB_ITEM_CLASS)
        esTabItemClass?.let { itemCls ->
            val instanceFields = itemCls.declaredFields.filter { !Modifier.isStatic(it.modifiers) }
            esTabItemLongField = instanceFields.singleOrNull { it.type == Long::class.javaPrimitiveType }
                ?.apply { isAccessible = true }
            esTabItemMarketKindField = instanceFields.singleOrNull { it.type == Int::class.javaObjectType }
                ?.apply { isAccessible = true }
        }

        requireClassOrNull(KEY_ES_TAB_KIND_CLASS)?.let { kindCls ->
            val constants = kindCls.enumConstants?.filterIsInstance<Enum<*>>().orEmpty()
            esOfficialKindOrdinal = constants.firstOrNull { it.name == "OFFICIAL" }?.ordinal
            esMarketKindOrdinal = constants.firstOrNull { it.name == "MARKET" }?.ordinal
        }

        val legacyReady = sortPanelInfoMethod != null
        val esReady = esUiStateCtor != null && esTabItemClass != null
        LogUtils.d(
            "EmoticonPanelCustom: legacy=$legacyReady, fixSelect=${fixSelectIndexMethod != null}, " +
                "adapterObserve=${adapterUpdateDataMethod != null}, es=$esReady"
        )
        return (legacyReady || esReady) && super.onInit()
    }

    override fun onHook() {
        sortPanelInfoMethod?.hookAfter(this) { param ->
            val helper = param.thisObject
            @Suppress("UNCHECKED_CAST")
            val rawResult = param.result as? List<Any> ?: return@hookAfter
            if (rawResult.isEmpty()) return@hookAfter

            val snapshot = ArrayList<Any>(rawResult)
            val descriptors = snapshot.map { describeLegacyObject(it, helper) }
            recordDiscovered(descriptors)

            val cfg = config
            val sortEnabled = readBooleanField(panelTabSortEnableField, helper)
            val frontList = if (sortEnabled) readMutableListField(frontListField, helper) else null
            val behindList = if (sortEnabled) readMutableListField(behindListField, helper) else null

            val frontCount = countLeadingOverlap(snapshot, frontList)
            val behindCount = countTrailingOverlap(snapshot, behindList, frontCount)
            val previousActive = readStaticIntField(lastSelectedIndexField, -1)

            val result = EmoticonPanelRules.filterWithFallback(
                items = snapshot,
                frontCount = frontCount,
                behindCount = behindCount,
                describe = { item ->
                    val idx = snapshot.indexOfFirst { it === item }
                    if (idx >= 0) descriptors[idx] else describeLegacyObject(item, helper)
                },
                config = cfg,
                previousActiveIndex = previousActive
            )

            if (sortEnabled) {
                replaceListContents(frontList, result.filteredFront)
                replaceListContents(behindList, result.filteredBehind)
                setFieldSafe(emotionPanelInfosField, helper, Collections.synchronizedList(ArrayList(result.filtered)))
                if (result.activeTabWasDisabled || previousActive !in result.filtered.indices) {
                    writeStaticIntField(lastSelectedIndexField, result.resolvedActiveIndex)
                    writeStaticIntField(oldSelectedIndexField, -1)
                }
            } else if (result.activeTabWasDisabled || previousActive !in result.filtered.indices) {
                writeStaticIntField(lastSelectedIndexField, result.resolvedActiveIndex)
                writeStaticIntField(oldSelectedIndexField, -1)
            }

            if (result.fallbackTriggered) {
                LogUtils.d("EmoticonPanelCustom: all legacy tabs matched disabled rules; kept 1 fallback tab.")
            }

            param.result = Collections.synchronizedList(ArrayList(result.filtered))
        }

        fixSelectIndexMethod?.hookAfter(this) { param ->
            val basePanelView = param.thisObject
            val list = param.args.getOrNull(1) as? List<*> ?: return@hookAfter
            if (list.isEmpty()) return@hookAfter

            val helper = resolveHelperFromBasePanelView(basePanelView)
            val sortEnabled = readBooleanField(panelTabSortEnableField, helper)
            val frontCount = if (sortEnabled) readMutableListField(frontListField, helper)?.size ?: 0 else 0
            val behindCount = if (sortEnabled) readMutableListField(behindListField, helper)?.size ?: 0 else 0

            val originalIndex = (param.result as? Int) ?: 0
            val clamped = EmoticonPanelRules.clampLegacySelectIndex(
                candidateIndex = originalIndex,
                listSize = list.size,
                frontCount = frontCount,
                behindCount = behindCount
            )
            if (clamped != originalIndex) {
                param.result = clamped
            }
        }

        adapterUpdateDataMethod?.hookBefore(this) { param ->
            val items = param.args.getOrNull(0) as? List<*> ?: return@hookBefore
            if (items.isEmpty()) return@hookBefore
            val observed = items.mapNotNull { item ->
                if (item == null) null else EmoticonPanelRules.parseLegacyTabItemToString(item.toString())
            }
            recordDiscovered(observed)
        }

        esUiStateCtor?.hookBefore(this) { param ->
            @Suppress("UNCHECKED_CAST")
            val tabItems = param.args.getOrNull(0) as? List<Any> ?: return@hookBefore
            if (tabItems.isEmpty()) return@hookBefore
            @Suppress("UNCHECKED_CAST")
            val pageTabs = param.args.getOrNull(1) as? List<Any> ?: emptyList()
            val currentSelectedKey = param.args.getOrNull(2) as? String

            val parsedItems = tabItems.map { parseEsTabItem(it) ?: return@hookBefore }
            val descriptors = parsedItems.map {
                EmoticonPanelRules.describeEsTab(
                    item = it,
                    officialKindOrdinal = esOfficialKindOrdinal,
                    marketKindOrdinal = esMarketKindOrdinal
                )
            }
            recordDiscovered(descriptors)

            val cfg = config
            val hasRules = cfg.disabledKeys.isNotEmpty() ||
                EmoticonPanelRules.parseKeywords(cfg.disabledKeywords).isNotEmpty()
            if (!hasRules) return@hookBefore

            val leadingSearchCount = descriptors.takeWhile { it.isSearchEntry }.size
            val separator = EmoticonPanelRules.detectKeySeparator(currentSelectedKey)
            val currentTabType = currentSelectedKey?.substringAfterLast(separator, "")?.toLongOrNull()
            val prevActiveIndex = if (currentTabType != null) {
                parsedItems.indexOfFirst { it.tabType == currentTabType }
            } else {
                -1
            }

            val filterResult = EmoticonPanelRules.filterWithFallback(
                items = parsedItems,
                frontCount = leadingSearchCount,
                behindCount = 0,
                describe = { item ->
                    val idx = parsedItems.indexOfFirst { it === item }
                    if (idx >= 0) {
                        descriptors[idx]
                    } else {
                        EmoticonPanelRules.describeEsTab(item, esOfficialKindOrdinal, esMarketKindOrdinal)
                    }
                },
                config = cfg,
                previousActiveIndex = prevActiveIndex
            )

            val keptTabObjects = ArrayList<Any>(filterResult.filtered.size)
            val keptNonSearchOrigIndices = LinkedHashSet<Int>()
            val keptNonSearchTypes = LinkedHashSet<Long>()
            val origNonSearchIndices = ArrayList<Int>(parsedItems.size)
            val allTabTypes = parsedItems.mapTo(HashSet()) { it.tabType }

            parsedItems.forEachIndexed { idx, item ->
                if (item.tabType != EmoticonPanelRules.ES_TAB_SEARCH) {
                    origNonSearchIndices.add(idx)
                }
            }

            filterResult.filtered.forEach { kept ->
                val origIndex = parsedItems.indexOfFirst { it === kept }
                if (origIndex >= 0) {
                    keptTabObjects.add(tabItems[origIndex])
                    if (kept.tabType != EmoticonPanelRules.ES_TAB_SEARCH) {
                        keptNonSearchOrigIndices.add(origIndex)
                        keptNonSearchTypes.add(kept.tabType)
                    }
                }
            }

            val filteredPageTabs = ArrayList<Any>(keptNonSearchTypes.size)
            if (pageTabs.isNotEmpty() && keptNonSearchOrigIndices.isNotEmpty()) {
                if (pageTabs.size == origNonSearchIndices.size) {
                    // Exact 1-to-1 positional match with ESPanelTabBarViewModel's pageTabs construction.
                    origNonSearchIndices.forEachIndexed { pagePos, origIdx ->
                        if (origIdx in keptNonSearchOrigIndices) {
                            filteredPageTabs.add(pageTabs[pagePos])
                        }
                    }
                } else {
                    pageTabs.forEach { pageTab ->
                        val tabType = extractEsPageTabType(pageTab, allTabTypes)
                        if (tabType != null && tabType in keptNonSearchTypes) {
                            filteredPageTabs.add(pageTab)
                        }
                    }
                }
            }

            val safeSelectedKey = EmoticonPanelRules.resolveEsSelectedKey(
                currentKey = currentSelectedKey,
                filteredTabItems = filterResult.filtered,
                separator = separator
            )

            if (filterResult.fallbackTriggered) {
                LogUtils.d("EmoticonPanelCustom: all ES tabs matched disabled rules; kept 1 fallback tab.")
            }

            param.args[0] = keptTabObjects
            param.args[1] = filteredPageTabs
            param.args[2] = safeSelectedKey
        }
    }

    private fun recordDiscovered(observed: List<EmoticonTabDescriptor>) {
        if (observed.isEmpty()) return
        synchronized(discoveryLock) {
            val current = config
            val merged = EmoticonPanelRules.mergeNewDiscovery(current.discoveredTabs, observed) ?: return
            updateConfig(current.copy(discoveredTabs = merged))
        }
    }

    private fun describeLegacyObject(info: Any, helper: Any): EmoticonTabDescriptor {
        val type = readIntField(info, "type", -1)
        val pkg = readObjectField(info, "emotionPkg")
        val epId = pkg?.let { readStringField(it, "epId") }
        val pkgName = pkg?.let { readStringField(it, "name") }

        var hostDescription: String? = null
        if (pkgName.isNullOrBlank() && EmoticonPanelRules.defaultDisplayNameForLegacyType(type) == null) {
            hostDescription = runCatching {
                val view = resolveBasePanelViewFromHelper(helper) ?: return@runCatching null
                val tabItem = convertTabItemMethod?.invoke(view, info) ?: return@runCatching null
                EmoticonPanelRules.parseLegacyTabItemToString(tabItem.toString())?.displayName
            }.getOrNull()
        }

        return EmoticonPanelRules.describeLegacyTab(
            type = type,
            epId = epId,
            packageName = pkgName,
            hostDescription = hostDescription
        )
    }

    private fun parseEsTabItem(obj: Any): ParsedEsTabItem? {
        val parsed = EmoticonPanelRules.parseEsTabItemToString(obj.toString())
        if (parsed != null) return parsed
        val tabType = runCatching { esTabItemLongField?.getLong(obj) }.getOrNull() ?: return null
        val marketKind = runCatching { esTabItemMarketKindField?.get(obj) as? Int }.getOrNull()
        return ParsedEsTabItem(tabType = tabType, kind = 0, name = "", marketPackKind = marketKind)
    }

    private fun extractEsPageTabType(pageTab: Any, knownTabTypes: Set<Long>): Long? {
        val cls = pageTab.javaClass
        val cached = cachedPageTabLongGetter
        if (cached != null && cached.first === cls) {
            val value = runCatching { cached.second.invoke(pageTab) as? Long }.getOrNull()
            if (value != null && value in knownTabTypes) return value
        }
        val candidates = cls.declaredMethods.filter { method ->
            !Modifier.isStatic(method.modifiers) &&
                method.parameterCount == 0 &&
                (method.returnType == Long::class.java || method.returnType == Long::class.javaPrimitiveType)
        }
        for (method in candidates) {
            try {
                method.isAccessible = true
            } catch (_: Throwable) {
            }
            val value = runCatching { method.invoke(pageTab) as? Long }.getOrNull()
            if (value != null && value in knownTabTypes) {
                cachedPageTabLongGetter = cls to method
                return value
            }
        }
        return null
    }

    private fun countLeadingOverlap(all: List<Any>, front: List<Any>?): Int {
        if (front.isNullOrEmpty()) return 0
        var count = 0
        val limit = minOf(front.size, all.size)
        while (count < limit && all[count] === front[count]) {
            count++
        }
        return count
    }

    private fun countTrailingOverlap(all: List<Any>, behind: List<Any>?, frontCount: Int): Int {
        if (behind.isNullOrEmpty()) return 0
        var count = 0
        val maxBehind = minOf(behind.size, all.size - frontCount)
        while (count < maxBehind && all[all.size - 1 - count] === behind[behind.size - 1 - count]) {
            count++
        }
        return count
    }

    private fun resolveBasePanelViewFromHelper(helper: Any): Any? = runCatching {
        val controller = panelControllerField?.get(helper) ?: return@runCatching null
        controller.javaClass.findFieldInHierarchy("mBasePanelView")?.get(controller)
    }.getOrNull()

    private fun resolveHelperFromBasePanelView(view: Any): Any? = runCatching {
        val controller = basePanelViewField?.get(view) ?: return@runCatching null
        controller.javaClass.findFieldInHierarchy("mPanelTabSortHelper")?.get(controller)
    }.getOrNull()

    private fun replaceListContents(target: MutableList<Any>?, updated: List<Any>) {
        if (target == null) return
        try {
            target.clear()
            target.addAll(updated)
        } catch (_: Throwable) {
        }
    }

    private fun findFieldAny(cls: Class<*>?, fieldName: String): Field? =
        cls?.findFieldInHierarchy(fieldName)?.apply { isAccessible = true }

    private fun Class<*>.findFieldInHierarchy(fieldName: String): Field? =
        generateSequence(this) { it.superclass }
            .takeWhile { it != Any::class.java }
            .firstNotNullOfOrNull { current ->
                runCatching { current.getDeclaredField(fieldName) }.getOrNull()
            }?.apply { isAccessible = true }

    private fun readBooleanField(field: Field?, target: Any?): Boolean {
        if (field == null || target == null) return false
        return runCatching { field.getBoolean(target) }.getOrDefault(false)
    }

    @Suppress("UNCHECKED_CAST")
    private fun readMutableListField(field: Field?, target: Any?): MutableList<Any>? =
        if (field == null || target == null) null else runCatching { field.get(target) as? MutableList<Any> }.getOrNull()

    private fun setFieldSafe(field: Field?, target: Any, value: Any?) {
        if (field == null) return
        try {
            field.set(target, value)
        } catch (_: Throwable) {
        }
    }

    private fun readStaticIntField(field: Field?, defaultValue: Int): Int {
        if (field == null) return defaultValue
        return runCatching { field.getInt(null) }.getOrDefault(defaultValue)
    }

    private fun writeStaticIntField(field: Field?, value: Int) {
        if (field == null) return
        try {
            field.setInt(null, value)
        } catch (_: Throwable) {
        }
    }

    private fun readIntField(target: Any, name: String, defaultValue: Int): Int =
        runCatching {
            target.javaClass.findFieldInHierarchy(name)?.getInt(target) ?: defaultValue
        }.getOrDefault(defaultValue)

    private fun readObjectField(target: Any, name: String): Any? =
        runCatching {
            target.javaClass.findFieldInHierarchy(name)?.get(target)
        }.getOrNull()

    private fun readStringField(target: Any, name: String): String? =
        readObjectField(target, name) as? String
}
