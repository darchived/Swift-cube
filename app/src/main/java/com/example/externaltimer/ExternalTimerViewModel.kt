package com.example.externaltimer

import android.view.KeyEvent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

data class ExternalTimerUiState(
    val connectionState: ExternalTimerConnectionState = ExternalTimerConnectionState.Disconnected,
    val discoveredDevices: List<DiscoveredBleDevice> = emptyList(),
    val preferences: ExternalTimerPreferences = ExternalTimerPreferences(),
    val testEvents: List<ExternalTimerTestEvent> = emptyList(),
    val isBleSupported: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasBlePermissions: Boolean = false,
    val compatibility: List<ExternalTimerDeviceSpec> = ExternalTimerCompatibility.specs,
    val statusNotice: String? = null,
) {
    val shortBadge: String?
        get() = when (val c = connectionState) {
            is ExternalTimerConnectionState.Connected -> "HW: ${c.deviceName.take(14)}"
            is ExternalTimerConnectionState.Connecting -> "HW: Connecting..."
            ExternalTimerConnectionState.Scanning -> "HW: Scanning..."
            else -> null
        }
}

class ExternalTimerViewModel(
    private val manager: ExternalTimerManager,
    private val repository: ExternalTimerRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ExternalTimerUiState(
            isBleSupported = manager.isBleSupported(),
            isBluetoothEnabled = manager.isBluetoothEnabled(),
            hasBlePermissions = manager.hasBlePermissions(),
        ),
    )
    val uiState: StateFlow<ExternalTimerUiState> = _uiState.asStateFlow()

    val signals: SharedFlow<ExternalTimerSignal> = manager.signals

    init {
        viewModelScope.launch {
            repository.preferences.collectLatest { prefs ->
                _uiState.value = _uiState.value.copy(preferences = prefs)
            }
        }
        viewModelScope.launch {
            manager.connectionState.collectLatest { conn ->
                _uiState.value = _uiState.value.copy(connectionState = conn)
            }
        }
        viewModelScope.launch {
            manager.discoveredDevices.collectLatest { list ->
                _uiState.value = _uiState.value.copy(discoveredDevices = list)
            }
        }
        viewModelScope.launch {
            manager.testEvents.collectLatest { events ->
                _uiState.value = _uiState.value.copy(testEvents = events)
            }
        }
    }

    fun requiredPermissions(): Array<String> = manager.requiredPermissions()

    fun refreshCapabilityState() {
        _uiState.value = _uiState.value.copy(
            isBleSupported = manager.isBleSupported(),
            isBluetoothEnabled = manager.isBluetoothEnabled(),
            hasBlePermissions = manager.hasBlePermissions(),
        )
    }

    fun startScan() {
        refreshCapabilityState()
        _uiState.value = _uiState.value.copy(statusNotice = null)
        manager.startScan()
    }

    fun stopScan() {
        manager.stopScan()
    }

    fun connect(device: DiscoveredBleDevice) {
        viewModelScope.launch {
            repository.saveLastDevice(device.address, device.name)
        }
        manager.connect(device.address, device.name)
    }

    fun reconnectLastDevice() {
        val prefs = _uiState.value.preferences
        val address = prefs.lastDeviceAddress ?: return
        manager.connect(address, prefs.lastDeviceName)
    }

    fun disconnect() {
        manager.disconnect()
        _uiState.value = _uiState.value.copy(
            statusNotice = "Disconnected. Touchscreen timer remains ready with no data loss.",
        )
    }

    fun updateMapping(transform: (ExternalTimerInputMapping) -> ExternalTimerInputMapping) {
        val next = transform(_uiState.value.preferences.mapping)
        _uiState.value = _uiState.value.copy(
            preferences = _uiState.value.preferences.copy(mapping = next),
        )
        viewModelScope.launch {
            repository.saveMapping(next)
        }
    }

    fun handleHidKeyEvent(event: KeyEvent): Boolean =
        manager.handleHidKeyEvent(event, _uiState.value.preferences.mapping)

    fun clearTestEvents() {
        manager.clearTestEvents()
    }

    fun dismissNotice() {
        _uiState.value = _uiState.value.copy(statusNotice = null)
    }

    override fun onCleared() {
        super.onCleared()
        manager.release()
    }

    class Factory(
        private val manager: ExternalTimerManager,
        private val repository: ExternalTimerRepository,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            require(modelClass.isAssignableFrom(ExternalTimerViewModel::class.java)) {
                "Unknown ViewModel class: ${modelClass.name}"
            }
            return ExternalTimerViewModel(manager, repository) as T
        }
    }
}
