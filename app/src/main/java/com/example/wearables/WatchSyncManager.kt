package com.example.wearables

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.data.model.HealthMetric
import com.example.data.model.MetricSource
import com.example.data.repository.HealthDataRepository
import com.example.util.AppPreferences
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class WatchSyncOutcome(
    val success: Boolean,
    val hrSyncedCount: Int = 0,
    val todayStepsSynced: Int? = null,
    val message: String
)

/**
 * Coordinates Health Connect foreground/background sync, throttled BLE persistence,
 * and WorkManager periodic scheduling.
 */
class WatchSyncManager(
    private val context: Context,
    private val userId: String,
    private val firestoreRepository: HealthDataRepository,
    private val appPreferences: AppPreferences,
    private val healthConnectManager: HealthConnectManager = HealthConnectManager(context)
) {
    private var lastBlePersistedBpm: Int? = null
    private var lastBlePersistedAtMs: Long = 0L

    suspend fun syncFromHealthConnect(isBackground: Boolean = false): WatchSyncOutcome {
        val status = healthConnectManager.getStatus()
        if (status.availability != HealthConnectAvailability.AVAILABLE) {
            val msg = "Health Connect is not available on this device."
            appPreferences.recordWatchSyncError(msg)
            return WatchSyncOutcome(false, message = msg)
        }
        if (!status.hasAnyForegroundReadPermission) {
            val msg = "Grant Heart Rate or Steps access in Health Connect."
            appPreferences.recordWatchSyncError(msg)
            return WatchSyncOutcome(false, message = msg)
        }
        if (isBackground && !status.canSyncInBackground) {
            return WatchSyncOutcome(false, message = "Background Health Connect access not granted.")
        }

        val lastSyncMs = appPreferences.state.value.watchLastSyncMs
        val daysBack = if (lastSyncMs <= 0L) 7 else 2
        val readResult = healthConnectManager.readHeartRateAndSteps(
            userId = userId,
            daysBack = daysBack,
            maxHeartRateSamples = if (isBackground) 20 else 40
        )

        if (readResult.errorMessage != null && readResult.heartRateMetrics.isEmpty() && readResult.stepsMetrics.isEmpty()) {
            appPreferences.recordWatchSyncError(readResult.errorMessage)
            return WatchSyncOutcome(false, message = readResult.errorMessage)
        }

        val prefs = appPreferences.state.value
        val hrToWrite = if (prefs.watchSyncHeartRate) readResult.heartRateMetrics else emptyList()
        val stepsToWrite = if (prefs.watchSyncSteps) readResult.stepsMetrics else emptyList()
        val stepsTotal = if (prefs.watchSyncSteps) readResult.todayStepsTotal else null

        return try {
            var hrWritten = 0
            for (metric in hrToWrite) {
                firestoreRepository.upsertMetricByExternalId(metric)
                hrWritten += 1
            }
            for (stepMetric in stepsToWrite) {
                firestoreRepository.upsertMetricByExternalId(stepMetric)
            }
            val nowMs = System.currentTimeMillis()
            appPreferences.recordWatchSyncSuccess(
                syncTimeMs = nowMs,
                hrCount = hrWritten,
                stepsSynced = stepsTotal
            )
            val summary = buildString {
                append("Synced ")
                if (hrWritten > 0) append("$hrWritten heart rate readings")
                if (hrWritten > 0 && stepsTotal != null) append(" & ")
                if (stepsTotal != null) append("$stepsTotal steps today")
                if (hrWritten == 0 && stepsTotal == null) append("— no new readings found")
            }
            WatchSyncOutcome(
                success = true,
                hrSyncedCount = hrWritten,
                todayStepsSynced = readResult.todayStepsTotal,
                message = summary
            )
        } catch (e: Exception) {
            val err = e.localizedMessage ?: "Failed to sync readings to your cloud account."
            appPreferences.recordWatchSyncError(err)
            WatchSyncOutcome(false, message = err)
        }
    }

    suspend fun persistBleHeartRateIfDue(bpm: Int, deviceName: String, timestampMs: Long, intervals: List<Int>): Boolean {
        if (!appPreferences.state.value.watchSyncHeartRate) return false
        val shouldPersist = BleHeartRateParser.shouldPersistSample(
            bpm = bpm,
            nowMs = timestampMs,
            lastPersistedBpm = lastBlePersistedBpm,
            lastPersistedAtMs = lastBlePersistedAtMs
        )
        if (!shouldPersist) return false

        val utcDate = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(Date(timestampMs))
        val minuteBucket = timestampMs / 60_000L
        val metric = HealthMetric(
            userId = userId,
            date = utcDate,
            heartRate = bpm,
            rrIntervalsMs = if (appPreferences.state.value.watchSyncHrv) intervals else emptyList(),
            source = MetricSource.BLE_WATCH,
            sourceDevice = deviceName.take(80),
            recordedAtMs = timestampMs,
            externalId = "ble_hr_${minuteBucket}_$bpm"
        )
        return try {
            firestoreRepository.upsertMetricByExternalId(metric)
            lastBlePersistedBpm = bpm
            lastBlePersistedAtMs = timestampMs
            true
        } catch (_: Exception) {
            false
        }
    }

    fun updatePeriodicSchedule(enabled: Boolean, intervalMinutes: Int) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val uniqueName = uniqueWorkName(userId)
        if (!enabled) {
            workManager.cancelUniqueWork(uniqueName)
            return
        }
        val safeMinutes = intervalMinutes.coerceAtLeast(15).toLong()
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = PeriodicWorkRequestBuilder<WatchSyncWorker>(safeMinutes, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.MINUTES)
            .setInputData(workDataOf(WatchSyncWorker.KEY_USER_ID to userId))
            .build()

        workManager.enqueueUniquePeriodicWork(
            uniqueName,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    companion object {
        fun uniqueWorkName(userId: String): String = "medz_watch_sync_$userId"

        fun cancelScheduledSync(context: Context, userId: String) {
            runCatching {
                WorkManager.getInstance(context.applicationContext)
                    .cancelUniqueWork(uniqueWorkName(userId))
            }
        }
    }
}
