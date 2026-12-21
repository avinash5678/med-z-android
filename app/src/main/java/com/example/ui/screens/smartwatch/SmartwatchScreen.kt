package com.example.ui.screens.smartwatch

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
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Sync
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
import androidx.compose.runtime.key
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
import com.example.ui.components.SourceBadge
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.SmartwatchViewModel
import com.example.util.ClinicalEvaluator
import com.example.wearables.BleConnectionStatus
import com.example.wearables.BleHeartRateManager
import com.example.wearables.HealthConnectAvailability
import kotlinx.coroutines.launch

@Composable
fun SmartwatchScreen(
    viewModel: SmartwatchViewModel,
    sharedHealthState: SharedHealthState,
    onBack: () -> Unit,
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
    val list = rememberLazyListState()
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
    val latestHrMetric = sharedHealthState.latestHeartRateMetric
    val steps = if (hcStatus.hasStepsPermission && settings.watchSyncSteps) todaySteps(sharedHealthState.metrics) else null
    val lastSyncLabel = remember(settings.watchLastSyncMs) {
        if (settings.watchLastSyncMs > 0L) ClinicalEvaluator.relativeTimeLabel(settings.watchLastSyncMs) else "Never synced"
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Go back",
                onClick = onBack,
                modifier = Modifier.testTag("smartwatch_back_button")
            )
            Text(
                text = "Wearables",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            if (uiState.isSyncing) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.iconButtonBg),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = colors.accent,
                        strokeWidth = 2.dp
                    )
                }
            } else {
                RoundIconButton(
                    icon = Icons.Outlined.Refresh,
                    contentDescription = "Sync smartwatch now",
                    onClick = { viewModel.syncNow() },
                    variant = Glass.Primary,
                    modifier = Modifier.testTag("smartwatch_sync_top_button")
                )
            }
        }
        LazyColumn(
            state = list,
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .testTag("smartwatch_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 116.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            // 2. Editorial Headline
            item {
                Column {
                    Text(
                        text = "Tracking your heart",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Manage heart rate and daily steps from Health Connect or a Bluetooth LE watch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            }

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
                val liveBpm = ble.watchBpm
                val source = if (liveBpm != null) "BLE Live" else latestHrMetric?.let { "Last · " + it.shortSourceLabel }
                val bpm = liveBpm ?: latestHrMetric?.heartRate
                Row(Modifier.fillMaxWidth().testTag("smartwatch_hero_card"),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MedZCard(Modifier.weight(0.36f), containerColor = colors.bentoMint) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 190.dp).padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceEvenly) {
                            Icon3D(Icon3DName.BLUETOOTH_LE, Modifier.size(34.dp))
                            Text(if (isAnyRealConnected) "Connected" else "Offline",
                                style = MaterialTheme.typography.titleSmall)
                            Column(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(MedZRadii.tile))
                                .padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                for ((label, linked) in listOf("Health" to hcStatus.hasAnyForegroundReadPermission, "BLE" to isBleConnected)) {
                                    Text(label, style = MaterialTheme.typography.labelSmall)
                                    Box(Modifier.fillMaxWidth().height(6.dp).background(
                                        if (linked) colors.statusGood else colors.divider, CircleShape))
                                }
                            }
                        }
                    }
                    MedZCard(Modifier.weight(0.64f), containerColor = colors.cardNeutral) {
                        Column(Modifier.fillMaxWidth().heightIn(min = 190.dp).padding(16.dp),
                            verticalArrangement = Arrangement.SpaceBetween) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                WatchThumbnail(watch, ble, steps)
                                Spacer(Modifier.width(6.dp))
                                Text(bleState.connectedDeviceName ?: if (hcStatus.hasAnyForegroundReadPermission)
                                    "Health Connect" else settings.pairedBleName ?: "No device",
                                    style = MaterialTheme.typography.titleSmall)
                            }
                            Text("Heart rate", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(bpm?.toString() ?: "—", style = MaterialTheme.typography.displayMedium)
                                Text(" bpm", style = MaterialTheme.typography.bodySmall)
                            }
                            if (source != null) SourceBadge(label = source)
                            Text("Steps today · " + (steps ?: "—"),
                                style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            item(key = "customize") {
                MedZCard(Modifier.fillMaxWidth(), containerColor = colors.bentoSky) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        key(viewModel) { WatchModel(watch, ble, isAnyRealConnected, steps) }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Customize your device", style = MaterialTheme.typography.headlineSmall)
                            if (viewModel.canUseHealthConnect) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                RoundIconButton(Icons.Outlined.Sync, "Sync now", {
                                    if (!uiState.isSyncing) viewModel.syncNow()
                                })
                                RoundIconButton(Icons.Outlined.Settings, "Sync schedule", {
                                    scope.launch {
                                        val index = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == "customize" }
                                        // The connect button and both source cards precede the schedule.
                                        if (index != null) list.animateScrollToItem(index.index + 4)
                                    }
                                })
                            }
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
                            if (index != null) list.animateScrollToItem(index.index + 1)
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
                        else -> "Connect   ›››"
                    }, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.weight(1f))
                    Icon3D(Icon3DName.BLUETOOTH_LE, Modifier.size(44.dp))
                }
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
                                        text = if (bleState.isScanning) "Scanning…" else "Live Heart Rate Profile (0x180D)",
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
                                text = "BLE can report heart rate, R-R intervals and battery. Phone health data syncs only to Self.",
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
                                    Text("Scanning... (Tap to stop)", fontWeight = FontWeight.Bold)
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.BluetoothSearching,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (bleState.hasPermissions) "Scan for Watches" else "Grant Bluetooth & Scan",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Discovered BLE Watches
                        if (bleState.discoveredDevices.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Nearby Heart-Rate Devices",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.inkSecondary
                                )
                                bleState.discoveredDevices.forEach { watch ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .glassClick(Glass.Clear) { viewModel.connectBleWatch(watch.address, watch.name) }
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.FavoriteBorder,
                                                contentDescription = null,
                                                tint = colors.accent,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column {
                                                Text(
                                                    text = watch.name,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = colors.inkPrimary
                                                )
                                                Text(
                                                    text = "Signal ${watch.rssi} dBm",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkSecondary
                                                )
                                            }
                                        }
                                        Text(
                                            text = "Pair",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = colors.accent
                                        )
                                    }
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
                    "Med Z requests read-only access to Heart Rate and aggregated Steps so your watch vitals stay current on Home, Health, and Records. Optional Background Sync keeps data updated when the app is closed. Data stays inside your private account and is never sold or shared."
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
