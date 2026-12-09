package com.kulykp47.rgbbledom.ble

import com.kulykp47.rgbbledom.model.BuiltInEffect
import com.kulykp47.rgbbledom.model.ChannelOrder
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.EffectCategory
import com.kulykp47.rgbbledom.model.GattCharacteristicInfo
import com.kulykp47.rgbbledom.model.GattServiceInfo
import com.kulykp47.rgbbledom.model.LedProfile
import com.kulykp47.rgbbledom.model.RgbColor
import java.util.Locale
import kotlin.math.roundToInt

/**
 * BLE LED Protocol Layer — exact port of PC rgb_bledom-1.5.0 js/protocols.js.
 *
 * Supports:
 *  - Profile A: LEDBLE / Triones (Services 0xFFD5 / 0xFFE5, Chars 0xFFD9 / 0xFFE9)
 *  - Profile B: ELK-BLEDOM       (Service 0xFFF0, Char 0xFFF3)
 *  - Channel order remapping: RGB, RBG, GRB, GBR, BRG, BGR
 *  - HEX utilities & UUID normalization
 */
object LedProtocols {

    val QUICK_SCAN_NAME_PREFIXES: List<String> = listOf(
        "LEDBLE",
        "Triones",
        "ELK-BLEDOM",
        "MELK",
        "QHM",
        "LED",
    )

    val KNOWN_SHORT_SERVICE_UUIDS: Set<String> = setOf(
        "ffe5",
        "ffd5",
        "fff0",
        "ffe0",
        "ae00",
    )

    val BUILT_IN_EFFECTS: List<BuiltInEffect> = listOf(
        BuiltInEffect(
            id = "rainbow-fade",
            name = "7-цветный плавный перелив",
            category = EffectCategory.SMOOTH,
            trionesMode = 0x25,
            elkMode = 0x8A,
            previewColors = listOf("#FF2A2A", "#FF8C00", "#FFEE00", "#00E676", "#00D4FF", "#2962FF", "#AA00FF"),
        ),
        BuiltInEffect(
            id = "rgb-jump",
            name = "7-цветная резкая смена",
            category = EffectCategory.JUMP,
            trionesMode = 0x38,
            elkMode = 0x88,
            previewColors = listOf("#FF2A2A", "#00E676", "#2962FF", "#FFEE00", "#00D4FF", "#AA00FF", "#FFFFFF"),
        ),
        BuiltInEffect(
            id = "seven-strobe",
            name = "7-цветный стробоскоп",
            category = EffectCategory.STROBE,
            trionesMode = 0x30,
            elkMode = 0x95,
            previewColors = listOf("#FF2A2A", "#00E676", "#2962FF", "#FFEE00", "#00D4FF", "#AA00FF", "#FFFFFF"),
        ),
        BuiltInEffect(
            id = "rg-fade",
            name = "Красно-зелёный перелив",
            category = EffectCategory.SMOOTH,
            trionesMode = 0x2D,
            elkMode = 0x92,
            previewColors = listOf("#FF2A2A", "#00E676"),
        ),
        BuiltInEffect(
            id = "rb-fade",
            name = "Красно-синий перелив",
            category = EffectCategory.SMOOTH,
            trionesMode = 0x2E,
            elkMode = 0x93,
            previewColors = listOf("#FF2A2A", "#2962FF"),
        ),
        BuiltInEffect(
            id = "gb-fade",
            name = "Зелёно-синий перелив",
            category = EffectCategory.SMOOTH,
            trionesMode = 0x2F,
            elkMode = 0x94,
            previewColors = listOf("#00E676", "#2962FF"),
        ),
        BuiltInEffect(
            id = "red-pulse",
            name = "Красная пульсация",
            category = EffectCategory.PULSE,
            trionesMode = 0x26,
            elkMode = 0x8B,
            previewColors = listOf("#FF2A2A"),
        ),
        BuiltInEffect(
            id = "green-pulse",
            name = "Зелёная пульсация",
            category = EffectCategory.PULSE,
            trionesMode = 0x27,
            elkMode = 0x8C,
            previewColors = listOf("#00E676"),
        ),
        BuiltInEffect(
            id = "blue-pulse",
            name = "Синяя пульсация",
            category = EffectCategory.PULSE,
            trionesMode = 0x28,
            elkMode = 0x8D,
            previewColors = listOf("#2962FF"),
        ),
        BuiltInEffect(
            id = "yellow-pulse",
            name = "Жёлтая пульсация",
            category = EffectCategory.PULSE,
            trionesMode = 0x29,
            elkMode = 0x8E,
            previewColors = listOf("#FFD600"),
        ),
        BuiltInEffect(
            id = "cyan-pulse",
            name = "Голубая пульсация",
            category = EffectCategory.PULSE,
            trionesMode = 0x2A,
            elkMode = 0x8F,
            previewColors = listOf("#00D4FF"),
        ),
        BuiltInEffect(
            id = "purple-pulse",
            name = "Фиолетовая пульсация",
            category = EffectCategory.PULSE,
            trionesMode = 0x2B,
            elkMode = 0x90,
            previewColors = listOf("#AA00FF"),
        ),
        BuiltInEffect(
            id = "white-pulse",
            name = "Белая пульсация",
            category = EffectCategory.PULSE,
            trionesMode = 0x2C,
            elkMode = 0x91,
            previewColors = listOf("#F2F6FF"),
        ),
        BuiltInEffect(
            id = "red-strobe",
            name = "Красный стробоскоп",
            category = EffectCategory.STROBE,
            trionesMode = 0x31,
            elkMode = 0x96,
            previewColors = listOf("#FF2A2A"),
        ),
        BuiltInEffect(
            id = "blue-strobe",
            name = "Синий стробоскоп",
            category = EffectCategory.STROBE,
            trionesMode = 0x33,
            elkMode = 0x98,
            previewColors = listOf("#2962FF"),
        ),
        BuiltInEffect(
            id = "white-strobe",
            name = "Белый стробоскоп",
            category = EffectCategory.STROBE,
            trionesMode = 0x37,
            elkMode = 0x9C,
            previewColors = listOf("#FFFFFF"),
        ),
    )

    private val BASE_UUID_REGEX = Regex("^0000([0-9a-f]{4})-0000-1000-8000-00805f9b34fb$")
    private val HEX_PREFIX_REGEX = Regex("^0x([0-9a-f]{4})$")
    private val SHORT_HEX_4_REGEX = Regex("^[0-9a-f]{4}$")
    private val HEX_BYTE_REGEX = Regex("^[0-9a-fA-F]{1,2}$")
    private val TOKEN_SPLIT_REGEX = Regex("[\\s,;:-]+")

    fun shortUuid(uuid: String): String {
        val str = uuid.trim().lowercase(Locale.ROOT)
        BASE_UUID_REGEX.matchEntire(str)?.let { return it.groupValues[1] }
        HEX_PREFIX_REGEX.matchEntire(str)?.let { return it.groupValues[1] }
        return str
    }

    fun formatUuidLabel(uuid: String): String {
        val short = shortUuid(uuid)
        return if (SHORT_HEX_4_REGEX.matches(short)) {
            "0x${short.uppercase(Locale.ROOT)}"
        } else {
            short
        }
    }

    fun matchesQuickScanFilter(deviceName: String?, advertisedServiceUuids: List<String>): Boolean {
        val name = deviceName?.trim().orEmpty()
        if (name.isNotEmpty() && QUICK_SCAN_NAME_PREFIXES.any { prefix ->
                name.startsWith(prefix, ignoreCase = true)
            }
        ) {
            return true
        }
        return advertisedServiceUuids.any { shortUuid(it) in KNOWN_SHORT_SERVICE_UUIDS }
    }

    fun reorderRgb(r: Int, g: Int, b: Int, order: ChannelOrder = ChannelOrder.RGB): IntArray {
        val rr = r.coerceIn(0, 255)
        val gg = g.coerceIn(0, 255)
        val bb = b.coerceIn(0, 255)
        return when (order) {
            ChannelOrder.RGB -> intArrayOf(rr, gg, bb)
            ChannelOrder.RBG -> intArrayOf(rr, bb, gg)
            ChannelOrder.GRB -> intArrayOf(gg, rr, bb)
            ChannelOrder.GBR -> intArrayOf(gg, bb, rr)
            ChannelOrder.BRG -> intArrayOf(bb, rr, gg)
            ChannelOrder.BGR -> intArrayOf(bb, gg, rr)
        }
    }

    fun mapSpeedToTrionesByte(speedPercent: Int): Int {
        val pct = speedPercent.coerceIn(1, 100)
        val raw = (31.0 - ((pct - 1).toDouble() / 99.0) * 30.0).roundToInt()
        return raw.coerceIn(0x01, 0x1F)
    }

    fun buildPowerPacket(profile: LedProfile, isOn: Boolean): ByteArray {
        return if (profile == LedProfile.ELK_BLEDOM) {
            if (isOn) {
                byteArrayOf(0x7E, 0x00, 0x04, 0xF0.toByte(), 0x00, 0x01, 0xFF.toByte(), 0x00, 0xEF.toByte())
            } else {
                byteArrayOf(0x7E, 0x00, 0x04, 0x00, 0x00, 0x00, 0xFF.toByte(), 0x00, 0xEF.toByte())
            }
        } else {
            if (isOn) {
                byteArrayOf(0xCC.toByte(), 0x23, 0x33)
            } else {
                byteArrayOf(0xCC.toByte(), 0x24, 0x33)
            }
        }
    }

    fun buildColorPacket(
        profile: LedProfile,
        r: Int,
        g: Int,
        b: Int,
        brightness: Int = 100,
        channelOrder: ChannelOrder = ChannelOrder.RGB,
    ): ByteArray {
        if (profile == LedProfile.ELK_BLEDOM) {
            val ch = reorderRgb(r, g, b, channelOrder)
            return byteArrayOf(
                0x7E, 0x00, 0x05, 0x03,
                ch[0].toByte(), ch[1].toByte(), ch[2].toByte(),
                0x00, 0xEF.toByte(),
            )
        }
        val scaled = ColorMath.scaleRgbByBrightness(r, g, b, brightness)
        val ch = reorderRgb(scaled.r, scaled.g, scaled.b, channelOrder)
        return byteArrayOf(
            0x56,
            ch[0].toByte(), ch[1].toByte(), ch[2].toByte(),
            0x00, 0xF0.toByte(), 0xAA.toByte(),
        )
    }

    /**
     * Build an atomic brightness-scaled RGB packet for smooth dynamic transitions.
     * Pre-multiplies brightness into RGB for BOTH Profile A (Triones) and Profile B (ELK-BLEDOM)
     * so color and brightness change simultaneously in a single BLE write with zero flicker.
     */
    fun buildScaledColorPacket(
        profile: LedProfile,
        r: Int,
        g: Int,
        b: Int,
        brightness: Int = 100,
        channelOrder: ChannelOrder = ChannelOrder.RGB,
    ): ByteArray {
        val scaled = ColorMath.scaleRgbByBrightness(r, g, b, brightness)
        val ch = reorderRgb(scaled.r, scaled.g, scaled.b, channelOrder)
        return if (profile == LedProfile.ELK_BLEDOM) {
            byteArrayOf(
                0x7E, 0x00, 0x05, 0x03,
                ch[0].toByte(), ch[1].toByte(), ch[2].toByte(),
                0x00, 0xEF.toByte(),
            )
        } else {
            byteArrayOf(
                0x56,
                ch[0].toByte(), ch[1].toByte(), ch[2].toByte(),
                0x00, 0xF0.toByte(), 0xAA.toByte(),
            )
        }
    }

    fun buildBrightnessPacket(
        profile: LedProfile,
        brightness: Int,
        currentRgb: RgbColor,
        channelOrder: ChannelOrder = ChannelOrder.RGB,
    ): ByteArray {
        val value = brightness.coerceIn(0, 100)
        if (profile == LedProfile.ELK_BLEDOM) {
            return byteArrayOf(0x7E, 0x00, 0x01, value.toByte(), 0x00, 0x00, 0x00, 0x00, 0xEF.toByte())
        }
        return buildColorPacket(
            profile = LedProfile.TRIONES,
            r = currentRgb.r,
            g = currentRgb.g,
            b = currentRgb.b,
            brightness = value,
            channelOrder = channelOrder,
        )
    }

    fun buildEffectPackets(
        profile: LedProfile,
        effectId: String,
        speedPercent: Int = 50,
    ): List<ByteArray> {
        val effect = BUILT_IN_EFFECTS.firstOrNull { it.id == effectId } ?: BUILT_IN_EFFECTS.first()
        if (profile == LedProfile.ELK_BLEDOM) {
            val modeByte = effect.elkMode.coerceIn(0x80, 0x9C)
            val speedVal = speedPercent.coerceIn(0, 100)
            return listOf(
                byteArrayOf(0x7E, 0x00, 0x03, modeByte.toByte(), 0x03, 0x00, 0x00, 0x00, 0xEF.toByte()),
                byteArrayOf(0x7E, 0x00, 0x02, speedVal.toByte(), 0x00, 0x00, 0x00, 0x00, 0xEF.toByte()),
            )
        }
        val modeByte = effect.trionesMode.coerceIn(0x25, 0x38)
        val speedByte = mapSpeedToTrionesByte(speedPercent)
        return listOf(
            byteArrayOf(0xBB.toByte(), modeByte.toByte(), speedByte.toByte(), 0x44),
        )
    }

    fun buildSpeedPacket(
        profile: LedProfile,
        effectId: String,
        speedPercent: Int = 50,
    ): ByteArray {
        if (profile == LedProfile.ELK_BLEDOM) {
            val speedVal = speedPercent.coerceIn(0, 100)
            return byteArrayOf(0x7E, 0x00, 0x02, speedVal.toByte(), 0x00, 0x00, 0x00, 0x00, 0xEF.toByte())
        }
        val effect = BUILT_IN_EFFECTS.firstOrNull { it.id == effectId } ?: BUILT_IN_EFFECTS.first()
        val modeByte = effect.trionesMode.coerceIn(0x25, 0x38)
        val speedByte = mapSpeedToTrionesByte(speedPercent)
        return byteArrayOf(0xBB.toByte(), modeByte.toByte(), speedByte.toByte(), 0x44)
    }

    fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }

    fun parseHexString(input: String): ByteArray {
        val cleaned = input.trim()
        require(cleaned.isNotEmpty()) {
            "Введите хотя бы один байт в HEX (например: CC 23 33)"
        }

        var tokens = cleaned.split(TOKEN_SPLIT_REGEX).filter { it.isNotEmpty() }

        if (tokens.size == 1 && !tokens[0].lowercase(Locale.ROOT).startsWith("0x") && tokens[0].length > 2) {
            val raw = tokens[0]
            require(raw.length % 2 == 0) {
                "Нечётное количество HEX-символов в слитной строке"
            }
            tokens = raw.chunked(2)
        }

        val bytes = ArrayList<Byte>(tokens.size)
        for (token in tokens) {
            val stripped = token.removePrefix("0x").removePrefix("0X")
            require(HEX_BYTE_REGEX.matches(stripped)) {
                "Некорректный HEX-байт: \"$token\""
            }
            bytes.add(stripped.toInt(16).toByte())
        }

        require(bytes.isNotEmpty()) { "Не удалось распознать байты HEX" }
        require(bytes.size <= 512) { "Пакет слишком длинный (максимум 512 байт)" }

        return bytes.toByteArray()
    }

    data class DetectedProtocol(
        val profile: LedProfile,
        val serviceUuid: String?,
        val characteristic: GattCharacteristicInfo?,
    )

    fun detectProtocolFromServices(servicesTree: List<GattServiceInfo>): DetectedProtocol {
        fun findMatch(targetServices: List<String>, targetChars: List<String>): Pair<GattServiceInfo, GattCharacteristicInfo>? {
            for (svc in servicesTree) {
                if (svc.shortUuid !in targetServices) continue
                svc.characteristics.firstOrNull { ch ->
                    ch.shortUuid in targetChars && ch.properties.isWritable
                }?.let { return svc to it }
                svc.characteristics.firstOrNull { ch ->
                    ch.properties.isWritable
                }?.let { return svc to it }
            }
            return null
        }

        findMatch(listOf("ffd5", "ffe5"), listOf("ffd9", "ffe9"))?.let { (svc, ch) ->
            return DetectedProtocol(
                profile = LedProfile.TRIONES,
                serviceUuid = svc.uuid,
                characteristic = ch,
            )
        }

        findMatch(listOf("fff0"), listOf("fff3"))?.let { (svc, ch) ->
            return DetectedProtocol(
                profile = LedProfile.ELK_BLEDOM,
                serviceUuid = svc.uuid,
                characteristic = ch,
            )
        }

        return DetectedProtocol(
            profile = LedProfile.MANUAL,
            serviceUuid = null,
            characteristic = null,
        )
    }
}
