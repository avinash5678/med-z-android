package com.example.util

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import java.util.Locale
import java.util.Date
import java.text.SimpleDateFormat

fun doseDay(now: Long = System.currentTimeMillis()) =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))

fun clockLabel(minutes: Int) = String.format(Locale.US, "%02d:%02d", minutes / 60, minutes % 60)

enum class DoseSlot(val label: String, val sortOrder: Int) {
    MORNING("Morning", 0),
    AFTERNOON("Afternoon", 1),
    NIGHT("Night", 2);

    companion object {
        fun fromName(raw: String?): DoseSlot? = entries.firstOrNull {
            it.name.equals(raw, ignoreCase = true) || it.label.equals(raw, ignoreCase = true)
        }
    }
}

enum class DoseLogStatus {
    TAKEN,
    MISSED;

    companion object {
        fun fromName(raw: String?): DoseLogStatus? = entries.firstOrNull {
            it.name.equals(raw, ignoreCase = true)
        }
    }
}

data class ScheduledMedication(
    val id: String = UUID.randomUUID().toString(),
    val prescriptionId: String? = null,
    val name: String,
    val dosage: String = "",
    val instructions: String = "",
    val slots: List<DoseSlot> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis(),
    val minutes: Map<DoseSlot, Int> = emptyMap(),
    val through: String = ""
) {
    fun activeOn(day: String) = through.isBlank() || day <= through
    fun timeLabel(slot: DoseSlot) = minutes[slot]?.let(::clockLabel) ?: slot.label
    val scheduleReady: Boolean get() = slots.isNotEmpty() &&
        slots.all { (minutes[it] ?: -1) in 0..1439 } &&
        slots.map { minutes.getValue(it) }.zipWithNext().all { (a, b) -> a < b }
    val displayTitle: String
        get() = listOf(name.trim(), dosage.trim()).filter { it.isNotBlank() }.joinToString(" ")
}

/**
 * Pure Kotlin helper that auto-parses Morning / Afternoon / Night dose slots from
 * scanned prescription frequency/timing text and serializes scheduled medications locally.
 */
object MedicationScheduleParser {

    fun parseSlots(frequency: String, timing: String = "", extraText: String = ""): List<DoseSlot> {
        val combined = "$frequency $timing $extraText".lowercase()
        if (Regex("""\b(prn|as needed|if needed|weekly|monthly|alternate days?|every other day|qod|sos|qid|q6h|four times|4 times|4x|every 6)\b""").containsMatchIn(combined)) return emptyList()
        val explicit = mutableSetOf<DoseSlot>()

        // Explicit time-of-day cues
        if (Regex("\\b(morning|breakfast|am|wake|waking)\\b").containsMatchIn(combined)) {
            explicit.add(DoseSlot.MORNING)
        }
        if (Regex("\\b(afternoon|lunch|midday|noon)\\b").containsMatchIn(combined)) {
            explicit.add(DoseSlot.AFTERNOON)
        }
        if (Regex("\\b(night|nightly|evening|dinner|bedtime|bed|pm|hs|qhs)\\b").containsMatchIn(combined)) {
            explicit.add(DoseSlot.NIGHT)
        }

        // Standard prescription shorthand (e.g., 1-0-1, 1-1-1, 0-0-1)
        val dashPattern = Regex("\\b([0-9])\\s*-\\s*([0-9])\\s*-\\s*([0-9])\\b").find(combined)
        if (dashPattern != null) {
            if ((dashPattern.groupValues[1].toIntOrNull() ?: 0) > 0) explicit.add(DoseSlot.MORNING)
            if ((dashPattern.groupValues[2].toIntOrNull() ?: 0) > 0) explicit.add(DoseSlot.AFTERNOON)
            if ((dashPattern.groupValues[3].toIntOrNull() ?: 0) > 0) explicit.add(DoseSlot.NIGHT)
        }

        if (explicit.isNotEmpty()) {
            return explicit.sortedBy { it.sortOrder }
        }

        // Frequency shorthand cues
        return when {
            Regex("\\b(qid|four times|4 times|4x|q6h|every 6)\\b").containsMatchIn(combined) -> emptyList()
            Regex("\\b(tid|tds|three times|3 times|3x|thrice|q8h|every 8)\\b").containsMatchIn(combined) ->
                listOf(DoseSlot.MORNING, DoseSlot.AFTERNOON, DoseSlot.NIGHT)
            Regex("\\b(bid|bd|twice|two times|2 times|2x|q12h|every 12)\\b").containsMatchIn(combined) ->
                listOf(DoseSlot.MORNING, DoseSlot.NIGHT)
            Regex("\\b(od|qd|once daily|once a day|1x|daily|every day|q24h)\\b").containsMatchIn(combined) ->
                listOf(DoseSlot.MORNING)
            else -> emptyList()
        }
    }

    fun buildFromFreeText(text: String, prescriptionId: String? = null): List<ScheduledMedication> {
        return text.lines()
            .map { it.trim().removePrefix("•").removePrefix("-").trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                val parts = line.split("—", "|").map { it.trim() }.filter { it.isNotBlank() }
                val primary = parts.firstOrNull().orEmpty()
                val rest = parts.drop(1).joinToString(" • ")
                ScheduledMedication(
                    prescriptionId = prescriptionId,
                    name = primary,
                    dosage = "",
                    instructions = rest,
                    slots = parseSlots(rest, "", primary)
                )
            }
    }

    fun toJsonString(items: List<ScheduledMedication>): String {
        val array = JSONArray()
        items.forEach { item ->
            val slotsArr = JSONArray()
            item.slots.sortedBy { it.sortOrder }.distinct().forEach { slotsArr.put(it.name) }
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("prescriptionId", item.prescriptionId ?: "")
                    put("name", item.name)
                    put("dosage", item.dosage)
                    put("instructions", item.instructions)
                    put("slots", slotsArr)
                    put("through", item.through)
                    put("minutes", JSONObject().apply {
                        item.minutes.forEach { (slot, time) -> put(slot.name, time) }
                    })
                    put("createdAtMs", item.createdAtMs)
                }
            )
        }
        return array.toString()
    }

    fun fromJsonString(json: String?): List<ScheduledMedication> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val name = obj.optString("name").trim()
                    if (name.isBlank()) continue
                    val slotsArr = obj.optJSONArray("slots")
                    val slots = buildList {
                        if (slotsArr != null) {
                            for (j in 0 until slotsArr.length()) {
                                DoseSlot.fromName(slotsArr.optString(j))?.let { add(it) }
                            }
                        }
                    }
                    if (slots.isEmpty()) continue
                    add(
                        ScheduledMedication(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            prescriptionId = obj.optString("prescriptionId").takeIf { it.isNotBlank() },
                            name = name,
                            dosage = obj.optString("dosage"),
                            instructions = obj.optString("instructions"),
                            slots = slots.distinct().sortedBy { it.sortOrder },
                            createdAtMs = obj.optLong("createdAtMs", 0L),
                            through = obj.optString("through"),
                            minutes = slots.mapNotNull { slot ->
                                obj.optJSONObject("minutes")?.optInt(slot.name, -1)
                                    ?.takeIf { it in 0..1439 }?.let { slot to it }
                            }.toMap()
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
