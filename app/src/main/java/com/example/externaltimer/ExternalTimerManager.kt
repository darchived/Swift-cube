package com.example.externaltimer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.ParcelUuid
import android.view.KeyEvent
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Pure duplicate-event debouncer shared by HID key listeners and tests.
 */
class ExternalInputDebouncer(
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    private val lastAcceptedByKey = HashMap<Int, Long>()

    fun shouldAccept(keyCode: Int, debounceWindowMs: Long): Boolean {
        val now = clockMs()
        val last = lastAcceptedByKey[keyCode]
        if (last != null && (now - last) < debounceWindowMs) {
            return false
        }
        lastAcceptedByKey[keyCode] = now
        return true
    }

    fun reset() {
        lastAcceptedByKey.clear()
    }
}

sealed interface ExternalTimerSignal {
    data object PressDown : ExternalTimerSignal
    data object PressUp : ExternalTimerSignal
    data object ToggleInspect : ExternalTimerSignal
    data object ResetOrCancel : ExternalTimerSignal
    data class RemoteStart(val reportedState: GanTimerState) : ExternalTimerSignal
    data class RemoteStop(val reportedTimeMs: Long?) : ExternalTimerSignal
    data class RemoteDisconnected(val message: String) : ExternalTimerSignal
}

/**
 * Real Android BLE + HID external timer manager.
 * - Never fabricates or mocks connected devices.
 * - Requests zero permissions on initialization; caller checks [requiredPermissions] only when user taps Scan.
 * - Safe disconnect handling: disconnecting emits [ExternalTimerSignal.RemoteDisconnected] without clearing or altering saved solves.
 */
class ExternalTimerManager(
    context: Context,
) {
    private val appContext = context.applicationContext
    private val debouncer = ExternalInputDebouncer()

    private val _connectionState = MutableStateFlow<ExternalTimerConnectionState>(ExternalTimerConnectionState.Disconnected)
    val connectionState: StateFlow<ExternalTimerConnectionState> = _connectionState.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredBleDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredBleDevice>> = _discoveredDevices.asStateFlow()

    private val _signals = MutableSharedFlow<ExternalTimerSignal>(extraBufferCapacity = 32)
    val signals: SharedFlow<ExternalTimerSignal> = _signals.asSharedFlow()

    private val _testEvents = MutableStateFlow<List<ExternalTimerTestEvent>>(emptyList())
    val testEvents: StateFlow<List<ExternalTimerTestEvent>> = _testEvents.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var activeScanner: BluetoothLeScanner? = null
    private var isScanning = false
    private var activeDeviceName: String = ""
    private var activeDeviceAddress: String = ""

    private fun bluetoothAdapter(): BluetoothAdapter? {
        val manager = appContext.getSystemService(BluetoothManager::class.java)
        return manager?.adapter
    }

    fun isBleSupported(): Boolean =
        appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE) &&
            bluetoothAdapter() != null

    fun isBluetoothEnabled(): Boolean =
        runCatching { bluetoothAdapter()?.isEnabled == true }.getOrDefault(false)

    fun requiredPermissions(): Array<String> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
        )
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasBlePermissions(): Boolean = requiredPermissions().all { perm ->
        ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
    }

    private fun recordTestEvent(source: String, label: String, wasDebounced: Boolean) {
        val event = ExternalTimerTestEvent(
            timestampMs = System.currentTimeMillis(),
            source = source,
            label = label,
            wasDebounced = wasDebounced,
        )
        _testEvents.value = (listOf(event) + _testEvents.value).take(20)
    }

    fun clearTestEvents() {
        _testEvents.value = emptyList()
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!isBleSupported()) {
            _connectionState.value = ExternalTimerConnectionState.Error(
                "Bluetooth Low Energy is not supported on this device. Use a BT/USB HID timer or the touchscreen timer.",
            )
            return
        }
        if (!hasBlePermissions()) {
            _connectionState.value = ExternalTimerConnectionState.Error(
                "Bluetooth permission is required to scan for external BLE timers.",
            )
            return
        }
        val adapter = bluetoothAdapter()
        if (adapter == null || !adapter.isEnabled) {
            _connectionState.value = ExternalTimerConnectionState.Error(
                "Bluetooth is turned off. Enable Bluetooth and try scanning again.",
            )
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _connectionState.value = ExternalTimerConnectionState.Error(
                "BLE scanner is unavailable on this device.",
            )
            return
        }
        stopScan()
        _discoveredDevices.value = emptyList()
        activeScanner = scanner
        isScanning = true
        _connectionState.value = ExternalTimerConnectionState.Scanning

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        runCatching {
            // Broad scan so both GAN 0xFFF0 and compatible bridge/unverified timers appear honestly
            scanner.startScan(emptyList<ScanFilter>(), settings, scanCallback)
        }.onFailure { err ->
            isScanning = false
            _connectionState.value = ExternalTimerConnectionState.Error(
                err.message ?: "Failed to start Bluetooth LE scan.",
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!isScanning) return
        isScanning = false
        if (hasBlePermissions()) {
            runCatching { activeScanner?.stopScan(scanCallback) }
        }
        activeScanner = null
        if (_connectionState.value is ExternalTimerConnectionState.Scanning) {
            _connectionState.value = ExternalTimerConnectionState.Disconnected
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val advertisedName = result.scanRecord?.deviceName ?: runCatching { device.name }.getOrNull()
            val ganUuid = ParcelUuid(GanTimerUuids.SERVICE_UUID)
            val advertisesGan = result.scanRecord?.serviceUuids?.contains(ganUuid) == true
            val isLikelyTimer = advertisesGan || (advertisedName != null && (
                advertisedName.contains("GAN", ignoreCase = true) ||
                    advertisedName.contains("Stackmat", ignoreCase = true) ||
                    advertisedName.contains("Timer", ignoreCase = true) ||
                    advertisedName.contains("QiYi", ignoreCase = true) ||
                    advertisedName.contains("QY-", ignoreCase = true)
                ))
            if (!isLikelyTimer) return

            val entry = DiscoveredBleDevice(
                address = address,
                name = advertisedName?.takeIf { it.isNotBlank() } ?: "BLE Timer ($address)",
                rssi = result.rssi,
                advertisesGanService = advertisesGan,
            )
            val current = _discoveredDevices.value.toMutableList()
            val existingIdx = current.indexOfFirst { it.address == address }
            if (existingIdx >= 0) {
                current[existingIdx] = entry
            } else {
                current.add(entry)
            }
            current.sortWith(compareByDescending<DiscoveredBleDevice> { it.advertisesGanService }.thenByDescending { it.rssi })
            _discoveredDevices.value = current
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            _connectionState.value = ExternalTimerConnectionState.Error("BLE scan failed (code $errorCode).")
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, fallbackName: String? = null) {
        if (!hasBlePermissions()) {
            _connectionState.value = ExternalTimerConnectionState.Error("Bluetooth permission is required to connect.")
            return
        }
        val adapter = bluetoothAdapter() ?: run {
            _connectionState.value = ExternalTimerConnectionState.Error("Bluetooth adapter unavailable.")
            return
        }
        stopScan()
        disconnectInternal(emitNotice = false)

        val device: BluetoothDevice = runCatching { adapter.getRemoteDevice(address) }.getOrElse {
            _connectionState.value = ExternalTimerConnectionState.Error("Invalid device address: $address")
            return
        }
        activeDeviceAddress = address
        activeDeviceName = fallbackName?.takeIf { it.isNotBlank() }
            ?: runCatching { device.name }.getOrNull()
            ?: address
        _connectionState.value = ExternalTimerConnectionState.Connecting(activeDeviceName, address)
        activeGatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        stopScan()
        disconnectInternal(emitNotice = true)
    }

    @SuppressLint("MissingPermission")
    private fun disconnectInternal(emitNotice: Boolean) {
        val wasConnected = _connectionState.value is ExternalTimerConnectionState.Connected
        runCatching {
            if (hasBlePermissions()) {
                activeGatt?.disconnect()
            }
            activeGatt?.close()
        }
        activeGatt = null
        _connectionState.value = ExternalTimerConnectionState.Disconnected
        if (emitNotice && wasConnected) {
            _signals.tryEmit(
                ExternalTimerSignal.RemoteDisconnected("External timer disconnected. Active solve is preserved on touchscreen."),
            )
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                runCatching { gatt.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                val hadConnected = _connectionState.value is ExternalTimerConnectionState.Connected
                runCatching { gatt.close() }
                if (activeGatt == gatt) activeGatt = null
                _connectionState.value = ExternalTimerConnectionState.Disconnected
                if (hadConnected) {
                    _signals.tryEmit(
                        ExternalTimerSignal.RemoteDisconnected(
                            "External timer lost connection (status $status). Your touchscreen timer remains active.",
                        ),
                    )
                } else if (status != BluetoothGatt.GATT_SUCCESS) {
                    _connectionState.value = ExternalTimerConnectionState.Error(
                        "Connection failed (GATT status $status).",
                    )
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = ExternalTimerConnectionState.Error(
                    "Could not discover BLE services (status $status).",
                )
                return
            }
            val service = gatt.getService(GanTimerUuids.SERVICE_UUID)
            val notifyChar = service?.getCharacteristic(GanTimerUuids.NOTIFY_CHAR_UUID)
            if (service == null || notifyChar == null) {
                _connectionState.value = ExternalTimerConnectionState.Error(
                    "Connected device does not expose GAN 0xFFF0/0xFFF5 protocol. If this is a QiYi Smart Timer, its proprietary protocol is not yet verified.",
                )
                runCatching { gatt.disconnect() }
                return
            }
            gatt.setCharacteristicNotification(notifyChar, true)
            val cccd = notifyChar.getDescriptor(GanTimerUuids.CCCD_UUID)
            if (cccd != null) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    gatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    gatt.writeDescriptor(cccd)
                }
            }
            _connectionState.value = ExternalTimerConnectionState.Connected(
                deviceName = activeDeviceName,
                address = activeDeviceAddress,
                transport = ExternalTimerTransport.BLE,
                padState = GanTimerState.IDLE,
            )
            recordTestEvent("BLE", "Connected to $activeDeviceName", wasDebounced = false)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            handleBlePayload(characteristic.uuid, bytes)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handleBlePayload(characteristic.uuid, value)
        }
    }

    private fun handleBlePayload(uuid: java.util.UUID, bytes: ByteArray) {
        when (uuid) {
            GanTimerUuids.NOTIFY_CHAR_UUID -> {
                val parsed = GanTimerPacketParser.parseNotifyPayload(bytes) ?: return
                val current = _connectionState.value
                if (current is ExternalTimerConnectionState.Connected) {
                    _connectionState.value = current.copy(
                        padState = parsed.state,
                        lastReportedMs = parsed.timeMs ?: current.lastReportedMs,
                    )
                }
                recordTestEvent(
                    source = "BLE",
                    label = parsed.state.label + (parsed.timeMs?.let { " · ${it}ms" } ?: ""),
                    wasDebounced = false,
                )
                when (parsed.state) {
                    GanTimerState.RUNNING -> _signals.tryEmit(ExternalTimerSignal.RemoteStart(parsed.state))
                    GanTimerState.STOPPED -> _signals.tryEmit(ExternalTimerSignal.RemoteStop(parsed.timeMs))
                    GanTimerState.DISCONNECT -> disconnectInternal(emitNotice = true)
                    else -> Unit
                }
            }
            GanTimerUuids.READ_TIME_CHAR_UUID -> {
                val stored = GanTimerPacketParser.parseStoredTimePayload(bytes) ?: return
                val current = _connectionState.value
                if (current is ExternalTimerConnectionState.Connected) {
                    _connectionState.value = current.copy(lastReportedMs = stored.timeMs)
                }
            }
        }
    }

    /**
     * Routes Bluetooth HID / USB keyboard timer events with duplicate-input debouncing.
     * Returns true if the event was consumed by the external timer mapping.
     */
    fun handleHidKeyEvent(event: KeyEvent, mapping: ExternalTimerInputMapping): Boolean {
        if (!mapping.hidEnabled) return false
        val action = mapping.actionForKeyCode(event.keyCode) ?: return false
        if (event.repeatCount > 0) return true

        val keyLabel = ExternalTimerInputMapping.keyCodeLabel(event.keyCode)
        return when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (!debouncer.shouldAccept(event.keyCode, mapping.debounceMs)) {
                    recordTestEvent("HID", "$keyLabel → ${action.label} (debounced)", wasDebounced = true)
                    return true
                }
                recordTestEvent("HID", "$keyLabel ↓ ${action.label}", wasDebounced = false)
                when (action) {
                    ExternalTimerAction.START_STOP -> _signals.tryEmit(ExternalTimerSignal.PressDown)
                    ExternalTimerAction.INSPECT -> _signals.tryEmit(ExternalTimerSignal.ToggleInspect)
                    ExternalTimerAction.RESET -> _signals.tryEmit(ExternalTimerSignal.ResetOrCancel)
                }
                true
            }
            KeyEvent.ACTION_UP -> {
                if (action == ExternalTimerAction.START_STOP) {
                    recordTestEvent("HID", "$keyLabel ↑ Release", wasDebounced = false)
                    _signals.tryEmit(ExternalTimerSignal.PressUp)
                }
                true
            }
            else -> false
        }
    }

    fun release() {
        stopScan()
        disconnectInternal(emitNotice = false)
    }
}
