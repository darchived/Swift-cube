package com.example.smartcube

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
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Real Android Bluetooth LE Smart Cube connection manager.
 *
 * Play-policy compliant:
 * - Zero permissions requested on initialization.
 * - Uses `BLUETOOTH_SCAN` (`neverForLocation`) & `BLUETOOTH_CONNECT` on Android 12+.
 * - Never mocks or simulates smart cube connections.
 */
class SmartCubeBleManager(context: Context) {
    private val appContext = context.applicationContext

    private val _connectionState = MutableStateFlow<SmartCubeConnectionState>(SmartCubeConnectionState.Disconnected)
    val connectionState: StateFlow<SmartCubeConnectionState> = _connectionState.asStateFlow()

    private val _discoveredCubes = MutableStateFlow<List<DiscoveredSmartCube>>(emptyList())
    val discoveredCubes: StateFlow<List<DiscoveredSmartCube>> = _discoveredCubes.asStateFlow()

    private val _moves = MutableSharedFlow<SmartCubeMoveEvent>(extraBufferCapacity = 64)
    val moves: SharedFlow<SmartCubeMoveEvent> = _moves.asSharedFlow()

    private val _orientation = MutableStateFlow<SmartCubeQuaternion?>(null)
    val orientation: StateFlow<SmartCubeQuaternion?> = _orientation.asStateFlow()

    private var activeGatt: BluetoothGatt? = null
    private var activeScanner: BluetoothLeScanner? = null
    private var isScanning = false
    private var activeDevice: DiscoveredSmartCube? = null

    private fun bluetoothAdapter(): BluetoothAdapter? =
        appContext.getSystemService(BluetoothManager::class.java)?.adapter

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

    @SuppressLint("MissingPermission")
    fun startScan() {
        if (!isBleSupported()) {
            _connectionState.value = SmartCubeConnectionState.Error(
                "Bluetooth LE is not supported on this device.",
            )
            return
        }
        if (!hasBlePermissions()) {
            _connectionState.value = SmartCubeConnectionState.Error(
                "Bluetooth permission is required to scan for smart cubes.",
            )
            return
        }
        val adapter = bluetoothAdapter()
        if (adapter == null || !adapter.isEnabled) {
            _connectionState.value = SmartCubeConnectionState.Error(
                "Bluetooth is turned off. Enable Bluetooth and try again.",
            )
            return
        }
        val scanner = adapter.bluetoothLeScanner ?: run {
            _connectionState.value = SmartCubeConnectionState.Error(
                "BLE scanner is unavailable on this device.",
            )
            return
        }

        stopScan()
        _discoveredCubes.value = emptyList()
        activeScanner = scanner
        isScanning = true
        _connectionState.value = SmartCubeConnectionState.Scanning

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(emptyList<ScanFilter>(), settings, scanCallback)
        }.onFailure { err ->
            isScanning = false
            _connectionState.value = SmartCubeConnectionState.Error(
                err.message ?: "Failed to start smart cube scan.",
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
        if (_connectionState.value is SmartCubeConnectionState.Scanning) {
            _connectionState.value = SmartCubeConnectionState.Disconnected
        }
    }

    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val name = result.scanRecord?.deviceName ?: runCatching { device.name }.getOrNull()
            val uuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString() }?.toSet().orEmpty()
            if (!SmartCubeUuids.isLikelySmartCube(name, uuids)) return

            val brand = SmartCubeUuids.detectBrandFromNameOrUuids(name, uuids)
            val entry = DiscoveredSmartCube(
                address = address,
                name = name?.takeIf { it.isNotBlank() } ?: "${brand.displayName} ($address)",
                rssi = result.rssi,
                brand = brand,
            )
            val list = _discoveredCubes.value.toMutableList()
            val idx = list.indexOfFirst { it.address == address }
            if (idx >= 0) list[idx] = entry else list.add(entry)
            list.sortWith(compareBy<DiscoveredSmartCube> { it.brand == SmartCubeBrand.UNKNOWN_BLE }.thenByDescending { it.rssi })
            _discoveredCubes.value = list
        }

        override fun onScanFailed(errorCode: Int) {
            isScanning = false
            _connectionState.value = SmartCubeConnectionState.Error("BLE scan failed (code $errorCode).")
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(cube: DiscoveredSmartCube) {
        if (!hasBlePermissions()) {
            _connectionState.value = SmartCubeConnectionState.Error("Bluetooth permission required to connect.")
            return
        }
        val adapter = bluetoothAdapter() ?: run {
            _connectionState.value = SmartCubeConnectionState.Error("Bluetooth adapter unavailable.")
            return
        }
        stopScan()
        disconnectInternal()
        val device = runCatching { adapter.getRemoteDevice(cube.address) }.getOrElse {
            _connectionState.value = SmartCubeConnectionState.Error("Invalid BLE address: ${cube.address}")
            return
        }
        activeDevice = cube
        _connectionState.value = SmartCubeConnectionState.Connecting(cube)
        activeGatt = device.connectGatt(appContext, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        stopScan()
        disconnectInternal()
    }

    @SuppressLint("MissingPermission")
    private fun disconnectInternal() {
        runCatching {
            if (hasBlePermissions()) activeGatt?.disconnect()
            activeGatt?.close()
        }
        activeGatt = null
        activeDevice = null
        _orientation.value = null
        _connectionState.value = SmartCubeConnectionState.Disconnected
    }

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                runCatching { gatt.discoverServices() }
            } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                runCatching { gatt.close() }
                if (activeGatt == gatt) activeGatt = null
                _orientation.value = null
                _connectionState.value = if (status != BluetoothGatt.GATT_SUCCESS) {
                    SmartCubeConnectionState.Error("Smart cube disconnected (GATT status $status).")
                } else {
                    SmartCubeConnectionState.Disconnected
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _connectionState.value = SmartCubeConnectionState.Error("Service discovery failed (status $status).")
                return
            }
            val baseCube = activeDevice ?: return
            val notifyChar = resolveNotifyCharacteristic(gatt)
            if (notifyChar == null) {
                _connectionState.value = SmartCubeConnectionState.Error(
                    "Connected to ${baseCube.name}, but no compatible smart cube move service was found.",
                )
                runCatching { gatt.disconnect() }
                return
            }

            gatt.setCharacteristicNotification(notifyChar, true)
            val cccd = notifyChar.getDescriptor(SmartCubeUuids.CCCD)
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

            val detectedBrand = detectBrandFromGatt(gatt, baseCube.brand)
            val finalCube = baseCube.copy(brand = detectedBrand)
            activeDevice = finalCube
            _connectionState.value = SmartCubeConnectionState.Connected(
                device = finalCube,
                protocolDetail = detectedBrand.protocolLabel,
                supportsGyro = detectedBrand.supportsGyro,
            )
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            @Suppress("DEPRECATION")
            val bytes = characteristic.value ?: return
            handlePayload(characteristic.uuid, bytes)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            handlePayload(characteristic.uuid, value)
        }
    }

    private fun resolveNotifyCharacteristic(gatt: BluetoothGatt): BluetoothGattCharacteristic? {
        val candidates = listOf(
            SmartCubeUuids.GAN_GEN3_SERVICE to SmartCubeUuids.GAN_GEN3_STATE,
            SmartCubeUuids.GAN_GEN4_SERVICE to SmartCubeUuids.GAN_GEN4_STATE,
            SmartCubeUuids.GAN_GEN2_SERVICE to SmartCubeUuids.GAN_GEN2_STATE,
            SmartCubeUuids.NORDIC_UART_SERVICE to SmartCubeUuids.NORDIC_UART_NOTIFY,
            SmartCubeUuids.GIIKER_SERVICE to SmartCubeUuids.GIIKER_NOTIFY,
            SmartCubeUuids.QIYI_SERVICE to SmartCubeUuids.QIYI_NOTIFY,
        )
        for ((svcUuid, charUuid) in candidates) {
            val ch = gatt.getService(svcUuid)?.getCharacteristic(charUuid)
            if (ch != null) return ch
        }
        // Fallback: first NOTIFY characteristic inside a recognized cube service (e.g., MoYu variants).
        val services = listOf(
            SmartCubeUuids.MOYU_SERVICE,
            SmartCubeUuids.MOYU_ALT_SERVICE,
            SmartCubeUuids.QIYI_SERVICE,
        )
        for (svcUuid in services) {
            val ch = gatt.getService(svcUuid)?.characteristics?.firstOrNull {
                (it.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
            }
            if (ch != null) return ch
        }
        return null
    }

    private fun detectBrandFromGatt(gatt: BluetoothGatt, hint: SmartCubeBrand): SmartCubeBrand {
        if (hint != SmartCubeBrand.UNKNOWN_BLE) return hint
        return when {
            gatt.getService(SmartCubeUuids.GAN_GEN3_SERVICE) != null ||
                gatt.getService(SmartCubeUuids.GAN_GEN4_SERVICE) != null -> SmartCubeBrand.GAN
            gatt.getService(SmartCubeUuids.GIIKER_SERVICE) != null -> SmartCubeBrand.GIIKER
            gatt.getService(SmartCubeUuids.NORDIC_UART_SERVICE) != null -> SmartCubeBrand.GOCUBE
            gatt.getService(SmartCubeUuids.MOYU_SERVICE) != null -> SmartCubeBrand.MOYU
            gatt.getService(SmartCubeUuids.QIYI_SERVICE) != null -> SmartCubeBrand.QIYI
            else -> hint
        }
    }

    private fun handlePayload(uuid: java.util.UUID, bytes: ByteArray) {
        val cube = activeDevice ?: return
        val packets = when (cube.brand) {
            SmartCubeBrand.GOCUBE -> SmartCubeProtocolParsers.parseGoCube(bytes)
            SmartCubeBrand.GIIKER -> SmartCubeProtocolParsers.parseGiiker(bytes)
            SmartCubeBrand.QIYI -> SmartCubeProtocolParsers.parseQiYi(bytes)
            SmartCubeBrand.GAN -> {
                val dec = SmartCubeProtocolParsers.decryptGanGen2(bytes, cube.address)
                SmartCubeProtocolParsers.parseGanDecrypted(dec)
            }
            SmartCubeBrand.MOYU, SmartCubeBrand.UNKNOWN_BLE -> {
                SmartCubeProtocolParsers.parseGoCube(bytes)
                    .ifEmpty { SmartCubeProtocolParsers.parseGiiker(bytes) }
            }
        }
        if (packets.isEmpty()) return

        for (pkt in packets) {
            when (pkt) {
                is SmartCubePacket.Move -> _moves.tryEmit(
                    SmartCubeMoveEvent(
                        moveNotation = pkt.notation,
                        hardwareTimestampMs = pkt.hardwareTimestampMs,
                    ),
                )
                is SmartCubePacket.Orientation -> _orientation.value = pkt.quaternion
                is SmartCubePacket.Battery -> {
                    val cur = _connectionState.value
                    if (cur is SmartCubeConnectionState.Connected) {
                        _connectionState.value = cur.copy(batteryPercent = pkt.percent)
                    }
                }
            }
        }
    }

    fun release() {
        stopScan()
        disconnectInternal()
    }
}
