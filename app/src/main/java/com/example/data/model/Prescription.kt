package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

data class MedicationItem(
    val name: String = "",
    val dosage: String = "",
    val frequency: String = "",
    val duration: String = "",
    val timing: String = "", // Before food, After food
    val instructions: String = ""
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
    val status: String = "active", // active, completed, archived
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
