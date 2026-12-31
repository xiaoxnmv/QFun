package me.yxp.qfun.hook.purify

import kotlinx.serialization.json.Json
import me.yxp.qfun.conf.DiscoveredEmoticonTab
import me.yxp.qfun.conf.EmoticonPanelConfig
import me.yxp.qfun.conf.EmoticonPanelPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmoticonPanelCustomTest {

    private data class FakeTab(
        val id: String,
        val desc: EmoticonTabDescriptor
    )

    @Test
    fun legacyAndEsTabsMapToIdenticalCanonicalKeys() {
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(18),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_SEARCH, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(7),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_YELLOW_FACE, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(19),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_SUPER_EMOJI, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(4),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_FAVORITE, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(12),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_HOT_PIC, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(20),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_AI_EMOJI, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(17),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_ZPLAN, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(22),
            EmoticonPanelRules.esCanonicalKey(EmoticonPanelRules.ES_TAB_QQSHOW_AVATAR, kind = 0, marketPackKind = null)
        )
        assertEquals(
            EmoticonPanelRules.legacyCanonicalKey(6, epId = "123456"),
            EmoticonPanelRules.esCanonicalKey(123456L, kind = 1, marketPackKind = 2)
        )
    }

    @Test
    fun parseKeywordsHandlesMixedCommasWhitespaceAndCase() {
        val parsed = EmoticonPanelRules.parseKeywords(" 搜索,  互动表情，AI , 搜索， , 贴纸 ")
        assertEquals(listOf("搜索", "互动表情", "ai", "贴纸"), parsed)
        assertTrue(EmoticonPanelRules.parseKeywords("  ,，  ").isEmpty())
    }

    @Test
    fun parseEsTabItemAndLegacyTabItemToString() {
        val esRaw = "ESEmoticonTabItem(tabType=10086, kind=1, name=小黄鸡, iconUrl=https://x/a,b, marketPackKind=2, sortIndex=5)"
        val parsedEs = EmoticonPanelRules.parseEsTabItemToString(esRaw)
        assertNotNull(parsedEs)
        assertEquals(10086L, parsedEs!!.tabType)
        assertEquals(1, parsedEs.kind)
        assertEquals("小黄鸡", parsedEs.name)
        assertEquals(2, parsedEs.marketPackKind)

        val esWithCommaInName = "ESEmoticonTabItem(tabType=10087, kind=1, name=你好, 世界, iconUrl=null, marketPackKind=null, sortIndex=6)"
        val parsedComma = EmoticonPanelRules.parseEsTabItemToString(esWithCommaInName)
        assertNotNull(parsedComma)
        assertEquals("你好, 世界", parsedComma!!.name)
        assertNull(parsedComma.marketPackKind)

        val legacyRaw = "type:6, subType:0, epId:209999, description:可爱小猫表情"
        val parsedLegacy = EmoticonPanelRules.parseLegacyTabItemToString(legacyRaw)
        assertNotNull(parsedLegacy)
        assertEquals("pkg:209999", parsedLegacy!!.key)
        assertEquals("可爱小猫表情", parsedLegacy.displayName)
        assertTrue(parsedLegacy.isMallPackage)
    }

    @Test
    fun disabledMatchingCoversKeysAllMallGroupAndKeywords() {
        val search = EmoticonPanelRules.describeLegacyTab(18)
        val yellow = EmoticonPanelRules.describeLegacyTab(7)
        val superEmoji = EmoticonPanelRules.describeLegacyTab(19)
        val mallPkg = EmoticonPanelRules.describeLegacyTab(6, epId = "999", packageName = "小恐龙")
        val hotPic = EmoticonPanelRules.describeLegacyTab(12)

        val keyCfg = EmoticonPanelConfig(
            disabledKeys = setOf(EmoticonPanelPresets.KEY_SEARCH, EmoticonPanelPresets.KEY_ALL_MALL_PACKAGES)
        )
        assertTrue(EmoticonPanelRules.isDisabled(search, keyCfg))
        assertTrue(EmoticonPanelRules.isDisabled(mallPkg, keyCfg))
        assertFalse(EmoticonPanelRules.isDisabled(yellow, keyCfg))

        val kwCfg = EmoticonPanelConfig(disabledKeywords = "互动表情, 斗图, 小恐龙")
        assertTrue(EmoticonPanelRules.isDisabled(superEmoji, kwCfg))
        assertTrue(EmoticonPanelRules.isDisabled(hotPic, kwCfg))
        assertTrue(EmoticonPanelRules.isDisabled(mallPkg, kwCfg))
        assertFalse(EmoticonPanelRules.isDisabled(search, kwCfg))
        assertFalse(EmoticonPanelRules.isDisabled(yellow, kwCfg))
    }

    @Test
    fun filterWithFallbackRemovesFrontAndReassignsDisabledActiveTab() {
        val search = FakeTab("search", EmoticonPanelRules.describeLegacyTab(18))
        val yellow = FakeTab("yellow", EmoticonPanelRules.describeLegacyTab(7))
        val superEmoji = FakeTab("super", EmoticonPanelRules.describeLegacyTab(19))
        val fav = FakeTab("fav", EmoticonPanelRules.describeLegacyTab(4))
        val mallEntry = FakeTab("mall", EmoticonPanelRules.describeLegacyTab(13))

        val items = listOf(search, yellow, superEmoji, fav, mallEntry)
        val cfg = EmoticonPanelConfig(
            disabledKeys = setOf(EmoticonPanelPresets.KEY_SEARCH, EmoticonPanelPresets.KEY_YELLOW_FACE)
        )

        val res = EmoticonPanelRules.filterWithFallback(
            items = items,
            frontCount = 1,
            behindCount = 1,
            describe = { it.desc },
            config = cfg,
            previousActiveIndex = 1 // yellow was active
        )

        assertFalse(res.fallbackTriggered)
        assertTrue(res.activeTabWasDisabled)
        assertEquals(listOf(superEmoji, fav, mallEntry), res.filtered)
        assertTrue(res.filteredFront.isEmpty())
        assertEquals(listOf(mallEntry), res.filteredBehind)
        // First remaining selectable tab is superEmoji at index 0.
        assertEquals(0, res.resolvedActiveIndex)
    }

    @Test
    fun filterWithFallbackKeepsSurvivingActiveTabIndexAdjusted() {
        val search = FakeTab("search", EmoticonPanelRules.describeLegacyTab(18))
        val yellow = FakeTab("yellow", EmoticonPanelRules.describeLegacyTab(7))
        val fav = FakeTab("fav", EmoticonPanelRules.describeLegacyTab(4))

        val items = listOf(search, yellow, fav)
        val cfg = EmoticonPanelConfig(
            disabledKeys = setOf(EmoticonPanelPresets.KEY_SEARCH)
        )

        val res = EmoticonPanelRules.filterWithFallback(
            items = items,
            frontCount = 1,
            behindCount = 0,
            describe = { it.desc },
            config = cfg,
            previousActiveIndex = 2 // fav was at index 2, now shifts to index 1
        )

        assertFalse(res.activeTabWasDisabled)
        assertEquals(listOf(yellow, fav), res.filtered)
        assertEquals(1, res.resolvedActiveIndex)
    }

    @Test
    fun filterWithFallbackPreventsBlankScreenWhenAllTabsDisabled() {
        val search = FakeTab("search", EmoticonPanelRules.describeLegacyTab(18))
        val yellow = FakeTab("yellow", EmoticonPanelRules.describeLegacyTab(7))
        val superEmoji = FakeTab("super", EmoticonPanelRules.describeLegacyTab(19))

        val items = listOf(search, yellow, superEmoji)
        val cfg = EmoticonPanelConfig(
            disabledKeys = setOf(
                EmoticonPanelPresets.KEY_SEARCH,
                EmoticonPanelPresets.KEY_YELLOW_FACE,
                EmoticonPanelPresets.KEY_SUPER_EMOJI
            )
        )

        val res = EmoticonPanelRules.filterWithFallback(
            items = items,
            frontCount = 1,
            behindCount = 0,
            describe = { it.desc },
            config = cfg,
            previousActiveIndex = 2
        )

        assertTrue(res.fallbackTriggered)
        assertEquals(listOf(yellow), res.filtered)
        assertEquals(0, res.resolvedActiveIndex)
    }

    @Test
    fun clampLegacySelectIndexAvoidsDisSelectedAndOutOfBounds() {
        // [search(front), super, fav, mall(behind)]
        assertEquals(1, EmoticonPanelRules.clampLegacySelectIndex(0, listSize = 4, frontCount = 1, behindCount = 1))
        assertEquals(1, EmoticonPanelRules.clampLegacySelectIndex(-1, listSize = 4, frontCount = 1, behindCount = 1))
        assertEquals(1, EmoticonPanelRules.clampLegacySelectIndex(3, listSize = 4, frontCount = 1, behindCount = 1))
        assertEquals(1, EmoticonPanelRules.clampLegacySelectIndex(9, listSize = 4, frontCount = 1, behindCount = 1))
        assertEquals(2, EmoticonPanelRules.clampLegacySelectIndex(2, listSize = 4, frontCount = 1, behindCount = 1))
        assertEquals(0, EmoticonPanelRules.clampLegacySelectIndex(5, listSize = 0, frontCount = 0, behindCount = 0))
    }

    @Test
    fun resolveEsSelectedKeyFallsBackToFirstVisibleNonSearchTab() {
        val search = ParsedEsTabItem(EmoticonPanelRules.ES_TAB_SEARCH, 0, "搜索表情", null)
        val superEmoji = ParsedEsTabItem(EmoticonPanelRules.ES_TAB_SUPER_EMOJI, 0, "超级表情", null)
        val fav = ParsedEsTabItem(EmoticonPanelRules.ES_TAB_FAVORITE, 0, "收藏表情", null)

        val list = listOf(search, superEmoji, fav)
        // Yellow face was active and got removed -> falls back to superEmoji.
        assertEquals(
            "0|${EmoticonPanelRules.ES_TAB_SUPER_EMOJI}",
            EmoticonPanelRules.resolveEsSelectedKey("0|${EmoticonPanelRules.ES_TAB_YELLOW_FACE}", list, "|")
        )
        // Still visible -> keeps original key.
        assertEquals(
            "0|${EmoticonPanelRules.ES_TAB_FAVORITE}",
            EmoticonPanelRules.resolveEsSelectedKey("0|${EmoticonPanelRules.ES_TAB_FAVORITE}", list, "|")
        )
        // Search icon selected -> jumps to first non-search tab.
        assertEquals(
            "0|${EmoticonPanelRules.ES_TAB_SUPER_EMOJI}",
            EmoticonPanelRules.resolveEsSelectedKey("0|${EmoticonPanelRules.ES_TAB_SEARCH}", list, "|")
        )
    }

    @Test
    fun mergeDiscoveryDeduplicatesAndReturnsNullWhenUnchanged() {
        val legacyYellow = EmoticonPanelRules.describeLegacyTab(7)
        val first = EmoticonPanelRules.mergeNewDiscovery(emptyList(), listOf(legacyYellow))
        assertNotNull(first)
        assertEquals(1, first!!.size)
        assertNull(EmoticonPanelRules.mergeNewDiscovery(first, listOf(legacyYellow)))

        val esYellow = EmoticonPanelRules.describeEsTab(
            ParsedEsTabItem(EmoticonPanelRules.ES_TAB_YELLOW_FACE, 0, "经典表情", null)
        )
        val mergedBoth = EmoticonPanelRules.mergeNewDiscovery(first, listOf(esYellow))
        assertNotNull(mergedBoth)
        assertEquals(1, mergedBoth!!.size)
        assertEquals(DiscoveredEmoticonTab.SOURCE_BOTH, mergedBoth[0].source)
    }

    @Test
    fun configSerializationRoundTripAndUnknownFieldDefaults() {
        val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
        val original = EmoticonPanelConfig(
            disabledKeys = setOf(EmoticonPanelPresets.KEY_SEARCH, "pkg:12345"),
            disabledKeywords = "互动表情, 斗图",
            discoveredTabs = listOf(
                DiscoveredEmoticonTab(
                    key = EmoticonPanelPresets.KEY_SEARCH,
                    displayName = "搜索表情",
                    rawType = "type=18",
                    source = DiscoveredEmoticonTab.SOURCE_LEGACY
                )
            )
        )
        val encoded = json.encodeToString(EmoticonPanelConfig.serializer(), original)
        val decoded = json.decodeFromString(EmoticonPanelConfig.serializer(), encoded)
        assertEquals(original, decoded)

        val fromUnknown = json.decodeFromString(EmoticonPanelConfig.serializer(), """{"futureFlag":true}""")
        assertEquals(EmoticonPanelConfig(), fromUnknown)
    }
}
