package com.example.util

import com.example.data.model.HealthMetric
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

enum class ClinicalSeverity {
    GOOD,
    CAUTION,
    ALERT,
    NEUTRAL
}

data class VitalAssessment(
    val label: String,
    val severity: ClinicalSeverity
)

object ClinicalEvaluator {

    fun evaluateHeartRate(bpm: Int?, age: Int? = null): VitalAssessment {
        if (bpm == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        val normalRange = ClinicalReferenceConfig.restingHeartRateNormalRange(age)
        return when {
            bpm < 50 -> VitalAssessment("Low", ClinicalSeverity.CAUTION)
            bpm < normalRange.first -> VitalAssessment("Low Resting", ClinicalSeverity.GOOD)
            bpm in normalRange -> VitalAssessment("Optimal", ClinicalSeverity.GOOD)
            bpm <= normalRange.last + 15 -> VitalAssessment("Elevated", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("High", ClinicalSeverity.ALERT)
        }
    }

    fun evaluateBloodPressure(sys: Int?, dia: Int?): VitalAssessment {
        if (sys == null || dia == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        return when {
            sys < 90 || dia < 60 -> VitalAssessment("Low", ClinicalSeverity.CAUTION)
            sys < 120 && dia < 80 -> VitalAssessment("Optimal", ClinicalSeverity.GOOD)
            sys in 120..129 && dia < 80 -> VitalAssessment("Elevated", ClinicalSeverity.CAUTION)
            sys in 130..139 || dia in 80..89 -> VitalAssessment("Stage 1 High", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("High", ClinicalSeverity.ALERT)
        }
    }

    fun evaluateBloodSugar(mgDl: Int?, isPostMeal: Boolean = false): VitalAssessment {
        return ClinicalReferenceConfig.evaluateGlucose(mgDl, isPostMeal)
    }

    fun evaluateSleep(hours: Double?): VitalAssessment {
        if (hours == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        return when {
            hours < 6.0 -> VitalAssessment("Short", ClinicalSeverity.CAUTION)
            hours < 7.0 -> VitalAssessment("Fair", ClinicalSeverity.CAUTION)
            hours <= 9.0 -> VitalAssessment("Optimal", ClinicalSeverity.GOOD)
            else -> VitalAssessment("Extended", ClinicalSeverity.NEUTRAL)
        }
    }

    fun evaluateSteps(steps: Int?): VitalAssessment {
        if (steps == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        return when {
            steps >= 8000 -> VitalAssessment("Goal Met", ClinicalSeverity.GOOD)
            steps >= 4000 -> VitalAssessment("Active", ClinicalSeverity.GOOD)
            else -> VitalAssessment("Low Activity", ClinicalSeverity.CAUTION)
        }
    }

    fun computeHrvSdnnMs(metrics: List<HealthMetric>): Int? {
        val logs = metrics.map { it.measuredIntervals }.filter { it.isNotEmpty() }
        if (logs.size < ClinicalReferenceConfig.MIN_HR_READINGS_FOR_INSIGHTS) return null
        val intervals = logs.flatten()
        val mean = intervals.average()
        val variance = intervals.sumOf { (it - mean) * (it - mean) } / (intervals.size - 1)
        return sqrt(variance).roundToInt()
    }

    fun overallVitalsStatus(
        latestHr: Int?,
        latestBpSys: Int?,
        latestBpDia: Int?,
        latestSugar: Int?,
        age: Int? = null
    ): VitalAssessment {
        val assessments = listOfNotNull(
            latestHr?.let { evaluateHeartRate(it, age) },
            if (latestBpSys != null && latestBpDia != null) evaluateBloodPressure(latestBpSys, latestBpDia) else null,
            latestSugar?.let { evaluateBloodSugar(it) }
        )
        if (assessments.isEmpty()) return VitalAssessment("No data yet", ClinicalSeverity.NEUTRAL)
        return when {
            assessments.any { it.severity == ClinicalSeverity.ALERT } -> VitalAssessment("Attention Needed", ClinicalSeverity.ALERT)
            assessments.any { it.severity == ClinicalSeverity.CAUTION } -> VitalAssessment("Monitor Closely", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("Vitals Normal", ClinicalSeverity.GOOD)
        }
    }

    /**
     * Detects out-of-range critical readings requiring user attention.
     */
    fun detectOutOfRangeAlert(latestHr: Int?, latestBpSys: Int?, latestBpDia: Int?, latestSugar: Int?): String? {
        if (latestBpSys != null && latestBpDia != null &&
            (latestBpSys >= ClinicalReferenceConfig.BP_CRISIS_SYS || latestBpDia >= ClinicalReferenceConfig.BP_CRISIS_DIA)
        ) {
            return "Blood pressure reading ($latestBpSys/$latestBpDia mmHg) is severely elevated. Rest and seek prompt medical advice."
        }
        if (latestHr != null && (latestHr < ClinicalReferenceConfig.HR_URGENT_LOW || latestHr > ClinicalReferenceConfig.HR_URGENT_HIGH)) {
            return "Heart rate reading ($latestHr bpm) is outside typical resting bounds. If you feel dizzy or unwell, seek medical care."
        }
        if (latestSugar != null && (latestSugar < ClinicalReferenceConfig.GLUCOSE_URGENT_LOW || latestSugar > ClinicalReferenceConfig.GLUCOSE_URGENT_HIGH)) {
            return "Blood glucose ($latestSugar mg/dL) is critically out of range. Verify with a re-test and contact your clinician."
        }
        return null
    }

    fun computeInsightMessage(metrics: List<HealthMetric>): String? {
        if (metrics.none { it.heartRate != null }) return null
        val sdnn = computeHrvSdnnMs(metrics) ?: return "Need 3+ real logs with BLE R-R intervals."
        return "HRV (SDNN) across saved R-R intervals · $sdnn ms"
    }

    // Compare the same local hour across days, keeping the existing minimum sample count per estimate.
    fun hourlyHrvRanges(metrics: List<HealthMetric>): Map<Int, IntRange> {
        val hour = SimpleDateFormat("yyyyMMddHH", Locale.US)
        return metrics.filter { it.heartRate != null && it.effectiveRecordedAtMs > 0 }
            .groupBy { hour.format(Date(it.effectiveRecordedAtMs)) }
            .mapNotNull { (key, readings) ->
                computeHrvSdnnMs(readings)?.let { key.takeLast(2).toInt() to it }
            }
            .groupBy({ it.first }, { it.second })
            .mapValues { (_, values) -> values.min()..values.max() }
    }

    fun filterMetricsByDays(metrics: List<HealthMetric>, days: Int, nowMillis: Long = System.currentTimeMillis()): List<HealthMetric> {
        val cutoffMillis = nowMillis - days * 24L * 60L * 60L * 1000L
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return metrics.filter { m ->
            val ts = m.effectiveRecordedAtMs.takeIf { it > 0L }
            if (ts != null) {
                ts >= cutoffMillis
            } else {
                val parsed = runCatching { fmt.parse(m.date)?.time }.getOrNull()
                parsed != null && parsed >= cutoffMillis
            }
        }.sortedByDescending { it.effectiveRecordedAtMs }
    }

    fun relativeTimeLabel(metric: HealthMetric, nowMillis: Long = System.currentTimeMillis()): String {
        val ms = metric.effectiveRecordedAtMs
        return if (ms > 0L) relativeTimeLabel(ms, nowMillis) else relativeTimeLabel(metric.createdAt, metric.date, nowMillis)
    }

    fun relativeTimeLabel(epochMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (epochMillis <= 0L) return ""
        val diffMs = (nowMillis - epochMillis).coerceAtLeast(0L)
        val minutes = diffMs / 60_000L
        val hours = minutes / 60L
        val days = hours / 24L
        return when {
            minutes < 1 -> "Just now"
            minutes < 60 -> "${minutes}m ago"
            hours < 24 -> "${hours}h ago"
            days < 7 -> "${days}d ago"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(epochMillis))
        }
    }

    fun relativeTimeLabel(timestamp: Timestamp?, fallbackDate: String = "", nowMillis: Long = System.currentTimeMillis()): String {
        val ts = timestamp?.toDate()?.time ?: return if (fallbackDate.isNotBlank()) fallbackDate else ""
        return relativeTimeLabel(ts, nowMillis)
    }

    /**
     * Counts consecutive calendar days with at least one real vital logged (ending today or yesterday).
     */
    fun computeLoggingStreakDays(metrics: List<HealthMetric>): Int {
        if (metrics.size < 3) return 0
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val loggedDates = metrics.mapNotNull { m ->
            val tsMs = m.effectiveRecordedAtMs.takeIf { it > 0L }
            if (tsMs != null) fmt.format(Date(tsMs)) else m.date.takeIf { it.isNotBlank() }
        }.toSet()

        if (loggedDates.isEmpty()) return 0

        val cal = Calendar.getInstance()
        val today = fmt.format(cal.time)
        if (!loggedDates.contains(today)) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            if (!loggedDates.contains(fmt.format(cal.time))) return 0
        }

        var streak = 0
        while (loggedDates.contains(fmt.format(cal.time))) {
            streak += 1
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }
}
