package me.yxp.qfun.utils.dexkit

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DexKitCacheTest {

    @Test
    fun encodeAndDecodeDescriptorsDeduplicatesAndSkipsBlanks() {
        val encoded = DexKitCache.encodeDescriptors(
            listOf(
                "Lcom/qzone/reborn/feedx/itemview/ad/a;->b()Lcom/qzone/reborn/feedx/itemview/QZoneFeedType;",
                "",
                "Lcom/qzone/reborn/feedx/itemview/ad/a;->b()Lcom/qzone/reborn/feedx/itemview/QZoneFeedType;",
                "   ",
                "Lcom/qzone/reborn/feedx/itemview/ad/b;->b()Lcom/qzone/reborn/feedx/itemview/QZoneFeedType;"
            )
        )

        val decoded = DexKitCache.decodeDescriptors(encoded)
        assertEquals(
            listOf(
                "Lcom/qzone/reborn/feedx/itemview/ad/a;->b()Lcom/qzone/reborn/feedx/itemview/QZoneFeedType;",
                "Lcom/qzone/reborn/feedx/itemview/ad/b;->b()Lcom/qzone/reborn/feedx/itemview/QZoneFeedType;"
            ),
            decoded
        )
    }

    @Test
    fun decodeDescriptorsHandlesNullAndEmpty() {
        assertTrue(DexKitCache.decodeDescriptors(null).isEmpty())
        assertTrue(DexKitCache.decodeDescriptors("").isEmpty())
        assertTrue(DexKitCache.decodeDescriptors("\n \n").isEmpty())
    }

    @Test
    fun findMissingKeysDetectsStaleCacheWithoutLoopingOnScannedUnmatchedKeys() {
        val expected = setOf(
            "EmoticonPanelCustom->@custom",
            "EmoticonPanelCustom->sortPanelInfoList",
            "EmoticonPanelCustom->esUiStateClass",
            "OnReceiveMsg->msgService"
        )

        // Legacy cache lacking EmoticonPanelCustom keys and scanned metadata -> triggers rescan.
        val legacyCache = mapOf("OnReceiveMsg->msgService" to "Lcom/tencent/qqnt/msg/MsgService\$d;")
        assertEquals(
            setOf(
                "EmoticonPanelCustom->@custom",
                "EmoticonPanelCustom->sortPanelInfoList",
                "EmoticonPanelCustom->esUiStateClass"
            ),
            DexKitCache.findMissingKeys(legacyCache, expected)
        )

        // Cache generated after scanning all expected keys, even when esUiStateClass didn't match (e.g. QQ 9.3.65).
        val scannedCache = mapOf(
            "OnReceiveMsg->msgService" to "Lcom/tencent/qqnt/msg/MsgService\$d;",
            "EmoticonPanelCustom->sortPanelInfoList" to "Lcom/tencent/mobileqq/emoticonview/EmoticonPanelTabSortHelper;->a(Ljava/util/List;)Ljava/util/List;",
            DexKitCache.META_SCANNED_KEYS to DexKitCache.encodeKeySet(expected)
        )
        assertTrue(DexKitCache.findMissingKeys(scannedCache, expected).isEmpty())

        // Adding a new key later triggers exactly one rescan until it is recorded in scannedKeys.
        val expandedExpected = expected + "EmoticonPanelCustom->esExtraClass"
        assertEquals(
            setOf("EmoticonPanelCustom->esExtraClass"),
            DexKitCache.findMissingKeys(scannedCache, expandedExpected)
        )
    }

    @Test
    fun encodeAndDecodeKeySetSortsDeduplicatesAndSkipsBlanks() {
        val encoded = DexKitCache.encodeKeySet(listOf("b->2", "", "a->1", "b->2", "  "))
        assertEquals("a->1\nb->2", encoded)
        assertEquals(setOf("a->1", "b->2"), DexKitCache.decodeKeySet(encoded))
        assertTrue(DexKitCache.decodeKeySet(null).isEmpty())
    }
}
