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

    /**
     * Parses a Bluetooth SIG Heart Rate Measurement characteristic payload (0x2A37).
     * Bit 0 of byte 0 indicates format: 0 = UINT8 at byte 1, 1 = UINT16 little-endian at bytes 1..2.
     * Returns null if packet is malformed or outside clinically plausible HR bounds.
     */
    fun parseHeartRateMeasurement(bytes: ByteArray?): Int? {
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
        return bpm.takeIf { it in ClinicalReferenceConfig.HR_PLAUSIBLE_MIN..ClinicalReferenceConfig.HR_PLAUSIBLE_MAX }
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
