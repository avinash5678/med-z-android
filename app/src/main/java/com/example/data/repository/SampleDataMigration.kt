package com.example.data.repository

import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.tasks.await

private const val TAG = "SampleDataMigration"

/**
 * One-time idempotent migration that purges legacy sample documents previously seeded in
 * earlier versions of Med Z so existing accounts start clean with strictly real user data.
 * Never deletes genuine user-entered records.
 */
object SampleDataMigration {

    private const val PREF_FILE = "medz_migrations"

    suspend fun purgeLegacySampleDataOnce(
        context: Context,
        userId: String,
        db: FirebaseFirestore
    ) {
        val prefs = context.applicationContext.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        val migrationKey = "purged_legacy_samples_v1_$userId"
        if (prefs.getBoolean(migrationKey, false)) return

        try {
            val userDoc = db.collection("users").document(userId)

            // 1. Purge legacy seeded prescriptions
            val rxSnap = userDoc.collection("prescriptions").get().await()
            for (doc in rxSnap.documents) {
                val diag = doc.getString("diagnosis").orEmpty()
                val doctor = doc.getString("doctorName").orEmpty()
                val date = doc.getString("date").orEmpty()
                if (diag.contains("Sample Record", ignoreCase = true) ||
                    (doctor.equals("Dr. Sarah Jenkins, MD", ignoreCase = true) && date == "2026-11-02")
                ) {
                    doc.reference.delete().await()
                }
            }

            // 2. Purge legacy seeded appointments
            val apptSnap = userDoc.collection("appointments").get().await()
            for (doc in apptSnap.documents) {
                val doctor = doc.getString("doctorName").orEmpty()
                val date = doc.getString("date").orEmpty()
                if (doctor.equals("Dr. Robert Vance", ignoreCase = true) && date == "2026-11-14") {
                    doc.reference.delete().await()
                }
            }

            // 3. Purge legacy seeded records
            val recSnap = userDoc.collection("records").get().await()
            for (doc in recSnap.documents) {
                val title = doc.getString("title").orEmpty()
                val lab = doc.getString("doctorOrLab").orEmpty()
                if (title.contains("(Sample)", ignoreCase = true) ||
                    lab.equals("St. Jude Diagnostic Laboratories", ignoreCase = true)
                ) {
                    doc.reference.delete().await()
                }
            }

            // 4. Purge legacy seeded health metric
            val metricSnap = userDoc.collection("healthMetrics").get().await()
            for (doc in metricSnap.documents) {
                val date = doc.getString("date").orEmpty()
                val hr = doc.getLong("heartRate")?.toInt()
                val sys = doc.getLong("bloodPressureSys")?.toInt()
                val dia = doc.getLong("bloodPressureDia")?.toInt()
                val steps = doc.getLong("steps")?.toInt()
                if (date == "2026-11-07" && hr == 72 && sys == 118 && dia == 78 && steps == 8450) {
                    doc.reference.delete().await()
                }
            }

            prefs.edit().putBoolean(migrationKey, true).apply()
            Log.d(TAG, "Legacy sample data cleanup completed.")
        } catch (e: Exception) {
            // Do not mark complete on network failure so it retries automatically when online
            Log.w(TAG, "Legacy sample data cleanup deferred due to error.")
        }
    }
}
