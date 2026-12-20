package com.example.ui.screens.profile

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.outlined.Bloodtype
import androidx.compose.material.icons.outlined.ContactEmergency
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.MedZBrandLogo
import com.example.ui.components.MedZCard
import com.example.ui.components.MedZSegmentedControl
import com.example.ui.components.RoundIconButton
import com.example.ui.components.UserAvatar
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.viewmodel.ProfileViewModel
import com.example.util.AppPreferences
import com.example.util.GlucoseUnit
import com.example.util.WeightUnit
import com.example.util.getAppCheckDebugToken

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    appPreferences: AppPreferences,
    visualTheme: MedZVisualTheme,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onScreenshotProtectionChanged: (Boolean) -> Unit,
    onCallEmergency: (String) -> Unit,
    onOpenEcgRecording: () -> Unit,
    onOpenSmartwatch: () -> Unit = {},
    onOpenEmergencyId: () -> Unit = {},
    isViewingDependent: Boolean = false,
    onSwitchBackToSelf: () -> Unit = {},
    watchStatusSummary: String = "Connect watch",
    onSignOutComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.sharedState.collectAsState()
    val controls by viewModel.controls.collectAsState()
    val settings by appPreferences.state.collectAsState()
    val colors = MedZTheme.colors
    val context = LocalContext.current
    val notifPrefs = remember { context.getSharedPreferences("medz_notification_prefs", Context.MODE_PRIVATE) }

    var medRemindersEnabled by remember {
        mutableStateOf(runCatching { notifPrefs.getBoolean("med_reminders", true) }.getOrDefault(true))
    }
    var vitalsRemindersEnabled by remember {
        mutableStateOf(runCatching { notifPrefs.getBoolean("vitals_reminders", true) }.getOrDefault(true))
    }
    var showEditSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var deleteConfirmInput by remember { mutableStateOf("") }
    var showPinDialog by remember { mutableStateOf(false) }
    var newPinText by remember { mutableStateOf("") }
    var showPrivacySheet by remember { mutableStateOf(false) }

    val profile = state.userProfile

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .testTag("profile_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 120.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Profile",
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    RoundIconButton(
                        icon = Icons.Outlined.Edit,
                        contentDescription = "Edit medical profile",
                        onClick = { showEditSheet = true },
                        modifier = Modifier.testTag("profile_edit_button")
                    )
                }
            }

            val err = controls.actionError ?: state.errorMessage
            if (err != null) {
                item {
                    ErrorRetryCard(
                        message = err,
                        onRetry = {
                            viewModel.clearStatus()
                            viewModel.refresh()
                        }
                    )
                }
            }

            // 2. Identity Hero Card
            item {
                MedZCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.cardSurface,
                    cornerRadius = MedZRadii.card
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UserAvatar(
                            photoUrl = state.authPhotoUrl,
                            displayName = state.fullDisplayName,
                            size = 64.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.fullDisplayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            val email = profile?.email ?: state.authEmail
                            if (!email.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            if (!profile?.phoneNumber.isNullOrBlank()) {
                                Text(
                                    text = profile?.phoneNumber.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                        }
                    }
                }
            }

            // 3. Heart Measurement Feature Shortcut (Pulse Timer)
            item {
                MedZCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_ecg_card"),
                    containerColor = colors.bentoSky,
                    cornerRadius = MedZRadii.card,
                    onClick = onOpenEcgRecording
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FavoriteBorder,
                                contentDescription = "Pulse Timer",
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pulse Cadence Timer",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "30-second manual tap counter • Not a medical device",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Launch Pulse Timer",
                            tint = colors.inkPrimary
                        )
                    }
                }
            }

            // 3b. Smartwatch & Wearables Sync Shortcut
            item {
                MedZCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_smartwatch_card"),
                    containerColor = colors.bentoMint,
                    cornerRadius = MedZRadii.card,
                    onClick = onOpenSmartwatch
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Watch,
                                contentDescription = "Smartwatch and sync",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Smartwatch & Sync",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "$watchStatusSummary • Health Connect & BLE",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Smartwatch settings",
                            tint = colors.inkPrimary
                        )
                    }
                }
            }

            // 3c. Offline Emergency Medical ID & QR Card Shortcut
            item {
                MedZCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_emergency_id_card"),
                    containerColor = colors.danger.copy(alpha = 0.12f),
                    cornerRadius = MedZRadii.card,
                    onClick = onOpenEmergencyId
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LocalHospital,
                                contentDescription = "Emergency Medical ID",
                                tint = colors.danger,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Emergency Medical ID & QR",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "Saved for offline access • Shareable wallet card",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Emergency Medical ID",
                            tint = colors.danger
                        )
                    }
                }
            }

            // 4. Appearance & Units
            item {
                SectionLabel("Appearance & Units")
                Spacer(modifier = Modifier.height(8.dp))
                MedZCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.cardSurface,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Theme Accent",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkSecondary
                            )
                            MedZSegmentedControl(
                                options = listOf("Minimal Orange", "Pastel"),
                                selectedIndex = if (visualTheme == MedZVisualTheme.MINIMAL_ORANGE) 0 else 1,
                                onSelect = { idx ->
                                    onSelectVisualTheme(
                                        if (idx == 0) MedZVisualTheme.MINIMAL_ORANGE else MedZVisualTheme.PASTEL
                                    )
                                }
                            )
                        }
                        HorizontalDivider(color = colors.divider)
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Weight", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                                MedZSegmentedControl(
                                    options = listOf("kg", "lb"),
                                    selectedIndex = if (settings.weightUnit == WeightUnit.KG) 0 else 1,
                                    onSelect = { idx ->
                                        appPreferences.setWeightUnit(if (idx == 0) WeightUnit.KG else WeightUnit.LB)
                                    }
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Glucose", style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                                MedZSegmentedControl(
                                    options = listOf("mg/dL", "mmol/L"),
                                    selectedIndex = if (settings.glucoseUnit == GlucoseUnit.MG_DL) 0 else 1,
                                    onSelect = { idx ->
                                        appPreferences.setGlucoseUnit(if (idx == 0) GlucoseUnit.MG_DL else GlucoseUnit.MMOL_L)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 5. Medical ID Grouped Card
            item {
                SectionLabel("Medical ID")
                Spacer(modifier = Modifier.height(8.dp))
                MedZCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.cardSurface,
                    cornerRadius = MedZRadii.card,
                    onClick = { showEditSheet = true }
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        GroupedProfileRow(
                            icon = Icons.Outlined.Bloodtype,
                            label = "Blood Group",
                            value = profile?.bloodGroup?.takeIf { it.isNotBlank() } ?: "Not set"
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))
                        GroupedProfileRow(
                            icon = Icons.Outlined.HealthAndSafety,
                            label = "Age & Gender",
                            value = listOfNotNull(
                                profile?.age?.let { "$it yrs" },
                                profile?.gender?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank { "Not set" }
                        )
                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))
                        GroupedProfileRow(
                            icon = Icons.Outlined.HealthAndSafety,
                            label = "Allergies",
                            value = profile?.allergies?.takeIf { it.isNotBlank() } ?: "Not set"
                        )
                    }
                }
            }

            // 6. Emergency Contact (1-Tap Dial & Share Emergency Info)
            item {
                SectionLabel("Emergency Contact")
                Spacer(modifier = Modifier.height(8.dp))
                val emergency = profile?.emergencyContact?.takeIf { it.isNotBlank() }
                if (emergency == null) {
                    EmptyStateCard(
                        title = "No emergency contact set",
                        subtitle = "Add a trusted family member or clinician number for 1-tap calling.",
                        actionLabel = "Add Contact",
                        onActionClick = { showEditSheet = true },
                        showIllustration = false
                    )
                } else {
                    val dialNumber = emergency.filter { it.isDigit() || it == '+' }.takeIf { it.count(Char::isDigit) >= 7 }
                    val buttonBg = Color.White
                    MedZCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.bentoButter,
                        cornerRadius = MedZRadii.card,
                        onClick = { showEditSheet = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContactEmergency,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Primary Contact",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                                Text(
                                    text = emergency,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                            }
                            if (dialNumber != null) {
                                RoundIconButton(
                                    icon = Icons.Outlined.Phone,
                                    contentDescription = "Call emergency contact",
                                    onClick = { onCallEmergency(dialNumber) },
                                    containerColor = buttonBg,
                                    size = 40.dp
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            RoundIconButton(
                                icon = Icons.Outlined.Share,
                                contentDescription = "Share emergency card",
                                onClick = {
                                    val cardText = buildString {
                                        appendLine("Med Z Emergency Medical ID")
                                        appendLine("Name: ${state.fullDisplayName}")
                                        appendLine("Blood Group: ${profile.bloodGroup ?: "Not set"}")
                                        appendLine("Allergies: ${profile.allergies ?: "None recorded"}")
                                        appendLine("Emergency Contact: $emergency")
                                    }
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Emergency Medical ID")
                                        putExtra(Intent.EXTRA_TEXT, cardText)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(send, "Share Emergency Info")) }
                                },
                                containerColor = buttonBg,
                                size = 40.dp
                            )
                        }
                    }
                }
            }

            // 7. Privacy, Security & Data Controls
            item {
                SectionLabel("Privacy, Security & Data")
                Spacer(modifier = Modifier.height(8.dp))
                MedZCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.cardSurface,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        // 4-Digit PIN App Lock
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (settings.hasAppPin) {
                                        appPreferences.clearAppPin()
                                    } else {
                                        newPinText = ""
                                        showPinDialog = true
                                    }
                                }
                                .padding(horizontal = 18.dp, vertical = 12.dp)
                                .testTag("profile_pin_lock_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Lock, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("4-Digit PIN App Lock", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                Text(
                                    text = if (settings.hasAppPin) "Enabled — tap to remove PIN" else "Protect records with a local PIN",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            Switch(
                                checked = settings.hasAppPin,
                                onCheckedChange = { enable ->
                                    if (enable) {
                                        newPinText = ""
                                        showPinDialog = true
                                    } else {
                                        appPreferences.clearAppPin()
                                    }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))

                        // Screenshot Protection (FLAG_SECURE)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                                .testTag("profile_screenshot_protection_row"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.ScreenLockPortrait, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Screenshot Protection", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                Text("Block screen capture & app switcher preview", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                            Switch(
                                checked = settings.screenshotProtection,
                                onCheckedChange = { enabled ->
                                    appPreferences.setScreenshotProtection(enabled)
                                    onScreenshotProtectionChanged(enabled)
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))

                        // Opt-In Share Vitals with AI
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Security, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Share Vitals with Ask Med Z", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                Text("Opt-in to include latest vitals & allergies in AI chat", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                            Switch(
                                checked = settings.aiShareHealthContext,
                                onCheckedChange = { appPreferences.setAiShareHealthContext(it) },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))

                        // Reminders toggles
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Notifications, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Medication & Vitals Reminders", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                Text("Keep schedules and weekly trends current", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                            Switch(
                                checked = medRemindersEnabled && vitalsRemindersEnabled,
                                onCheckedChange = {
                                    medRemindersEnabled = it
                                    vitalsRemindersEnabled = it
                                    notifPrefs.edit()
                                        .putBoolean("med_reminders", it)
                                        .putBoolean("vitals_reminders", it)
                                        .apply()
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))

                        // Export All Health Data (JSON)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    val json = viewModel.buildExportJson()
                                    val exportIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/json"
                                        putExtra(Intent.EXTRA_SUBJECT, "Med Z Health Data Export")
                                        putExtra(Intent.EXTRA_TEXT, json)
                                    }
                                    runCatching { context.startActivity(Intent.createChooser(exportIntent, "Export Health Data (JSON)")) }
                                }
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .testTag("profile_export_data_button"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Export Health Data (JSON)", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                Text("Download or share a portable copy of your records", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.inkMuted)
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))

                        // Privacy Policy & Medical Disclaimer
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showPrivacySheet = true }
                                .padding(horizontal = 18.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Outlined.Policy, contentDescription = null, tint = colors.inkPrimary, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Privacy Policy & Medical Disclaimer", style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary)
                                Text("How your health records are protected", style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.inkMuted)
                        }

                        // Debug-only App Check Token Copy Row (preserved for Firebase Console registration)
                        if (BuildConfig.DEBUG) {
                            val debugToken = remember { getAppCheckDebugToken(context) }
                            var copiedToken by remember { mutableStateOf(false) }
                            if (!debugToken.isNullOrBlank()) {
                                HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                            cm?.setPrimaryClip(ClipData.newPlainText("App Check Debug Token", debugToken))
                                            copiedToken = true
                                        }
                                        .padding(horizontal = 18.dp, vertical = 14.dp)
                                        .testTag("copy_app_check_debug_token"),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = if (copiedToken) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                                        contentDescription = "Copy App Check Debug Token",
                                        tint = colors.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(14.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (copiedToken) "Debug Token Copied" else "App Check Debug Token (Tap to Copy)",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = debugToken,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 8. Sign Out & Play-Compliant Delete Account
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    MedZCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sign_out_button"),
                        containerColor = colors.cardSurface,
                        cornerRadius = MedZRadii.card,
                        onClick = { showSignOutDialog = true }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.Logout,
                                contentDescription = "Sign Out",
                                tint = colors.danger,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Sign Out",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.danger
                            )
                        }
                    }

                    if (!isViewingDependent) {
                        MedZCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("delete_account_button"),
                            containerColor = colors.danger.copy(alpha = 0.08f),
                            cornerRadius = MedZRadii.card,
                            onClick = {
                                deleteConfirmInput = ""
                                showDeleteAccountDialog = true
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                if (controls.isDeletingAccount) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.danger, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteForever,
                                        contentDescription = "Delete Account & All Data",
                                        tint = colors.danger,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Delete Account & All Data",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.danger
                                )
                            }
                        }
                    } else {
                        MedZCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_return_to_self_button"),
                            containerColor = colors.bentoMint,
                            cornerRadius = MedZRadii.card,
                            onClick = onSwitchBackToSelf
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "Switch Back to Self Profile",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MedZBrandLogo(
                        size = 28.dp,
                        cornerRadius = 8.dp,
                        modifier = Modifier.testTag("profile_brand_logo")
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Med Z • Personal Health Companion",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.inkMuted
                    )
                }
            }
        }
    }

    if (showEditSheet) {
        EditProfileBottomSheet(
            profile = profile,
            isSaving = controls.isSaving,
            onDismiss = { showEditSheet = false },
            onSave = { name, phone, age, gender, bloodGroup, allergies, emergency ->
                viewModel.updateProfile(
                    fullName = name,
                    phone = phone,
                    age = age,
                    gender = gender,
                    bloodGroup = bloodGroup,
                    allergies = allergies,
                    emergencyContact = emergency,
                    onSuccess = { showEditSheet = false }
                )
            }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit App PIN") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("You'll be asked for this PIN each time you launch Med Z.")
                    OutlinedTextField(
                        value = newPinText,
                        onValueChange = { newPinText = it.filter(Char::isDigit).take(4) },
                        label = { Text("4-Digit PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = newPinText.length == 4,
                    onClick = {
                        appPreferences.setAppPin(newPinText)
                        showPinDialog = false
                    }
                ) {
                    Text("Save PIN", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showPrivacySheet) {
        ModalBottomSheet(
            onDismissRequest = { showPrivacySheet = false },
            containerColor = colors.cardSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 12.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Privacy Policy & Medical Disclaimer", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = colors.inkPrimary)
                Text(
                    text = "• Private Cloud Vault: Your profile, vitals, prescriptions, appointments, and records are scoped exclusively to your signed-in Google UID with server-side Firestore owner rules.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                Text(
                    text = "• AI Privacy: Health context is NEVER sent to Ask Med Z unless you explicitly enable 'Share Vitals with Ask Med Z'.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                Text(
                    text = "• Medical Disclaimer: Med Z is an informational wellness organizer—not a medical device, diagnostic tool, or substitute for licensed clinical care. Always call 112/108 in an emergency.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
                Text(
                    text = "• Data Control: You can export all your records in JSON or permanently delete your account and all cloud data at any time from Profile.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
        }
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text("Sign out of Med Z?") },
            text = { Text("Your health records and vitals remain safely synced to your Google account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutDialog = false
                        viewModel.signOut(onSignOutComplete)
                    }
                ) {
                    Text("Sign Out", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            title = { Text("Delete Account & All Data?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("This permanently erases your Medical ID, vitals, prescriptions, appointments, clinical documents, and chat history. Type DELETE to confirm.")
                    OutlinedTextField(
                        value = deleteConfirmInput,
                        onValueChange = { deleteConfirmInput = it },
                        placeholder = { Text("Type DELETE") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = deleteConfirmInput.trim().equals("DELETE", ignoreCase = true) && !controls.isDeletingAccount,
                    onClick = {
                        showDeleteAccountDialog = false
                        viewModel.deleteAccountAndAllData(onSignOutComplete)
                    }
                ) {
                    Text("Delete Permanently", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MedZTheme.colors.inkPrimary
    )
}

@Composable
private fun GroupedProfileRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    val colors = MedZTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.inkPrimary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.inkPrimary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditProfileBottomSheet(
    profile: UserProfile?,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, Int?, String, String, String, String) -> Unit
) {
    val colors = MedZTheme.colors
    var fullName by remember(profile?.fullName) { mutableStateOf(profile?.fullName ?: "") }
    var phone by remember(profile?.phoneNumber) { mutableStateOf(profile?.phoneNumber ?: "") }
    var ageText by remember(profile?.age) { mutableStateOf(profile?.age?.toString() ?: "") }
    var gender by remember(profile?.gender) { mutableStateOf(profile?.gender ?: "") }
    var bloodGroup by remember(profile?.bloodGroup) { mutableStateOf(profile?.bloodGroup ?: "") }
    var allergies by remember(profile?.allergies) { mutableStateOf(profile?.allergies ?: "") }
    var emergencyContact by remember(profile?.emergencyContact) { mutableStateOf(profile?.emergencyContact ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Edit Medical ID",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it },
                label = { Text("Phone Number") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = ageText,
                    onValueChange = { ageText = it.filter(Char::isDigit) },
                    label = { Text("Age") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = bloodGroup,
                    onValueChange = { bloodGroup = it },
                    label = { Text("Blood Group") },
                    placeholder = { Text("e.g. O+") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = gender,
                onValueChange = { gender = it },
                label = { Text("Gender") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = allergies,
                onValueChange = { allergies = it },
                label = { Text("Known Allergies") },
                placeholder = { Text("e.g., Penicillin, Peanuts") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = emergencyContact,
                onValueChange = { emergencyContact = it },
                label = { Text("Emergency Contact") },
                placeholder = { Text("Name & phone number") },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(4.dp))

            Button(
                onClick = {
                    onSave(
                        fullName,
                        phone,
                        ageText.toIntOrNull()?.coerceIn(1, 130),
                        gender,
                        bloodGroup,
                        allergies,
                        emergencyContact
                    )
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(MedZRadii.chip),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tabActiveBg,
                    contentColor = colors.tabActiveIcon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = colors.tabActiveIcon, strokeWidth = 2.dp)
                } else {
                    Text("Save Changes", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
