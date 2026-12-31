package me.yxp.qfun.hook.troop

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RememberLastReadTest {

    private class DummyNavType
    private class DummyMsgInfo
    private class DummyMarker

    @Test
    fun buildDefaultCtorArgsMatchesKnownEightArgSignature() {
        val params = arrayOf<Class<*>>(
            String::class.java,
            Long::class.javaPrimitiveType!!,
            Long::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,
            DummyNavType::class.java,
            Boolean::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,
            DummyMsgInfo::class.java,
            Int::class.javaPrimitiveType!!,
            DummyMarker::class.java
        )

        val args = RememberLastRead.buildDefaultCtorArgs(params, 12345L)
        assertArrayEquals(
            arrayOf<Any?>("", 12345L, 0L, false, null, false, false, null, 228, null),
            args
        )
    }

    @Test
    fun buildDefaultCtorArgsAdaptsToExpandedConstructor() {
        val params = arrayOf<Class<*>>(
            String::class.java,
            Long::class.javaPrimitiveType!!,
            Long::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,
            DummyNavType::class.java,
            Boolean::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,
            DummyMsgInfo::class.java,
            Int::class.javaPrimitiveType!!,
            Int::class.javaPrimitiveType!!,
            DummyMarker::class.java
        )

        val args = RememberLastRead.buildDefaultCtorArgs(params, 999L)
        assertEquals("", args[0])
        assertEquals(999L, args[1])
        assertEquals(0L, args[2])
        assertEquals(false, args[3])
        assertNull(args[4])
        assertEquals(0, args[8])
        val expectedMask = (1 shl 2) or (1 shl 3) or (1 shl 4) or (1 shl 5) or (1 shl 6) or (1 shl 7) or (1 shl 8)
        assertEquals(expectedMask, args[9])
        assertNull(args[10])
    }

    @Test
    fun buildPrimaryCtorArgsPopulatesTypesDynamically() {
        val params = arrayOf<Class<*>>(
            String::class.java,
            Long::class.javaPrimitiveType!!,
            Long::class.javaPrimitiveType!!,
            Boolean::class.javaPrimitiveType!!,
            DummyNavType::class.java
        )

        val args = RememberLastRead.buildPrimaryCtorArgs(params, 42L)
        assertArrayEquals(
            arrayOf<Any?>("", 42L, 0L, false, null),
            args
        )
    }
}
