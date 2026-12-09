package com.kulykp47.rgbbledom

import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.EffectColorSlot
import com.kulykp47.rgbbledom.model.RgbColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ColorMathTest {

    @Test
    fun hexRgbRoundTripWorks() {
        assertEquals("#FF9E2C", ColorMath.rgbToHex(255, 158, 44))
        assertEquals(RgbColor(255, 158, 44), ColorMath.hexToRgb("#FF9E2C"))
        assertEquals(RgbColor(255, 170, 0), ColorMath.hexToRgb("fa0"))
        assertNull(ColorMath.hexToRgb("not-hex"))
    }

    @Test
    fun cycleDurationMatchesPcEndpoints() {
        assertEquals(18000L, ColorMath.getCycleDurationMs(1))
        assertEquals(900L, ColorMath.getCycleDurationMs(100))
        val mid = ColorMath.getCycleDurationMs(55)
        assert(mid in 3300L..3700L) { "Expected ~3.5s at speed 55%, got $mid ms" }
    }

    @Test
    fun dualTransitionEndpointsAndMidpoint() {
        val c1 = EffectColorSlot(255, 0, 0, brightness = 100)
        val c2 = EffectColorSlot(0, 0, 255, brightness = 20)

        val start = ColorMath.sampleDualTransition(c1, c2, 0.0)
        assertEquals(RgbColor(255, 0, 0), start.rgb)
        assertEquals(100, start.brightness)
        assertEquals("Цвет 1 → Цвет 2", start.direction)

        val mid = ColorMath.sampleDualTransition(c1, c2, 0.5)
        assertEquals(RgbColor(0, 0, 255), mid.rgb)
        assertEquals(20, mid.brightness)
        assertEquals("Цвет 2 → Цвет 1", mid.direction)

        val quarter = ColorMath.sampleDualTransition(c1, c2, 0.25)
        assertEquals(RgbColor(128, 0, 128), quarter.rgb)
        assertEquals(60, quarter.brightness)
    }

    @Test
    fun countdownFormattingMatchesPcUi() {
        assertEquals("05:09", ColorMath.formatCountdown(309))
        assertEquals("01:05:00", ColorMath.formatCountdown(3900))
    }
}
