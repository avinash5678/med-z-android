package com.example.util

import com.example.data.model.HealthMetric
import java.util.Calendar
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

    fun evaluateHeartRate(bpm: Int?): VitalAssessment {
        if (bpm == null) return VitalAssessment("Not logged", ClinicalSeverity.NEUTRAL)
        return when {
            bpm < 50 -> VitalAssessment("Low", ClinicalSeverity.CAUTION)
            bpm in 50..59 -> VitalAssessment("Athletic", ClinicalSeverity.GOOD)
            bpm in 60..100 -> VitalAssessment("Optimal", ClinicalSeverity.GOOD)
            bpm in 101..115 -> VitalAssessment("Elevated", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("High", ClinicalSeverity.ALERT)
        }
    }

    fun evaluateBloodPressure(sys: Int?, dia: Int?): VitalAssessment {
        if (sys == null || dia == null) return VitalAssessment("Not logged", ClinicalSeverity.NEUTRAL)
        return when {
            sys < 90 || dia < 60 -> VitalAssessment("Low", ClinicalSeverity.CAUTION)
            sys < 120 && dia < 80 -> VitalAssessment("Optimal", ClinicalSeverity.GOOD)
            sys in 120..129 && dia < 80 -> VitalAssessment("Elevated", ClinicalSeverity.CAUTION)
            sys in 130..139 || dia in 80..89 -> VitalAssessment("Stage 1 High", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("High", ClinicalSeverity.ALERT)
        }
    }

    fun evaluateBloodSugar(mgDl: Int?): VitalAssessment {
        if (mgDl == null) return VitalAssessment("Not logged", ClinicalSeverity.NEUTRAL)
        return when {
            mgDl < 70 -> VitalAssessment("Low", ClinicalSeverity.ALERT)
            mgDl in 70..99 -> VitalAssessment("Normal", ClinicalSeverity.GOOD)
            mgDl in 100..125 -> VitalAssessment("Borderline", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("High", ClinicalSeverity.ALERT)
        }
    }

    fun evaluateSleep(hours: Double?): VitalAssessment {
        if (hours == null) return VitalAssessment("Not logged", ClinicalSeverity.NEUTRAL)
        return when {
            hours < 6.0 -> VitalAssessment("Short", ClinicalSeverity.CAUTION)
            hours < 7.0 -> VitalAssessment("Fair", ClinicalSeverity.CAUTION)
            hours <= 9.0 -> VitalAssessment("Optimal", ClinicalSeverity.GOOD)
            else -> VitalAssessment("Extended", ClinicalSeverity.NEUTRAL)
        }
    }

    fun evaluateSteps(steps: Int?): VitalAssessment {
        if (steps == null) return VitalAssessment("Not logged", ClinicalSeverity.NEUTRAL)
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
     * Computes real R-R interval variability (SDNN in ms) across the user's logged heart-rate readings.
     * Returns null when fewer than 2 heart-rate readings exist (never fabricates values).
     */
    fun computeHrvSdnnMs(metrics: List<HealthMetric>): Int? {
        val rrValues = metrics.mapNotNull { computeRrIntervalMs(it.heartRate)?.toDouble() }
        if (rrValues.size < 2) return null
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

    fun overallVitalsStatus(latest: HealthMetric?): VitalAssessment {
        if (latest == null) return VitalAssessment("No Vitals", ClinicalSeverity.NEUTRAL)
        val assessments = listOfNotNull(
            latest.heartRate?.let { evaluateHeartRate(it) },
            if (latest.bloodPressureSys != null && latest.bloodPressureDia != null) {
                evaluateBloodPressure(latest.bloodPressureSys, latest.bloodPressureDia)
            } else null,
            latest.bloodSugar?.let { evaluateBloodSugar(it) }
        )
        if (assessments.isEmpty()) return VitalAssessment("Logged", ClinicalSeverity.NEUTRAL)
        return when {
            assessments.any { it.severity == ClinicalSeverity.ALERT } -> VitalAssessment("Attention Needed", ClinicalSeverity.ALERT)
            assessments.any { it.severity == ClinicalSeverity.CAUTION } -> VitalAssessment("Monitor Closely", ClinicalSeverity.CAUTION)
            else -> VitalAssessment("Vitals Normal", ClinicalSeverity.GOOD)
        }
    }

    /**
     * Reference median SDNN (ms) by adult age bracket for educational comparison.
     */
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
     * Computes a plain-language insight strictly from real user metrics and age.
     * Returns null when no heart-rate or vital readings exist yet.
     */
    fun computeInsightMessage(metrics: List<HealthMetric>, age: Int?): String? {
        if (metrics.isEmpty()) return null
        val hrs = metrics.mapNotNull { it.heartRate }
        val hrv = computeHrvSdnnMs(metrics)

        if (hrv != null && hrs.size >= 2) {
            val norm = referenceHrvForAge(age)
            val pctDiff = (((hrv - norm) / norm) * 100.0).roundToInt()
            val agePhrase = if (age != null) "for your age group" else "for adult resting norms"
            return when {
                pctDiff >= 3 -> "Your logged HRV (${hrv} ms) is ${pctDiff}% higher than average $agePhrase."
                pctDiff <= -3 -> "Your logged HRV (${hrv} ms) is ${abs(pctDiff)}% below average $agePhrase — prioritize rest and hydration."
                else -> "Your logged HRV (${hrv} ms) is right on average $agePhrase."
            }
        }

        if (hrs.isNotEmpty()) {
            val avgHr = hrs.average().roundToInt()
            val assessment = evaluateHeartRate(avgHr)
            return "Average resting heart rate is $avgHr bpm (${assessment.label}) across ${hrs.size} logged reading${if (hrs.size == 1) "" else "s"}."
        }

        val latest = metrics.first()
        if (latest.bloodPressureSys != null && latest.bloodPressureDia != null) {
            val bpStatus = evaluateBloodPressure(latest.bloodPressureSys, latest.bloodPressureDia)
            return "Latest blood pressure is ${latest.bloodPressureSys}/${latest.bloodPressureDia} mmHg (${bpStatus.label})."
        }

        return "Keep logging daily vitals to unlock personalized cardiovascular trend insights."
    }

    /**
     * Maps real metric timestamps into 18 time-of-day buckets across 24 hours (12am .. 8pm+)
     * for DotBarChart. Buckets without readings remain 0f (no synthetic bars).
     */
    fun buildTimeOfDayBuckets(metrics: List<HealthMetric>, bucketCount: Int = 18): List<Float> {
        val hrs = metrics.mapNotNull { m ->
            val hr = m.heartRate ?: return@mapNotNull null
            val ts = m.createdAt?.toDate()
            val hour = if (ts != null) {
                val cal = Calendar.getInstance().apply { time = ts }
                cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60f
            } else {
                12f
            }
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

    fun filterMetricsByDays(metrics: List<HealthMetric>, days: Int): List<HealthMetric> {
        val cutoffMillis = System.currentTimeMillis() - days * 24L * 60L * 60L * 1000L
        return metrics.filter { m ->
            val ts = m.createdAt?.toDate()?.time
            ts == null || ts >= cutoffMillis
        }
    }
}
