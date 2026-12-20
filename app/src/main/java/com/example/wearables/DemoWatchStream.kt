package com.example.wearables

import com.example.data.model.HealthMetric
import com.example.data.model.MetricSource
import com.example.data.repository.SharedHealthState
import com.example.util.AppSettingsState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Generates strictly local, in-memory simulated smartwatch readings for testing UI charts
 * without physical hardware. NEVER written to Firestore, NEVER included in exports, and
 * NEVER sent to AI context.
 */
object DemoWatchStream {

    private val heartRateSeries = listOf(64, 68, 72, 76, 71, 69, 74)
    private const val DEMO_STEPS_TODAY = 6420
    private const val DEMO_SLEEP_HOURS = 7.4
    private const val DEMO_DEVICE_NAME = "Simulated Watch"

    fun generateMetrics(settings: AppSettingsState, nowMs: Long = System.currentTimeMillis()): List<HealthMetric> {
        val utcFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        val results = mutableListOf<HealthMetric>()

        if (settings.watchSyncHeartRate) {
            heartRateSeries.forEachIndexed { index, bpm ->
                val hoursAgo = (heartRateSeries.lastIndex - index).toLong()
                val ts = (nowMs - hoursAgo * 3_600_000L).coerceAtLeast(1L)
                results.add(
                    HealthMetric(
                        id = "demo_hr_$index",
                        userId = "demo_local",
                        date = utcFmt.format(Date(ts)),
                        heartRate = bpm,
                        source = MetricSource.DEMO_STREAM,
                        sourceDevice = DEMO_DEVICE_NAME,
                        recordedAtMs = ts,
                        externalId = "demo_hr_$index"
                    )
                )
            }
        }

        if (settings.watchSyncSteps || settings.watchSyncSleep) {
            results.add(
                HealthMetric(
                    id = "demo_daily_summary",
                    userId = "demo_local",
                    date = utcFmt.format(Date(nowMs)),
                    steps = if (settings.watchSyncSteps) DEMO_STEPS_TODAY else null,
                    sleepHours = if (settings.watchSyncSleep) DEMO_SLEEP_HOURS else null,
                    source = MetricSource.DEMO_STREAM,
                    sourceDevice = DEMO_DEVICE_NAME,
                    recordedAtMs = nowMs - 60_000L,
                    externalId = "demo_daily_summary"
                )
            )
        }

        return results
    }

    /**
     * Returns a display-only overlay state. Leaves [realState] completely untouched when [enabled] is false.
     */
    fun applyOverlay(
        realState: SharedHealthState,
        enabled: Boolean,
        settings: AppSettingsState,
        liveDemoBpm: Int? = null,
        nowMs: Long = System.currentTimeMillis()
    ): SharedHealthState {
        if (!enabled) return realState
        val demoMetrics = generateMetrics(settings, nowMs).toMutableList()
        if (settings.watchSyncHeartRate && liveDemoBpm != null && liveDemoBpm in 40..200) {
            val utcFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            demoMetrics.add(
                0,
                HealthMetric(
                    id = "demo_hr_live",
                    userId = "demo_local",
                    date = utcFmt.format(Date(nowMs)),
                    heartRate = liveDemoBpm,
                    source = MetricSource.DEMO_STREAM,
                    sourceDevice = DEMO_DEVICE_NAME,
                    recordedAtMs = nowMs,
                    externalId = "demo_hr_live"
                )
            )
        }
        val merged = (demoMetrics + realState.metrics)
            .sortedByDescending { it.effectiveRecordedAtMs }
        return realState.copy(metrics = merged)
    }
}
