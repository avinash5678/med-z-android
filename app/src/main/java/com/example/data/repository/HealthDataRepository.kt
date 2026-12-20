package com.example.data.repository

import android.content.Context
import com.example.data.model.Appointment
import com.example.data.model.ChatMessage
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over FirestoreRepository (used for the primary "Self" profile) and
 * LocalFamilyDataRepository (used for isolated secondary family profiles).
 */
interface HealthDataRepository {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    suspend fun saveUserProfile(profile: UserProfile)

    fun observeMetrics(userId: String): Flow<List<HealthMetric>>
    suspend fun logMetric(metric: HealthMetric)
    suspend fun upsertMetricByExternalId(metric: HealthMetric): Boolean

    fun observePrescriptions(userId: String): Flow<List<Prescription>>
    suspend fun addPrescription(prescription: Prescription): String
    suspend fun updatePrescriptionStatus(prescriptionId: String, status: String)

    fun observeAppointments(userId: String): Flow<List<Appointment>>
    suspend fun bookAppointment(appointment: Appointment)
    suspend fun cancelAppointment(appointmentId: String)

    fun observeRecords(userId: String): Flow<List<HealthRecord>>
    suspend fun addRecord(record: HealthRecord)

    fun observeChatMessages(userId: String): Flow<List<ChatMessage>>
    suspend fun saveChatMessage(message: ChatMessage)

    suspend fun deleteRecord(recordId: String)
    suspend fun deletePrescription(prescriptionId: String)
    suspend fun deleteMetric(metricId: String)
    suspend fun updateAppointment(appointment: Appointment)
    suspend fun clearChatHistory()
    suspend fun deleteAllUserData()

    suspend fun purgeLegacySampleDataOnce(context: Context, userId: String)
}
