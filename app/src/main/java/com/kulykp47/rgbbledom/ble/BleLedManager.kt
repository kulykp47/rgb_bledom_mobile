package com.kulykp47.rgbbledom.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import com.kulykp47.rgbbledom.model.BleConnectionSnapshot
import com.kulykp47.rgbbledom.model.BleLogEntry
import com.kulykp47.rgbbledom.model.GattCharacteristicInfo
import com.kulykp47.rgbbledom.model.GattCharacteristicProperties
import com.kulykp47.rgbbledom.model.GattServiceInfo
import com.kulykp47.rgbbledom.model.LedProfile
import com.kulykp47.rgbbledom.model.LogLevel
import com.kulykp47.rgbbledom.model.ProtocolOverride
import com.kulykp47.rgbbledom.model.ScannedBleDevice
import kotlinx.coroutines.CompletableDeferred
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.atomic.AtomicLong

sealed interface BleEvent {
    data class Connected(val snapshot: BleConnectionSnapshot) : BleEvent
    data class Disconnected(val unexpected: Boolean, val deviceName: String) : BleEvent
    data object ManualCharacteristicRequired : BleEvent
    data class Toast(val message: String, val isError: Boolean = false) : BleEvent
}

class BleLedManager(
    private val context: Context,
    private val throttleMs: Long = 70L,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val _snapshot = MutableStateFlow(BleConnectionSnapshot())
    val snapshot: StateFlow<BleConnectionSnapshot> = _snapshot.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _scannedDevices = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val scannedDevices: StateFlow<List<ScannedBleDevice>> = _scannedDevices.asStateFlow()

    private val _logs = MutableStateFlow<List<BleLogEntry>>(emptyList())
    val logs: StateFlow<List<BleLogEntry>> = _logs.asStateFlow()

    private val _txPacketCount = MutableStateFlow(0)
    val txPacketCount: StateFlow<Int> = _txPacketCount.asStateFlow()

    private val _events = MutableSharedFlow<BleEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<BleEvent> = _events.asSharedFlow()

    private val logIdSeq = AtomicLong(1L)
    private val scannedMap = LinkedHashMap<String, ScannedBleDevice>()
    private val scanLock = Any()

    @Volatile
    var autoReconnectEnabled: Boolean = true

    @Volatile
    private var gatt: BluetoothGatt? = null

    @Volatile
    private var activeCharacteristic: BluetoothGattCharacteristic? = null

    @Volatile
    private var intentionalDisconnect = false

    @Volatile
    private var reconnecting = false

    @Volatile
    private var pendingWriteDeferred: CompletableDeferred<Int>? = null

    private var scanTimeoutJob: Job? = null
    private var reconnectJob: Job? = null

    // Serialized write queue + 70ms leading/trailing throttle
    private data class QueuedWrite(
        val bytes: ByteArray,
        val label: String,
        val completion: CompletableDeferred<Boolean>,
    )

    private val queueMutex = Mutex()
    private val writeQueue = ArrayDeque<QueuedWrite>()
    private var isFlushing = false

    private val throttleLock = Any()
    private var lastThrottleSendMs = 0L
    private var pendingThrottled: Pair<ByteArray, String>? = null
    private var throttleJob: Job? = null

    val isBluetoothSupported: Boolean
        get() = bluetoothAdapter != null &&
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    val isBluetoothEnabled: Boolean
        get() = bluetoothAdapter?.isEnabled == true

    fun hasScanPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasConnectPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun setLastKnownDevice(address: String?, name: String?) {
        if (address.isNullOrBlank()) return
        _snapshot.update {
            it.copy(
                lastKnownDeviceAddress = address,
                lastKnownDeviceName = name?.takeIf { n -> n.isNotBlank() } ?: address,
            )
        }
    }

    fun dismissUnexpectedDisconnectBanner() {
        _snapshot.update { it.copy(unexpectedDisconnectDeviceName = null) }
    }

    fun setProtocolOverride(override: ProtocolOverride) {
        _snapshot.update { it.copy(protocolOverride = override) }
        val snap = _snapshot.value
        val msg = if (override == ProtocolOverride.AUTO) {
            "Протокол: автоопределение (${snap.activeProfile.shortLabel})"
        } else {
            "Выбран протокол вручную: ${snap.activeProfile.label}"
        }
        appendLog(LogLevel.SYS, msg)
    }

    fun clearLogs() {
        _txPacketCount.value = 0
        _logs.value = emptyList()
    }

    @SuppressLint("MissingPermission")
    fun startScan(scanAll: Boolean = false) {
        if (!isBluetoothSupported) {
            appendLog(LogLevel.ERR, "Bluetooth LE не поддерживается на этом устройстве")
            _events.tryEmit(BleEvent.Toast("Bluetooth LE не поддерживается", isError = true))
            return
        }
        if (!isBluetoothEnabled) {
            appendLog(LogLevel.WARN, "Bluetooth выключен — включите Bluetooth для поиска")
            _events.tryEmit(BleEvent.Toast("Включите Bluetooth на телефоне", isError = true))
            return
        }
        if (!hasScanPermission()) {
            appendLog(LogLevel.WARN, "Нет разрешения на поиск Bluetooth-устройств")
            return
        }

        stopScan()

        synchronized(scanLock) {
            scannedMap.clear()
            _scannedDevices.value = emptyList()
        }

        val scanner = bluetoothAdapter?.bluetoothLeScanner
        if (scanner == null) {
            appendLog(LogLevel.ERR, "BLE-сканер недоступен")
            return
        }

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        try {
            scanner.startScan(null, settings, scanCallback)
            _isScanning.value = true
            appendLog(
                LogLevel.SYS,
                if (scanAll) {
                    "Открыт поиск всех BLE-устройств..."
                } else {
                    "Быстрый поиск BLE (${LedProtocols.QUICK_SCAN_NAME_PREFIXES.joinToString(", ")})..."
                },
            )
            scanTimeoutJob?.cancel()
            scanTimeoutJob = scope.launch {
                delay(15_000L)
                stopScan()
            }
        } catch (t: Throwable) {
            _isScanning.value = false
            appendLog(LogLevel.ERR, "Ошибка запуска сканирования BLE: ${t.message ?: t}")
            _events.tryEmit(BleEvent.Toast("Не удалось запустить поиск BLE", isError = true))
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        scanTimeoutJob?.cancel()
        scanTimeoutJob = null
        if (!_isScanning.value) return
        _isScanning.value = false
        try {
            if (hasScanPermission() && isBluetoothEnabled) {
                bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
            }
        } catch (_: Throwable) {
            // Ignore scanner stop race if BT turned off
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val advertisedName = result.scanRecord?.deviceName
            val deviceName = try {
                if (hasConnectPermission()) device.name else null
            } catch (_: SecurityException) {
                null
            }
            val resolvedName = advertisedName?.takeIf { it.isNotBlank() }
                ?: deviceName?.takeIf { it.isNotBlank() }

            val serviceUuids = result.scanRecord?.serviceUuids
                ?.map { it.uuid.toString() }
                .orEmpty()

            val matchesQuick = LedProtocols.matchesQuickScanFilter(resolvedName, serviceUuids)

            synchronized(scanLock) {
                val existing = scannedMap[address]
                val mergedName = resolvedName ?: existing?.name
                val mergedUuids = (serviceUuids + existing?.advertisedServiceUuids.orEmpty()).distinct()
                val mergedMatches = matchesQuick ||
                    (existing?.matchesQuickFilter == true) ||
                    LedProtocols.matchesQuickScanFilter(mergedName, mergedUuids)

                scannedMap[address] = ScannedBleDevice(
                    address = address,
                    name = mergedName,
                    rssi = result.rssi,
                    advertisedServiceUuids = mergedUuids,
                    matchesQuickFilter = mergedMatches,
                    lastSeenMs = System.currentTimeMillis(),
                )
                _scannedDevices.value = scannedMap.values
                    .sortedWith(
                        compareByDescending<ScannedBleDevice> { it.matchesQuickFilter }
                            .thenByDescending { !it.name.isNullOrBlank() }
                            .thenByDescending { it.rssi },
                    )
            }
        }

        override fun onScanFailed(errorCode: Int) {
            _isScanning.value = false
            appendLog(LogLevel.ERR, "Ошибка сканирования BLE (код $errorCode)")
        }
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(address: String, displayName: String? = null) {
        if (!isBluetoothEnabled) {
            _events.tryEmit(BleEvent.Toast("Включите Bluetooth для подключения", isError = true))
            return
        }
        if (!hasConnectPermission()) {
            appendLog(LogLevel.WARN, "Нет разрешения BLUETOOTH_CONNECT")
            return
        }

        stopScan()
        reconnectJob?.cancel()
        clearPendingWrites()

        val adapter = bluetoothAdapter ?: return
        val remoteDevice = try {
            adapter.getRemoteDevice(address)
        } catch (t: Throwable) {
            appendLog(LogLevel.ERR, "Некорректный адрес BLE: $address")
            return
        }

        val resolvedName = displayName?.takeIf { it.isNotBlank() }
            ?: try {
                remoteDevice.name?.takeIf { it.isNotBlank() }
            } catch (_: SecurityException) {
                null
            }
            ?: address

        closeExistingGatt(intentional = true)
        intentionalDisconnect = false

        _snapshot.update {
            it.copy(
                isConnected = false,
                isConnecting = true,
                deviceName = resolvedName,
                deviceAddress = address,
                lastKnownDeviceName = resolvedName,
                lastKnownDeviceAddress = address,
                unexpectedDisconnectDeviceName = null,
                detectedProfile = null,
                activeServiceUuid = null,
                activeCharUuid = null,
                servicesTree = emptyList(),
            )
        }

        appendLog(LogLevel.SYS, "Подключение к «$resolvedName» ($address)...")

        try {
            gatt = remoteDevice.connectGatt(
                context,
                false,
                gattCallback,
                BluetoothDevice.TRANSPORT_LE,
            )
        } catch (t: Throwable) {
            _snapshot.update { it.copy(isConnecting = false, isConnected = false) }
            appendLog(LogLevel.ERR, "Ошибка подключения GATT: ${t.message ?: t}")
            _events.tryEmit(BleEvent.Toast("Ошибка подключения: ${t.message ?: "BLE"}", isError = true))
        }
    }

    fun reconnectLastDevice() {
        val snap = _snapshot.value
        val address = snap.lastKnownDeviceAddress
        if (address.isNullOrBlank()) {
            _events.tryEmit(BleEvent.Toast("Нет сохранённого устройства для переподключения", isError = true))
            return
        }
        appendLog(LogLevel.SYS, "Переподключение к ${snap.lastKnownDeviceName ?: address}...")
        connectToDevice(address, snap.lastKnownDeviceName)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        reconnectJob?.cancel()
        clearPendingWrites()
        val devName = _snapshot.value.deviceName ?: _snapshot.value.lastKnownDeviceName ?: "устройства"
        if (gatt != null) {
            appendLog(LogLevel.SYS, "Отключение от «$devName»...")
        }
        closeExistingGatt(intentional = true)
        activeCharacteristic = null

        _snapshot.update {
            it.copy(
                isConnected = false,
                isConnecting = false,
                detectedProfile = null,
                activeServiceUuid = null,
                activeCharUuid = null,
                servicesTree = emptyList(),
                unexpectedDisconnectDeviceName = null,
            )
        }
        _events.tryEmit(BleEvent.Disconnected(unexpected = false, deviceName = devName))
    }

    @SuppressLint("MissingPermission")
    private fun closeExistingGatt(intentional: Boolean) {
        val currentGatt = gatt
        gatt = null
        activeCharacteristic = null
        pendingWriteDeferred?.complete(-1)
        pendingWriteDeferred = null
        if (currentGatt != null) {
            intentionalDisconnect = intentional
            try {
                currentGatt.disconnect()
            } catch (_: Throwable) {
                // ignore
            }
            try {
                currentGatt.close()
            } catch (_: Throwable) {
                // ignore
            }
        }
    }

    fun selectCharacteristic(serviceUuid: String, charUuid: String): Boolean {
        val currentGatt = gatt ?: return false
        val svc = currentGatt.services.firstOrNull {
            it.uuid.toString().equals(serviceUuid, ignoreCase = true)
        } ?: return false
        val ch = svc.characteristics.firstOrNull {
            it.uuid.toString().equals(charUuid, ignoreCase = true)
        } ?: return false

        val props = extractProperties(ch)
        if (!props.isWritable) {
            appendLog(
                LogLevel.WARN,
                "Характеристика ${LedProtocols.formatUuidLabel(ch.uuid.toString())} не поддерживает запись",
            )
            return false
        }

        activeCharacteristic = ch
        _snapshot.update {
            it.copy(
                activeServiceUuid = svc.uuid.toString(),
                activeCharUuid = ch.uuid.toString(),
            )
        }
        appendLog(
            LogLevel.SYS,
            "Выбрана характеристика записи: ${LedProtocols.formatUuidLabel(ch.uuid.toString())} (сервис ${LedProtocols.formatUuidLabel(svc.uuid.toString())})",
        )
        return true
    }

    private fun extractProperties(ch: BluetoothGattCharacteristic): GattCharacteristicProperties {
        val p = ch.properties
        return GattCharacteristicProperties(
            read = (p and BluetoothGattCharacteristic.PROPERTY_READ) != 0,
            write = (p and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0,
            writeWithoutResponse = (p and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0,
            notify = (p and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0,
            indicate = (p and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0,
        )
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gattObj: BluetoothGatt, status: Int, newState: Int) {
            if (gattObj !== gatt) {
                try {
                    gattObj.close()
                } catch (_: Throwable) {
                }
                return
            }

            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                val devName = _snapshot.value.deviceName ?: gattObj.device.address
                appendLog(LogLevel.SYS, "GATT-соединение установлено с «$devName»")
                try {
                    gattObj.discoverServices()
                } catch (t: Throwable) {
                    appendLog(LogLevel.ERR, "Ошибка поиска сервисов GATT: ${t.message ?: t}")
                    handleDisconnected(gattObj, unexpected = true)
                }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val wasIntentional = intentionalDisconnect
                intentionalDisconnect = false
                if (!wasIntentional && status != BluetoothGatt.GATT_SUCCESS) {
                    appendLog(LogLevel.WARN, "GATT разрыв соединения (status=$status)")
                }
                handleDisconnected(gattObj, unexpected = !wasIntentional)
            }
        }

        override fun onServicesDiscovered(gattObj: BluetoothGatt, status: Int) {
            if (gattObj !== gatt) return
            if (status != BluetoothGatt.GATT_SUCCESS) {
                appendLog(LogLevel.ERR, "Не удалось получить сервисы GATT (status=$status)")
                handleDisconnected(gattObj, unexpected = true)
                return
            }

            val tree = gattObj.services.map { service ->
                val svcUuid = service.uuid.toString()
                GattServiceInfo(
                    uuid = svcUuid,
                    shortUuid = LedProtocols.shortUuid(svcUuid),
                    characteristics = service.characteristics.map { ch ->
                        val chUuid = ch.uuid.toString()
                        GattCharacteristicInfo(
                            uuid = chUuid,
                            shortUuid = LedProtocols.shortUuid(chUuid),
                            properties = extractProperties(ch),
                        )
                    },
                )
            }

            val detected = LedProtocols.detectProtocolFromServices(tree)
            val resolvedChar = if (detected.serviceUuid != null && detected.characteristic != null) {
                gattObj.services
                    .firstOrNull { it.uuid.toString().equals(detected.serviceUuid, ignoreCase = true) }
                    ?.characteristics
                    ?.firstOrNull { it.uuid.toString().equals(detected.characteristic.uuid, ignoreCase = true) }
            } else {
                null
            }

            activeCharacteristic = resolvedChar
            val updated = _snapshot.value.copy(
                isConnected = true,
                isConnecting = false,
                detectedProfile = detected.profile,
                activeServiceUuid = detected.serviceUuid,
                activeCharUuid = detected.characteristic?.uuid,
                servicesTree = tree,
                unexpectedDisconnectDeviceName = null,
            )
            _snapshot.value = updated

            if (detected.profile == LedProfile.MANUAL || detected.characteristic == null) {
                appendLog(
                    LogLevel.WARN,
                    "Стандартный профиль (LEDBLE/Triones или ELK-BLEDOM) не найден. Выберите характеристику для записи вручную в консоли отладки.",
                )
                _events.tryEmit(BleEvent.ManualCharacteristicRequired)
            } else {
                val modeStr = if (detected.characteristic.properties.writeWithoutResponse) {
                    "writeWithoutResponse"
                } else {
                    "writeWithResponse"
                }
                appendLog(
                    LogLevel.SYS,
                    "Определён ${detected.profile.label} (Service ${LedProtocols.formatUuidLabel(detected.serviceUuid.orEmpty())}, Char ${LedProtocols.formatUuidLabel(detected.characteristic.uuid)}, $modeStr)",
                )
            }

            _events.tryEmit(BleEvent.Connected(updated))
        }

        override fun onCharacteristicWrite(
            gattObj: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            pendingWriteDeferred?.complete(status)
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleDisconnected(gattObj: BluetoothGatt, unexpected: Boolean) {
        clearPendingWrites()
        pendingWriteDeferred?.complete(-1)
        pendingWriteDeferred = null
        activeCharacteristic = null

        val wasConnected = _snapshot.value.isConnected
        val devName = _snapshot.value.deviceName ?: _snapshot.value.lastKnownDeviceName ?: gattObj.device.address
        val devAddress = _snapshot.value.deviceAddress ?: _snapshot.value.lastKnownDeviceAddress

        if (gatt === gattObj) {
            gatt = null
        }
        try {
            gattObj.close()
        } catch (_: Throwable) {
        }

        _snapshot.update {
            it.copy(
                isConnected = false,
                isConnecting = false,
                activeCharUuid = null,
                activeServiceUuid = null,
                detectedProfile = null,
                servicesTree = emptyList(),
                unexpectedDisconnectDeviceName = if (unexpected && wasConnected) devName else null,
            )
        }

        if (!unexpected) {
            appendLog(LogLevel.SYS, "Устройство «$devName» отключено")
            _events.tryEmit(BleEvent.Disconnected(unexpected = false, deviceName = devName))
            return
        }

        if (wasConnected) {
            appendLog(LogLevel.WARN, "Соединение с «$devName» потеряно")
            _events.tryEmit(BleEvent.Disconnected(unexpected = true, deviceName = devName))

            if (autoReconnectEnabled && !devAddress.isNullOrBlank() && !reconnecting) {
                reconnecting = true
                reconnectJob?.cancel()
                reconnectJob = scope.launch {
                    try {
                        appendLog(LogLevel.SYS, "Попытка автоматического переподключения через 1.5 сек...")
                        delay(1500L)
                        if (!_snapshot.value.isConnected && !_snapshot.value.isConnecting && isBluetoothEnabled) {
                            connectToDevice(devAddress, devName)
                        }
                    } finally {
                        reconnecting = false
                    }
                }
            }
        } else {
            appendLog(LogLevel.ERR, "Не удалось подключиться к «$devName»")
            _events.tryEmit(BleEvent.Toast("Не удалось подключиться к «$devName»", isError = true))
        }
    }

    private fun clearPendingWrites() {
        synchronized(throttleLock) {
            throttleJob?.cancel()
            throttleJob = null
            pendingThrottled = null
        }
        scope.launch {
            queueMutex.withLock {
                while (writeQueue.isNotEmpty()) {
                    writeQueue.removeFirst().completion.complete(false)
                }
            }
        }
    }

    fun sendImmediate(
        bytes: ByteArray,
        label: String = "CMD",
        cancelPending: Boolean = false,
    ): CompletableDeferred<Boolean> {
        if (cancelPending) {
            synchronized(throttleLock) {
                throttleJob?.cancel()
                throttleJob = null
                pendingThrottled = null
            }
        }
        return enqueueWrite(bytes, label)
    }

    fun sendThrottled(bytes: ByteArray, label: String = "STREAM") {
        val now = SystemClock.elapsedRealtime()
        var sendNow = false

        synchronized(throttleLock) {
            val elapsed = now - lastThrottleSendMs
            if (elapsed >= throttleMs && throttleJob == null) {
                lastThrottleSendMs = now
                sendNow = true
            } else {
                pendingThrottled = bytes to label
                if (throttleJob == null) {
                    val waitMs = (throttleMs - elapsed).coerceAtLeast(10L)
                    throttleJob = scope.launch {
                        delay(waitMs)
                        val payload = synchronized(throttleLock) {
                            throttleJob = null
                            val item = pendingThrottled
                            pendingThrottled = null
                            if (item != null) {
                                lastThrottleSendMs = SystemClock.elapsedRealtime()
                            }
                            item
                        }
                        if (payload != null) {
                            enqueueWrite(payload.first, payload.second)
                        }
                    }
                }
            }
        }

        if (sendNow) {
            enqueueWrite(bytes, label)
        }
    }

    private fun enqueueWrite(bytes: ByteArray, label: String): CompletableDeferred<Boolean> {
        val deferred = CompletableDeferred<Boolean>()
        if (!_snapshot.value.isConnected) {
            deferred.complete(false)
            return deferred
        }

        val copy = bytes.copyOf()
        scope.launch {
            var shouldFlush = false
            queueMutex.withLock {
                if (!_snapshot.value.isConnected) {
                    deferred.complete(false)
                    return@withLock
                }
                if (writeQueue.size >= 12) {
                    writeQueue.removeFirst().completion.complete(false)
                }
                writeQueue.addLast(QueuedWrite(copy, label, deferred))
                if (!isFlushing) {
                    isFlushing = true
                    shouldFlush = true
                }
            }
            if (shouldFlush) {
                flushQueue()
            }
        }
        return deferred
    }

    private suspend fun flushQueue() {
        try {
            while (true) {
                val item = queueMutex.withLock {
                    if (writeQueue.isEmpty()) {
                        isFlushing = false
                        null
                    } else {
                        writeQueue.removeFirst()
                    }
                } ?: break

                if (!_snapshot.value.isConnected) {
                    item.completion.complete(false)
                    continue
                }

                val ok = performWrite(item.bytes, item.label)
                item.completion.complete(ok)
            }
        } catch (t: Throwable) {
            queueMutex.withLock { isFlushing = false }
        }
    }

    @SuppressLint("MissingPermission")
    @Suppress("DEPRECATION")
    private suspend fun performWrite(bytes: ByteArray, label: String): Boolean {
        val currentGatt = gatt
        val ch = activeCharacteristic
        val hex = LedProtocols.bytesToHex(bytes)

        if (currentGatt == null || ch == null) {
            appendLog(
                LogLevel.ERR,
                "Ошибка отправки [$label]: характеристика для записи не выбрана",
                hex = hex,
            )
            return false
        }

        val props = extractProperties(ch)
        val primaryType = if (props.writeWithoutResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }
        val fallbackType = if (primaryType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE && props.write) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            null
        }

        suspend fun attempt(writeType: Int): Boolean {
            val writeDeferred = CompletableDeferred<Int>()
            pendingWriteDeferred = writeDeferred

            val initiated = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    currentGatt.writeCharacteristic(ch, bytes, writeType) == BluetoothStatusCodes.SUCCESS
                } else {
                    ch.writeType = writeType
                    ch.value = bytes
                    currentGatt.writeCharacteristic(ch)
                }
            } catch (t: Throwable) {
                pendingWriteDeferred = null
                appendLog(LogLevel.ERR, "Ошибка записи [$label]: ${t.message ?: t}", hex = hex)
                return false
            }

            if (!initiated) {
                pendingWriteDeferred = null
                return false
            }

            // Wait for callback with safety timeout (some BLE LED chips are fire-and-forget on NO_RESPONSE)
            val timeoutMs = if (writeType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) 120L else 450L
            val resultStatus = withTimeoutOrNull(timeoutMs) { writeDeferred.await() }
            pendingWriteDeferred = null

            return resultStatus == null || resultStatus == BluetoothGatt.GATT_SUCCESS
        }

        var usedMethod = if (primaryType == BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE) {
            "writeNoResp"
        } else {
            "writeWithResp"
        }

        var success = attempt(primaryType)
        if (!success && fallbackType != null) {
            usedMethod = "writeWithResp (fallback)"
            success = attempt(fallbackType)
        }

        if (success) {
            _txPacketCount.update { it + 1 }
            appendLog(
                level = LogLevel.TX,
                message = label,
                hex = hex,
                charUuid = LedProtocols.formatUuidLabel(ch.uuid.toString()),
                method = usedMethod,
                profile = _snapshot.value.activeProfile.shortLabel,
            )
            return true
        } else {
            appendLog(
                level = LogLevel.ERR,
                message = "Ошибка отправки [$label]: контроллер не принял пакет",
                hex = hex,
            )
            return false
        }
    }

    fun appendLog(
        level: LogLevel,
        message: String,
        hex: String? = null,
        charUuid: String? = null,
        method: String? = null,
        profile: String? = null,
    ) {
        val entry = BleLogEntry(
            id = logIdSeq.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            level = level,
            message = message,
            hex = hex,
            charUuid = charUuid,
            method = method,
            profile = profile,
        )
        _logs.update { current ->
            val next = if (current.size >= 120) current.drop(current.size - 119) else current
            next + entry
        }
    }
}
