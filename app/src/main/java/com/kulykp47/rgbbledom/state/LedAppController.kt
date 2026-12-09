package com.kulykp47.rgbbledom.state

import android.content.Context
import android.os.SystemClock
import com.kulykp47.rgbbledom.ble.BleEvent
import com.kulykp47.rgbbledom.ble.BleLedManager
import com.kulykp47.rgbbledom.ble.LedControlService
import com.kulykp47.rgbbledom.ble.LedProtocols
import com.kulykp47.rgbbledom.data.SettingsRepository
import com.kulykp47.rgbbledom.model.BleConnectionSnapshot
import com.kulykp47.rgbbledom.model.BleLogEntry
import com.kulykp47.rgbbledom.model.ChannelOrder
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.ColorPreset
import com.kulykp47.rgbbledom.model.DefaultPresets
import com.kulykp47.rgbbledom.model.DualTransitionSample
import com.kulykp47.rgbbledom.model.EffectColorSlot
import com.kulykp47.rgbbledom.model.FavoriteEffect
import com.kulykp47.rgbbledom.model.LedProfile
import com.kulykp47.rgbbledom.model.LightMode
import com.kulykp47.rgbbledom.model.ProtocolOverride
import com.kulykp47.rgbbledom.model.RgbColor
import com.kulykp47.rgbbledom.model.SavedSettings
import com.kulykp47.rgbbledom.model.ScannedBleDevice
import com.kulykp47.rgbbledom.model.ThemePreference
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

data class LedUiState(
    val power: Boolean = true,
    val rgb: RgbColor = RgbColor(255, 158, 44),
    val brightness: Int = 85,
    val mode: LightMode = LightMode.STATIC,
    val speed: Int = 55,
    val builtInSpeed: Int = 55,
    val activeBuiltInEffectId: String? = null,
    val effectColor1: EffectColorSlot = EffectColorSlot(255, 106, 0, 100),
    val effectColor2: EffectColorSlot = EffectColorSlot(0, 200, 255, 35),
    val dualSample: DualTransitionSample = DualTransitionSample(
        u = 0f,
        rgb = RgbColor(255, 106, 0),
        brightness = 100,
        direction = "Остановлен",
    ),
    val favoriteEffects: List<FavoriteEffect> = emptyList(),
    val selectedFavoriteEffectId: String? = null,
    val channelOrder: ChannelOrder = ChannelOrder.RGB,
    val presets: List<ColorPreset> = DefaultPresets,
    val presetEditMode: Boolean = false,
    val timerTotalSec: Long = 0L,
    val timerRemainingSec: Long? = null,
    val autoReconnect: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val useSystemDynamicColor: Boolean = false,
    val ble: BleConnectionSnapshot = BleConnectionSnapshot(),
    val isScanning: Boolean = false,
    val scannedDevices: List<ScannedBleDevice> = emptyList(),
    val logs: List<BleLogEntry> = emptyList(),
    val txPacketCount: Int = 0,
) {
    val isDualRunning: Boolean
        get() = mode == LightMode.DUAL_EFFECT && power

    val displayRgb: RgbColor
        get() = if (isDualRunning) dualSample.rgb else rgb

    val displayBrightness: Int
        get() = if (isDualRunning) dualSample.brightness else brightness

    val stripModeLabel: String
        get() {
            if (!power) return "Лента выключена"
            return when (mode) {
                LightMode.STATIC -> {
                    "Статический цвет ${ColorMath.rgbToHex(rgb)} · Яркость $brightness%"
                }
                LightMode.DUAL_EFFECT -> {
                    val h1 = ColorMath.rgbToHex(effectColor1.rgb)
                    val h2 = ColorMath.rgbToHex(effectColor2.rgb)
                    val liveHex = ColorMath.rgbToHex(dualSample.rgb)
                    "Цикл $h1 (${effectColor1.brightness}%) ⇄ $h2 (${effectColor2.brightness}%) · $liveHex (${dualSample.brightness}%)"
                }
                LightMode.BUILTIN_EFFECT -> {
                    val fx = LedProtocols.BUILT_IN_EFFECTS.firstOrNull { it.id == activeBuiltInEffectId }
                    "Режим контроллера: ${fx?.name ?: "Встроенный"} · $builtInSpeed%"
                }
            }
        }
}

class LedAppController(
    private val appContext: Context,
    val bleManager: BleLedManager,
    private val repository: SettingsRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private val _uiState = MutableStateFlow(LedUiState())
    val uiState: StateFlow<LedUiState> = _uiState.asStateFlow()

    private val _snackbar = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val snackbar: SharedFlow<String> = _snackbar.asSharedFlow()

    private val _openDebugTab = MutableSharedFlow<Unit>(extraBufferCapacity = 4)
    val openDebugTab: SharedFlow<Unit> = _openDebugTab.asSharedFlow()

    private var dualLoopJob: Job? = null
    private var dualPhase: Double = 0.0
    @Volatile
    private var lastDualBleKey: String = ""

    private var timerJob: Job? = null
    private var timerEndMs: Long? = null

    private var saveJob: Job? = null

    init {
        scope.launch {
            val saved = repository.load()
            bleManager.autoReconnectEnabled = saved.autoReconnect
            bleManager.setLastKnownDevice(saved.lastDeviceAddress, saved.lastDeviceName)
            _uiState.update { state ->
                state.copy(
                    rgb = saved.rgb,
                    brightness = saved.brightness,
                    speed = saved.speed,
                    builtInSpeed = saved.builtInSpeed,
                    channelOrder = saved.channelOrder,
                    effectColor1 = saved.effectColor1,
                    effectColor2 = saved.effectColor2,
                    favoriteEffects = saved.favoriteEffects,
                    presets = saved.presets,
                    autoReconnect = saved.autoReconnect,
                    themePreference = saved.themePreference,
                    useSystemDynamicColor = saved.useSystemDynamicColor,
                    dualSample = ColorMath.sampleDualTransition(saved.effectColor1, saved.effectColor2, 0.0)
                        .copy(direction = "Остановлен"),
                )
            }
        }

        scope.launch {
            combine(
                bleManager.snapshot,
                bleManager.isScanning,
                bleManager.scannedDevices,
                bleManager.logs,
                bleManager.txPacketCount,
            ) { snap, scanning, devices, logs, txCount ->
                BleCombined(snap, scanning, devices, logs, txCount)
            }.collect { combined ->
                _uiState.update { state ->
                    state.copy(
                        ble = combined.snap,
                        isScanning = combined.scanning,
                        scannedDevices = combined.devices,
                        logs = combined.logs,
                        txPacketCount = combined.txCount,
                    )
                }
            }
        }

        scope.launch {
            bleManager.events.collect { event ->
                when (event) {
                    is BleEvent.Connected -> {
                        val snap = event.snapshot
                        persistStateSoon()
                        if (_uiState.value.isDualRunning) {
                            prepareBleForDualEffect()
                            lastDualBleKey = ""
                        }
                        val msg = if (snap.needsManualCharacteristic) {
                            "Подключено к ${snap.deviceName} — выберите характеристику записи вручную"
                        } else {
                            "Подключено к ${snap.deviceName} (${snap.activeProfile.shortLabel})"
                        }
                        emitToast(msg)
                    }
                    is BleEvent.Disconnected -> {
                        if (event.unexpected) {
                            emitToast("Соединение с «${event.deviceName}» прервано")
                        } else {
                            emitToast("Отключено от «${event.deviceName}»")
                        }
                    }
                    BleEvent.ManualCharacteristicRequired -> {
                        _openDebugTab.tryEmit(Unit)
                    }
                    is BleEvent.Toast -> {
                        emitToast(event.message)
                    }
                }
            }
        }
    }

    private data class BleCombined(
        val snap: BleConnectionSnapshot,
        val scanning: Boolean,
        val devices: List<ScannedBleDevice>,
        val logs: List<BleLogEntry>,
        val txCount: Int,
    )

    fun showMessage(message: String) {
        _snackbar.tryEmit(message)
    }

    private fun emitToast(message: String) {
        _snackbar.tryEmit(message)
    }

    private fun persistStateSoon() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(150L)
            val s = _uiState.value
            repository.save(
                SavedSettings(
                    rgb = s.rgb,
                    brightness = s.brightness,
                    speed = s.speed,
                    builtInSpeed = s.builtInSpeed,
                    channelOrder = s.channelOrder,
                    effectColor1 = s.effectColor1,
                    effectColor2 = s.effectColor2,
                    favoriteEffects = s.favoriteEffects,
                    presets = s.presets,
                    lastDeviceAddress = s.ble.lastKnownDeviceAddress,
                    lastDeviceName = s.ble.lastKnownDeviceName,
                    autoReconnect = s.autoReconnect,
                    themePreference = s.themePreference,
                    useSystemDynamicColor = s.useSystemDynamicColor,
                ),
            )
        }
    }

    private fun updateForegroundServiceState() {
        val s = _uiState.value
        val runningLoop = s.isDualRunning
        val timerSec = s.timerRemainingSec
        if (runningLoop || timerSec != null) {
            val parts = buildList {
                if (runningLoop) {
                    add("Цикл ${ColorMath.rgbToHex(s.effectColor1.rgb)} ⇄ ${ColorMath.rgbToHex(s.effectColor2.rgb)}")
                }
                if (timerSec != null) {
                    add("Таймер: ${ColorMath.formatCountdown(timerSec)}")
                }
            }
            val title = s.ble.deviceName?.let { "RGB BLEDOM · $it" } ?: "RGB BLEDOM"
            LedControlService.startOrUpdate(appContext, title, parts.joinToString(" · "))
        } else {
            LedControlService.stop(appContext)
        }
    }

    /* ---------------------------------------------------------------------- */
    /* BLE Command Dispatchers                                                */
    /* ---------------------------------------------------------------------- */

    private fun sendCurrentColor(throttled: Boolean) {
        val s = _uiState.value
        if (!s.ble.isConnected) return
        val packet = LedProtocols.buildColorPacket(
            profile = s.ble.activeProfile,
            r = s.rgb.r,
            g = s.rgb.g,
            b = s.rgb.b,
            brightness = s.brightness,
            channelOrder = s.channelOrder,
        )
        val label = "COLOR ${ColorMath.rgbToHex(s.rgb)} [${s.channelOrder.code}]"
        if (throttled) {
            bleManager.sendThrottled(packet, label)
        } else {
            bleManager.sendImmediate(packet, label, cancelPending = true)
        }
    }

    private fun sendCurrentBrightness(throttled: Boolean) {
        val s = _uiState.value
        if (!s.ble.isConnected) return
        val packet = LedProtocols.buildBrightnessPacket(
            profile = s.ble.activeProfile,
            brightness = s.brightness,
            currentRgb = s.rgb,
            channelOrder = s.channelOrder,
        )
        val label = "BRIGHTNESS ${s.brightness}%"
        if (throttled) {
            bleManager.sendThrottled(packet, label)
        } else {
            bleManager.sendImmediate(packet, label, cancelPending = true)
        }
    }

    private fun sendPower(isOn: Boolean, labelPrefix: String = "POWER") {
        val s = _uiState.value
        if (!s.ble.isConnected) return
        val packet = LedProtocols.buildPowerPacket(s.ble.activeProfile, isOn)
        bleManager.sendImmediate(packet, "$labelPrefix ${if (isOn) "ON" else "OFF"}", cancelPending = true)
    }

    private fun prepareBleForDualEffect() {
        val s = _uiState.value
        if (!s.ble.isConnected) return
        if (s.ble.activeProfile == LedProfile.ELK_BLEDOM) {
            val fullBright = LedProtocols.buildBrightnessPacket(
                profile = LedProfile.ELK_BLEDOM,
                brightness = 100,
                currentRgb = s.effectColor1.rgb,
                channelOrder = s.channelOrder,
            )
            bleManager.sendImmediate(fullBright, "EFFECT BRIGHTNESS 100%", cancelPending = true)
        }
    }

    /* ---------------------------------------------------------------------- */
    /* Power, Static Color, Brightness & Presets                              */
    /* ---------------------------------------------------------------------- */

    fun togglePower() {
        setPower(!_uiState.value.power)
    }

    fun setPower(isOn: Boolean) {
        _uiState.update { it.copy(power = isOn) }
        sendPower(isOn)
        val s = _uiState.value
        if (!isOn) {
            stopDualLoopJob()
            _uiState.update {
                it.copy(
                    dualSample = it.dualSample.copy(
                        direction = if (it.mode == LightMode.DUAL_EFFECT) "Пауза (питание выкл)" else "Остановлен",
                    ),
                )
            }
        } else if (s.mode == LightMode.DUAL_EFFECT) {
            prepareBleForDualEffect()
            startDualLoopJob()
        }
        updateForegroundServiceState()
    }

    fun onColorWheelInput(rgb: RgbColor) {
        val clamped = rgb.clamped()
        val prev = _uiState.value
        val wasDual = prev.mode == LightMode.DUAL_EFFECT
        if (wasDual) {
            stopDualLoopJob()
        }
        val needPowerOn = !prev.power
        _uiState.update {
            it.copy(
                rgb = clamped,
                power = true,
                mode = LightMode.STATIC,
                activeBuiltInEffectId = null,
            )
        }
        if (needPowerOn) {
            sendPower(true)
        }
        if (wasDual && _uiState.value.ble.isConnected && _uiState.value.ble.activeProfile == LedProfile.ELK_BLEDOM) {
            sendCurrentBrightness(throttled = false)
        }
        sendCurrentColor(throttled = true)
        if (wasDual) updateForegroundServiceState()
    }

    fun onColorWheelCommit(rgb: RgbColor) {
        val clamped = rgb.clamped()
        _uiState.update { it.copy(rgb = clamped) }
        persistStateSoon()
        sendCurrentColor(throttled = true)
    }

    fun applyStaticHex(rawHex: String): Boolean {
        val parsed = ColorMath.hexToRgb(rawHex)
        if (parsed == null) {
            emitToast("Введите корректный HEX-цвет (например #FF7A00)")
            return false
        }
        val prev = _uiState.value
        val wasDual = prev.mode == LightMode.DUAL_EFFECT
        if (wasDual) stopDualLoopJob()
        val needPowerOn = !prev.power
        _uiState.update {
            it.copy(
                rgb = parsed,
                power = true,
                mode = LightMode.STATIC,
                activeBuiltInEffectId = null,
            )
        }
        if (needPowerOn) sendPower(true)
        persistStateSoon()
        if (_uiState.value.ble.isConnected && _uiState.value.ble.activeProfile == LedProfile.ELK_BLEDOM) {
            sendCurrentBrightness(throttled = false)
        }
        sendCurrentColor(throttled = false)
        if (wasDual) updateForegroundServiceState()
        return true
    }

    fun onBrightnessInput(brightnessPercent: Int) {
        val value = brightnessPercent.coerceIn(1, 100)
        val prev = _uiState.value
        val wasDual = prev.mode == LightMode.DUAL_EFFECT
        if (wasDual) stopDualLoopJob()
        _uiState.update {
            it.copy(
                brightness = value,
                mode = if (wasDual) LightMode.STATIC else it.mode,
            )
        }
        if (wasDual) {
            sendCurrentColor(throttled = false)
            updateForegroundServiceState()
        }
        sendCurrentBrightness(throttled = true)
    }

    fun onBrightnessCommit(brightnessPercent: Int) {
        val value = brightnessPercent.coerceIn(1, 100)
        _uiState.update { it.copy(brightness = value) }
        persistStateSoon()
        sendCurrentBrightness(throttled = true)
    }

    fun togglePresetEditMode() {
        _uiState.update { it.copy(presetEditMode = !it.presetEditMode) }
    }

    fun resetPresets() {
        _uiState.update { it.copy(presets = DefaultPresets, presetEditMode = false) }
        persistStateSoon()
        emitToast("Пресеты сброшены к значениям по умолчанию")
    }

    fun onPresetClick(index: Int) {
        val state = _uiState.value
        val preset = state.presets.getOrNull(index) ?: return

        if (state.presetEditMode) {
            overwritePreset(index)
            return
        }

        val wasDual = state.mode == LightMode.DUAL_EFFECT
        if (wasDual) stopDualLoopJob()
        val needPowerOn = !state.power
        val nextRgb = preset.rgb
        _uiState.update {
            it.copy(
                rgb = nextRgb,
                power = true,
                mode = LightMode.STATIC,
                activeBuiltInEffectId = null,
            )
        }
        if (needPowerOn) sendPower(true)
        persistStateSoon()
        if (wasDual && _uiState.value.ble.isConnected && _uiState.value.ble.activeProfile == LedProfile.ELK_BLEDOM) {
            sendCurrentBrightness(throttled = false)
        }
        sendCurrentColor(throttled = false)
        if (wasDual) updateForegroundServiceState()
    }

    fun overwritePreset(index: Int) {
        val state = _uiState.value
        val preset = state.presets.getOrNull(index) ?: return
        val updated = state.presets.toMutableList()
        updated[index] = preset.copy(r = state.rgb.r, g = state.rgb.g, b = state.rgb.b)
        _uiState.update { it.copy(presets = updated, presetEditMode = false) }
        persistStateSoon()
        emitToast("Пресет «${preset.name}» обновлён на ${ColorMath.rgbToHex(state.rgb)}")
    }

    /* ---------------------------------------------------------------------- */
    /* Two-Color Ping-Pong Dynamic Effect Engine                              */
    /* ---------------------------------------------------------------------- */

    fun toggleDualEffect() {
        if (_uiState.value.isDualRunning) {
            stopDualEffect(restoreStatic = true)
        } else {
            startDualEffect(resetPhase = true)
        }
    }

    fun startDualEffect(resetPhase: Boolean = true) {
        val wasOff = !_uiState.value.power
        if (resetPhase) dualPhase = 0.0
        _uiState.update {
            it.copy(
                mode = LightMode.DUAL_EFFECT,
                power = true,
                activeBuiltInEffectId = null,
            )
        }
        if (wasOff) sendPower(true)
        prepareBleForDualEffect()
        startDualLoopJob()
        updateForegroundServiceState()
    }

    fun stopDualEffect(restoreStatic: Boolean = true) {
        val wasDual = _uiState.value.mode == LightMode.DUAL_EFFECT
        stopDualLoopJob()
        _uiState.update {
            it.copy(
                mode = if (wasDual) LightMode.STATIC else it.mode,
                dualSample = it.dualSample.copy(direction = "Остановлен"),
            )
        }
        if (wasDual && restoreStatic && _uiState.value.power && _uiState.value.ble.isConnected) {
            if (_uiState.value.ble.activeProfile == LedProfile.ELK_BLEDOM) {
                sendCurrentBrightness(throttled = false)
            }
            sendCurrentColor(throttled = false)
        }
        updateForegroundServiceState()
    }

    private fun stopDualLoopJob() {
        dualLoopJob?.cancel()
        dualLoopJob = null
    }

    private fun startDualLoopJob() {
        stopDualLoopJob()
        lastDualBleKey = ""

        dualLoopJob = scope.launch {
            var lastFrameMs = SystemClock.elapsedRealtime()
            var lastBleSentMs = 0L

            while (isActive) {
                val state = _uiState.value
                if (state.mode != LightMode.DUAL_EFFECT || !state.power) break

                val now = SystemClock.elapsedRealtime()
                val dt = (now - lastFrameMs).coerceIn(0L, 250L)
                lastFrameMs = now

                val cycleMs = ColorMath.getCycleDurationMs(state.speed).coerceAtLeast(100L)
                dualPhase = (dualPhase + dt.toDouble() / cycleMs.toDouble()) % 1.0

                val sample = ColorMath.sampleDualTransition(state.effectColor1, state.effectColor2, dualPhase)
                _uiState.update { it.copy(dualSample = sample) }

                if (state.ble.isConnected && now - lastBleSentMs >= EFFECT_BLE_INTERVAL_MS) {
                    val scaled = ColorMath.scaleRgbByBrightness(
                        sample.rgb.r,
                        sample.rgb.g,
                        sample.rgb.b,
                        sample.brightness,
                    )
                    val key = "${scaled.r},${scaled.g},${scaled.b},${state.channelOrder.code},${state.ble.activeProfile.id}"
                    if (key != lastDualBleKey) {
                        lastDualBleKey = key
                        lastBleSentMs = now
                        val pkt = LedProtocols.buildScaledColorPacket(
                            profile = state.ble.activeProfile,
                            r = sample.rgb.r,
                            g = sample.rgb.g,
                            b = sample.rgb.b,
                            brightness = sample.brightness,
                            channelOrder = state.channelOrder,
                        )
                        val liveHex = ColorMath.rgbToHex(sample.rgb)
                        bleManager.sendThrottled(pkt, "LOOP $liveHex (${sample.brightness}%)")
                    }
                }

                delay(16L) // ~60 FPS UI visuals, steady 80ms BLE cadence
            }
        }
    }

    fun swapEffectColors() {
        _uiState.update {
            it.copy(
                effectColor1 = it.effectColor2,
                effectColor2 = it.effectColor1,
            )
        }
        lastDualBleKey = ""
        persistStateSoon()
        emitToast("Цвет 1 и Цвет 2 поменяны местами")
    }

    fun updateEffectSlotColor(slotIndex: Int, rgb: RgbColor, commit: Boolean = true) {
        val clamped = rgb.clamped()
        _uiState.update {
            if (slotIndex == 1) {
                it.copy(effectColor1 = it.effectColor1.copy(r = clamped.r, g = clamped.g, b = clamped.b))
            } else {
                it.copy(effectColor2 = it.effectColor2.copy(r = clamped.r, g = clamped.g, b = clamped.b))
            }
        }
        lastDualBleKey = ""
        if (commit) persistStateSoon()
    }

    fun applyEffectSlotHex(slotIndex: Int, rawHex: String): Boolean {
        val parsed = ColorMath.hexToRgb(rawHex)
        if (parsed == null) {
            emitToast("Введите корректный HEX-цвет (например #FF6A00)")
            return false
        }
        updateEffectSlotColor(slotIndex, parsed, commit = true)
        return true
    }

    fun updateEffectSlotBrightness(slotIndex: Int, brightnessPercent: Int, commit: Boolean = false) {
        val b = brightnessPercent.coerceIn(1, 100)
        _uiState.update {
            if (slotIndex == 1) {
                it.copy(effectColor1 = it.effectColor1.copy(brightness = b))
            } else {
                it.copy(effectColor2 = it.effectColor2.copy(brightness = b))
            }
        }
        lastDualBleKey = ""
        if (commit) persistStateSoon()
    }

    fun copyWheelToEffectSlot(slotIndex: Int) {
        val s = _uiState.value
        val newSlot = EffectColorSlot(
            r = s.rgb.r,
            g = s.rgb.g,
            b = s.rgb.b,
            brightness = s.brightness,
        )
        _uiState.update {
            if (slotIndex == 1) it.copy(effectColor1 = newSlot) else it.copy(effectColor2 = newSlot)
        }
        lastDualBleKey = ""
        persistStateSoon()
        val label = if (slotIndex == 1) "Цвет 1" else "Цвет 2"
        emitToast("$label: ${ColorMath.rgbToHex(s.rgb)} (${s.brightness}%)")
    }

    fun updateDualSpeed(speedPercent: Int, commit: Boolean = false) {
        val v = speedPercent.coerceIn(1, 100)
        _uiState.update { it.copy(speed = v) }
        if (commit) persistStateSoon()
    }

    /* ---------------------------------------------------------------------- */
    /* Favorite Custom Effects                                                */
    /* ---------------------------------------------------------------------- */

    fun saveFavoriteEffect(rawName: String) {
        val s = _uiState.value
        val trimmed = rawName.trim()
        val name = (if (trimmed.isNotEmpty()) trimmed else "Эффект #${s.favoriteEffects.size + 1}").take(36)
        val entry = FavoriteEffect(
            id = "fx_${System.currentTimeMillis()}_${(1000..9999).random()}",
            name = name,
            color1 = s.effectColor1,
            color2 = s.effectColor2,
            speed = s.speed,
        )
        _uiState.update {
            it.copy(
                favoriteEffects = listOf(entry) + it.favoriteEffects,
                selectedFavoriteEffectId = entry.id,
            )
        }
        persistStateSoon()
        emitToast("Эффект «${entry.name}» сохранён в избранное")
    }

    /**
     * Exact parity with PC app.js: loads favorite settings into the editor WITHOUT auto-starting.
     */
    fun loadFavoriteEffect(effectId: String) {
        val s = _uiState.value
        val fx = s.favoriteEffects.firstOrNull { it.id == effectId } ?: return

        if (s.mode == LightMode.DUAL_EFFECT) {
            stopDualEffect(restoreStatic = true)
        }
        lastDualBleKey = ""
        _uiState.update {
            it.copy(
                effectColor1 = fx.color1,
                effectColor2 = fx.color2,
                speed = fx.speed,
                selectedFavoriteEffectId = fx.id,
            )
        }
        persistStateSoon()
        emitToast("Настройки «${fx.name}» загружены — можно отрегулировать и нажать «Запустить»")
    }

    fun updateFavoriteEffect(effectId: String) {
        val s = _uiState.value
        val target = s.favoriteEffects.firstOrNull { it.id == effectId } ?: return
        val updatedList = s.favoriteEffects.map { item ->
            if (item.id == effectId) {
                item.copy(
                    color1 = s.effectColor1,
                    color2 = s.effectColor2,
                    speed = s.speed,
                )
            } else {
                item
            }
        }
        _uiState.update {
            it.copy(
                favoriteEffects = updatedList,
                selectedFavoriteEffectId = target.id,
            )
        }
        persistStateSoon()
        emitToast("Эффект «${target.name}» обновлён текущими настройками")
    }

    fun deleteFavoriteEffect(effectId: String) {
        val s = _uiState.value
        val target = s.favoriteEffects.firstOrNull { it.id == effectId } ?: return
        _uiState.update {
            it.copy(
                favoriteEffects = it.favoriteEffects.filterNot { item -> item.id == effectId },
                selectedFavoriteEffectId = if (it.selectedFavoriteEffectId == effectId) null else it.selectedFavoriteEffectId,
            )
        }
        persistStateSoon()
        emitToast("Эффект «${target.name}» удалён из избранного")
    }

    /* ---------------------------------------------------------------------- */
    /* Built-in Controller Hardware Effects (from protocols.js EFFECTS)       */
    /* ---------------------------------------------------------------------- */

    fun activateBuiltInEffect(effectId: String) {
        val effect = LedProtocols.BUILT_IN_EFFECTS.firstOrNull { it.id == effectId } ?: return
        val prev = _uiState.value
        if (prev.mode == LightMode.DUAL_EFFECT) {
            stopDualLoopJob()
        }
        val needPowerOn = !prev.power
        _uiState.update {
            it.copy(
                power = true,
                mode = LightMode.BUILTIN_EFFECT,
                activeBuiltInEffectId = effect.id,
            )
        }
        if (needPowerOn) sendPower(true)
        val s = _uiState.value
        if (s.ble.isConnected) {
            val packets = LedProtocols.buildEffectPackets(s.ble.activeProfile, effect.id, s.builtInSpeed)
            packets.forEachIndexed { idx, pkt ->
                bleManager.sendImmediate(pkt, "MODE ${effect.name} #${idx + 1}", cancelPending = idx == 0)
            }
        }
        updateForegroundServiceState()
    }

    fun updateBuiltInSpeed(speedPercent: Int, commit: Boolean = false) {
        val v = speedPercent.coerceIn(1, 100)
        _uiState.update { it.copy(builtInSpeed = v) }
        val s = _uiState.value
        val activeId = s.activeBuiltInEffectId
        if (s.mode == LightMode.BUILTIN_EFFECT && activeId != null && s.ble.isConnected) {
            val pkt = LedProtocols.buildSpeedPacket(s.ble.activeProfile, activeId, v)
            bleManager.sendThrottled(pkt, "EFFECT SPEED $v%")
        }
        if (commit) persistStateSoon()
    }

    /* ---------------------------------------------------------------------- */
    /* RGB Calibration, Sleep Timer & Appearance Settings                     */
    /* ---------------------------------------------------------------------- */

    fun setChannelOrder(order: ChannelOrder) {
        _uiState.update { it.copy(channelOrder = order) }
        lastDualBleKey = ""
        persistStateSoon()
        emitToast("Порядок каналов установлен: ${order.code}")
        val s = _uiState.value
        if (s.ble.isConnected && s.power && s.mode == LightMode.STATIC) {
            sendCurrentColor(throttled = false)
        }
    }

    fun startSleepTimer(minutes: Int) {
        if (minutes < 1 || minutes > 720) {
            emitToast("Укажите время таймера от 1 до 720 минут")
            return
        }
        cancelSleepTimer(silent = true)

        val totalSec = minutes * 60L
        timerEndMs = System.currentTimeMillis() + totalSec * 1000L
        _uiState.update {
            it.copy(
                timerTotalSec = totalSec,
                timerRemainingSec = totalSec,
            )
        }
        updateForegroundServiceState()

        timerJob = scope.launch {
            while (isActive) {
                val end = timerEndMs ?: break
                val remaining = ceil((end - System.currentTimeMillis()) / 1000.0).toLong()
                if (remaining <= 0L) {
                    timerEndMs = null
                    _uiState.update {
                        it.copy(
                            timerTotalSec = 0L,
                            timerRemainingSec = null,
                            power = false,
                            dualSample = it.dualSample.copy(
                                direction = if (it.mode == LightMode.DUAL_EFFECT) "Пауза (питание выкл)" else "Остановлен",
                            ),
                        )
                    }
                    stopDualLoopJob()
                    sendPower(false, "TIMER")
                    updateForegroundServiceState()
                    emitToast("Таймер истёк — светодиодная лента выключена")
                    break
                } else {
                    _uiState.update { it.copy(timerRemainingSec = remaining) }
                    if (remaining % 15L == 0L) {
                        updateForegroundServiceState()
                    }
                }
                delay(500L)
            }
        }

        emitToast("Таймер автовыключения установлен на $minutes мин")
    }

    fun cancelSleepTimer(silent: Boolean = false) {
        timerJob?.cancel()
        timerJob = null
        timerEndMs = null
        _uiState.update { it.copy(timerTotalSec = 0L, timerRemainingSec = null) }
        updateForegroundServiceState()
        if (!silent) {
            emitToast("Таймер автовыключения отменён")
        }
    }

    fun setAutoReconnect(enabled: Boolean) {
        bleManager.autoReconnectEnabled = enabled
        _uiState.update { it.copy(autoReconnect = enabled) }
        persistStateSoon()
    }

    fun setThemePreference(pref: ThemePreference) {
        _uiState.update { it.copy(themePreference = pref) }
        persistStateSoon()
    }

    fun setUseSystemDynamicColor(enabled: Boolean) {
        _uiState.update { it.copy(useSystemDynamicColor = enabled) }
        persistStateSoon()
    }

    /* ---------------------------------------------------------------------- */
    /* Debug Console Actions                                                  */
    /* ---------------------------------------------------------------------- */

    fun setProtocolOverride(override: ProtocolOverride) {
        bleManager.setProtocolOverride(override)
        lastDualBleKey = ""
        if (_uiState.value.isDualRunning) {
            prepareBleForDualEffect()
        }
    }

    fun selectCharacteristic(serviceUuid: String, charUuid: String) {
        val ok = bleManager.selectCharacteristic(serviceUuid, charUuid)
        if (ok) {
            emitToast("Выбрана характеристика ${LedProtocols.formatUuidLabel(charUuid)} для записи")
        }
    }

    fun sendManualHex(rawInput: String) {
        if (!_uiState.value.ble.isConnected) {
            emitToast("Сначала подключите Bluetooth-контроллер")
            return
        }
        try {
            val bytes = LedProtocols.parseHexString(rawInput)
            bleManager.sendImmediate(bytes, "MANUAL HEX")
            emitToast("Отправлено ${bytes.size} байт")
        } catch (e: IllegalArgumentException) {
            emitToast(e.message ?: "Ошибка разбора HEX")
        }
    }

    fun clearLogs() {
        bleManager.clearLogs()
    }

    fun formatLogsText(): String {
        val logs = _uiState.value.logs
        if (logs.isEmpty()) return ""
        val fmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.ROOT)
        return logs.joinToString("\n") { entry ->
            val ts = fmt.format(Date(entry.timestampMs))
            val meta = listOfNotNull(entry.charUuid, entry.method, entry.profile).joinToString(" • ")
            buildString {
                append(ts)
                append(" [")
                append(entry.level.badge)
                append("] ")
                append(entry.message)
                if (!entry.hex.isNullOrBlank()) {
                    append("  ")
                    append(entry.hex)
                    if (meta.isNotBlank()) {
                        append(" (")
                        append(meta)
                        append(")")
                    }
                }
            }
        }
    }

    companion object {
        private const val EFFECT_BLE_INTERVAL_MS = 80L
    }
}
