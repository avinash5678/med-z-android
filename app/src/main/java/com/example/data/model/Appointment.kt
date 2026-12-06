package com.example.data.model

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@IgnoreExtraProperties
data class Appointment(
    @DocumentId val id: String = "",
    val userId: String = "",
    val doctorName: String = "",
    val specialty: String? = null,
    val clinicName: String? = null,
    val date: String = "",
    val time: String = "",
    val status: String = "upcoming", // upcoming, completed, cancelled
    val notes: String? = null,
    val type: String = "in-person", // in-person, video
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
