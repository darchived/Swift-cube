package com.example.externaltimer

import android.view.KeyEvent
import java.util.UUID

object GanTimerUuids {
    val SERVICE_UUID: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")
    val NOTIFY_CHAR_UUID: UUID = UUID.fromString("0000fff5-0000-1000-8000-00805f9b34fb")
    val READ_TIME_CHAR_UUID: UUID = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
}

enum class ExternalTimerSupportTier(val label: String) {
    SUPPORTED("Supported"),
    SUPPORTED_WITH_BRIDGE("Supported via bridge"),
    LIMITED_UNVERIFIED("Limited / Unverified"),
    REQUIRES_ADAPTER("Adapter required"),
}

enum class ExternalTimerTransport(val label: String) {
    BLE("Bluetooth LE"),
    HID_KEYBOARD("Bluetooth / USB HID"),
    AUDIO_JACK("Audio jack (TRRS)"),
}

data class ExternalTimerDeviceSpec(
    val id: String,
    val name: String,
    val transport: ExternalTimerTransport,
    val supportTier: ExternalTimerSupportTier,
    val protocolSummary: String,
    val notes: String,
)

object ExternalTimerCompatibility {
    val specs: List<ExternalTimerDeviceSpec> = listOf(
        ExternalTimerDeviceSpec(
            id = "gan_smart_timer",
            name = "GAN Smart Timer / GAN Halo",
            transport = ExternalTimerTransport.BLE,
            supportTier = ExternalTimerSupportTier.SUPPORTED,
            protocolSummary = "GATT service 0xFFF0 · notify 0xFFF5 · stored time 0xFFF2",
            notes = "Streams pad state (IDLE, HANDS_ON, GET_SET, RUNNING, STOPPED) and exact centisecond/millisecond time payloads.",
        ),
        ExternalTimerDeviceSpec(
            id = "stackmat_link",
            name = "StackmatLink (ESP32-S3 Bridge)",
            transport = ExternalTimerTransport.BLE,
            supportTier = ExternalTimerSupportTier.SUPPORTED_WITH_BRIDGE,
            protocolSummary = "Emulates GAN Smart Timer BLE GATT (0xFFF0 / 0xFFF5 / 0xFFF2)",
            notes = "Open-source wireless bridge (liusonwood/StackmatLink) that forwards Stackmat Gen 3/4/5 serial data over BLE.",
        ),
        ExternalTimerDeviceSpec(
            id = "generic_hid_timer",
            name = "Generic BT / USB HID Timer",
            transport = ExternalTimerTransport.HID_KEYBOARD,
            supportTier = ExternalTimerSupportTier.SUPPORTED,
            protocolSummary = "Standard Android KeyEvent (Spacebar, Enter, or mapped keycode)",
            notes = "Works immediately with no Bluetooth scan permission. Includes configurable key mapping and duplicate-input debounce.",
        ),
        ExternalTimerDeviceSpec(
            id = "qiyi_smart_timer",
            name = "QiYi Smart Timer",
            transport = ExternalTimerTransport.BLE,
            supportTier = ExternalTimerSupportTier.LIMITED_UNVERIFIED,
            protocolSummary = "Proprietary / custom BLE protocol (not officially documented)",
            notes = "Discovery can list the device if advertised, but packet decoding is not claimed as verified until tested on real hardware.",
        ),
        ExternalTimerDeviceSpec(
            id = "stackmat_direct_audio",
            name = "Stackmat Gen 3 / 4 / 5 (Direct Audio)",
            transport = ExternalTimerTransport.AUDIO_JACK,
            supportTier = ExternalTimerSupportTier.REQUIRES_ADAPTER,
            protocolSummary = "2.5 mm / 3.5 mm TRRS serial audio signal",
            notes = "Direct microphone-jack decoding is not enabled in this build. Use a StackmatLink BLE bridge or USB adapter instead.",
        ),
    )
}

enum class GanTimerState(val code: Int, val label: String) {
    GET_SET(0x01, "Ready (Set)"),
    HANDS_OFF(0x02, "Hands off"),
    RUNNING(0x03, "Running"),
    STOPPED(0x04, "Stopped"),
    DISCONNECT(0x05, "Disconnected"),
    HANDS_ON(0x06, "Hands on"),
    IDLE(0x07, "Idle"),
    ;

    companion object {
        fun fromCode(code: Int): GanTimerState? = entries.firstOrNull { it.code == code }
    }
}

sealed interface GanTimerPacket {
    data class StateEvent(
        val state: GanTimerState,
        val timeMs: Long? = null,
    ) : GanTimerPacket

    data class StoredTime(
        val timeMs: Long,
    ) : GanTimerPacket
}

/**
 * Pure parser for GAN Smart Timer / StackmatLink BLE payloads.
 * Rejects empty, truncated, or malformed packets strictly.
 *
 * Time encoding (little-endian uint16 ms): `[minutes:u8, seconds:u8, millis_lo:u8, millis_hi:u8]`.
 * State event framing (0xFFF5): `[0xFE, len, stateCode, ...optional 4-byte time]`.
 * Direct short event (fallback for some bridge builds): `[stateCode]` or `[stateCode, min, sec, msLo, msHi]`.
 */
object GanTimerPacketParser {
    fun decodeTimeBytes(bytes: ByteArray, offset: Int): Long? {
        if (offset < 0 || bytes.size < offset + 4) return null
        val minutes = bytes[offset].toInt() and 0xFF
        val seconds = bytes[offset + 1].toInt() and 0xFF
        val millisLo = bytes[offset + 2].toInt() and 0xFF
        val millisHi = bytes[offset + 3].toInt() and 0xFF
        val millis = millisLo or (millisHi shl 8)
        if (seconds >= 60 || millis >= 1_000 || minutes > 180) return null
        return minutes * 60_000L + seconds * 1_000L + millis
    }

    fun parseNotifyPayload(bytes: ByteArray?): GanTimerPacket.StateEvent? {
        if (bytes == null || bytes.isEmpty()) return null
        val first = bytes[0].toInt() and 0xFF
        // Standard GAN framed packet: [0xFE, length, ..., state, (optional time)]
        if (first == 0xFE) {
            if (bytes.size < 4) return null
            val declaredLen = bytes[1].toInt() and 0xFF
            if (declaredLen < 1 || bytes.size < 2 + declaredLen) return null
            val stateCode = bytes[3].toInt() and 0xFF
            val state = GanTimerState.fromCode(stateCode) ?: return null
            val timeMs = if (bytes.size >= 8) decodeTimeBytes(bytes, 4) else null
            return GanTimerPacket.StateEvent(state = state, timeMs = timeMs)
        }
        // Compact single-state or state+time packet (used by compatible BLE bridges)
        val state = GanTimerState.fromCode(first) ?: return null
        val timeMs = if (bytes.size >= 5) decodeTimeBytes(bytes, 1) else null
        return GanTimerPacket.StateEvent(state = state, timeMs = timeMs)
    }

    fun parseStoredTimePayload(bytes: ByteArray?): GanTimerPacket.StoredTime? {
        if (bytes == null || bytes.size < 4) return null
        val ms = decodeTimeBytes(bytes, 0) ?: return null
        return GanTimerPacket.StoredTime(timeMs = ms)
    }
}

enum class ExternalTimerAction(val label: String) {
    START_STOP("Start / Stop / Ready"),
    INSPECT("Toggle inspection"),
    RESET("Reset / Cancel"),
}

data class ExternalTimerInputMapping(
    val startStopKeyCode: Int = KeyEvent.KEYCODE_SPACE,
    val inspectKeyCode: Int = KeyEvent.KEYCODE_I,
    val resetKeyCode: Int = KeyEvent.KEYCODE_ESCAPE,
    val debounceMs: Long = 120L,
    val hidEnabled: Boolean = true,
) {
    fun actionForKeyCode(keyCode: Int): ExternalTimerAction? = when (keyCode) {
        startStopKeyCode -> ExternalTimerAction.START_STOP
        inspectKeyCode -> ExternalTimerAction.INSPECT
        resetKeyCode -> ExternalTimerAction.RESET
        else -> null
    }

    companion object {
        fun keyCodeLabel(keyCode: Int): String = when (keyCode) {
            KeyEvent.KEYCODE_SPACE -> "Spacebar"
            KeyEvent.KEYCODE_ENTER -> "Enter"
            KeyEvent.KEYCODE_ESCAPE -> "Escape"
            KeyEvent.KEYCODE_I -> "I"
            KeyEvent.KEYCODE_R -> "R"
            KeyEvent.KEYCODE_DPAD_CENTER -> "Center"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
        }
    }
}

data class DiscoveredBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val advertisesGanService: Boolean,
)

sealed interface ExternalTimerConnectionState {
    data object Disconnected : ExternalTimerConnectionState
    data object Scanning : ExternalTimerConnectionState
    data class Connecting(val deviceName: String, val address: String) : ExternalTimerConnectionState
    data class Connected(
        val deviceName: String,
        val address: String,
        val transport: ExternalTimerTransport,
        val padState: GanTimerState = GanTimerState.IDLE,
        val lastReportedMs: Long? = null,
    ) : ExternalTimerConnectionState
    data class Error(val message: String) : ExternalTimerConnectionState
}

data class ExternalTimerTestEvent(
    val timestampMs: Long,
    val source: String,
    val label: String,
    val wasDebounced: Boolean,
)

data class ExternalTimerPreferences(
    val mapping: ExternalTimerInputMapping = ExternalTimerInputMapping(),
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
)
