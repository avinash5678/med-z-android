package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class HealthMetric(
    @DocumentId val id: String = "",
    val userId: String = "",
    val date: String = "", // e.g. "2026-11-07"
    val heartRate: Int? = null, // bpm
    val bloodPressureSys: Int? = null, // mmHg
    val bloodPressureDia: Int? = null, // mmHg
    val bloodSugar: Int? = null, // mg/dL
    val sleepHours: Double? = null, // hours
    val steps: Int? = null,
    val waterMl: Int? = null,
    val weightKg: Double? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
