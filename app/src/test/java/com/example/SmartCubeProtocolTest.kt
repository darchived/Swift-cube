package com.example

import com.example.smartcube.DiscoveredSmartCube
import com.example.smartcube.SmartCubeBrand
import com.example.smartcube.SmartCubeConnectionState
import com.example.smartcube.SmartCubePacket
import com.example.smartcube.SmartCubeProtocolParsers
import com.example.smartcube.SmartCubeQuaternion
import com.example.smartcube.SmartCubeUiState
import com.example.smartcube.SmartCubeUuids
import com.example.timer.engine.TimerEngine
import com.example.timer.model.SolvePenalty
import com.example.timer.model.TimerPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

class SmartCubeProtocolTest {

    @Test
    fun virtualCubeVisibility_strictlyRequiresConnectedState() {
        val sampleDevice = DiscoveredSmartCube(
            address = "AA:BB:CC:DD:EE:FF",
            name = "GAN-i3",
            rssi = -52,
            brand = SmartCubeBrand.GAN,
        )
        assertFalse(SmartCubeUiState(SmartCubeConnectionState.Disconnected).isVirtualCubeVisible)
        assertFalse(SmartCubeUiState(SmartCubeConnectionState.Scanning).isVirtualCubeVisible)
        assertFalse(SmartCubeUiState(SmartCubeConnectionState.Connecting(sampleDevice)).isVirtualCubeVisible)
        assertFalse(SmartCubeUiState(SmartCubeConnectionState.Error("BLE off")).isVirtualCubeVisible)
        assertTrue(SmartCubeUiState(SmartCubeConnectionState.Connected(sampleDevice)).isVirtualCubeVisible)
    }

    @Test
    fun brandDetection_identifiesAllSupportedSmartCubeFamilies() {
        assertEquals(SmartCubeBrand.GAN, SmartCubeUuids.detectBrandFromNameOrUuids("GAN12ui", emptySet()))
        assertEquals(SmartCubeBrand.GAN, SmartCubeUuids.detectBrandFromNameOrUuids("MG-iCarry", emptySet()))
        assertEquals(SmartCubeBrand.GOCUBE, SmartCubeUuids.detectBrandFromNameOrUuids("GoCube_1234", emptySet()))
        assertEquals(SmartCubeBrand.GOCUBE, SmartCubeUuids.detectBrandFromNameOrUuids("Rubik's Connected", emptySet()))
        assertEquals(SmartCubeBrand.GIIKER, SmartCubeUuids.detectBrandFromNameOrUuids("GiC12345", emptySet()))
        assertEquals(SmartCubeBrand.QIYI, SmartCubeUuids.detectBrandFromNameOrUuids("QY-QYSC-S-01", emptySet()))
        assertEquals(SmartCubeBrand.MOYU, SmartCubeUuids.detectBrandFromNameOrUuids("WCU_MY01", emptySet()))
        assertTrue(SmartCubeUuids.isLikelySmartCube("GAN-i4", emptySet()))
        assertFalse(SmartCubeUuids.isLikelySmartCube("LivingRoomTV", emptySet()))
    }

    @Test
    fun goCubeParser_decodesMovesQuaternionAndBattery_andRejectsMalformedPackets() {
        // Move R CW (faceIdx 4, isCcw 0 -> 8) + U CCW (faceIdx 2, isCcw 1 -> 5)
        val moveFrame = byteArrayOf(0x2A, 0x06, 0x01, 8, 0, 5, 0, 0x00, 0x00, 0x0D, 0x0A)
        val moves = SmartCubeProtocolParsers.parseGoCube(moveFrame)
        assertEquals(listOf(SmartCubePacket.Move("R"), SmartCubePacket.Move("U'")), moves)

        // Identity quaternion (0, 0, 0, 16384)
        val quatFrame = byteArrayOf(0x2A, 0x08, 0x03, 0, 0, 0, 0, 0, 0, 0x00, 0x40, 0x00, 0x00, 0x0D, 0x0A)
        val quatPackets = SmartCubeProtocolParsers.parseGoCube(quatFrame)
        assertEquals(1, quatPackets.size)
        val orient = quatPackets.first() as SmartCubePacket.Orientation
        assertEquals(1f, orient.quaternion.w, 0.01f)

        // Battery 87%
        val batFrame = byteArrayOf(0x2A, 0x01, 0x05, 87, 0x00, 0x00, 0x0D, 0x0A)
        assertEquals(listOf(SmartCubePacket.Battery(87)), SmartCubeProtocolParsers.parseGoCube(batFrame))

        // Invalid header & truncated frames rejected cleanly
        assertTrue(SmartCubeProtocolParsers.parseGoCube(byteArrayOf(0x00, 0x01, 0x01, 0x02, 0x03, 0x04)).isEmpty())
        assertTrue(SmartCubeProtocolParsers.parseGoCube(byteArrayOf(0x2A, 0x01)).isEmpty())
        assertTrue(SmartCubeProtocolParsers.parseGoCube(null).isEmpty())
    }

    @Test
    fun giikerParser_decodesUnencryptedAndRejectsShortOrOutOfRangePackets() {
        // Face 5 (R), amount 3 (prime -> R') at byte 16
        val packet = ByteArray(20)
        packet[16] = ((5 shl 4) or 3).toByte()
        assertEquals(listOf(SmartCubePacket.Move("R'")), SmartCubeProtocolParsers.parseGiiker(packet))

        // Amount 2 -> F2 (face 6, amount 2)
        packet[16] = ((6 shl 4) or 2).toByte()
        assertEquals(listOf(SmartCubePacket.Move("F2")), SmartCubeProtocolParsers.parseGiiker(packet))

        // Invalid face & truncated packet rejected
        packet[16] = ((9 shl 4) or 1).toByte()
        assertTrue(SmartCubeProtocolParsers.parseGiiker(packet).isEmpty())
        assertTrue(SmartCubeProtocolParsers.parseGiiker(ByteArray(12)).isEmpty())
    }

    @Test
    fun ganParser_decodesBitPackedMoveAndBattery_andBoundsChecksTruncatedFrames() {
        // Type 0x02 (move): bits [0..3]=0x2, [4..11]=0x05 (counter), [12..16]=moveIndex 3 (faceIdx=1 -> R, prime=1 -> R')
        val moveBytes = byteArrayOf(0x20, 0x51, 0x80.toByte(), 0x00)
        assertEquals(listOf(SmartCubePacket.Move("R'")), SmartCubeProtocolParsers.parseGanDecrypted(moveBytes))

        // Type 0x09 (battery): 74%
        val batBytes = byteArrayOf(0x90.toByte(), 74, 0x00, 0x00)
        assertEquals(listOf(SmartCubePacket.Battery(74)), SmartCubeProtocolParsers.parseGanDecrypted(batBytes))

        // Truncated gyro frame rejected
        assertTrue(SmartCubeProtocolParsers.parseGanDecrypted(byteArrayOf(0x10, 0x00, 0x00, 0x00)).isEmpty())
        assertTrue(SmartCubeProtocolParsers.parseGanDecrypted(null).isEmpty())
    }

    @Test
    fun qiyiParser_validatesCrc16AndRejectsCorruptedPacket() {
        val key = byteArrayOf(
            0x57, 0xB1.toByte(), 0xF9.toByte(), 0xAB.toByte(), 0xCD.toByte(), 0x5A, 0xE8.toByte(), 0xA7.toByte(),
            0x9C.toByte(), 0xB9.toByte(), 0x8C.toByte(), 0xE7.toByte(), 0x57, 0x8C.toByte(), 0x51, 0x08,
        )
        val plain = ByteArray(16)
        plain[0] = 0xFE.toByte()
        plain[1] = 6 // length including 2 CRC bytes
        plain[2] = 0x02 // battery opcode
        plain[3] = 64 // battery 64%
        val crc = SmartCubeProtocolParsers.crc16Modbus(plain, 4)
        plain[4] = (crc and 0xFF).toByte()
        plain[5] = ((crc shr 8) and 0xFF).toByte()

        val cipher = Cipher.getInstance("AES/ECB/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        val encrypted = cipher.doFinal(plain)
        assertEquals(listOf(SmartCubePacket.Battery(64)), SmartCubeProtocolParsers.parseQiYi(encrypted))

        // Corrupt a byte -> CRC check rejects
        plain[3] = 65
        val badEnc = cipher.doFinal(plain)
        assertTrue(SmartCubeProtocolParsers.parseQiYi(badEnc).isEmpty())
    }

    @Test
    fun quaternionToYawPitch_returnsFiniteClampedDegrees() {
        val (yaw, pitch) = SmartCubeProtocolParsers.quaternionToYawPitch(SmartCubeQuaternion(0f, 0f, 0f, 1f))
        assertEquals(0f, yaw, 0.01f)
        assertEquals(0f, pitch, 0.01f)
        assertTrue(pitch in -80f..80f)
    }

    @Test
    fun timerEngine_inspectionHoldReleaseRunStop_doesNotStallOrFalseDnf() {
        var nowNs = 1_000_000_000L
        val fakeClock = object : com.example.timer.engine.TimeSource {
            override fun elapsedNanos(): Long = nowNs
        }
        val engine = TimerEngine(timeSource = fakeClock).apply {
            inspectionEnabled = true
            inspectionDurationSec = 15
            holdDelayMs = 300L
        }

        // 1. Tap to start 15s inspection
        engine.onPressDown()
        nowNs += 50_000_000L
        engine.onPressUp(cancelled = false)
        assertEquals(TimerPhase.INSPECTION, engine.snapshot.value.phase)
        assertEquals(SolvePenalty.NONE, engine.snapshot.value.inspectionPenalty)

        // 2. Hold during inspection (2s in), satisfy 300ms hold threshold
        nowNs += 2_000_000_000L
        engine.tick()
        engine.onPressDown()
        assertEquals(TimerPhase.READY, engine.snapshot.value.phase)

        nowNs += 350_000_000L
        engine.tick()
        assertTrue(engine.snapshot.value.isHoldSatisfied)

        // 3. Release starts solve cleanly with ZERO penalty (NOT DNF!)
        engine.onPressUp(cancelled = false)
        assertEquals(TimerPhase.RUNNING, engine.snapshot.value.phase)
        assertEquals(SolvePenalty.NONE, engine.snapshot.value.inspectionPenalty)

        // 4. Advance 4.25s and stop cleanly
        nowNs += 4_250_000_000L
        engine.tick()
        val completed = engine.onPressDown()
        engine.onPressUp(cancelled = false)
        assertEquals(TimerPhase.STOPPED, engine.snapshot.value.phase)
        assertEquals(4250L, completed?.rawTimeMs)
        assertEquals(SolvePenalty.NONE, completed?.penalty)
    }
}
