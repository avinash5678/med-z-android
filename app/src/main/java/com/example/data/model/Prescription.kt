package com.example.data.model

import com.example.util.IndianPharmacyHelper
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class MedicationItem(
    val name: String = "",
    val strength: String = "",
    val dosage: String = "",
    val frequency: String = "",
    val duration: String = "",
    val timing: String = "", // Before food, After food
    val instructions: String = ""
) {
    val buyQuery: String
        get() {
            val strengthCandidate = strength.ifBlank {
                if (Regex("\\d+\\s*(mg|mcg|g|ml|iu|%)", RegexOption.IGNORE_CASE).containsMatchIn(dosage)) {
                    dosage
                } else {
                    ""
                }
            }
            return IndianPharmacyHelper.buildMedicineQuery(name, strengthCandidate)
        }
}

@IgnoreExtraProperties
data class RecommendedLabTest(
    val testName: String = "",
    val notes: String = ""
)

@IgnoreExtraProperties
data class Prescription(
    @DocumentId val id: String = "",
    val userId: String = "",
    val doctorName: String = "",
    val date: String = "",
    val diagnosis: String? = null,
    val notes: String? = null,
    val medicationsSummary: String? = null,
    val medications: List<MedicationItem> = emptyList(),
    val recommendedLabTests: List<RecommendedLabTest> = emptyList(),
    val status: String = "active", // active, completed, archived
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
