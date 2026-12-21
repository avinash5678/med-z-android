package com.example.wearables

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.RemoteException
import androidx.annotation.RequiresApi
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import com.example.data.model.HealthMetric
import com.example.data.model.MetricSource
import com.example.util.ClinicalReferenceConfig
import java.io.IOException
import java.text.SimpleDateFormat
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import java.util.TimeZone

enum class HealthConnectAvailability {
    AVAILABLE,
    PROVIDER_UPDATE_REQUIRED,
    NOT_INSTALLED,
    UNSUPPORTED_ANDROID_VERSION
}

data class HealthConnectStatus(
    val availability: HealthConnectAvailability = HealthConnectAvailability.UNSUPPORTED_ANDROID_VERSION,
    val hasHeartRatePermission: Boolean = false,
    val hasStepsPermission: Boolean = false,
    val hasBackgroundPermission: Boolean = false,
    val isBackgroundFeatureAvailable: Boolean = false
) {
    val hasAnyForegroundReadPermission: Boolean
        get() = hasHeartRatePermission || hasStepsPermission

    val canSyncInBackground: Boolean
        get() = availability == HealthConnectAvailability.AVAILABLE &&
            hasAnyForegroundReadPermission &&
            isBackgroundFeatureAvailable &&
            hasBackgroundPermission
}

data class HealthConnectReadResult(
    val heartRateMetrics: List<HealthMetric> = emptyList(),
    val stepsMetrics: List<HealthMetric> = emptyList(),
    val todayStepsTotal: Int? = null,
    val errorMessage: String? = null
)

class HealthConnectManager(private val context: Context) {

    fun getAvailability(): HealthConnectAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectAvailability.UNSUPPORTED_ANDROID_VERSION
        }
        return when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED
            else -> HealthConnectAvailability.NOT_INSTALLED
        }
    }

    fun getForegroundPermissions(): Set<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptySet()
        return Api26Impl.foregroundPermissions()
    }

    fun getAllRequestedPermissions(includeBackground: Boolean): Set<String> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptySet()
        return Api26Impl.allPermissions(includeBackground)
    }

    suspend fun getStatus(): HealthConnectStatus {
        val availability = getAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectStatus(availability = availability)
        }
        return Api26Impl.queryStatus(context)
    }

    suspend fun readHeartRateAndSteps(
        userId: String,
        daysBack: Int = 7,
        maxHeartRateSamples: Int = 40
    ): HealthConnectReadResult {
        val availability = getAvailability()
        if (availability != HealthConnectAvailability.AVAILABLE || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return HealthConnectReadResult(errorMessage = "Health Connect is not available on this device.")
        }
        return Api26Impl.readData(context, userId, daysBack, maxHeartRateSamples)
    }

    fun buildInstallOrUpdateIntent(): Intent {
        val uri = Uri.parse("market://details?id=$PROVIDER_PACKAGE&url=healthconnect%3A%2F%2Fonboarding")
        return Intent(Intent.ACTION_VIEW, uri).apply {
            setPackage("com.android.vending")
            putExtra("overlay", true)
            putExtra("callerId", context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun buildHealthConnectSettingsIntent(): Intent {
        val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            "android.health.connect.action.MANAGE_HEALTH_PERMISSIONS"
        } else {
            HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS
        }
        return Intent(action).apply {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                putExtra(Intent.EXTRA_PACKAGE_NAME, context.packageName)
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private object Api26Impl {
        private val hrPerm = HealthPermission.getReadPermission(HeartRateRecord::class)
        private val stepsPerm = HealthPermission.getReadPermission(StepsRecord::class)
        private val bgPerm = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND

        fun foregroundPermissions(): Set<String> = setOf(hrPerm, stepsPerm)

        fun allPermissions(includeBackground: Boolean): Set<String> {
            return if (includeBackground) setOf(hrPerm, stepsPerm, bgPerm) else setOf(hrPerm, stepsPerm)
        }

        suspend fun queryStatus(context: Context): HealthConnectStatus {
            return try {
                val client = HealthConnectClient.getOrCreate(context)
                val granted = client.permissionController.getGrantedPermissions()
                val bgFeatureStatus = runCatching {
                    client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND)
                }.getOrDefault(HealthConnectFeatures.FEATURE_STATUS_UNAVAILABLE)

                HealthConnectStatus(
                    availability = HealthConnectAvailability.AVAILABLE,
                    hasHeartRatePermission = granted.contains(hrPerm),
                    hasStepsPermission = granted.contains(stepsPerm),
                    hasBackgroundPermission = granted.contains(bgPerm),
                    isBackgroundFeatureAvailable = bgFeatureStatus == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
                )
            } catch (_: Exception) {
                HealthConnectStatus(availability = HealthConnectAvailability.AVAILABLE)
            }
        }

        suspend fun readData(
            context: Context,
            userId: String,
            daysBack: Int,
            maxHeartRateSamples: Int
        ): HealthConnectReadResult {
            val client = HealthConnectClient.getOrCreate(context)
            val granted = try {
                client.permissionController.getGrantedPermissions()
            } catch (e: Exception) {
                return HealthConnectReadResult(errorMessage = "Could not verify Health Connect permissions.")
            }

            val hasHr = granted.contains(hrPerm)
            val hasSteps = granted.contains(stepsPerm)
            if (!hasHr && !hasSteps) {
                return HealthConnectReadResult(errorMessage = "Grant Heart Rate or Steps access in Health Connect first.")
            }

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val safeDays = daysBack.coerceIn(1, 29) // stay safely inside 30-day default read window
            val endTime = Instant.now()
            val startTime = today.minusDays((safeDays - 1).toLong()).atStartOfDay(zone).toInstant()
            val utcFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }

            val hrMetrics = mutableListOf<HealthMetric>()
            val stepsMetrics = mutableListOf<HealthMetric>()
            var todayStepsTotal: Int? = null
            var lastError: String? = null

            // 1. Read Heart Rate samples with pageToken pagination (isNullOrEmpty check per Android guidance)
            if (hasHr) {
                try {
                    val collected = mutableListOf<HealthMetric>()
                    var pageToken: String? = null
                    var pagesRead = 0
                    do {
                        val response = client.readRecords(
                            ReadRecordsRequest(
                                recordType = HeartRateRecord::class,
                                timeRangeFilter = TimeRangeFilter.between(startTime, endTime),
                                pageToken = pageToken
                            )
                        )
                        for (record in response.records) {
                            val originApp = formatOriginName(
                                record.metadata.dataOrigin.packageName,
                                record.metadata.device?.model
                            )
                            val recordId = record.metadata.id
                            for (sample in record.samples) {
                                val bpm = sample.beatsPerMinute.toInt()
                                if (bpm !in ClinicalReferenceConfig.HR_PLAUSIBLE_MIN..ClinicalReferenceConfig.HR_PLAUSIBLE_MAX) {
                                    continue
                                }
                                val sampleMs = sample.time.toEpochMilli()
                                collected.add(
                                    HealthMetric(
                                        userId = userId,
                                        date = utcFmt.format(Date(sampleMs)),
                                        heartRate = bpm,
                                        source = MetricSource.HEALTH_CONNECT,
                                        sourceDevice = originApp,
                                        recordedAtMs = sampleMs,
                                        externalId = "hc_hr_${recordId}_$sampleMs"
                                    )
                                )
                            }
                        }
                        pageToken = response.pageToken
                        pagesRead += 1
                    } while (!pageToken.isNullOrEmpty() && pagesRead < 5)

                    // Keep most recent unique-minute samples capped cleanly for Firestore quota efficiency
                    val deduped = collected
                        .sortedByDescending { it.effectiveRecordedAtMs }
                        .distinctBy { "${it.sourceDevice}_${it.effectiveRecordedAtMs / 60_000L}" }
                        .take(maxHeartRateSamples)
                    hrMetrics.addAll(deduped)
                } catch (_: SecurityException) {
                    lastError = "Heart Rate permission was revoked in Health Connect."
                } catch (_: IllegalStateException) {
                    lastError = "Health Connect is temporarily rate-limited or unavailable."
                } catch (_: RemoteException) {
                    lastError = "Lost connection to Health Connect service."
                } catch (_: IOException) {
                    lastError = "Unable to read Heart Rate records from Health Connect."
                }
            }

            // 2. Aggregate daily steps per local day to avoid double counting across phone + watch
            if (hasSteps) {
                try {
                    val daysToAggregate = minOf(safeDays, 7)
                    for (offset in 0 until daysToAggregate) {
                        val day = today.minusDays(offset.toLong())
                        val dayStart = day.atStartOfDay(zone).toInstant()
                        val dayEnd = if (offset == 0) endTime else day.plusDays(1).atStartOfDay(zone).toInstant()
                        if (!dayEnd.isAfter(dayStart)) continue

                        val aggResponse = client.aggregate(
                            AggregateRequest(
                                metrics = setOf(StepsRecord.COUNT_TOTAL),
                                timeRangeFilter = TimeRangeFilter.between(dayStart, dayEnd)
                            )
                        )
                        val countLong = aggResponse[StepsRecord.COUNT_TOTAL]
                        if (countLong != null && countLong in 0L..ClinicalReferenceConfig.STEPS_MAX.toLong()) {
                            val total = countLong.toInt()
                            if (offset == 0) {
                                todayStepsTotal = total
                            }
                            val dayStr = day.toString()
                            val recordedMs = dayEnd.toEpochMilli() - if (offset == 0) 0L else 1L
                            stepsMetrics.add(
                                HealthMetric(
                                    userId = userId,
                                    date = dayStr,
                                    steps = total,
                                    source = MetricSource.HEALTH_CONNECT,
                                    sourceDevice = "Health Connect",
                                    recordedAtMs = recordedMs,
                                    externalId = "hc_steps_$dayStr"
                                )
                            )
                        }
                    }
                } catch (_: SecurityException) {
                    lastError = lastError ?: "Steps permission was revoked in Health Connect."
                } catch (_: IllegalStateException) {
                    lastError = lastError ?: "Health Connect is temporarily unavailable for step aggregation."
                } catch (_: RemoteException) {
                    lastError = lastError ?: "Lost connection to Health Connect while reading steps."
                } catch (_: IOException) {
                    lastError = lastError ?: "Unable to read step totals from Health Connect."
                }
            }

            return HealthConnectReadResult(
                heartRateMetrics = hrMetrics,
                stepsMetrics = stepsMetrics,
                todayStepsTotal = todayStepsTotal,
                errorMessage = if (hrMetrics.isEmpty() && stepsMetrics.isEmpty()) lastError else null
            )
        }

        private fun formatOriginName(packageName: String, deviceModel: String?): String {
            if (!deviceModel.isNullOrBlank()) return deviceModel.take(80)
            val pkg = packageName.lowercase()
            return when {
                pkg.contains("samsung") || pkg.contains("shealth") -> "Samsung Health"
                pkg.contains("fitbit") -> "Fitbit"
                pkg.contains("garmin") -> "Garmin"
                pkg.contains("google.android.apps.fitness") -> "Google Fit"
                pkg.contains("wearos") || pkg.contains("clockwork") -> "Wear OS Watch"
                pkg.contains("mi.health") || pkg.contains("xiaomi") -> "Mi Fitness"
                pkg.contains("huawei") -> "Huawei Health"
                pkg.contains("polar") -> "Polar"
                else -> "Health Connect"
            }
        }
    }

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
    }
}
