package com.kulykp47.rgbbledom.model

import kotlinx.serialization.Serializable

@Serializable
data class RgbColor(
    val r: Int,
    val g: Int,
    val b: Int,
) {
    fun clamped(): RgbColor = RgbColor(
        r = r.coerceIn(0, 255),
        g = g.coerceIn(0, 255),
        b = b.coerceIn(0, 255),
    )
}

@Serializable
data class ColorPreset(
    val id: String,
    val name: String,
    val r: Int,
    val g: Int,
    val b: Int,
) {
    val rgb: RgbColor get() = RgbColor(r, g, b)
}

@Serializable
data class EffectColorSlot(
    val r: Int,
    val g: Int,
    val b: Int,
    val brightness: Int = 100,
) {
    val rgb: RgbColor get() = RgbColor(r, g, b)

    fun sanitized(): EffectColorSlot = EffectColorSlot(
        r = r.coerceIn(0, 255),
        g = g.coerceIn(0, 255),
        b = b.coerceIn(0, 255),
        brightness = brightness.coerceIn(1, 100),
    )
}

@Serializable
data class FavoriteEffect(
    val id: String,
    val name: String,
    val color1: EffectColorSlot,
    val color2: EffectColorSlot,
    val speed: Int,
)

enum class ChannelOrder(val code: String) {
    RGB("RGB"),
    RBG("RBG"),
    GRB("GRB"),
    GBR("GBR"),
    BRG("BRG"),
    BGR("BGR");

    companion object {
        fun fromCode(code: String?): ChannelOrder =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: RGB
    }
}

enum class LedProfile(
    val id: String,
    val label: String,
    val shortLabel: String,
    val serviceUuids: List<String>,
    val writeCharUuids: List<String>,
    val supportsHardwareBrightness: Boolean,
    val supportsSeparateSpeed: Boolean,
) {
    TRIONES(
        id = "triones",
        label = "Профиль A — LEDBLE / Triones",
        shortLabel = "LEDBLE / Triones",
        serviceUuids = listOf("ffd5", "ffe5"),
        writeCharUuids = listOf("ffd9", "ffe9"),
        supportsHardwareBrightness = false,
        supportsSeparateSpeed = false,
    ),
    ELK_BLEDOM(
        id = "elk-bledom",
        label = "Профиль B — ELK-BLEDOM",
        shortLabel = "ELK-BLEDOM",
        serviceUuids = listOf("fff0"),
        writeCharUuids = listOf("fff3"),
        supportsHardwareBrightness = true,
        supportsSeparateSpeed = true,
    ),
    MANUAL(
        id = "manual",
        label = "Ручной режим (отладка)",
        shortLabel = "Ручной выбор",
        serviceUuids = emptyList(),
        writeCharUuids = emptyList(),
        supportsHardwareBrightness = false,
        supportsSeparateSpeed = false,
    ),
}

enum class ProtocolOverride(val id: String, val label: String) {
    AUTO("auto", "Автоопределение (Auto)"),
    TRIONES("triones", "Профиль A — LEDBLE / Triones (0x56 / 0xCC)"),
    ELK_BLEDOM("elk-bledom", "Профиль B — ELK-BLEDOM (0x7E ... 0xEF)");

    companion object {
        fun fromId(id: String?): ProtocolOverride =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class LightMode {
    STATIC,
    DUAL_EFFECT,
    BUILTIN_EFFECT,
}

enum class ThemePreference(val id: String, val label: String) {
    DARK("dark", "Тёмная"),
    LIGHT("light", "Светлая"),
    SYSTEM("system", "Системная");

    companion object {
        fun fromId(id: String?): ThemePreference =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class EffectCategory(val label: String) {
    SMOOTH("Перелив"),
    PULSE("Пульсация"),
    JUMP("Смена"),
    STROBE("Стробоскоп"),
}

data class BuiltInEffect(
    val id: String,
    val name: String,
    val category: EffectCategory,
    val trionesMode: Int,
    val elkMode: Int,
    val previewColors: List<String>,
)

data class DualTransitionSample(
    val u: Float,
    val rgb: RgbColor,
    val brightness: Int,
    val direction: String,
)

data class ScannedBleDevice(
    val address: String,
    val name: String?,
    val rssi: Int,
    val advertisedServiceUuids: List<String> = emptyList(),
    val matchesQuickFilter: Boolean = false,
    val lastSeenMs: Long = System.currentTimeMillis(),
) {
    val displayName: String get() = name?.takeIf { it.isNotBlank() } ?: "Без имени"
}

data class GattCharacteristicProperties(
    val read: Boolean,
    val write: Boolean,
    val writeWithoutResponse: Boolean,
    val notify: Boolean,
    val indicate: Boolean,
) {
    val isWritable: Boolean get() = write || writeWithoutResponse
}

data class GattCharacteristicInfo(
    val uuid: String,
    val shortUuid: String,
    val properties: GattCharacteristicProperties,
)

data class GattServiceInfo(
    val uuid: String,
    val shortUuid: String,
    val characteristics: List<GattCharacteristicInfo>,
)

enum class LogLevel(val badge: String) {
    SYS("SYS"),
    TX("TX"),
    WARN("WARN"),
    ERR("ERR"),
}

data class BleLogEntry(
    val id: Long,
    val timestampMs: Long,
    val level: LogLevel,
    val message: String,
    val hex: String? = null,
    val charUuid: String? = null,
    val method: String? = null,
    val profile: String? = null,
)

data class BleConnectionSnapshot(
    val isConnected: Boolean = false,
    val isConnecting: Boolean = false,
    val deviceName: String? = null,
    val deviceAddress: String? = null,
    val detectedProfile: LedProfile? = null,
    val protocolOverride: ProtocolOverride = ProtocolOverride.AUTO,
    val activeServiceUuid: String? = null,
    val activeCharUuid: String? = null,
    val servicesTree: List<GattServiceInfo> = emptyList(),
    val unexpectedDisconnectDeviceName: String? = null,
    val lastKnownDeviceName: String? = null,
    val lastKnownDeviceAddress: String? = null,
) {
    val activeProfile: LedProfile
        get() = when (protocolOverride) {
            ProtocolOverride.TRIONES -> LedProfile.TRIONES
            ProtocolOverride.ELK_BLEDOM -> LedProfile.ELK_BLEDOM
            ProtocolOverride.AUTO -> detectedProfile ?: LedProfile.TRIONES
        }

    val needsManualCharacteristic: Boolean
        get() = isConnected && activeCharUuid == null

    val canQuickReconnect: Boolean
        get() = !isConnected && !lastKnownDeviceAddress.isNullOrBlank()
}

data class SavedSettings(
    val rgb: RgbColor = RgbColor(255, 158, 44),
    val brightness: Int = 85,
    val speed: Int = 55,
    val builtInSpeed: Int = 55,
    val channelOrder: ChannelOrder = ChannelOrder.RGB,
    val effectColor1: EffectColorSlot = EffectColorSlot(255, 106, 0, 100),
    val effectColor2: EffectColorSlot = EffectColorSlot(0, 200, 255, 35),
    val favoriteEffects: List<FavoriteEffect> = emptyList(),
    val presets: List<ColorPreset> = DefaultPresets,
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
    val autoReconnect: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val useSystemDynamicColor: Boolean = false,
)

val DefaultPresets: List<ColorPreset> = listOf(
    ColorPreset("warm-white", "Тёплый белый", 255, 214, 153),
    ColorPreset("cool-white", "Холодный белый", 224, 240, 255),
    ColorPreset("red", "Красный", 255, 42, 42),
    ColorPreset("orange", "Оранжевый", 255, 138, 0),
    ColorPreset("green", "Зелёный", 0, 230, 118),
    ColorPreset("cyan", "Голубой", 0, 212, 255),
    ColorPreset("blue", "Синий", 41, 98, 255),
    ColorPreset("violet", "Фиолетовый", 170, 0, 255),
)
