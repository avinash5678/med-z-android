package com.example.util

import com.example.data.model.HealthRecord
import java.text.SimpleDateFormat
import java.util.Locale

enum class BiomarkerStatus(val label: String) {
    NORMAL("In Range"),
    BORDERLINE("Borderline"),
    OUT_OF_RANGE("Out of Range"),
    UNKNOWN("Recorded")
}

data class BiomarkerDefinition(
    val id: String,
    val displayName: String,
    val unit: String,
    val normalMin: Double,
    val normalMax: Double,
    val borderlineMax: Double? = null,
    val borderlineMin: Double? = null,
    val aliases: List<String>
) {
    val referenceRangeLabel: String
        get() = when {
            normalMin <= 0.0 -> "< ${formatNum(normalMax)} $unit"
            else -> "${formatNum(normalMin)}–${formatNum(normalMax)} $unit"
        }

    fun evaluate(value: Double): BiomarkerStatus {
        if (value in normalMin..normalMax) return BiomarkerStatus.NORMAL
        if (borderlineMax != null && value > normalMax && value <= borderlineMax) {
            return BiomarkerStatus.BORDERLINE
        }
        if (borderlineMin != null && value < normalMin && value >= borderlineMin) {
            return BiomarkerStatus.BORDERLINE
        }
        return BiomarkerStatus.OUT_OF_RANGE
    }

    private fun formatNum(v: Double): String {
        return if (v % 1.0 == 0.0) v.toInt().toString() else String.format(Locale.US, "%.1f", v)
    }
}

data class BiomarkerDataPoint(
    val recordId: String,
    val recordTitle: String,
    val labName: String?,
    val date: String,
    val dateLabel: String,
    val sortTimestamp: Long,
    val value: Double,
    val formattedValue: String,
    val unit: String,
    val status: BiomarkerStatus
)

data class BiomarkerSeries(
    val definition: BiomarkerDefinition,
    val points: List<BiomarkerDataPoint>,
    val latestPoint: BiomarkerDataPoint
) {
    val overallStatus: BiomarkerStatus
        get() = latestPoint.status
}

/**
 * Pure Kotlin clinical biomarker parser & trend aggregator.
 * STRICT REAL-DATA RULE: extracts values exclusively from user-saved HealthRecord entries
 * (keyFindings, notes, title). Never fabricates or extrapolates lab readings.
 */
object LabBiomarkerAnalyzer {

    val trackedDefinitions: List<BiomarkerDefinition> = listOf(
        BiomarkerDefinition(
            id = "hba1c",
            displayName = "HbA1c",
            unit = "%",
            normalMin = 4.0,
            normalMax = 5.6,
            borderlineMax = 6.4,
            aliases = listOf("hba1c", "hb a1c", "a1c", "glycated hemoglobin")
        ),
        BiomarkerDefinition(
            id = "hemoglobin",
            displayName = "Hemoglobin",
            unit = "g/dL",
            normalMin = 12.0,
            normalMax = 17.5,
            borderlineMin = 10.5,
            aliases = listOf("hemoglobin", "haemoglobin", "hb")
        ),
        BiomarkerDefinition(
            id = "vitamin_d",
            displayName = "Vitamin D",
            unit = "ng/mL",
            normalMin = 30.0,
            normalMax = 100.0,
            borderlineMin = 20.0,
            aliases = listOf("vitamin d", "vit d", "25-oh vitamin d", "25(oh)d")
        ),
        BiomarkerDefinition(
            id = "tsh",
            displayName = "TSH",
            unit = "mIU/L",
            normalMin = 0.4,
            normalMax = 4.5,
            borderlineMax = 6.0,
            aliases = listOf("tsh", "thyroid stimulating hormone")
        ),
        BiomarkerDefinition(
            id = "total_cholesterol",
            displayName = "Cholesterol",
            unit = "mg/dL",
            normalMin = 0.0,
            normalMax = 200.0,
            borderlineMax = 239.9,
            aliases = listOf("total cholesterol", "cholesterol")
        ),
        BiomarkerDefinition(
            id = "ldl",
            displayName = "LDL",
            unit = "mg/dL",
            normalMin = 0.0,
            normalMax = 100.0,
            borderlineMax = 129.9,
            aliases = listOf("ldl", "ldl cholesterol", "ldl-c")
        ),
        BiomarkerDefinition(
            id = "fasting_glucose",
            displayName = "Fasting Glucose",
            unit = "mg/dL",
            normalMin = 70.0,
            normalMax = 99.0,
            borderlineMax = 125.9,
            aliases = listOf("fasting glucose", "fasting blood sugar", "fbs", "fasting sugar")
        ),
        BiomarkerDefinition(
            id = "creatinine",
            displayName = "Creatinine",
            unit = "mg/dL",
            normalMin = 0.6,
            normalMax = 1.3,
            borderlineMax = 1.6,
            aliases = listOf("creatinine", "serum creatinine")
        )
    )

    fun extractSeries(records: List<HealthRecord>): List<BiomarkerSeries> {
        if (records.isEmpty()) return emptyList()

        val pointsByBiomarker = linkedMapOf<String, MutableList<BiomarkerDataPoint>>()
        trackedDefinitions.forEach { pointsByBiomarker[it.id] = mutableListOf() }

        for (record in records) {
            val corpus = listOfNotNull(
                record.keyFindings?.takeIf { it.isNotBlank() },
                record.notes?.takeIf { it.isNotBlank() },
                record.title.takeIf { it.isNotBlank() }
            ).joinToString("\n")
            if (corpus.isBlank()) continue

            val parsedTs = parseDateMillis(record.date) ?: record.createdAt?.toDate()?.time ?: 0L
            val shortDate = formatShortDate(record.date, parsedTs)

            for (def in trackedDefinitions) {
                val value = extractBiomarkerValue(corpus, def) ?: continue
                val status = def.evaluate(value)
                val formatted = if (value % 1.0 == 0.0 && def.unit == "mg/dL") {
                    value.toInt().toString()
                } else {
                    String.format(Locale.US, "%.1f", value)
                }
                pointsByBiomarker[def.id]?.add(
                    BiomarkerDataPoint(
                        recordId = record.id.ifBlank { "${record.title}_${record.date}_${def.id}" },
                        recordTitle = record.title,
                        labName = record.doctorOrLab,
                        date = record.date,
                        dateLabel = shortDate,
                        sortTimestamp = parsedTs,
                        value = value,
                        formattedValue = formatted,
                        unit = def.unit,
                        status = status
                    )
                )
            }
        }

        return trackedDefinitions.mapNotNull { def ->
            val pts = pointsByBiomarker[def.id].orEmpty()
                .sortedWith(compareBy<BiomarkerDataPoint> { it.sortTimestamp }.thenBy { it.date })
            if (pts.isEmpty()) {
                null
            } else {
                BiomarkerSeries(
                    definition = def,
                    points = pts,
                    latestPoint = pts.last()
                )
            }
        }
    }

    internal fun extractBiomarkerValue(text: String, def: BiomarkerDefinition): Double? {
        val sortedAliases = def.aliases.sortedByDescending { it.length }
        for (alias in sortedAliases) {
            val escaped = Regex.escape(alias)
            // Avoid matching "hb" inside "hba1c"
            val boundaryPrefix = "(?<![a-zA-Z0-9])"
            val negativeSuffix = if (alias.equals("hb", ignoreCase = true)) "(?!a1c|A1C)" else "(?![a-zA-Z0-9])"
            val pattern = Regex(
                "$boundaryPrefix$escaped$negativeSuffix\\s*[:=\\-]?\\s*([0-9]+(?:\\.[0-9]+)?)",
                RegexOption.IGNORE_CASE
            )
            val match = pattern.find(text)
            val rawNum = match?.groupValues?.getOrNull(1)?.toDoubleOrNull()
            if (rawNum != null && rawNum > 0.0 && isPlausibleValue(def.id, rawNum)) {
                return rawNum
            }
        }
        return null
    }

    private fun isPlausibleValue(biomarkerId: String, value: Double): Boolean {
        return when (biomarkerId) {
            "hba1c" -> value in 2.5..20.0
            "hemoglobin" -> value in 3.0..24.0
            "vitamin_d" -> value in 2.0..200.0
            "tsh" -> value in 0.01..100.0
            "total_cholesterol" -> value in 40.0..600.0
            "ldl" -> value in 15.0..450.0
            "fasting_glucose" -> value in 30.0..600.0
            "creatinine" -> value in 0.1..20.0
            else -> true
        }
    }

    private fun parseDateMillis(dateStr: String): Long? {
        val trimmed = dateStr.trim()
        if (trimmed.isBlank()) return null
        val patterns = listOf("yyyy-MM-dd", "dd/MM/yyyy", "dd-MM-yyyy", "dd MMM yyyy", "MMM d, yyyy")
        for (p in patterns) {
            val parsed = runCatching {
                SimpleDateFormat(p, Locale.US).apply { isLenient = false }.parse(trimmed)?.time
            }.getOrNull()
            if (parsed != null) return parsed
        }
        return null
    }

    private fun formatShortDate(dateStr: String, timestamp: Long): String {
        if (timestamp > 0L) {
            return SimpleDateFormat("dd MMM", Locale.US).format(java.util.Date(timestamp))
        }
        return dateStr.take(10).ifBlank { "Saved" }
    }
}
