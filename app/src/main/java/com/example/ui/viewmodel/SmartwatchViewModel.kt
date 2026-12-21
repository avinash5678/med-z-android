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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SmartwatchUiState(
    val healthConnectStatus: HealthConnectStatus = HealthConnectStatus(),
    val isCheckingHealthConnect: Boolean = false,
    val isSyncing: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class SmartwatchViewModel(
    context: Context,
    private val userId: String,
    firestoreRepository: HealthDataRepository,
    val appPreferences: AppPreferences
) : ViewModel() {

    private val appContext = context.applicationContext
    val canUseHealthConnect = firestoreRepository !is com.example.data.repository.LocalFamilyDataRepository
    val healthConnectManager = HealthConnectManager(appContext)
    val watchSyncManager = WatchSyncManager(appContext, userId, firestoreRepository, appPreferences, healthConnectManager)

    val bleManager = BleHeartRateManager(appContext) { bpm, deviceName, tsMs, intervals ->
        viewModelScope.launch {
            watchSyncManager.persistBleHeartRateIfDue(bpm, deviceName, tsMs, intervals)
        }
    }

    private val _uiState = MutableStateFlow(SmartwatchUiState())
    val uiState: StateFlow<SmartwatchUiState> = _uiState.asStateFlow()

    val bleState: StateFlow<BleUiState> = bleManager.state

    val liveHeartRateStream = bleState.map { it.liveBpm }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, replayExpirationMillis = 0), null)

    init {
        refreshAllStatus()
        syncScheduleWithPreferences()
    }

    fun refreshAllStatus() {
        bleManager.refreshAvailability()
        if (!canUseHealthConnect) return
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
        if (!canUseHealthConnect) return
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
        if (!canUseHealthConnect) return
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
        if (!canUseHealthConnect) return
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
        if (!canUseHealthConnect) return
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
        bleManager.dispose()
    }

    fun close() {
        viewModelScope.cancel()
        bleManager.dispose()
    }
}
