package me.yxp.qfun.ui.designsystem.theme

import androidx.compose.ui.unit.dp
import com.kyant.shapes.RoundedCornerStyle
import me.yxp.qfun.ui.designsystem.glass.GlassTier
import me.yxp.qfun.ui.designsystem.glass.GlassTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiStyleConfigTest {

    @Test
    fun defaultConfigReportsIsDefault() {
        assertTrue(UiStyleConfig.Default.isDefault)
        assertTrue(UiStyleConfig().normalized().isDefault)
        assertFalse(UiStyleConfig(cornerStyle = UiCornerStyle.Circular).isDefault)
        assertFalse(UiStyleConfig(liquidGlassEnabled = false).isDefault)
        assertFalse(UiStyleConfig(accentPreset = UiAccentPreset.Indigo).isDefault)
        assertFalse(UiStyleConfig(motionSpeed = UiMotionSpeed.Fast).isDefault)
    }

    @Test
    fun normalizedClampsOutOfRangeParameters() {
        val normalized = UiStyleConfig(
            cornerScale = 3.0f,
            blurScale = -1.0f,
            tintScale = 0.1f,
            refractionScale = 9.0f
        ).normalized()

        assertEquals(1.25f, normalized.cornerScale, 0.001f)
        assertEquals(0.0f, normalized.blurScale, 0.001f)
        assertEquals(0.50f, normalized.tintScale, 0.001f)
        assertEquals(1.50f, normalized.refractionScale, 0.001f)
    }

    @Test
    fun shapesFromRespectsCornerStyleAndScale() {
        val continuous = QFunShapes.from(UiCornerStyle.Continuous, 1.0f)
        assertEquals(RoundedCornerStyle.Continuous, continuous.style)
        assertEquals(14.dp, continuous.inputCornerDp)

        val circular = QFunShapes.from(UiCornerStyle.Circular, 0.5f)
        assertEquals(RoundedCornerStyle.Circular, circular.style)
        assertEquals(0.60f, circular.scale, 0.001f)
        assertEquals((14f * 0.60f).dp, circular.inputCornerDp)
    }

    @Test
    fun glassTokensDefaultMatchesBaseAndScalesCorrectly() {
        val base = GlassTokens.specFor(GlassTier.Panel, LightQFunColors)
        val same = GlassTokens.specFor(GlassTier.Panel, LightQFunColors, UiStyleConfig.Default)
        assertEquals(base, same)

        val tuned = GlassTokens.specFor(
            GlassTier.Panel,
            LightQFunColors,
            UiStyleConfig(blurScale = 1.5f, tintScale = 1.2f, refractionScale = 0f)
        )
        assertEquals((base.blurRadius.value * 1.5f).dp, tuned.blurRadius)
        assertEquals(0.dp, tuned.lensHeight)
        assertEquals(0.dp, tuned.lensAmount)
        assertTrue(tuned.surfaceTint.alpha > base.surfaceTint.alpha)
    }

    @Test
    fun enumFromKeyFallsBackToDefaults() {
        assertEquals(UiCornerStyle.Continuous, UiCornerStyle.fromKey(99))
        assertEquals(UiAccentPreset.Blue, UiAccentPreset.fromKey(-1))
        assertEquals(UiMotionSpeed.Standard, UiMotionSpeed.fromKey(42))
    }

    @Test
    fun iosPaletteMatchesSystemGroupedColors() {
        assertEquals(0xFFF2F2F7L, LightQFunColors.canvas.value.shr(32).toLong() and 0xFFFFFFFFL)
        assertEquals(0xFFFFFFFFL, LightQFunColors.surface.value.shr(32).toLong() and 0xFFFFFFFFL)
        assertEquals(0xFF000000L, DarkQFunColors.canvas.value.shr(32).toLong() and 0xFFFFFFFFL)
        assertEquals(0xFF1C1C1EL, DarkQFunColors.surface.value.shr(32).toLong() and 0xFFFFFFFFL)
        assertEquals(0xFF007AFFL, LightQFunColors.accent.value.shr(32).toLong() and 0xFFFFFFFFL)
        assertEquals(0xFF0A84FFL, DarkQFunColors.accent.value.shr(32).toLong() and 0xFFFFFFFFL)
    }

    @Test
    fun groupedPositionClassifiesSingleAndMultiRows() {
        assertEquals(
            me.yxp.qfun.ui.designsystem.components.lists.QFunGroupedPosition.Single,
            me.yxp.qfun.ui.designsystem.components.lists.groupedPositionOf(0, 1)
        )
        assertEquals(
            me.yxp.qfun.ui.designsystem.components.lists.QFunGroupedPosition.First,
            me.yxp.qfun.ui.designsystem.components.lists.groupedPositionOf(0, 3)
        )
        assertEquals(
            me.yxp.qfun.ui.designsystem.components.lists.QFunGroupedPosition.Middle,
            me.yxp.qfun.ui.designsystem.components.lists.groupedPositionOf(1, 3)
        )
        assertEquals(
            me.yxp.qfun.ui.designsystem.components.lists.QFunGroupedPosition.Last,
            me.yxp.qfun.ui.designsystem.components.lists.groupedPositionOf(2, 3)
        )
    }
}
