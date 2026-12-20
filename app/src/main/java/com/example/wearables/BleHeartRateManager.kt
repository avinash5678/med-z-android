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
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DiscoveredBleWatch(
    val name: String,
    val address: String,
    val rssi: Int
)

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
    val discoveredDevices: List<DiscoveredBleWatch> = emptyList(),
    val connectionStatus: BleConnectionStatus = BleConnectionStatus.DISCONNECTED,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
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
    private val onHeartRateSample: (bpm: Int, deviceName: String, timestampMs: Long) -> Unit = { _, _, _ -> }
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val bluetoothManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private var activeGatt: BluetoothGatt? = null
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
            discoveredDevices = emptyList(),
            errorMessage = null
        )

        val callback = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult?) {
                val device = result?.device ?: return
                val address = device.address ?: return
                val name = runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: result.scanRecord?.deviceName?.takeIf { it.isNotBlank() }
                    ?: "Heart Rate Watch"
                val watch = DiscoveredBleWatch(name = name, address = address, rssi = result.rssi)

                mainHandler.post {
                    val existing = _state.value.discoveredDevices.toMutableList()
                    val idx = existing.indexOfFirst { it.address == address }
                    if (idx >= 0) existing[idx] = watch else existing.add(watch)
                    existing.sortByDescending { it.rssi }
                    _state.value = _state.value.copy(discoveredDevices = existing)
                }
            }

            override fun onScanFailed(errorCode: Int) {
                mainHandler.post {
                    _state.value = _state.value.copy(
                        isScanning = false,
                        errorMessage = "BLE scan failed (code $errorCode). Try again."
                    )
                }
            }
        }
        scanCallback = callback

        val filter = ScanFilter.Builder()
            .setServiceUuid(ParcelUuid(BleHeartRateParser.HEART_RATE_SERVICE_UUID))
            .build()
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        runCatching {
            scanner.startScan(listOf(filter), settings, callback)
            val stopRunnable = Runnable { stopScan() }
            stopScanRunnable = stopRunnable
            mainHandler.postDelayed(stopRunnable, SCAN_DURATION_MS)
        }.onFailure {
            _state.value = _state.value.copy(
                isScanning = false,
                errorMessage = "Unable to start BLE scan. Ensure Bluetooth is enabled."
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        stopScanRunnable?.let { mainHandler.removeCallbacks(it) }
        stopScanRunnable = null
        val cb = scanCallback
        scanCallback = null
        if (cb != null && hasBlePermissions()) {
            runCatching { bluetoothAdapter?.bluetoothLeScanner?.stopScan(cb) }
        }
        if (_state.value.isScanning) {
            _state.value = _state.value.copy(isScanning = false)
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
                if (status != BluetoothGatt.GATT_SUCCESS && newState == BluetoothProfile.STATE_DISCONNECTED) {
                    mainHandler.post {
                        _state.value = _state.value.copy(
                            connectionStatus = BleConnectionStatus.DISCONNECTED,
                            liveBpm = null,
                            errorMessage = "Watch disconnected (status $status)."
                        )
                    }
                    closeGattQuietly(gatt)
                    return
                }
                when (newState) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        mainHandler.post {
                            _state.value = _state.value.copy(
                                connectionStatus = BleConnectionStatus.CONNECTED,
                                errorMessage = null
                            )
                        }
                        runCatching { gatt.discoverServices() }
                    }
                    BluetoothProfile.STATE_DISCONNECTED -> {
                        mainHandler.post {
                            _state.value = _state.value.copy(
                                connectionStatus = BleConnectionStatus.DISCONNECTED,
                                liveBpm = null
                            )
                        }
                        closeGattQuietly(gatt)
                    }
                }
            }

            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                if (status != BluetoothGatt.GATT_SUCCESS) {
                    mainHandler.post {
                        _state.value = _state.value.copy(errorMessage = "Could not discover heart-rate service on watch.")
                    }
                    return
                }
                val service = gatt.getService(BleHeartRateParser.HEART_RATE_SERVICE_UUID)
                val hrChar = service?.getCharacteristic(BleHeartRateParser.HEART_RATE_MEASUREMENT_CHAR_UUID)
                if (hrChar == null) {
                    mainHandler.post {
                        _state.value = _state.value.copy(
                            errorMessage = "This device does not expose the standard BLE Heart Rate service."
                        )
                    }
                    return
                }
                enableHeartRateNotifications(gatt, hrChar)
            }

            @Suppress("DEPRECATION")
            override fun onCharacteristicChanged(gatt: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                if (characteristic.uuid == BleHeartRateParser.HEART_RATE_MEASUREMENT_CHAR_UUID) {
                    handleHeartRateBytes(characteristic.value, displayName)
                }
            }

            override fun onCharacteristicChanged(
                gatt: BluetoothGatt,
                characteristic: BluetoothGattCharacteristic,
                value: ByteArray
            ) {
                if (characteristic.uuid == BleHeartRateParser.HEART_RATE_MEASUREMENT_CHAR_UUID) {
                    handleHeartRateBytes(value, displayName)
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
            mainHandler.post {
                _state.value = _state.value.copy(errorMessage = "Could not subscribe to live heart-rate updates.")
            }
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeDescriptor(descriptor, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
        } else {
            @Suppress("DEPRECATION")
            descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            gatt.writeDescriptor(descriptor)
        }
    }

    private fun handleHeartRateBytes(bytes: ByteArray?, deviceName: String) {
        val bpm = BleHeartRateParser.parseHeartRateMeasurement(bytes) ?: return
        val nowMs = System.currentTimeMillis()
        mainHandler.post {
            _state.value = _state.value.copy(
                connectionStatus = BleConnectionStatus.STREAMING,
                liveBpm = bpm,
                liveTimestampMs = nowMs,
                errorMessage = null
            )
        }
        onHeartRateSample(bpm, deviceName, nowMs)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        val gatt = activeGatt
        activeGatt = null
        if (gatt != null) {
            runCatching { gatt.disconnect() }
            runCatching { gatt.close() }
        }
        _state.value = _state.value.copy(
            connectionStatus = BleConnectionStatus.DISCONNECTED,
            liveBpm = null
        )
    }

    @SuppressLint("MissingPermission")
    private fun closeGattQuietly(gatt: BluetoothGatt) {
        if (activeGatt === gatt) activeGatt = null
        runCatching { gatt.close() }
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
