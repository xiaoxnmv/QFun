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
}
