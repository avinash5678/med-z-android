package com.example.util

import android.content.Context
import com.example.data.model.MedicationItem
import com.example.data.model.Prescription
import com.example.data.model.RecommendedLabTest
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class IndianPharmacy(
    val id: String,
    val displayName: String,
    val shortLabel: String
) {
    TATA_1MG(
        id = "tata_1mg",
        displayName = "Tata 1mg",
        shortLabel = "1mg"
    ),
    FLIPKART_HEALTH(
        id = "flipkart_health",
        displayName = "Flipkart Health",
        shortLabel = "Flipkart"
    ),
    PHARMEASY(
        id = "pharmeasy",
        displayName = "PharmEasy",
        shortLabel = "PharmEasy"
    ),
    APOLLO(
        id = "apollo_pharmacy",
        displayName = "Apollo Pharmacy",
        shortLabel = "Apollo"
    ),
    NETMEDS(
        id = "netmeds",
        displayName = "Netmeds",
        shortLabel = "Netmeds"
    );

    companion object {
        fun fromId(raw: String?): IndianPharmacy {
            return entries.firstOrNull { it.id == raw || it.name == raw } ?: TATA_1MG
        }
    }
}

object IndianPharmacyHelper {

    const val COMPLIANCE_NOTE =
        "External redirect to verified pharmacy. Prescription medicines require uploading your valid doctor's prescription at checkout."

    fun buildMedicineQuery(name: String, strength: String = ""): String {
        val cleanName = name.trim()
        val cleanStrength = strength.trim()
        if (cleanName.isBlank()) return cleanStrength.replace(Regex("\\s+"), " ").trim()
        val combined = if (cleanStrength.isNotBlank() && !cleanName.contains(cleanStrength, ignoreCase = true)) {
            "$cleanName $cleanStrength"
        } else {
            cleanName
        }
        return combined.replace(Regex("\\s+"), " ").trim()
    }

    fun encodeQueryComponent(raw: String): String {
        return URLEncoder.encode(raw.trim(), StandardCharsets.UTF_8.name())
            .replace("+", "%20")
    }

    fun buildBuyUrl(pharmacy: IndianPharmacy, medicineQuery: String): String {
        val cleanQuery = medicineQuery.replace(Regex("\\s+"), " ").trim()
        return when (pharmacy) {
            IndianPharmacy.TATA_1MG ->
                "https://www.1mg.com/search/all?name=${encodeQueryComponent(cleanQuery)}"
            IndianPharmacy.FLIPKART_HEALTH ->
                "https://www.flipkart.com/search?q=${encodeQueryComponent("$cleanQuery medicine")}"
            IndianPharmacy.PHARMEASY ->
                "https://pharmeasy.in/search/all?name=${encodeQueryComponent(cleanQuery)}"
            IndianPharmacy.APOLLO ->
                "https://www.apollopharmacy.in/search-medicines/${encodeQueryComponent(cleanQuery)}"
            IndianPharmacy.NETMEDS ->
                "https://www.netmeds.com/products?q=${encodeQueryComponent(cleanQuery)}"
        }
    }

    fun openPharmacyUrl(context: Context, pharmacy: IndianPharmacy, medicineQuery: String): Boolean {
        if (medicineQuery.isBlank()) return false
        val url = buildBuyUrl(pharmacy, medicineQuery)
        return ExternalUrlHelper.openWebUrl(
            context = context,
            rawUrl = url,
            fallbackMessage = "No browser app available to open ${pharmacy.displayName}"
        )
    }
}

data class StoredPrescriptionExtras(
    val medications: List<MedicationItem> = emptyList(),
    val recommendedLabTests: List<RecommendedLabTest> = emptyList()
)

object PrescriptionExtrasCodec {

    fun medicationsToJsonArray(items: List<MedicationItem>): JSONArray {
        return JSONArray().apply {
            items.forEach { med ->
                put(
                    JSONObject().apply {
                        put("name", med.name)
                        put("strength", med.strength)
                        put("dosage", med.dosage)
                        put("frequency", med.frequency)
                        put("duration", med.duration)
                        put("timing", med.timing)
                        put("instructions", med.instructions)
                    }
                )
            }
        }
    }

    fun labTestsToJsonArray(items: List<RecommendedLabTest>): JSONArray {
        return JSONArray().apply {
            items.forEach { test ->
                put(
                    JSONObject().apply {
                        put("testName", test.testName)
                        put("notes", test.notes)
                    }
                )
            }
        }
    }

    fun parseMedicationsArray(arr: JSONArray?): List<MedicationItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim()
                if (name.isBlank()) continue
                add(
                    MedicationItem(
                        name = name,
                        strength = o.optString("strength", "").trim(),
                        dosage = o.optString("dosage", "").trim(),
                        frequency = o.optString("frequency", "").trim(),
                        duration = o.optString("duration", "").trim(),
                        timing = o.optString("timing", "").trim(),
                        instructions = o.optString("instructions", "").trim()
                    )
                )
            }
        }
    }

    fun parseLabTestsArray(arr: JSONArray?): List<RecommendedLabTest> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val testName = o.optString("testName", "").trim()
                if (testName.isBlank()) continue
                add(
                    RecommendedLabTest(
                        testName = testName,
                        notes = o.optString("notes", "").trim()
                    )
                )
            }
        }
    }

    fun parseExtrasMap(raw: String?): Map<String, StoredPrescriptionExtras> {
        if (raw.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            buildMap {
                val keys = root.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val obj = root.optJSONObject(key) ?: continue
                    put(
                        key,
                        StoredPrescriptionExtras(
                            medications = parseMedicationsArray(obj.optJSONArray("medications")),
                            recommendedLabTests = parseLabTestsArray(obj.optJSONArray("recommendedLabTests"))
                        )
                    )
                }
            }
        }.getOrDefault(emptyMap())
    }

    fun serializeExtrasMap(map: Map<String, StoredPrescriptionExtras>): String {
        val root = JSONObject()
        map.forEach { (key, extras) ->
            root.put(
                key,
                JSONObject().apply {
                    put("medications", medicationsToJsonArray(extras.medications))
                    put("recommendedLabTests", labTestsToJsonArray(extras.recommendedLabTests))
                }
            )
        }
        return root.toString()
    }

    fun formatMedicationsSummary(items: List<MedicationItem>): String {
        return items.filter { it.name.isNotBlank() }.joinToString("\n") { med ->
            val head = IndianPharmacyHelper.buildMedicineQuery(med.name, med.strength)
            val details = listOf(med.dosage, med.frequency, med.timing)
                .filter { it.isNotBlank() }
                .joinToString(", ")
            val durationSuffix = med.duration.takeIf { it.isNotBlank() }?.let { " - $it" } ?: ""
            if (details.isNotBlank()) "$head ($details)$durationSuffix" else "$head$durationSuffix"
        }
    }

    /**
     * Resolves structured medicines for a saved Prescription, falling back cleanly
     * to local extras cache or line-by-line summary parsing for legacy entries.
     */
    fun resolveMedications(
        prescription: Prescription,
        cachedExtras: StoredPrescriptionExtras? = null
    ): List<MedicationItem> {
        if (prescription.medications.isNotEmpty()) return prescription.medications
        if (cachedExtras != null && cachedExtras.medications.isNotEmpty()) return cachedExtras.medications
        val summary = prescription.medicationsSummary.orEmpty().trim()
        if (summary.isBlank()) return emptyList()
        return summary.split("\n", ";")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .map { line ->
                val cleanLine = line.replace(Regex("^[•\\-*\\d.)\\s]+"), "").trim()
                val parenIdx = cleanLine.indexOf('(')
                val headPart = (if (parenIdx > 0) cleanLine.substring(0, parenIdx) else cleanLine.substringBefore(" - "))
                    .trim()
                val details = if (parenIdx > 0) cleanLine.substring(parenIdx).trim() else ""
                MedicationItem(
                    name = headPart.ifBlank { cleanLine },
                    frequency = details.removeSurrounding("(", ")").trim()
                )
            }
    }

    fun resolveRecommendedLabTests(
        prescription: Prescription,
        cachedExtras: StoredPrescriptionExtras? = null
    ): List<RecommendedLabTest> {
        if (prescription.recommendedLabTests.isNotEmpty()) return prescription.recommendedLabTests
        if (cachedExtras != null && cachedExtras.recommendedLabTests.isNotEmpty()) {
            return cachedExtras.recommendedLabTests
        }
        return emptyList()
    }
}
