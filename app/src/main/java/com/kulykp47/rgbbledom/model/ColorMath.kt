package com.kulykp47.rgbbledom.model

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.roundToLong

object ColorMath {

    fun rgbToHex(r: Int, g: Int, b: Int): String {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        return "#%02X%02X%02X".format(rr, gg, bb)
    }

    fun rgbToHex(rgb: RgbColor): String = rgbToHex(rgb.r, rgb.g, rgb.b)

    fun hexToRgb(hex: String?): RgbColor? {
        val cleaned = (hex ?: "").trim().removePrefix("#")
        val full = when {
            cleaned.length == 3 && cleaned.all { it.isHexDigit() } -> buildString(6) {
                for (c in cleaned) {
                    append(c)
                    append(c)
                }
            }
            cleaned.length == 6 && cleaned.all { it.isHexDigit() } -> cleaned
            else -> return null
        }
        return RgbColor(
            r = full.substring(0, 2).toInt(16),
            g = full.substring(2, 4).toInt(16),
            b = full.substring(4, 6).toInt(16),
        )
    }

    fun hsvToRgb(h: Float, s: Float, v: Float): RgbColor {
        val hue = ((h % 360f) + 360f) % 360f
        val sat = s.coerceIn(0f, 1f)
        val value = v.coerceIn(0f, 1f)
        val c = value * sat
        val x = c * (1f - abs((hue / 60f) % 2f - 1f))
        val m = value - c

        val (r1, g1, b1) = when {
            hue < 60f -> Triple(c, x, 0f)
            hue < 120f -> Triple(x, c, 0f)
            hue < 180f -> Triple(0f, c, x)
            hue < 240f -> Triple(0f, x, c)
            hue < 300f -> Triple(x, 0f, c)
            else -> Triple(c, 0f, x)
        }

        return RgbColor(
            r = ((r1 + m) * 255f).roundToInt().coerceIn(0, 255),
            g = ((g1 + m) * 255f).roundToInt().coerceIn(0, 255),
            b = ((b1 + m) * 255f).roundToInt().coerceIn(0, 255),
        )
    }

    data class Hsv(val h: Float, val s: Float, val v: Float)

    fun rgbToHsv(r: Int, g: Int, b: Int): Hsv {
        val rn = r.coerceIn(0, 255) / 255f
        val gn = g.coerceIn(0, 255) / 255f
        val bn = b.coerceIn(0, 255) / 255f
        val maxVal = max(rn, max(gn, bn))
        val minVal = min(rn, min(gn, bn))
        val delta = maxVal - minVal

        var h = 0f
        if (delta != 0f) {
            h = when (maxVal) {
                rn -> 60f * (((gn - bn) / delta) % 6f)
                gn -> 60f * (((bn - rn) / delta) + 2f)
                else -> 60f * (((rn - gn) / delta) + 4f)
            }
        }
        if (h < 0f) h += 360f
        val s = if (maxVal == 0f) 0f else delta / maxVal
        return Hsv(h = h, s = s, v = maxVal)
    }

    fun lerpRgb(c1: RgbColor, c2: RgbColor, t: Float): RgbColor {
        val clamped = t.coerceIn(0f, 1f)
        return RgbColor(
            r = (c1.r + (c2.r - c1.r) * clamped).roundToInt().coerceIn(0, 255),
            g = (c1.g + (c2.g - c1.g) * clamped).roundToInt().coerceIn(0, 255),
            b = (c1.b + (c2.b - c1.b) * clamped).roundToInt().coerceIn(0, 255),
        )
    }

    fun scaleRgbByBrightness(r: Int, g: Int, b: Int, brightnessPercent: Int): RgbColor {
        val factor = brightnessPercent.coerceIn(0, 100) / 100.0
        return RgbColor(
            r = (r * factor).roundToInt().coerceIn(0, 255),
            g = (g * factor).roundToInt().coerceIn(0, 255),
            b = (b * factor).roundToInt().coerceIn(0, 255),
        )
    }

    /**
     * Exact match with PC app.js getCycleDurationMs:
     *  - 1%   -> 18.0 s
     *  - 55%  -> ~3.5 s
     *  - 100% -> 0.9 s
     */
    fun getCycleDurationMs(speedPercent: Int): Long {
        val pct = speedPercent.coerceIn(1, 100)
        return (18000.0 * (900.0 / 18000.0).pow((pct - 1).toDouble() / 99.0)).roundToLong()
    }

    /**
     * Exact match with PC app.js sampleDualTransition:
     *  - phase = 0.0 -> Color 1 (u = 0)
     *  - phase = 0.5 -> Color 2 (u = 1)
     *  - phase = 1.0 -> Color 1 (u = 0)
     */
    fun sampleDualTransition(
        color1: EffectColorSlot,
        color2: EffectColorSlot,
        phase: Double,
    ): DualTransitionSample {
        val wrapped = ((phase % 1.0) + 1.0) % 1.0
        val u = (0.5 - 0.5 * cos(wrapped * PI * 2.0)).toFloat()
        val rgb = lerpRgb(color1.rgb, color2.rgb, u)
        val brightness = (color1.brightness + (color2.brightness - color1.brightness) * u)
            .roundToInt()
            .coerceIn(1, 100)
        return DualTransitionSample(
            u = u,
            rgb = rgb,
            brightness = brightness,
            direction = if (wrapped < 0.5) "Цвет 1 → Цвет 2" else "Цвет 2 → Цвет 1",
        )
    }

    fun formatCountdown(totalSeconds: Long): String {
        val s = totalSeconds.coerceAtLeast(0L)
        val hrs = s / 3600
        val mins = (s % 3600) / 60
        val secs = s % 60
        return if (hrs > 0) {
            "%02d:%02d:%02d".format(hrs, mins, secs)
        } else {
            "%02d:%02d".format(mins, secs)
        }
    }

    private fun Char.isHexDigit(): Boolean =
        this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'
}
