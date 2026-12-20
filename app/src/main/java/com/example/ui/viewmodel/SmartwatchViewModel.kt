package com.example.ui.viewmodel

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.repository.HealthDataRepository
import com.example.util.AppPreferences
import com.example.wearables.BleHeartRateManager
import com.example.wearables.BleUiState
import com.example.wearables.HealthConnectManager
import com.example.wearables.HealthConnectStatus
import com.example.wearables.WatchSyncManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class SmartwatchUiState(
    val healthConnectStatus: HealthConnectStatus = HealthConnectStatus(),
    val isCheckingHealthConnect: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val isDemoStreamEnabled: Boolean = false
)

class SmartwatchViewModel(
    context: Context,
    private val userId: String,
    firestoreRepository: HealthDataRepository,
    val appPreferences: AppPreferences
) : ViewModel() {

    private val appContext = context.applicationContext
    val healthConnectManager = HealthConnectManager(appContext)
    val watchSyncManager = WatchSyncManager(appContext, userId, firestoreRepository, appPreferences, healthConnectManager)

    val bleManager = BleHeartRateManager(appContext) { bpm, deviceName, tsMs ->
        viewModelScope.launch {
            watchSyncManager.persistBleHeartRateIfDue(bpm, deviceName, tsMs)
        }
    }

    private val _uiState = MutableStateFlow(SmartwatchUiState())
    val uiState: StateFlow<SmartwatchUiState> = _uiState.asStateFlow()

    val bleState: StateFlow<BleUiState> = bleManager.state

    private val _liveDemoBpm = MutableStateFlow<Int?>(null)
    val liveDemoBpm: StateFlow<Int?> = _liveDemoBpm.asStateFlow()

    /**
     * Isolated live heart-rate stream for leaf vitals text composables so 3s watch ticks
     * never re-render the Home Dashboard or Health Tracker scroll containers.
     */
    val liveHeartRateStream: StateFlow<Int?> = combine(
        bleManager.state,
        _uiState,
        _liveDemoBpm,
        appPreferences.state
    ) { ble, watch, demoBpm, prefs ->
        when {
            watch.isDemoStreamEnabled && prefs.watchSyncHeartRate && demoBpm != null -> demoBpm
            ble.liveBpm != null -> ble.liveBpm
            else -> null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private var demoTickerJob: Job? = null
    private val demoBpmCycle = listOf(72, 74, 71, 69, 73, 75, 70)

    init {
        refreshAllStatus()
        syncScheduleWithPreferences()
    }

    fun refreshAllStatus() {
        bleManager.refreshAvailability()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isCheckingHealthConnect = true)
            val status = healthConnectManager.getStatus()
            _uiState.value = _uiState.value.copy(
                healthConnectStatus = status,
                isCheckingHealthConnect = false
            )
            syncScheduleWithPreferences()
        }
    }

    fun onHealthConnectPermissionsResult() {
        viewModelScope.launch {
            val status = healthConnectManager.getStatus()
            _uiState.value = _uiState.value.copy(
                healthConnectStatus = status,
                errorMessage = null
            )
            syncScheduleWithPreferences()
            if (status.hasAnyForegroundReadPermission) {
                syncNow()
            }
        }
    }

    fun syncNow() {
        if (_uiState.value.isSyncing) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSyncing = true, statusMessage = null, errorMessage = null)
            val outcome = watchSyncManager.syncFromHealthConnect(isBackground = false)
            _uiState.value = _uiState.value.copy(
                isSyncing = false,
                statusMessage = if (outcome.success) outcome.message else null,
                errorMessage = if (!outcome.success) outcome.message else null
            )
            val status = healthConnectManager.getStatus()
            _uiState.value = _uiState.value.copy(healthConnectStatus = status)
        }
    }

    fun syncOnOpenIfEnabled() {
        val prefs = appPreferences.state.value
        if (!prefs.watchSyncOnOpenEnabled) return
        val elapsed = System.currentTimeMillis() - prefs.watchLastSyncMs
        if (elapsed < 5 * 60_000L) return // debounce to avoid spamming Health Connect on rapid tab switches
        viewModelScope.launch {
            val status = healthConnectManager.getStatus()
            _uiState.value = _uiState.value.copy(healthConnectStatus = status)
            if (status.hasAnyForegroundReadPermission) {
                watchSyncManager.syncFromHealthConnect(isBackground = false)
            }
        }
    }

    fun setAutoBackgroundSync(enabled: Boolean) {
        appPreferences.setWatchAutoSyncEnabled(enabled)
        syncScheduleWithPreferences()
    }

    fun setSyncIntervalMinutes(minutes: Int) {
        appPreferences.setWatchSyncIntervalMinutes(minutes)
        syncScheduleWithPreferences()
    }

    fun setSyncOnOpen(enabled: Boolean) {
        appPreferences.setWatchSyncOnOpenEnabled(enabled)
    }

    fun setMetricSyncHeartRate(enabled: Boolean) {
        appPreferences.setWatchSyncHeartRate(enabled)
    }

    fun setMetricSyncHrv(enabled: Boolean) {
        appPreferences.setWatchSyncHrv(enabled)
    }

    fun setMetricSyncSteps(enabled: Boolean) {
        appPreferences.setWatchSyncSteps(enabled)
    }

    fun setMetricSyncSleep(enabled: Boolean) {
        appPreferences.setWatchSyncSleep(enabled)
    }

    fun setMetricSyncSpO2Ecg(enabled: Boolean) {
        appPreferences.setWatchSyncSpO2Ecg(enabled)
    }

    fun setDemoStreamEnabled(enabled: Boolean) {
        demoTickerJob?.cancel()
        demoTickerJob = null
        if (!enabled) {
            _liveDemoBpm.value = null
            _uiState.value = _uiState.value.copy(isDemoStreamEnabled = false)
            return
        }
        _liveDemoBpm.value = demoBpmCycle.first()
        _uiState.value = _uiState.value.copy(isDemoStreamEnabled = true)
        demoTickerJob = viewModelScope.launch {
            var idx = 0
            while (isActive) {
                delay(3_000L)
                idx = (idx + 1) % demoBpmCycle.size
                _liveDemoBpm.value = demoBpmCycle[idx]
            }
        }
    }

    fun startBleScan() {
        bleManager.startScan()
    }

    fun stopBleScan() {
        bleManager.stopScan()
    }

    fun connectBleWatch(address: String, name: String) {
        appPreferences.setPairedBleDevice(address, name)
        bleManager.connect(address, name)
    }

    fun reconnectSavedBleWatch() {
        val prefs = appPreferences.state.value
        val address = prefs.pairedBleAddress ?: return
        val name = prefs.pairedBleName ?: "Heart Rate Watch"
        bleManager.connect(address, name)
    }

    fun disconnectBleWatch() {
        bleManager.disconnect()
    }

    fun forgetSavedBleWatch() {
        bleManager.disconnect()
        appPreferences.clearPairedBleDevice()
    }

    fun getHealthConnectInstallIntent(): Intent = healthConnectManager.buildInstallOrUpdateIntent()

    fun getHealthConnectSettingsIntent(): Intent = healthConnectManager.buildHealthConnectSettingsIntent()

    fun getRequestedHealthConnectPermissions(): Set<String> {
        val includeBg = _uiState.value.healthConnectStatus.isBackgroundFeatureAvailable
        return healthConnectManager.getAllRequestedPermissions(includeBackground = includeBg)
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(statusMessage = null, errorMessage = null)
        bleManager.clearError()
    }

    private fun syncScheduleWithPreferences() {
        val prefs = appPreferences.state.value
        val shouldSchedule = prefs.watchAutoSyncEnabled && _uiState.value.healthConnectStatus.canSyncInBackground
        watchSyncManager.updatePeriodicSchedule(
            enabled = shouldSchedule,
            intervalMinutes = prefs.watchSyncIntervalMinutes
        )
    }

    fun cancelBackgroundSync() {
        WatchSyncManager.cancelScheduledSync(appContext, userId)
    }

    override fun onCleared() {
        super.onCleared()
        demoTickerJob?.cancel()
        bleManager.dispose()
    }

    fun close() {
        demoTickerJob?.cancel()
        bleManager.dispose()
    }
}
