package com.example.wearables

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredBleWatch(
    val name: String,
    val address: String,
    val rssi: Int,
    val advertisesHeartRate: Boolean
)

internal fun List<DiscoveredBleWatch>.withAdvertisement(device: DiscoveredBleWatch): List<DiscoveredBleWatch> {
    val index = indexOfFirst { it.address == device.address }
    val previous = getOrNull(index)
    val updated = device.copy(
        name = device.name.ifBlank { previous?.name.orEmpty() },
        advertisesHeartRate = device.advertisesHeartRate || previous?.advertisesHeartRate == true
    )
    if (updated == previous) return this
    return toMutableList().apply {
        if (index < 0) add(updated) else set(index, updated)
        if (previous?.advertisesHeartRate != updated.advertisesHeartRate) sortByDescending { it.advertisesHeartRate }
    }
}

enum class BleConnectionStatus {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    STREAMING
}

data class BleUiState(
    val isHardwareSupported: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val isScanning: Boolean = false,
    val scanSummary: String? = null,
    val scanDeadlineMs: Long = 0,
    val discoveredDevices: List<DiscoveredBleWatch> = emptyList(),
    val connectionStatus: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val batteryPercent: Int? = null,
    val lastRrMs: Int? = null,
    val liveBpm: Int? = null,
    val liveTimestampMs: Long = 0L,
    val errorMessage: String? = null
)

/**
 * Direct Bluetooth LE Heart Rate Profile (0x180D / 0x2A37) client.
 * Never logs raw health values or device identifiers.
 */
class BleHeartRateManager(
    context: Context,
    private val onHeartRateSample: (bpm: Int, deviceName: String, timestampMs: Long, intervals: List<Int>) -> Unit = { _, _, _, _ -> }
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    @Volatile private var activeGatt: BluetoothGatt? = null
    private var scanCallback: ScanCallback? = null
    private var stopScanRunnable: Runnable? = null

    private val _state = MutableStateFlow(buildInitialState())
    val state: StateFlow<BleUiState> = _state.asStateFlow()

    private fun buildInitialState(): BleUiState {
        val supported = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val hasPerms = hasBlePermissions()
        val enabled = runCatching { bluetoothAdapter?.isEnabled == true }.getOrDefault(false)
        return BleUiState(
            isHardwareSupported = supported,
            isBluetoothEnabled = enabled,
            hasPermissions = hasPerms
        )
    }

    fun refreshAvailability() {
        val supported = appContext.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)
        val hasPerms = hasBlePermissions()
        val enabled = runCatching { bluetoothAdapter?.isEnabled == true }.getOrDefault(false)
        _state.value = _state.value.copy(
            isHardwareSupported = supported,
            isBluetoothEnabled = enabled,
            hasPermissions = hasPerms
        )
    }

    fun hasBlePermissions(): Boolean {
        return requiredBlePermissions().all { perm ->
            ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan() {
        refreshAvailability()
        val current = _state.value
        if (!current.isHardwareSupported) {
            _state.value = current.copy(errorMessage = "This device does not support Bluetooth LE.")
            return
        }
        if (!current.hasPermissions) {
            _state.value = current.copy(errorMessage = "Grant Bluetooth permission to scan for heart-rate watches.")
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _state.value = current.copy(errorMessage = "Turn on Bluetooth to scan for nearby watches.")
            return
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _state.value = current.copy(errorMessage = "Bluetooth LE scanner is unavailable.")
            return
        }

        stopScan()
        _state.value = _state.value.copy(
            isScanning = true,
            scanSummary = null,
            scanDeadlineMs = android.os.SystemClock.elapsedRealtime() + SCAN_DURATION_MS,
            discoveredDevices = emptyList(),
            errorMessage = null
        )

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                val device = result?.device ?: return
                val address = device.address ?: return
                val record = result.scanRecord
                val name = record?.deviceName ?: runCatching { device.name }.getOrNull().orEmpty()
                val heart = record?.serviceUuids?.any { it.uuid == BleHeartRateParser.HEART_RATE_SERVICE_UUID } == true
                val deviceInfo = DiscoveredBleWatch(name, address, result.rssi, heart)
                mainHandler.post {
                    if (scanCallback !== this) return@post
                    val state = _state.value
                    _state.value = state.copy(discoveredDevices = state.discoveredDevices.withAdvertisement(deviceInfo))
                }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.post {
                    if (scanCallback !== this) return@post
                    stopScan()
                    _state.value = _state.value.copy(scanSummary = "Scan failed ($errorCode). Wait a moment and retry.")
                }
            }
        }
        scanCallback = callback
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(null, settings, callback)
            val stopRunnable = Runnable { stopScan(completed = true) }
            stopScanRunnable = stopRunnable
            mainHandler.postDelayed(stopRunnable, SCAN_DURATION_MS)
        }.onFailure {
            stopScan()
            _state.value = _state.value.copy(scanSummary = "Could not start scan. Check Bluetooth and permissions.")
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan(completed: Boolean = false) {
        stopScanRunnable?.let { mainHandler.removeCallbacks(it) }
        stopScanRunnable = null
        val cb = scanCallback
        scanCallback = null
        if (cb != null && hasBlePermissions()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(cb) }
        }
        if (_state.value.isScanning) {
            _state.value = _state.value.copy(isScanning = false,
                scanSummary = if (completed) "Scan complete" else "Scan stopped")
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, displayName: String) {
        refreshAvailability()
        if (!hasBlePermissions()) {
            _state.value = _state.value.copy(errorMessage = "Grant Bluetooth permission before connecting.")
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !adapter.isEnabled) {
            _state.value = _state.value.copy(errorMessage = "Turn on Bluetooth to connect to your watch.")
            return
        }
        stopScan()
        _state.value = _state.value.copy(discoveredDevices = emptyList(), scanSummary = null)
        disconnect()

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(address)
        } catch (_: Exception) {
            _state.value = _state.value.copy(errorMessage = "Could not locate that Bluetooth device.")
            return
        }

        _state.value = _state.value.copy(
            connectionStatus = BleConnectionStatus.CONNECTING,
            connectedDeviceName = displayName,
            connectedDeviceAddress = address,
            liveBpm = null,
            errorMessage = null
        )

        val callback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
                mainHandler.post {
                    if (activeGatt !== gatt) return@post
                    if (status != BluetoothGatt.GATT_SUCCESS || newState == BluetoothProfile.STATE_DISCONNECTED) {
                        disconnect()
                        if (status != BluetoothGatt.GATT_SUCCESS) {
                            _state.value = _state.value.copy(errorMessage = "Watch disconnected (status $status).")
                        }
                    } else if (newState == BluetoothProfile.STATE_CONNECTED) {
                        _state.value = _state.value.copy(connectionStatus = BleConnectionStatus.CONNECTED, errorMessage = null)
                        if (!runCatching { gatt.discoverServices() }.getOrDefault(false)) disconnect()
                    }
                }
            }

            override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                if (activeGatt !== gatt || descriptor.uuid != BleHeartRateParser.CCCD_UUID) return
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    subscriptionFailed(gatt)
                    return
                }
                runCatching {
                    gatt.getService(BleHeartRateParser.BATTERY_SERVICE_UUID)
                        ?.getCharacteristic(BleHeartRateParser.BATTERY_LEVEL_UUID)
                        ?.let { gatt.readCharacteristic(it) }
                }
            }

            @Suppress("DEPRECATION")
            @Deprecated("Legacy Android callback")
            override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, status: Int) {
                onCharacteristicRead(gatt, characteristic, characteristic.value ?: return, status)
            }

            override fun onCharacteristicRead(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS || characteristic.uuid != BleHeartRateParser.BATTERY_LEVEL_UUID) return
                mainHandler.post {
                    if (activeGatt === gatt) _state.value = _state.value.copy(batteryPercent = BleHeartRateParser.parseBattery(value))
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (activeGatt !== gatt) return
                val hrChar = gatt.getService(BleHeartRateParser.HEART_RATE_SERVICE_UUID)
                    ?.getCharacteristic(BleHeartRateParser.HEART_RATE_MEASUREMENT_CHAR_UUID)
                if (status != BluetoothGatt.GATT_SUCCESS || hrChar == null) {
                    subscriptionFailed(gatt)
                    return
                }
                if (activeGatt === gatt) runCatching { enableHeartRateNotifications(gatt, hrChar) }.onFailure { subscriptionFailed(gatt) }
            }

            @Suppress("DEPRECATION")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (characteristic.uuid == BleHeartRateParser.HEART_RATE_MEASUREMENT_CHAR_UUID) {
                    handleHeartRateBytes(gatt, characteristic.value, displayName)
                }
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (characteristic.uuid == BleHeartRateParser.HEART_RATE_MEASUREMENT_CHAR_UUID) {
                    handleHeartRateBytes(gatt, value, displayName)
                }
            }
        }

        activeGatt = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                device.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
            } else {
                device.connectGatt(appContext, false, callback)
            }
        }.getOrElse {
            _state.value = _state.value.copy(
                connectionStatus = BleConnectionStatus.DISCONNECTED,
                errorMessage = "Failed to initiate BLE connection."
            )
            null
        }
    }

    @SuppressLint("MissingPermission")
    private fun enableHeartRateNotifications(gatt: BluetoothGatt, hrChar: BluetoothGattCharacteristic) {
        val enabled = gatt.setCharacteristicNotification(hrChar, true)
        val descriptor = hrChar.getDescriptor(BleHeartRateParser.CCCD_UUID)
        if (!enabled || descriptor == null) {
            subscriptionFailed(gatt)
            return
        }
        val started = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) == BluetoothStatusCodes.SUCCESS
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
        if (!started) subscriptionFailed(gatt)
    }

    private fun subscriptionFailed(gatt: BluetoothGatt) {
        mainHandler.post {
            if (activeGatt !== gatt) return@post
            disconnect()
            _state.value = _state.value.copy(errorMessage = "Could not subscribe to live heart-rate updates.")
        }
    }

    private val expireSample = Runnable {
        _state.value = _state.value.copy(connectionStatus = BleConnectionStatus.CONNECTED,
            liveBpm = null, liveTimestampMs = 0L, lastRrMs = null)
    }

    private fun handleHeartRateBytes(gatt: BluetoothGatt, bytes: ByteArray?, deviceName: String) {
        val (bpm, intervals) = BleHeartRateParser.parsePacket(bytes) ?: return
        val nowMs = System.currentTimeMillis()
        mainHandler.post {
            if (activeGatt !== gatt) return@post
            mainHandler.removeCallbacks(expireSample)
            mainHandler.postDelayed(expireSample, 15_000L)
            _state.value = _state.value.copy(
                lastRrMs = intervals.lastOrNull(),
                connectionStatus = BleConnectionStatus.STREAMING,
                liveBpm = bpm,
                liveTimestampMs = nowMs,
                errorMessage = null
            )
            onHeartRateSample(bpm, deviceName, nowMs, intervals)
        }
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        mainHandler.removeCallbacks(expireSample)
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null) {
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
        _state.value = _state.value.copy(
            connectionStatus = BleConnectionStatus.DISCONNECTED,
            liveBpm = null, liveTimestampMs = 0L, lastRrMs = null, batteryPercent = null,
            connectedDeviceName = null, connectedDeviceAddress = null
        )
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }

    fun dispose() {
        stopScan()
        disconnect()
    }

    companion object {
        private const val SCAN_DURATION_MS = 12_000L

        fun requiredBlePermissions(): Array<String> {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                arrayOf(
                    Manifest.permission.BLUETOOTH_SCAN,
                    Manifest.permission.BLUETOOTH_CONNECT
                )
            } else {
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
    }
}
