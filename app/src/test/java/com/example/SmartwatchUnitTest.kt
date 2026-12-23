package com.example

import com.example.data.model.HealthMetric
import com.example.data.model.MetricSource
import com.example.data.repository.SharedHealthState
import com.example.util.ClinicalEvaluator
import com.example.ui.screens.home.heartScale
import com.example.ui.screens.smartwatch.watchBpm
import com.example.ui.screens.smartwatch.watchSteps
import com.example.wearables.BleConnectionStatus
import com.example.wearables.BleUiState
import com.example.wearables.DiscoveredBleWatch
import com.example.wearables.withAdvertisement
import com.example.wearables.BleHeartRateParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartwatchUnitTest {
    @Test
    fun scanKeepsNearbyDevicesAndCombinesPacketsByAddress() {
        val other = DiscoveredBleWatch("Band", "A", -42, false)
        val watch = DiscoveredBleWatch("Band", "B", -62, false)
        val results = listOf(other).withAdvertisement(watch)
            .withAdvertisement(watch.copy(name = "", advertisesHeartRate = true))
            .withAdvertisement(watch.copy(rssi = -59))
        assertEquals(listOf(watch.copy(rssi = -59, advertisesHeartRate = true), other), results)
    }

    @Test
    fun measuredIntervalsAndBatteryRequireCompletePackets() {
        val parser = BleHeartRateParser
        assertEquals(listOf(1000, 750), parser.parsePacket(byteArrayOf(25, 70, 0, 12, 0, 0, 4, 0, 3))?.intervalsMs)
        assertEquals(listOf(500), parser.parsePacket(byteArrayOf(16, 120, 0, 2))?.intervalsMs)
        assertNull(parser.parsePacket(byteArrayOf(16, 70, 1)))
        assertNull(parser.parsePacket(byteArrayOf(16, 70, 0, 0)))
        assertNull(parser.parsePacket(byteArrayOf(8, 70, 0)))
        assertNull(parser.parsePacket(byteArrayOf(4, 70)))
        assertEquals(0, parser.parseBattery(byteArrayOf(0)))
        assertEquals(100, parser.parseBattery(byteArrayOf(100)))
        assertNull(parser.parseBattery(byteArrayOf(101)))
        assertNull(parser.parseBattery(byteArrayOf(-1)))
        assertNull(parser.parseBattery(null))
    }

    @Test
    fun watchFace_usesStreamingBpmAndLatestLocalDayHealthConnectStepsOnly() {
        val disconnected = BleUiState(liveBpm = 78)
        assertNull(disconnected.watchBpm)
        assertEquals(78, disconnected.copy(connectionStatus = BleConnectionStatus.STREAMING).watchBpm)
        val today = HealthMetric(source = MetricSource.HEALTH_CONNECT, date = "2026-12-21", steps = 240, recordedAtMs = 2)
        val ignored = listOf(today.copy(source = MetricSource.PULSE_TIMER),
            today.copy(date = "2026-12-20"), today.copy(source = MetricSource.MANUAL))
        assertNull(ignored.watchSteps(today.date))
        assertEquals(240, (ignored + today + today.copy(steps = 110, recordedAtMs = 1)).watchSteps(today.date))
    }

    @Test
    fun heart_lubDubAndRestingBreathReturnToBaseline() {
        assertTrue(heartScale(.12, true) > heartScale(.365, true))
        assertTrue(heartScale(.365, true) > 1f)
        assertEquals(1f, heartScale(.25, true))
        assertTrue(heartScale(.5, false) > 1f)
        assertEquals(1f, heartScale(1.0, false))
    }


    @Test
    fun bleParser_parsesUint8AndUint16HeartRatePackets() {
        // UINT8 format (flag bit 0 = 0), 74 bpm
        assertEquals(74, BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf(0x00, 74)))
        // UINT8 with sensor contact flags set (bit 1 & 2), 118 bpm
        assertEquals(118, BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf(0x06, 118)))
        // UINT16 little-endian format (flag bit 0 = 1): 0x00C8 = 200 bpm
        assertEquals(200, BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf(0x01, 0xC8.toByte(), 0x00)))
        // Malformed / short packets rejected
        assertNull(BleHeartRateParser.parseHeartRateMeasurement(null))
        assertNull(BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf()))
        assertNull(BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf(0x00)))
        assertNull(BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf(0x01, 0x50))) // missing high byte
        // Implausible clinical outliers rejected
        assertNull(BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf(0x00, 10)))
        assertNull(BleHeartRateParser.parseHeartRateMeasurement(byteArrayOf(0x01, 0x2C, 0x01))) // 300 bpm
    }

    @Test
    fun bleThrottle_persistsFirstSampleAndRateLimitsDuplicates() {
        val t0 = 1_700_000_000_000L
        assertTrue(BleHeartRateParser.shouldPersistSample(bpm = 72, nowMs = t0, lastPersistedBpm = null, lastPersistedAtMs = 0L))
        // 5 seconds later, tiny change -> skip
        assertFalse(BleHeartRateParser.shouldPersistSample(bpm = 74, nowMs = t0 + 5_000L, lastPersistedBpm = 72, lastPersistedAtMs = t0))
        // 20 seconds later, jump >= 8 bpm -> persist
        assertTrue(BleHeartRateParser.shouldPersistSample(bpm = 82, nowMs = t0 + 20_000L, lastPersistedBpm = 72, lastPersistedAtMs = t0))
        // 65 seconds later, same bpm -> persist
        assertTrue(BleHeartRateParser.shouldPersistSample(bpm = 72, nowMs = t0 + 65_000L, lastPersistedBpm = 72, lastPersistedAtMs = t0))
        // Out-of-range bpm -> never persist
        assertFalse(BleHeartRateParser.shouldPersistSample(bpm = 15, nowMs = t0 + 120_000L, lastPersistedBpm = 72, lastPersistedAtMs = t0))
    }

    @Test
    fun newestReadingResolver_alwaysPicksGreatestMeasurementTimestampAcrossSources() {
        val base = 1_750_000_000_000L
        val olderWatchHr = HealthMetric(
            id = "old_hc",
            heartRate = 65,
            source = MetricSource.HEALTH_CONNECT,
            recordedAtMs = base - 3_600_000L
        )
        val newerManualHr = HealthMetric(
            id = "new_manual",
            heartRate = 78,
            source = MetricSource.MANUAL,
            recordedAtMs = base
        )
        // Even if olderWatchHr appears first in the list, newest manual wins
        val stateManualWins = SharedHealthState(metrics = listOf(olderWatchHr, newerManualHr))
        assertEquals(78, stateManualWins.latestHeartRateMetric?.heartRate)
        assertEquals("Manual", stateManualWins.latestHeartRateMetric?.shortSourceLabel)

        val newestBleHr = HealthMetric(
            id = "new_ble",
            heartRate = 84,
            source = MetricSource.BLE_WATCH,
            recordedAtMs = base + 60_000L
        )
        val stateBleWins = SharedHealthState(metrics = listOf(newerManualHr, newestBleHr, olderWatchHr))
        assertEquals(84, stateBleWins.latestHeartRateMetric?.heartRate)
        assertEquals("Watch", stateBleWins.latestHeartRateMetric?.shortSourceLabel)
        assertEquals("BLE Watch", stateBleWins.latestHeartRateMetric?.sourceDisplayLabel)

        val stepsFromHc = HealthMetric(
            id = "hc_steps",
            steps = 7420,
            source = MetricSource.HEALTH_CONNECT,
            recordedAtMs = base + 120_000L
        )
        val stateWithSteps = SharedHealthState(metrics = listOf(stepsFromHc, newerManualHr))
        assertEquals(7420, stateWithSteps.latestStepsMetric?.steps)
        assertEquals("Health Connect", stateWithSteps.latestStepsMetric?.shortSourceLabel)
    }

    @Test
    fun relativeTimeLabel_usesMeasurementTimestamp() {
        val now = 1_750_000_000_000L
        val metric = HealthMetric(heartRate = 70, recordedAtMs = now - 12 * 60_000L, source = MetricSource.BLE_WATCH)
        assertEquals("12m ago", ClinicalEvaluator.relativeTimeLabel(metric, now))

        val justNow = HealthMetric(heartRate = 71, recordedAtMs = now - 20_000L)
        assertEquals("Just now", ClinicalEvaluator.relativeTimeLabel(justNow, now))
        assertNotNull(MetricSource.displayLabel(MetricSource.PULSE_TIMER))
    }
}
