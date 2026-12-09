package com.kulykp47.rgbbledom.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.kulykp47.rgbbledom.model.ChannelOrder
import com.kulykp47.rgbbledom.model.ColorPreset
import com.kulykp47.rgbbledom.model.DefaultPresets
import com.kulykp47.rgbbledom.model.EffectColorSlot
import com.kulykp47.rgbbledom.model.FavoriteEffect
import com.kulykp47.rgbbledom.model.RgbColor
import com.kulykp47.rgbbledom.model.SavedSettings
import com.kulykp47.rgbbledom.model.ThemePreference
import kotlinx.coroutines.flow.first
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rgb_bledom_settings_v1")

class SettingsRepository(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private object Keys {
        val RGB = stringPreferencesKey("rgb")
        val BRIGHTNESS = intPreferencesKey("brightness")
        val SPEED = intPreferencesKey("speed")
        val BUILTIN_SPEED = intPreferencesKey("builtin_speed")
        val CHANNEL_ORDER = stringPreferencesKey("channel_order")
        val EFFECT_COLOR_1 = stringPreferencesKey("effect_color_1")
        val EFFECT_COLOR_2 = stringPreferencesKey("effect_color_2")
        val FAVORITE_EFFECTS = stringPreferencesKey("favorite_effects")
        val PRESETS = stringPreferencesKey("presets")
        val LAST_DEVICE_ADDRESS = stringPreferencesKey("last_device_address")
        val LAST_DEVICE_NAME = stringPreferencesKey("last_device_name")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val USE_SYSTEM_DYNAMIC_COLOR = booleanPreferencesKey("use_system_dynamic_color")
    }

    suspend fun load(): SavedSettings {
        val defaults = SavedSettings()
        return try {
            val prefs = context.dataStore.data.first()
            val rgb = prefs[Keys.RGB]?.let {
                runCatching { json.decodeFromString<RgbColor>(it).clamped() }.getOrNull()
            } ?: defaults.rgb

            val effectColor1 = prefs[Keys.EFFECT_COLOR_1]?.let {
                runCatching { json.decodeFromString<EffectColorSlot>(it).sanitized() }.getOrNull()
            } ?: defaults.effectColor1

            val effectColor2 = prefs[Keys.EFFECT_COLOR_2]?.let {
                runCatching { json.decodeFromString<EffectColorSlot>(it).sanitized() }.getOrNull()
            } ?: defaults.effectColor2

            val favorites = prefs[Keys.FAVORITE_EFFECTS]?.let {
                runCatching {
                    json.decodeFromString<List<FavoriteEffect>>(it).mapNotNull { fx ->
                        val name = fx.name.trim().take(36)
                        if (name.isEmpty()) null else fx.copy(
                            name = name,
                            color1 = fx.color1.sanitized(),
                            color2 = fx.color2.sanitized(),
                            speed = fx.speed.coerceIn(1, 100),
                        )
                    }
                }.getOrNull()
            } ?: defaults.favoriteEffects

            val presets = prefs[Keys.PRESETS]?.let { raw ->
                runCatching {
                    val decoded = json.decodeFromString<List<ColorPreset>>(raw)
                    if (decoded.size == 8) {
                        decoded.mapIndexed { idx, p ->
                            val fallback = DefaultPresets[idx]
                            ColorPreset(
                                id = p.id.ifBlank { fallback.id },
                                name = p.name.trim().ifBlank { fallback.name },
                                r = p.r.coerceIn(0, 255),
                                g = p.g.coerceIn(0, 255),
                                b = p.b.coerceIn(0, 255),
                            )
                        }
                    } else {
                        defaults.presets
                    }
                }.getOrNull()
            } ?: defaults.presets

            SavedSettings(
                rgb = rgb,
                brightness = (prefs[Keys.BRIGHTNESS] ?: defaults.brightness).coerceIn(1, 100),
                speed = (prefs[Keys.SPEED] ?: defaults.speed).coerceIn(1, 100),
                builtInSpeed = (prefs[Keys.BUILTIN_SPEED] ?: defaults.builtInSpeed).coerceIn(1, 100),
                channelOrder = ChannelOrder.fromCode(prefs[Keys.CHANNEL_ORDER]),
                effectColor1 = effectColor1,
                effectColor2 = effectColor2,
                favoriteEffects = favorites,
                presets = presets,
                lastDeviceAddress = prefs[Keys.LAST_DEVICE_ADDRESS],
                lastDeviceName = prefs[Keys.LAST_DEVICE_NAME],
                autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: defaults.autoReconnect,
                themePreference = ThemePreference.fromId(prefs[Keys.THEME_PREFERENCE]),
                useSystemDynamicColor = prefs[Keys.USE_SYSTEM_DYNAMIC_COLOR] ?: defaults.useSystemDynamicColor,
            )
        } catch (_: Throwable) {
            defaults
        }
    }

    suspend fun save(settings: SavedSettings) {
        runCatching {
            context.dataStore.edit { prefs ->
                prefs[Keys.RGB] = json.encodeToString(settings.rgb)
                prefs[Keys.BRIGHTNESS] = settings.brightness
                prefs[Keys.SPEED] = settings.speed
                prefs[Keys.BUILTIN_SPEED] = settings.builtInSpeed
                prefs[Keys.CHANNEL_ORDER] = settings.channelOrder.code
                prefs[Keys.EFFECT_COLOR_1] = json.encodeToString(settings.effectColor1)
                prefs[Keys.EFFECT_COLOR_2] = json.encodeToString(settings.effectColor2)
                prefs[Keys.FAVORITE_EFFECTS] = json.encodeToString(settings.favoriteEffects)
                prefs[Keys.PRESETS] = json.encodeToString(settings.presets)
                settings.lastDeviceAddress?.let { prefs[Keys.LAST_DEVICE_ADDRESS] = it }
                settings.lastDeviceName?.let { prefs[Keys.LAST_DEVICE_NAME] = it }
                prefs[Keys.AUTO_RECONNECT] = settings.autoReconnect
                prefs[Keys.THEME_PREFERENCE] = settings.themePreference.id
                prefs[Keys.USE_SYSTEM_DYNAMIC_COLOR] = settings.useSystemDynamicColor
            }
        }
    }
}
