package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

object MetricSource {
    const val MANUAL = "manual"
    const val PULSE_TIMER = "pulse_timer"
    const val HEALTH_CONNECT = "health_connect"
    const val BLE_WATCH = "ble_watch"

    fun displayLabel(source: String?): String = when (source?.lowercase()) {
        HEALTH_CONNECT -> "Health Connect"
        BLE_WATCH -> "BLE Watch"
        PULSE_TIMER -> "Pulse Timer"
        else -> "Manual"
    }

    fun shortLabel(source: String?): String = when (source?.lowercase()) {
        HEALTH_CONNECT -> "Health Connect"
        BLE_WATCH -> "Watch"
        PULSE_TIMER -> "Pulse Timer"
        else -> "Manual"
    }
}

@IgnoreExtraProperties
data class HealthMetric(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "", // e.g. "2026-11-07" (UTC date)
    val heartRate: Int? = null, // bpm
    val bloodPressureSys: Int? = null, // mmHg
    val bloodPressureDia: Int? = null, // mmHg
    val bloodSugar: Int? = null, // mg/dL
    val sleepHours: Double? = null, // hours
    val steps: Int? = null,
    val waterMl: Int? = null,
    val weightKg: Double? = null,
    val source: String? = null, // manual, pulse_timer, health_connect, ble_watch
    val sourceDevice: String? = null, // optional watch/app display name
    val recordedAtMs: Long? = null, // actual measurement UTC epoch ms
    val externalId: String? = null, // deterministic id for sync deduplication
    @ServerTimestamp val createdAt: Timestamp? = null,
    val rrIntervalsMs: List<Int> = emptyList(),
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:com.google.firebase.firestore.Exclude
    val measuredIntervals: List<Int>
        get() = rrIntervalsMs.takeIf { source == MetricSource.BLE_WATCH && heartRate != null &&
            it.size <= 255 && it.all { ms -> ms in 1..64000 } }.orEmpty()

    val effectiveRecordedAtMs: Long
        get() = recordedAtMs ?: createdAt?.toDate()?.time ?: 0L

    val sourceDisplayLabel: String
        get() = MetricSource.displayLabel(source)

    val shortSourceLabel: String
        get() = MetricSource.shortLabel(source)
}
