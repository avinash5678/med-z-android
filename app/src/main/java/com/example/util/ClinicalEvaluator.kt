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

    fun computeRrIntervalMs(bpm: Int?): Int? {
        if (bpm == null || bpm <= 0) return null
        return (60_000.0 / bpm).roundToInt()
    }

    /**
     * Computes real R-R interval variability (SDNN in ms) strictly when at least
     * ClinicalReferenceConfig.MIN_HR_READINGS_FOR_INSIGHTS (3) real HR readings exist.
     * Never fabricates or extrapolates HRV from fewer than 3 readings.
     */
    fun computeHrvSdnnMs(metrics: List<HealthMetric>): Int? {
        val rrValues = metrics.mapNotNull { computeRrIntervalMs(it.heartRate)?.toDouble() }
        if (rrValues.size < ClinicalReferenceConfig.MIN_HR_READINGS_FOR_INSIGHTS) return null
        val mean = rrValues.average()
        val variance = rrValues.sumOf { (it - mean) * (it - mean) } / rrValues.size
        return sqrt(variance).roundToInt().coerceAtLeast(1)
    }

    fun evaluateStress(latestHr: Int?, hrvMs: Int?): VitalAssessment {
        if (latestHr == null) return VitalAssessment("No data", ClinicalSeverity.NEUTRAL)
        return when {
            hrvMs != null && hrvMs >= 50 && latestHr <= 85 -> VitalAssessment("Low", ClinicalSeverity.GOOD)
            latestHr <= 78 -> VitalAssessment("Low", ClinicalSeverity.GOOD)
            latestHr <= 95 -> VitalAssessment("Moderate", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("Elevated", ClinicalSeverity.ALERT)
        }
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

    private fun referenceHrvForAge(age: Int?): Double {
        return when {
            age == null -> 55.0
            age < 30 -> 65.0
            age < 40 -> 58.0
            age < 50 -> 50.0
            age < 60 -> 44.0
            else -> 38.0
        }
    }

    /**
     * Computes a plain-language insight strictly from real readings in the selected range.
     * Enforces minimum reading threshold (3 HR readings) before displaying comparative HRV stats.
     */
    fun computeInsightMessage(metrics: List<HealthMetric>, age: Int?): String? {
        val hrs = metrics.mapNotNull { it.heartRate }
        val minRequired = ClinicalReferenceConfig.MIN_HR_READINGS_FOR_INSIGHTS

        if (hrs.isEmpty()) return null
        if (hrs.size < minRequired) {
            val remaining = minRequired - hrs.size
            return "Log $remaining more heart-rate reading${if (remaining == 1) "" else "s"} in this range to unlock HRV trend insights."
        }

        val hrv = computeHrvSdnnMs(metrics) ?: return null
        val norm = referenceHrvForAge(age)
        val pctDiff = (((hrv - norm) / norm) * 100.0).roundToInt()
        val agePhrase = if (age != null) "for your age group" else "for adult resting norms"
        return when {
            pctDiff >= 3 -> "Your HRV ($hrv ms) across ${hrs.size} readings is ${pctDiff}% higher than average $agePhrase."
            pctDiff <= -3 -> "Your HRV ($hrv ms) across ${hrs.size} readings is ${abs(pctDiff)}% below average $agePhrase — prioritize rest and hydration."
            else -> "Your HRV ($hrv ms) across ${hrs.size} readings is right on average $agePhrase."
        }
    }

    fun buildTimeOfDayBuckets(metrics: List<HealthMetric>, bucketCount: Int = 18): List<Float> {
        val hrs = metrics.mapNotNull { m ->
            val hr = m.heartRate ?: return@mapNotNull null
            val tsMs = m.effectiveRecordedAtMs.takeIf { it > 0L } ?: return@mapNotNull null
            val cal = Calendar.getInstance().apply { timeInMillis = tsMs }
            val hour = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
            hour to hr
        }
        if (hrs.isEmpty()) return List(bucketCount) { 0f }

        val minHr = (hrs.minOf { it.second } - 10).coerceAtLeast(40)
        val maxHr = (hrs.maxOf { it.second } + 10).coerceAtLeast(minHr + 20)
        val buckets = MutableList(bucketCount) { mutableListOf<Int>() }

        hrs.forEach { (hour, hr) ->
            val idx = ((hour / 24f) * bucketCount).toInt().coerceIn(0, bucketCount - 1)
            buckets[idx].add(hr)
        }

        return buckets.map { list ->
            if (list.isEmpty()) {
                0f
            } else {
                val avg = list.average().toFloat()
                ((avg - minHr) / (maxHr - minHr)).coerceIn(0.25f, 1f)
            }
        }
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
        if (metrics.isEmpty()) return 0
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
