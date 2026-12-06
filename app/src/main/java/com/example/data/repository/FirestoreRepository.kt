package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.Appointment
import com.example.data.model.ChatMessage
import com.example.data.model.HealthMetric
import com.example.data.model.HealthRecord
import com.example.data.model.Prescription
import com.example.data.model.UserProfile
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    )
) {
    private val auth = Firebase.auth

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    // -------------------------------------------------------------
    // User Profile
    // -------------------------------------------------------------
    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) snapshot.toObject(UserProfile::class.java) else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveUserProfile(profile: UserProfile) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val payload = mapOf(
            "userId" to uid,
            "fullName" to profile.fullName.ifBlank { "User" },
            "email" to (profile.email ?: auth.currentUser?.email),
            "phoneNumber" to profile.phoneNumber,
            "age" to profile.age,
            "gender" to profile.gender,
            "bloodGroup" to profile.bloodGroup,
            "allergies" to profile.allergies,
            "emergencyContact" to profile.emergencyContact,
            "createdAt" to (profile.createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            throw e
        }
    }

    // -------------------------------------------------------------
    // Health Metrics
    // -------------------------------------------------------------
    fun observeMetrics(userId: String): Flow<List<HealthMetric>> = flow {
        val path = "users/$userId/healthMetrics"
        emitAll(
            db.collection("users").document(userId).collection("healthMetrics")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(HealthMetric::class.java) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun logMetric(metric: HealthMetric) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("healthMetrics").document()
        val payload = mapOf(
            "userId" to uid,
            "date" to metric.date,
            "heartRate" to metric.heartRate,
            "bloodPressureSys" to metric.bloodPressureSys,
            "bloodPressureDia" to metric.bloodPressureDia,
            "bloodSugar" to metric.bloodSugar,
            "sleepHours" to metric.sleepHours,
            "steps" to metric.steps,
            "waterMl" to metric.waterMl,
            "weightKg" to metric.weightKg,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    // -------------------------------------------------------------
    // Prescriptions
    // -------------------------------------------------------------
    fun observePrescriptions(userId: String): Flow<List<Prescription>> = flow {
        val path = "users/$userId/prescriptions"
        emitAll(
            db.collection("users").document(userId).collection("prescriptions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(Prescription::class.java) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addPrescription(prescription: Prescription): String {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("prescriptions").document()
        val payload = mapOf(
            "userId" to uid,
            "doctorName" to prescription.doctorName,
            "date" to prescription.date,
            "diagnosis" to prescription.diagnosis,
            "notes" to prescription.notes,
            "medicationsSummary" to prescription.medicationsSummary,
            "status" to prescription.status,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        try {
            docRef.set(payload).await()
            return docRef.id
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun updatePrescriptionStatus(prescriptionId: String, status: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("prescriptions").document(prescriptionId)
        try {
            docRef.update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // -------------------------------------------------------------
    // Appointments
    // -------------------------------------------------------------
    fun observeAppointments(userId: String): Flow<List<Appointment>> = flow {
        val path = "users/$userId/appointments"
        emitAll(
            db.collection("users").document(userId).collection("appointments")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(Appointment::class.java) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun bookAppointment(appointment: Appointment) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("appointments").document()
        val payload = mapOf(
            "userId" to uid,
            "doctorName" to appointment.doctorName,
            "specialty" to appointment.specialty,
            "clinicName" to appointment.clinicName,
            "date" to appointment.date,
            "time" to appointment.time,
            "status" to appointment.status,
            "notes" to appointment.notes,
            "type" to appointment.type,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun cancelAppointment(appointmentId: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("appointments").document(appointmentId)
        try {
            docRef.update(
                mapOf(
                    "status" to "cancelled",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    // -------------------------------------------------------------
    // Health Records
    // -------------------------------------------------------------
    fun observeRecords(userId: String): Flow<List<HealthRecord>> = flow {
        val path = "users/$userId/records"
        emitAll(
            db.collection("users").document(userId).collection("records")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(HealthRecord::class.java) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addRecord(record: HealthRecord) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("records").document()
        val payload = mapOf(
            "userId" to uid,
            "title" to record.title,
            "category" to record.category,
            "date" to record.date,
            "doctorOrLab" to record.doctorOrLab,
            "fileUrl" to record.fileUrl,
            "notes" to record.notes,
            "keyFindings" to record.keyFindings,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    // -------------------------------------------------------------
    // AI Chat Messages
    // -------------------------------------------------------------
    fun observeChatMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val path = "users/$userId/chatMessages"
        emitAll(
            db.collection("users").document(userId).collection("chatMessages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot -> snapshot.toObjects(ChatMessage::class.java) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveChatMessage(message: ChatMessage) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("chatMessages").document()
        val payload = mapOf(
            "userId" to uid,
            "role" to message.role,
            "content" to message.content,
            "createdAt" to FieldValue.serverTimestamp()
        )

        try {
            docRef.set(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            throw e
        }
    }

    suspend fun deleteRecord(recordId: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("records").document(recordId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun deletePrescription(prescriptionId: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("prescriptions").document(prescriptionId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun deleteMetric(metricId: String) {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid).collection("healthMetrics").document(metricId)
        try {
            docRef.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            throw e
        }
    }

    suspend fun updateAppointment(appointment: Appointment) {
        val uid = requireUserId()
        require(appointment.id.isNotBlank()) { "Appointment id is required for update." }
        val docRef = db.collection("users").document(uid).collection("appointments").document(appointment.id)
        val payload = mapOf(
            "doctorName" to appointment.doctorName,
            "specialty" to appointment.specialty,
            "clinicName" to appointment.clinicName,
            "date" to appointment.date,
            "time" to appointment.time,
            "status" to appointment.status,
            "notes" to appointment.notes,
            "type" to appointment.type,
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }

        try {
            docRef.update(payload).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            throw e
        }
    }

    suspend fun clearChatHistory() {
        val uid = requireUserId()
        try {
            val snap = db.collection("users").document(uid).collection("chatMessages").get().await()
            for (doc in snap.documents) {
                doc.reference.delete().await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/chatMessages")
            throw e
        }
    }

    suspend fun deleteAllUserData() {
        val uid = requireUserId()
        val userDoc = db.collection("users").document(uid)
        val subcollections = listOf("healthMetrics", "prescriptions", "appointments", "records", "chatMessages")
        try {
            for (sub in subcollections) {
                val snap = userDoc.collection(sub).get().await()
                for (doc in snap.documents) {
                    doc.reference.delete().await()
                }
            }
            userDoc.delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, userDoc.path)
            throw e
        }
    }

    suspend fun purgeLegacySampleDataOnce(context: Context, userId: String) {
        SampleDataMigration.purgeLegacySampleDataOnce(context, userId, db)
    }
}
