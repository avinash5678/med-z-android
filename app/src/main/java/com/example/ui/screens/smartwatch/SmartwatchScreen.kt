package com.example.ui.screens.smartwatch

import com.example.ui.navigation.TabBottomPadding
import androidx.compose.foundation.lazy.LazyListState
import com.example.ui.components.glassClick
import com.example.ui.components.ink
import com.example.ui.components.GlassButton
import com.example.ui.components.Glass
import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.repository.SharedHealthState
import com.example.ui.components.Icon3D
import com.example.ui.components.Icon3DName
import com.example.ui.components.MedZCard
import com.example.ui.components.MedZSegmentedControl
import com.example.ui.components.RoundIconButton
import com.example.data.model.MetricSource
import com.example.ui.components.TrendMetricType
import com.example.ui.components.VitalsTrendSeriesBuilder
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import kotlin.math.roundToInt
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.SmartwatchViewModel
import com.example.wearables.BleConnectionStatus
import com.example.wearables.BleHeartRateManager
import com.example.wearables.HealthConnectAvailability
import kotlinx.coroutines.launch

@Composable
fun SmartwatchScreen(
    viewModel: SmartwatchViewModel,
    sharedHealthState: SharedHealthState,
    topRightProfileAction: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val uiState by viewModel.uiState.collectAsState()
    val ble by viewModel.bleState.collectAsState()
    val bleState by remember(viewModel) {
        derivedStateOf { ble.copy(liveBpm = null, liveTimestampMs = 0L) }
    }
    val list = remember { LazyListState() }
    val scope = rememberCoroutineScope()
    val settings by viewModel.appPreferences.state.collectAsState()

    var showHealthConnectRationale by remember { mutableStateOf(false) }

    // Refresh Health Connect & Bluetooth availability whenever the user returns from system Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshAllStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Health Connect permission launcher (guarded cleanly for Android 8+ / API 26+)
    val healthConnectLauncher = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        rememberLauncherForActivityResult(
            contract = PermissionController.createRequestPermissionResultContract()
        ) {
            viewModel.onHealthConnectPermissionsResult()
        }
    } else null

    // Runtime BLE permission launcher (zero location permission on Android 12+)
    val blePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        viewModel.refreshAllStatus()
        if (result.values.all { it }) {
            viewModel.startBleScan()
        }
    }

    val enableBluetoothLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refreshAllStatus()
    }

    val hcStatus = uiState.healthConnectStatus
    val isBleConnected = bleState.connectionStatus == BleConnectionStatus.CONNECTED ||
        bleState.connectionStatus == BleConnectionStatus.STREAMING
    val isAnyRealConnected = hcStatus.hasAnyForegroundReadPermission || isBleConnected
    val watch = remember(viewModel) { WatchPreview() }
    val readings = remember(sharedHealthState.metrics, settings.watchSyncHeartRate, hcStatus.hasHeartRatePermission) {
        sharedHealthState.metrics.filter {
            settings.watchSyncHeartRate && (it.heartRate ?: 0) > 0 &&
                (it.source == MetricSource.BLE_WATCH ||
                    (hcStatus.hasHeartRatePermission && it.source == MetricSource.HEALTH_CONNECT))
        }
    }
    val latestHrMetric = remember(readings) { readings.maxByOrNull { it.effectiveRecordedAtMs } }
    val steps = if (hcStatus.hasStepsPermission && settings.watchSyncSteps) todaySteps(sharedHealthState.metrics) else null
    val lastSyncLabel = remember(settings.watchLastSyncMs) {
        if (settings.watchLastSyncMs > 0L) java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(java.util.Date(settings.watchLastSyncMs)) else "Never synced"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(colors.canvasTop.copy(alpha = .97f)).statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            topRightProfileAction()
            Text(
                text = "Smartwatch",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            if (viewModel.canUseHealthConnect) {
                RoundIconButton(Icons.Outlined.Settings, "Sync schedule", {
                    // Schedule sits immediately before metric controls and the privacy note.
                    scope.launch { list.animateScrollToItem((list.layoutInfo.totalItemsCount - 3).coerceAtLeast(0)) }
                })
            } else Spacer(Modifier.width(48.dp))
        }
        LazyColumn(
            state = list,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("smartwatch_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = TabBottomPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // Inline status / error banners
            val bannerError = uiState.errorMessage ?: bleState.errorMessage
            if (bannerError != null) {
                item {
                    MedZCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.danger.copy(alpha = 0.12f),
                        cornerRadius = 20.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = bannerError,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.danger,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                            GlassButton(variant = Glass.Clear, onClick = { viewModel.clearMessages() }) {
                                Text("Dismiss", color = Glass.Alert.ink, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            } else if (uiState.statusMessage != null) {
                item {
                    MedZCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.statusGood.copy(alpha = 0.14f),
                        cornerRadius = 20.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = colors.statusGood,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = uiState.statusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkPrimary,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            item(key = "wearable") {
                val live = ble.watchBpm.takeIf { settings.watchSyncHeartRate }
                val device = bleState.connectedDeviceName ?: if (hcStatus.hasAnyForegroundReadPermission)
                    "Health Connect" else settings.pairedBleName ?: "Your watch"
                MedZCard(Modifier.fillMaxWidth().testTag("smartwatch_hero_card"), containerColor = colors.bentoButter) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(8.dp).background(if (isBleConnected) colors.statusGood else colors.inkMuted, CircleShape))
                            Spacer(Modifier.width(8.dp))
                            Text(device, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
                                color = colors.inkPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(when {
                                isBleConnected -> "Connected"
                                hcStatus.hasAnyForegroundReadPermission -> "Linked"
                                else -> "Offline"
                            }, style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                WatchModel(watch, if (settings.watchSyncHeartRate) ble else bleState, isAnyRealConnected, steps)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                WatchStat("Heart rate", (live ?: latestHrMetric?.heartRate)?.let { "$it bpm" } ?: "—",
                                    if (live != null) "Live · Bluetooth" else latestHrMetric?.let { "Last · " + it.shortSourceLabel })
                                WatchStat("Steps today", steps?.toString() ?: "—", null)
                            }
                        }
                        if (isBleConnected && ble.batteryPercent != null) {
                            Text("Battery · ${ble.batteryPercent}%", style = MaterialTheme.typography.labelMedium, color = colors.inkPrimary)
                        }
                    }
                }
            }
            item(key = "connect") {
                GlassButton(
                    variant = Glass.Butter,
                    onClick = {
                        if (hcStatus.hasAnyForegroundReadPermission) viewModel.syncNow()
                        else scope.launch {
                            val index = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "connect" }
                            if (index != null) list.animateScrollToItem(index.index + 2)
                        }
                    },
                    enabled = !uiState.isSyncing,
                    contentPadding = PaddingValues(8.dp),
                    modifier = Modifier.fillMaxWidth().height(60.dp).testTag("smartwatch_sync_now_button")
                ) {
                    Icon3D(Icon3DName.HEALTH_CONNECT, Modifier.size(44.dp))
                    Spacer(Modifier.weight(1f))
                    Text(when {
                        uiState.isSyncing -> "Syncing…"
                        hcStatus.hasAnyForegroundReadPermission -> "Sync Now"
                        isBleConnected -> "Manage connections"
                        else -> "Connect a device"
                    }, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Icon3D(Icon3DName.BLUETOOTH_LE, Modifier.size(44.dp))
                }
            }

            item(key = "watch_activity") {
                WatchActivity(readings)
            }

            if (!viewModel.canUseHealthConnect) {
                item { Text("Switch to Self for Health Connect. Use a separate BLE watch for this profile.") }
            } else item {
                MedZCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smartwatch_health_connect_card"),
                    containerColor = colors.bentoMint,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon3D(Icon3DName.HEALTH_CONNECT, Modifier.size(48.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Health Connect",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                    Text(
                                        text = "Wear OS, Galaxy, Pixel, Fitbit, Garmin",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                        }

                        val statusText = when (hcStatus.availability) {
                            HealthConnectAvailability.UNSUPPORTED_ANDROID_VERSION ->
                                "Health Connect requires Android 8.0 or newer. You can still use direct Bluetooth LE or manual logging."
                            HealthConnectAvailability.NOT_INSTALLED ->
                                "Install Health Connect from Google Play to sync heart rate and aggregated daily steps from your watch."
                            HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED ->
                                "Update Health Connect to continue syncing smartwatch data."
                            HealthConnectAvailability.AVAILABLE ->
                                if (hcStatus.hasAnyForegroundReadPermission) {
                                    "Connected. Daily steps are aggregated automatically to prevent phone + watch double counting."
                                } else {
                                    "Grant read-only access to Heart Rate and Steps (plus optional Background Sync)."
                                }
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkPrimary
                        )

                        if (hcStatus.availability == HealthConnectAvailability.AVAILABLE) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PermissionStatusPill(
                                    label = "Heart Rate",
                                    granted = hcStatus.hasHeartRatePermission,
                                    modifier = Modifier.weight(1f)
                                )
                                PermissionStatusPill(
                                    label = "Steps",
                                    granted = hcStatus.hasStepsPermission,
                                    modifier = Modifier.weight(1f)
                                )
                                PermissionStatusPill(
                                    label = "Background",
                                    granted = hcStatus.hasBackgroundPermission,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        when (hcStatus.availability) {
                            HealthConnectAvailability.NOT_INSTALLED,
                            HealthConnectAvailability.PROVIDER_UPDATE_REQUIRED -> {
                                GlassButton(
                                    onClick = {
                                        runCatching { context.startActivity(viewModel.getHealthConnectInstallIntent()) }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text(
                                        text = if (hcStatus.availability == HealthConnectAvailability.NOT_INSTALLED) {
                                            "Install Health Connect"
                                        } else "Update Health Connect",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            HealthConnectAvailability.AVAILABLE -> {
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    GlassButton(
                                        onClick = { showHealthConnectRationale = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("smartwatch_connect_hc_button")
                                    ) {
                                        Text(
                                            text = if (hcStatus.hasAnyForegroundReadPermission) "Update Access" else "Connect",
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    if (hcStatus.hasAnyForegroundReadPermission) {
                                        GlassButton(
                                            variant = Glass.Clear,
                                            onClick = {
                                                runCatching { context.startActivity(viewModel.getHealthConnectSettingsIntent()) }
                                            },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Settings", color = colors.inkPrimary)
                                        }
                                    }
                                }
                            }
                            HealthConnectAvailability.UNSUPPORTED_ANDROID_VERSION -> Unit
                        }
                    }
                }
            }

            // 5. Direct Bluetooth LE Card (Butter Yellow)
            item {
                MedZCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smartwatch_ble_card"),
                    containerColor = colors.bentoButter,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon3D(Icon3DName.BLUETOOTH_LE, Modifier.size(48.dp))
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Direct Bluetooth LE",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary
                                    )
                                    Text(
                                        text = when {
                                            bleState.isScanning -> "Scanning nearby devices"
                                            bleState.connectionStatus == BleConnectionStatus.STREAMING -> "Receiving live heart rate"
                                            isBleConnected -> "Connected · Waiting for heart rate"
                                            bleState.connectionStatus == BleConnectionStatus.CONNECTING -> "Connecting…"
                                            else -> bleState.scanSummary ?: "No watch connected"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary
                                    )
                                }
                            }
                        }

                        if (isBleConnected) {
                            Text("Battery · " + (ble.batteryPercent?.let { "$it%" } ?: "Not reported by device"))
                            ble.lastRrMs?.let { Text("R-R · $it ms") }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.65f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Info,
                                contentDescription = null,
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Wake your watch and keep it close. Enable heart rate broadcasting if available. Only devices advertising heart rate can connect directly.",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                        }

                        // Saved / Connected Watch Row
                        if (!settings.pairedBleAddress.isNullOrBlank()) {
                            val isActive = bleState.connectionStatus == BleConnectionStatus.CONNECTED ||
                                bleState.connectionStatus == BleConnectionStatus.STREAMING
                            val isConnecting = bleState.connectionStatus == BleConnectionStatus.CONNECTING

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color.White.copy(alpha = 0.85f))
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Watch,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = settings.pairedBleName ?: "Heart Rate Watch",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when {
                                            ble.watchBpm != null -> "Live: ${ble.watchBpm} bpm"
                                            isActive -> "Connected — waiting for BPM"
                                            isConnecting -> "Connecting..."
                                            else -> "Saved • Disconnected"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.inkSecondary
                                    )
                                }
                                GlassButton(
                                    variant = Glass.Clear,
                                    onClick = {
                                        if (isActive || isConnecting) {
                                            viewModel.disconnectBleWatch()
                                        } else if (!bleState.hasPermissions) {
                                            blePermissionLauncher.launch(BleHeartRateManager.requiredBlePermissions())
                                        } else {
                                            viewModel.reconnectSavedBleWatch()
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (isActive || isConnecting) "Disconnect" else "Connect",
                                        color = colors.inkPrimary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                RoundIconButton(
                                    icon = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Forget saved watch",
                                    onClick = { viewModel.forgetSavedBleWatch() },
                                    iconTint = colors.inkSecondary,
                                    size = 36.dp
                                )
                            }
                        }

                        // Scan / Enable BT action
                        if (!bleState.isHardwareSupported) {
                            Text(
                                text = "Bluetooth LE hardware is not available on this device.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        } else if (!bleState.isBluetoothEnabled && bleState.hasPermissions) {
                            GlassButton(
                                variant = Glass.Sky,
                                onClick = {
                                    runCatching {
                                        enableBluetoothLauncher.launch(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                            ) {
                                Text("Turn On Bluetooth", fontWeight = FontWeight.Bold)
                            }
                        } else {
                            GlassButton(
                                variant = Glass.Sky,
                                onClick = {
                                    when {
                                        bleState.isScanning -> viewModel.stopBleScan()
                                        !bleState.hasPermissions -> blePermissionLauncher.launch(BleHeartRateManager.requiredBlePermissions())
                                        else -> viewModel.startBleScan()
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("smartwatch_ble_scan_button")
                            ) {
                                if (bleState.isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        color = Glass.Sky.ink,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    val deadline = bleState.scanDeadlineMs
                                    val seconds by androidx.compose.runtime.produceState(0L, deadline) {
                                        do {
                                            value = (deadline - android.os.SystemClock.elapsedRealtime() + 999).coerceAtLeast(0L) / 1000
                                            kotlinx.coroutines.delay(1000)
                                        } while (value > 0)
                                    }
                                    Text("Stop scan · ${seconds}s", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.BluetoothSearching,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = when {
                                            !bleState.hasPermissions -> "Grant Bluetooth & Scan"
                                            bleState.scanSummary != null -> "Scan again"
                                            else -> "Scan for Watches"
                                        },
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (bleState.isScanning || bleState.scanSummary != null) {
                            val devices = bleState.discoveredDevices
                            val ready = devices.count { it.advertisesHeartRate }
                            Text("Nearby devices · ${devices.size}   /   Heart rate · $ready",
                                style = MaterialTheme.typography.labelLarge, color = colors.inkPrimary)
                            if (!bleState.isScanning && ready == 0) {
                                Text(if (devices.isEmpty()) "No devices found. Check Bluetooth and nearby device permissions, then scan again."
                                    else "No heart rate broadcast found. Check your watch app for Health Connect sharing, then sync in Med-Z.",
                                    style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary)
                            }
                            devices.forEach { watch ->
                                val action = if (watch.advertisesHeartRate) Modifier.glassClick(Glass.Clear) {
                                    viewModel.connectBleWatch(watch.address, watch.name.ifBlank { "Heart rate sensor" })
                                } else Modifier
                                Row(Modifier.fillMaxWidth().then(action).heightIn(min = 48.dp).padding(8.dp),
                                    verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text(watch.name.ifBlank { "Unnamed device" }, maxLines = 2, overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                        Text(if (watch.advertisesHeartRate) "Heart rate · ${watch.rssi} dBm" else "Heart rate not advertised",
                                            style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                                    }
                                    if (watch.advertisesHeartRate) Text("Connect", color = colors.accent,
                                        style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }

            if (viewModel.canUseHealthConnect) item {
                MedZCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.cardSurface,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Sync Schedule",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Auto-Sync in Background",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = if (hcStatus.hasBackgroundPermission) {
                                        "Runs periodically with WorkManager"
                                    } else {
                                        "Needs Background Read permission in Health Connect"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            Switch(
                                checked = settings.watchAutoSyncEnabled,
                                onCheckedChange = { viewModel.setAutoBackgroundSync(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
                                modifier = Modifier.testTag("smartwatch_auto_sync_switch")
                            )
                        }

                        if (settings.watchAutoSyncEnabled) {
                            val options = listOf("15m", "30m", "1h", "4h")
                            val minutes = listOf(15, 30, 60, 240)
                            val selectedIdx = minutes.indexOf(settings.watchSyncIntervalMinutes).takeIf { it >= 0 } ?: 1
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Sync Frequency",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.inkSecondary
                                )
                                MedZSegmentedControl(
                                    options = options,
                                    selectedIndex = selectedIdx,
                                    onSelect = { idx -> viewModel.setSyncIntervalMinutes(minutes[idx]) }
                                )
                            }
                        }

                        HorizontalDivider(color = colors.divider)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sync When Opening App",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = "Refresh heart rate & steps on return (5 min cooldown)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            Switch(
                                checked = settings.watchSyncOnOpenEnabled,
                                onCheckedChange = { viewModel.setSyncOnOpen(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }

                        HorizontalDivider(color = colors.divider)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Last synced",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                            Text(
                                text = lastSyncLabel,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.inkPrimary
                            )
                        }

                        if (settings.watchLastSyncMs > 0L) {
                            Text(
                                text = "Last pull: ${settings.watchLastHrCount} HR readings" +
                                    (steps?.let { " • $it steps today" } ?: ""),
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkMuted
                            )
                        }
                        Text(
                            text = "Priority rule: Med Z always displays the newest reading across all sources with a source badge.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.inkMuted
                        )
                    }
                }
            }

            // 7. Individual Metric Sync Toggles
            item {
                MedZCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("smartwatch_metric_toggles_card"),
                    containerColor = colors.cardSurface,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Metric Sync Permissions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Text(
                            text = "Choose which watch metrics Med Z is allowed to sync and display.",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary
                        )
                        MetricToggleRow(
                            title = "Heart Rate",
                            subtitle = "Health Connect & BLE GATT 0x180D",
                            checked = settings.watchSyncHeartRate,
                            onCheckedChange = { viewModel.setMetricSyncHeartRate(it) },
                            testTag = "toggle_metric_hr"
                        )
                        HorizontalDivider(color = colors.divider)
                        MetricToggleRow(
                            title = "HRV",
                            subtitle = "Heart rate variability trends (when supported)",
                            checked = settings.watchSyncHrv,
                            onCheckedChange = { viewModel.setMetricSyncHrv(it) },
                            testTag = "toggle_metric_hrv"
                        )
                        HorizontalDivider(color = colors.divider)
                        MetricToggleRow(
                            title = "Steps",
                            subtitle = "Aggregated daily steps via Health Connect",
                            checked = settings.watchSyncSteps,
                            onCheckedChange = { viewModel.setMetricSyncSteps(it) },
                            testTag = "toggle_metric_steps"
                        )
                        HorizontalDivider(color = colors.divider)
                        MetricToggleRow(
                            title = "Sleep",
                            subtitle = "Nightly sleep duration when synced",
                            checked = settings.watchSyncSleep,
                            onCheckedChange = { viewModel.setMetricSyncSleep(it) },
                            testTag = "toggle_metric_sleep"
                        )
                        HorizontalDivider(color = colors.divider)
                        MetricToggleRow(
                            title = "SpO2 / ECG",
                            subtitle = "Oxygen saturation & rhythm readings (if available)",
                            checked = settings.watchSyncSpO2Ecg,
                            onCheckedChange = { viewModel.setMetricSyncSpO2Ecg(it) },
                            testTag = "toggle_metric_spo2_ecg"
                        )
                    }
                }
            }

            // 9. Consumer Sensor Wellness Disclaimer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.iconButtonBg)
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Wellness disclaimer",
                        tint = colors.inkMuted,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Consumer smartwatch sensors are for general wellness tracking only and are not intended for clinical diagnosis, treatment, or medical decision-making.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                }
            }
        }
    }

    if (showHealthConnectRationale) {
        AlertDialog(
            onDismissRequest = { showHealthConnectRationale = false },
            title = { Text("Connect Health Connect") },
            text = {
                Text(
                    "Med Z requests read-only access to Heart Rate and aggregated Steps so your watch vitals stay current on Home and Health. Optional Background Sync keeps data updated when the app is closed. Data stays inside your private account and is never sold or shared."
                )
            },
            confirmButton = {
                GlassButton(
                    variant = Glass.Clear,
                    onClick = {
                        showHealthConnectRationale = false
                        val perms = viewModel.getRequestedHealthConnectPermissions()
                        if (healthConnectLauncher != null && perms.isNotEmpty()) {
                            healthConnectLauncher.launch(perms)
                        }
                    }
                ) {
                    Text("Continue", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                GlassButton(variant = Glass.Clear, onClick = { showHealthConnectRationale = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun PermissionStatusPill(
    label: String,
    granted: Boolean,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val bg = if (granted) {
        colors.statusGood.copy(alpha = 0.16f)
    } else {
        Color.White.copy(alpha = 0.7f)
    }
    val fg = if (granted) colors.statusGood else colors.inkSecondary

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(MedZRadii.chip))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (granted) "✓ $label" else label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun MetricToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    val colors = MedZTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedTrackColor = colors.accent),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun WatchStat(label: String, value: String, source: String?) {
    val colors = MedZTheme.colors
    Column(Modifier.fillMaxWidth().background(colors.cardNeutral, RoundedCornerShape(MedZRadii.tile)).padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
        Text(value, style = MaterialTheme.typography.titleLarge, color = colors.inkPrimary, fontWeight = FontWeight.Bold)
        source?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary) }
    }
}

@Composable
internal fun WatchActivity(readings: List<com.example.data.model.HealthMetric>) {
    val colors = MedZTheme.colors
    var days by rememberSaveable { mutableStateOf(7) }
    val today = watchClock("yyyy-MM-dd")
    val series = remember(readings, days, today) {
        VitalsTrendSeriesBuilder.buildDailySeries(readings, emptyList(), days, TrendMetricType.HEART_RATE)
    }
    val peak = series.mapNotNull { it.value }.maxOrNull()
    MedZCard(Modifier.fillMaxWidth().testTag("watch_activity"), containerColor = colors.cardNeutral) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Daily heart rate", style = MaterialTheme.typography.titleMedium,
                color = colors.inkPrimary, fontWeight = FontWeight.Bold)
            Row(Modifier.fillMaxWidth().selectableGroup().background(colors.iconButtonBg, CircleShape)) {
                for (range in listOf(7, 30)) {
                    val selected = days == range
                    Box(Modifier.weight(1f).clip(CircleShape)
                        .background(if (selected) colors.inkPrimary else Color.Transparent)
                        .selectable(selected, role = Role.Tab, onClick = { days = range })
                        .heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                        Text("$range days", style = MaterialTheme.typography.labelLarge,
                            color = if (selected) colors.cardNeutral else colors.inkPrimary)
                    }
                }
            }
            if (peak == null) {
                Text("No saved watch readings in the last $days days.", style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkSecondary)
            } else {
                Text("Daily averages · bpm", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                Row(Modifier.fillMaxWidth().height(108.dp), verticalAlignment = Alignment.Bottom) {
                    for (point in series) {
                        val value = point.value
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (days == 7 && value != null) Text(value.roundToInt().toString(),
                                style = MaterialTheme.typography.labelSmall, color = colors.inkPrimary)
                            Box(Modifier.fillMaxWidth(if (days == 7) .4f else .6f)
                                .height(if (value == null) 2.dp else 78.dp * (value / peak))
                                .background(if (value == null) colors.divider else colors.accent, CircleShape)
                                .semantics { contentDescription = point.dateKey + (value?.let { ", ${it.roundToInt()} bpm" } ?: ", no reading") })
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    for ((i, point) in series.withIndex()) {
                        if (days == 7 || i == 0 || i == days - 1)
                            Text(if (days == 7) point.shortLabel else point.dateKey,
                                style = MaterialTheme.typography.labelSmall, color = colors.inkSecondary)
                    }
                }
            }
        }
    }
}
