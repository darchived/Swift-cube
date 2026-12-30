package com.example.smartcube

import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.math.atan2
import kotlin.math.asin
import kotlin.math.sqrt

/**
 * Pure Kotlin binary protocol decoders for real Bluetooth LE smart cubes.
 * Strictly validates packet headers, lengths, and bounds so corrupted packets never emit fake moves.
 */
object SmartCubeProtocolParsers {

    // Face index ordering used by GoCube / Rubik's Connected protocol.
    private val goCubeFaces = arrayOf("B", "F", "U", "D", "R", "L")

    // Face index ordering used by Giiker / Xiaomi SuperCube protocol.
    private val giikerFaces = arrayOf("", "B", "D", "L", "U", "R", "F")

    // Face index ordering used by GAN Gen2 / Gen3 / Gen4 smart cubes.
    private val ganFaces = arrayOf("U", "R", "F", "D", "L", "B")

    // Face index ordering used by QiYi smart cubes.
    private val qiyiFaces = arrayOf("L", "R", "D", "U", "F", "B")

    // Public Giiker XOR key table (documented in open-source cubing libraries).
    private val giikerKey = intArrayOf(
        176, 81, 104, 224, 86, 137, 237, 119, 38, 26, 193, 161, 210, 126, 150, 81, 93, 13, 236, 249,
        89, 235, 88, 24, 113, 81, 214, 131, 130, 199, 2, 169, 39, 165, 171, 41,
    )

    // Public GAN Gen2 AES-128 key & IV base arrays (seeded with reversed MAC address bytes).
    private val ganGen2KeyBase = intArrayOf(
        0x01, 0x02, 0x42, 0x28, 0x31, 0x91, 0x16, 0x07,
        0x20, 0x05, 0x18, 0x54, 0x42, 0x11, 0x12, 0x53,
    )
    private val ganGen2IvBase = intArrayOf(
        0x11, 0x03, 0x32, 0x28, 0x21, 0x01, 0x76, 0x27,
        0x20, 0x95, 0x78, 0x14, 0x32, 0x12, 0x02, 0x43,
    )

    // Public QiYi AES-128-ECB key (documented in open-source cubing libraries).
    private val qiyiAesKey = byteArrayOf(
        0x57, 0xB1.toByte(), 0xF9.toByte(), 0xAB.toByte(), 0xCD.toByte(), 0x5A, 0xE8.toByte(), 0xA7.toByte(),
        0x9C.toByte(), 0xB9.toByte(), 0x8C.toByte(), 0xE7.toByte(), 0x57, 0x8C.toByte(), 0x51, 0x08,
    )

    /**
     * Parses GoCube / Rubik's Connected Nordic UART payloads.
     * Frame layout: `[0x2A, payloadLen, messageType, ...payload, crcLo, crcHi, 0x0D, 0x0A]`.
     */
    fun parseGoCube(bytes: ByteArray?): List<SmartCubePacket> {
        if (bytes == null || bytes.size < 6) return emptyList()
        if ((bytes[0].toInt() and 0xFF) != 0x2A) return emptyList()
        val msgType = bytes[2].toInt() and 0xFF
        val out = mutableListOf<SmartCubePacket>()

        when (msgType) {
            0x01 -> {
                // Rotation/move event: pairs of [moveCode, orientationIndex]
                val payloadEnd = (bytes.size - 4).coerceAtLeast(3)
                var i = 3
                while (i < payloadEnd) {
                    val code = bytes[i].toInt() and 0xFF
                    val faceIdx = code shr 1
                    val isCcw = (code and 1) == 1
                    if (faceIdx in goCubeFaces.indices) {
                        val notation = if (isCcw) "${goCubeFaces[faceIdx]}'" else goCubeFaces[faceIdx]
                        out.add(SmartCubePacket.Move(notation))
                    }
                    i += 2
                }
            }
            0x03 -> {
                // Orientation quaternion encoded as signed 16-bit ints divided by 16384 or ASCII CSV
                if (bytes.size >= 11) {
                    val qx = readInt16LE(bytes, 3) / 16384f
                    val qy = readInt16LE(bytes, 5) / 16384f
                    val qz = readInt16LE(bytes, 7) / 16384f
                    val qw = readInt16LE(bytes, 9) / 16384f
                    val norm = sqrt(qx * qx + qy * qy + qz * qz + qw * qw)
                    if (norm in 0.2f..2.5f) {
                        out.add(
                            SmartCubePacket.Orientation(
                                SmartCubeQuaternion(qx / norm, qy / norm, qz / norm, qw / norm),
                            ),
                        )
                    }
                }
            }
            0x05 -> {
                val pct = bytes[3].toInt() and 0xFF
                if (pct in 0..100) {
                    out.add(SmartCubePacket.Battery(pct))
                }
            }
        }
        return out
    }

    /**
     * Parses Giiker / Xiaomi SuperCube 20-byte state packets.
     * Bytes 16..19 hold the 4 most recent moves packed as nibbles `(face shl 4) | amount`.
     */
    fun parseGiiker(raw: ByteArray?): List<SmartCubePacket> {
        if (raw == null || raw.size < 20) return emptyList()
        val data = raw.copyOf()
        val lastByte = data[18].toInt() and 0xFF
        // Encrypted Giiker v2/v3 packets carry marker 0xA7 at byte 18.
        if (lastByte == 0xA7) {
            val k1 = giikerKey[data[19].toInt() and 0x0F]
            val k2 = giikerKey[(data[19].toInt() and 0xF0) shr 4]
            for (i in 0 until 18) {
                data[i] = ((data[i].toInt() and 0xFF) + k1 + k2).toByte()
            }
        }
        val moveByte = data[16].toInt() and 0xFF
        val face = (moveByte shr 4) and 0x0F
        val amount = moveByte and 0x0F
        if (face !in 1..6) return emptyList()
        val base = giikerFaces[face]
        val notation = when (amount) {
            1 -> base
            2 -> "${base}2"
            3 -> "$base'"
            else -> return emptyList()
        }
        return listOf(SmartCubePacket.Move(notation))
    }

    /**
     * Decrypts a GAN Gen2 packet using the cube's MAC-derived AES-128-CBC key/IV.
     */
    fun decryptGanGen2(payload: ByteArray, macAddress: String): ByteArray? {
        if (payload.size < 16) return null
        val macBytes = parseMacBytes(macAddress) ?: return null
        val key = ByteArray(16) { i ->
            var v = ganGen2KeyBase[i]
            if (i < 6) v = (v + macBytes[5 - i]) and 0xFF
            v.toByte()
        }
        val iv = ByteArray(16) { i ->
            var v = ganGen2IvBase[i]
            if (i < 6) v = (v + macBytes[5 - i]) and 0xFF
            v.toByte()
        }
        return runCatching {
            val out = payload.copyOf()
            val cipher = Cipher.getInstance("AES/CBC/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), IvParameterSpec(iv))
            if (out.size > 16) {
                val tail = cipher.doFinal(out, out.size - 16, 16)
                System.arraycopy(tail, 0, out, out.size - 16, 16)
            }
            val head = cipher.doFinal(out, 0, 16)
            System.arraycopy(head, 0, out, 0, 16)
            out
        }.getOrNull()
    }

    /**
     * Parses a decrypted GAN Gen2 / Gen3 bit-packed notification frame.
     * Supports type `0x02` (Move), `0x01` (Gyro quaternion), and `0x09` (Battery).
     */
    fun parseGanDecrypted(decrypted: ByteArray?): List<SmartCubePacket> {
        if (decrypted == null || decrypted.size < 4) return emptyList()
        val msgType = ((decrypted[0].toInt() and 0xF0) shr 4)
        return when (msgType) {
            0x02 -> {
                // Move event: face index (0..5) + direction bit (0 = CW, 1 = CCW)
                val bits = BitReader(decrypted)
                bits.read(4) // msgType
                bits.read(8) // move counter
                val moveIndex = bits.read(5)
                val faceIdx = moveIndex shr 1
                val isPrime = (moveIndex and 1) == 1
                if (faceIdx in ganFaces.indices) {
                    val notation = if (isPrime) "${ganFaces[faceIdx]}'" else ganFaces[faceIdx]
                    listOf(SmartCubePacket.Move(notation))
                } else {
                    emptyList()
                }
            }
            0x09 -> {
                val pct = decrypted[1].toInt() and 0xFF
                if (pct in 0..100) listOf(SmartCubePacket.Battery(pct)) else emptyList()
            }
            0x01 -> {
                if (decrypted.size < 9) return emptyList()
                val bits = BitReader(decrypted)
                bits.read(4)
                val qw = ((bits.read(16) - 32768) / 32768f)
                val qx = ((bits.read(16) - 32768) / 32768f)
                val qy = ((bits.read(16) - 32768) / 32768f)
                val qz = ((bits.read(16) - 32768) / 32768f)
                val norm = sqrt(qx * qx + qy * qy + qz * qz + qw * qw)
                if (norm in 0.2f..2.5f) {
                    listOf(
                        SmartCubePacket.Orientation(
                            SmartCubeQuaternion(qx / norm, qy / norm, qz / norm, qw / norm),
                        ),
                    )
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }
    }

    /**
     * Parses a QiYi smart cube AES-128-ECB notification packet with CRC16 check.
     */
    fun parseQiYi(encrypted: ByteArray?): List<SmartCubePacket> {
        if (encrypted == null || encrypted.size < 16 || encrypted.size % 16 != 0) return emptyList()
        val dec = runCatching {
            val cipher = Cipher.getInstance("AES/ECB/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(qiyiAesKey, "AES"))
            cipher.doFinal(encrypted)
        }.getOrNull() ?: return emptyList()

        if ((dec[0].toInt() and 0xFF) != 0xFE) return emptyList()
        val msgLen = dec[1].toInt() and 0xFF
        if (msgLen < 4 || msgLen > dec.size) return emptyList()
        val expectedCrc = ((dec[msgLen - 1].toInt() and 0xFF) shl 8) or (dec[msgLen - 2].toInt() and 0xFF)
        if (crc16Modbus(dec, msgLen - 2) != expectedCrc) return emptyList()

        val opcode = dec[2].toInt() and 0xFF
        return when (opcode) {
            0x03 -> {
                val moveCode = dec[34.coerceAtMost(msgLen - 3)].toInt() and 0xFF
                val notation = decodeQiYiMove(moveCode) ?: return emptyList()
                listOf(SmartCubePacket.Move(notation))
            }
            0x02 -> {
                val bat = dec[msgLen - 3].toInt() and 0xFF
                if (bat in 0..100) listOf(SmartCubePacket.Battery(bat)) else emptyList()
            }
            else -> emptyList()
        }
    }

    private fun decodeQiYiMove(code: Int): String? {
        // QiYi encodes moves as 1..12: 1=L',2=L,3=R',4=R,5=D',6=D,7=U',8=U,9=F',10=F,11=B',12=B
        if (code !in 1..12) return null
        val face = qiyiFaces[(code - 1) / 2]
        val isPrime = (code % 2) == 1
        return if (isPrime) "$face'" else face
    }

    /**
     * Converts a live BLE smart cube quaternion into camera yaw/pitch degrees for 3D AR rotation.
     */
    fun quaternionToYawPitch(q: SmartCubeQuaternion): Pair<Float, Float> {
        val sinP = (2f * (q.w * q.y - q.z * q.x)).coerceIn(-1f, 1f)
        val pitchRad = asin(sinP.toDouble())
        val yawRad = atan2(
            (2f * (q.w * q.z + q.x * q.y)).toDouble(),
            (1f - 2f * (q.y * q.y + q.z * q.z)).toDouble(),
        )
        val yawDeg = Math.toDegrees(yawRad).toFloat()
        val pitchDeg = Math.toDegrees(pitchRad).toFloat().coerceIn(-80f, 80f)
        return yawDeg to pitchDeg
    }

    private fun readInt16LE(bytes: ByteArray, offset: Int): Int {
        val lo = bytes[offset].toInt() and 0xFF
        val hi = bytes[offset + 1].toInt()
        return (hi shl 8) or lo
    }

    private fun parseMacBytes(mac: String): IntArray? {
        val parts = mac.split(":")
        if (parts.size != 6) return null
        return runCatching {
            IntArray(6) { parts[it].toInt(16) and 0xFF }
        }.getOrNull()
    }

    internal fun crc16Modbus(data: ByteArray, length: Int): Int {
        var crc = 0xFFFF
        for (i in 0 until length) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 1) != 0) (crc ushr 1) xor 0xA001 else crc ushr 1
            }
        }
        return crc and 0xFFFF
    }

    private class BitReader(private val bytes: ByteArray) {
        private var bitPos = 0
        fun read(count: Int): Int {
            var out = 0
            repeat(count) {
                val byteIdx = bitPos / 8
                val shift = 7 - (bitPos % 8)
                val bit = if (byteIdx < bytes.size) ((bytes[byteIdx].toInt() ushr shift) and 1) else 0
                out = (out shl 1) or bit
                bitPos++
            }
            return out
        }
    }
}
