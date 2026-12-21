package com.example.wearables

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.repository.FirestoreRepository
import com.example.util.AppPreferences
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class WatchSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val currentUser = Firebase.auth.currentUser ?: return Result.success()
        val targetUserId = inputData.getString(KEY_USER_ID) ?: return Result.success()
        if (currentUser.uid != targetUserId) return Result.success()

        val prefs = AppPreferences(applicationContext, targetUserId)
        if (!prefs.state.value.watchAutoSyncEnabled) return Result.success()

        val healthConnect = HealthConnectManager(applicationContext)
        val status = healthConnect.getStatus()
        if (!status.canSyncInBackground) return Result.success()

        val repo = FirestoreRepository(applicationContext, targetUserId)
        val syncManager = WatchSyncManager(
            context = applicationContext,
            userId = targetUserId,
            firestoreRepository = repo,
            appPreferences = prefs,
            healthConnectManager = healthConnect
        )
        val outcome = syncManager.syncFromHealthConnect(isBackground = true)
        return if (outcome.success) {
            Result.success()
        } else if (runAttemptCount < 2) {
            Result.retry()
        } else {
            Result.failure()
        }
    }

    companion object {
        const val KEY_USER_ID = "user_id"
    }
}
