package com.example.smartcube

import java.util.UUID

/**
 * Supported Bluetooth LE smart cube families and their documented GATT UUIDs.
 * Note: Hardware verification against physical cubes cannot run in the cloud container;
 * protocol tiers disclose verification status honestly.
 */
enum class SmartCubeBrand(
    val displayName: String,
    val protocolLabel: String,
    val supportsGyro: Boolean,
    val verificationNote: String,
) {
    GAN(
        displayName = "GAN Smart Cube",
        protocolLabel = "GAN Gen2 / Gen3 / Gen4 (AES-128)",
        supportsGyro = true,
        verificationNote = "GAN i2, i3, iCarry, i4, 12 ui, 14 ui & Monster Go AI · Protocol implemented, physical test pending",
    ),
    GOCUBE(
        displayName = "GoCube / Rubik's Connected",
        protocolLabel = "Nordic UART (0x2A framing)",
        supportsGyro = true,
        verificationNote = "Moves, battery & quaternion gyro supported · Physical test pending",
    ),
    GIIKER(
        displayName = "Giiker / Xiaomi SuperCube",
        protocolLabel = "0xAADB GATT (XOR state stream)",
        supportsGyro = false,
        verificationNote = "Face turns & battery supported · Physical test pending",
    ),
    QIYI(
        displayName = "QiYi Smart Cube",
        protocolLabel = "0xFFF0 GATT (AES-128 + CRC16)",
        supportsGyro = false,
        verificationNote = "Discovery & AES packet decoding · Physical test pending",
    ),
    MOYU(
        displayName = "MoYu AI Smart Cube",
        protocolLabel = "MoYu WeiLong / V10 AI GATT",
        supportsGyro = true,
        verificationNote = "BLE discovery enabled · Encrypted stream unverified without hardware",
    ),
    UNKNOWN_BLE(
        displayName = "Compatible BLE Cube",
        protocolLabel = "Unrecognized GATT",
        supportsGyro = false,
        verificationNote = "Listed for inspection; proprietary protocol may require firmware mapping",
    ),
}

object SmartCubeUuids {
    val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    // GoCube / Rubik's Connected (Nordic UART)
    val NORDIC_UART_SERVICE: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    val NORDIC_UART_WRITE: UUID = UUID.fromString("6e400002-b5a3-f393-e0a9-e50e24dcca9e")
    val NORDIC_UART_NOTIFY: UUID = UUID.fromString("6e400003-b5a3-f393-e0a9-e50e24dcca9e")

    // GAN Gen2 (i2, i3, iCarry, 12 ui, Monster Go AI)
    val GAN_GEN2_SERVICE: UUID = UUID.fromString("6e400001-b5a3-f393-e0a9-e50e24dcca9e")
    val GAN_GEN2_STATE: UUID = UUID.fromString("28be4cb6-cd67-11e9-a32f-2a2ae2dbcce4")
    val GAN_GEN2_COMMAND: UUID = UUID.fromString("28be4a4a-cd67-11e9-a32f-2a2ae2dbcce4")

    // GAN Gen3 / Gen4 (iCarry S, i4, 14 ui, 12 ui FreePlay)
    val GAN_GEN3_SERVICE: UUID = UUID.fromString("8653000a-43e6-47b7-9cb0-5fc21d4ae3fc")
    val GAN_GEN3_STATE: UUID = UUID.fromString("8653000b-43e6-47b7-9cb0-5fc21d4ae3fc")
    val GAN_GEN3_COMMAND: UUID = UUID.fromString("8653000c-43e6-47b7-9cb0-5fc21d4ae3fc")

    // GAN Gen4 (0x00000010-... family)
    val GAN_GEN4_SERVICE: UUID = UUID.fromString("00000010-0000-fff7-fff6-fff5fff4fff0")
    val GAN_GEN4_STATE: UUID = UUID.fromString("0000fff6-0000-1000-8000-00805f9b34fb")
    val GAN_GEN4_COMMAND: UUID = UUID.fromString("0000fff5-0000-1000-8000-00805f9b34fb")

    // Giiker / Xiaomi SuperCube
    val GIIKER_SERVICE: UUID = UUID.fromString("0000aadb-0000-1000-8000-00805f9b34fb")
    val GIIKER_NOTIFY: UUID = UUID.fromString("0000aadc-0000-1000-8000-00805f9b34fb")

    // QiYi Smart Cube
    val QIYI_SERVICE: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")
    val QIYI_NOTIFY: UUID = UUID.fromString("0000fff6-0000-1000-8000-00805f9b34fb")
    val QIYI_WRITE: UUID = UUID.fromString("0000fff6-0000-1000-8000-00805f9b34fb")

    // MoYu AI (WeiLong AI / V10 AI)
    val MOYU_SERVICE: UUID = UUID.fromString("0783b03e-7735-b5a0-1760-a305d2795cb0")
    val MOYU_ALT_SERVICE: UUID = UUID.fromString("00001000-0000-1000-8000-00805f9b34fb")

    fun detectBrandFromNameOrUuids(name: String?, uuidStrings: Set<String>): SmartCubeBrand {
        val n = name.orEmpty().uppercase()
        val lowerUuids = uuidStrings.map { it.lowercase() }.toSet()
        return when {
            n.startsWith("GAN") || n.startsWith("MG-") || n.startsWith("MONSTER") ||
                GAN_GEN3_SERVICE.toString() in lowerUuids ||
                GAN_GEN4_SERVICE.toString() in lowerUuids -> SmartCubeBrand.GAN
            n.contains("GOCUBE") || n.contains("RUBIK") || n.startsWith("GOC") -> SmartCubeBrand.GOCUBE
            n.contains("GIIKER") || n.startsWith("GIC") || n.contains("SUPERCUBE") ||
                n.startsWith("MI ") || GIIKER_SERVICE.toString() in lowerUuids -> SmartCubeBrand.GIIKER
            n.startsWith("QY-") || n.contains("QIYI") -> SmartCubeBrand.QIYI
            n.contains("MOYU") || n.contains("WEILONG") || n.startsWith("MY") ||
                n.startsWith("WCU") || MOYU_SERVICE.toString() in lowerUuids -> SmartCubeBrand.MOYU
            NORDIC_UART_SERVICE.toString() in lowerUuids -> SmartCubeBrand.GOCUBE
            else -> SmartCubeBrand.UNKNOWN_BLE
        }
    }

    fun isLikelySmartCube(name: String?, uuidStrings: Set<String>): Boolean {
        val brand = detectBrandFromNameOrUuids(name, uuidStrings)
        if (brand != SmartCubeBrand.UNKNOWN_BLE) return true
        val n = name.orEmpty().uppercase()
        return n.contains("CUBE") || n.contains("SMART") ||
            QIYI_SERVICE.toString() in uuidStrings.map { it.lowercase() }
    }
}

data class DiscoveredSmartCube(
    val address: String,
    val name: String,
    val rssi: Int,
    val brand: SmartCubeBrand,
)

data class SmartCubeQuaternion(
    val x: Float,
    val y: Float,
    val z: Float,
    val w: Float,
)

data class SmartCubeMoveEvent(
    val moveNotation: String, // e.g., "R", "U'", "F2"
    val timestampMs: Long = System.currentTimeMillis(),
    val hardwareTimestampMs: Long? = null,
)

sealed interface SmartCubePacket {
    data class Move(val notation: String, val hardwareTimestampMs: Long? = null) : SmartCubePacket
    data class Orientation(val quaternion: SmartCubeQuaternion) : SmartCubePacket
    data class Battery(val percent: Int) : SmartCubePacket
}

sealed interface SmartCubeConnectionState {
    data object Disconnected : SmartCubeConnectionState
    data object Scanning : SmartCubeConnectionState
    data class Connecting(val device: DiscoveredSmartCube) : SmartCubeConnectionState
    data class Connected(
        val device: DiscoveredSmartCube,
        val batteryPercent: Int? = null,
        val protocolDetail: String = device.brand.protocolLabel,
        val supportsGyro: Boolean = device.brand.supportsGyro,
    ) : SmartCubeConnectionState
    data class Error(val message: String) : SmartCubeConnectionState

    val isConnected: Boolean get() = this is Connected
}

enum class SmartCubeSolvePhase(val label: String) {
    READY("Waiting for first turn"),
    INSPECTION("Inspecting"),
    RUNNING("Solving"),
    SOLVED("Solved"),
}
