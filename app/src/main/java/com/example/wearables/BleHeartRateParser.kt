package com.example.wearables

import com.example.util.ClinicalReferenceConfig
import java.util.UUID

/**
 * Pure Kotlin parser for Bluetooth LE GATT Heart Rate Profile (0x180D / 0x2A37).
 * Kept free of Android framework dependencies so it is directly unit-testable on the JVM.
 */
object BleHeartRateParser {
    val HEART_RATE_SERVICE_UUID: UUID = UUID.fromString("0000180d-0000-1000-8000-00805f9b34fb")
    val HEART_RATE_MEASUREMENT_CHAR_UUID: UUID = UUID.fromString("00002a37-0000-1000-8000-00805f9b34fb")
    val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    val BATTERY_SERVICE_UUID: UUID = UUID.fromString("0000180f-0000-1000-8000-00805f9b34fb")
    val BATTERY_LEVEL_UUID: UUID = UUID.fromString("00002a19-0000-1000-8000-00805f9b34fb")

    data class Measurement(val bpm: Int, val intervalsMs: List<Int>)

    fun parseBattery(bytes: ByteArray?): Int? = bytes?.singleOrNull()?.toInt()?.takeIf { it in 0..100 }

    fun parseHeartRateMeasurement(bytes: ByteArray?): Int? = parsePacket(bytes)?.bpm

    /**
     * Parses a Bluetooth SIG Heart Rate Measurement characteristic payload (0x2A37).
     * Bit 0 of byte 0 indicates format: 0 = UINT8 at byte 1, 1 = UINT16 little-endian at bytes 1..2.
     * Returns null if packet is malformed or outside clinically plausible HR bounds.
     */
    fun parsePacket(bytes: ByteArray?): Measurement? {
        if (bytes == null || bytes.size < 2) return null
        val flags = bytes[0].toInt() and 0xFF
        val isUint16 = (flags and 0x01) != 0
        val bpm = if (isUint16) {
            if (bytes.size < 3) return null
            val low = bytes[1].toInt() and 0xFF
            val high = bytes[2].toInt() and 0xFF
            (high shl 8) or low
        } else {
            bytes[1].toInt() and 0xFF
        }
        if (bpm !in ClinicalReferenceConfig.HR_PLAUSIBLE_MIN..ClinicalReferenceConfig.HR_PLAUSIBLE_MAX) return null
        if (flags and 6 == 4) return null // Sensor reports no contact.
        var offset = if (isUint16) 3 else 2
        if (flags and 8 != 0) offset += 2
        if (offset > bytes.size) return null
        if (flags and 16 == 0) return Measurement(bpm, emptyList())
        val length = bytes.size - offset
        if (length !in 2..510 || length % 2 != 0) return null
        val intervals = (offset until bytes.size step 2).map { i ->
            val ticks = (bytes[i].toInt() and 255) or ((bytes[i + 1].toInt() and 255) shl 8)
            if (ticks == 0) return null
            (ticks * 1000 + 512) / 1024
        }
        return Measurement(bpm, intervals)
    }

    /**
     * Determines whether a live BLE sample should be persisted to Firestore to avoid
     * excessive write traffic while keeping significant heart-rate changes accurate.
     */
    fun shouldPersistSample(
        bpm: Int,
        nowMs: Long,
        lastPersistedBpm: Int?,
        lastPersistedAtMs: Long,
        minIntervalMs: Long = 60_000L,
        significantDeltaBpm: Int = 8
    ): Boolean {
        if (bpm !in ClinicalReferenceConfig.HR_PLAUSIBLE_MIN..ClinicalReferenceConfig.HR_PLAUSIBLE_MAX) {
            return false
        }
        if (lastPersistedBpm == null || lastPersistedAtMs <= 0L) return true
        val elapsed = nowMs - lastPersistedAtMs
        if (elapsed >= minIntervalMs) return true
        val delta = kotlin.math.abs(bpm - lastPersistedBpm)
        return delta >= significantDeltaBpm && elapsed >= 15_000L
    }
}
