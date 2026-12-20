package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Biotech
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.util.FamilyProfile
import com.example.util.FamilyProfilesState
import com.example.util.FamilyRelationships

@Composable
fun ProfileSwitcherChip(
    activeProfile: FamilyProfile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val isDependent = !activeProfile.isDefault

    Row(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(MedZRadii.chip))
            .background(if (isDependent) colors.accent.copy(alpha = 0.16f) else colors.cardSurface)
            .border(
                width = 1.dp,
                color = if (isDependent) colors.accent else colors.divider,
                shape = RoundedCornerShape(MedZRadii.chip)
            )
            .clickable(onClick = onClick)
            .padding(start = 5.dp, end = 10.dp, top = 5.dp, bottom = 5.dp)
            .testTag("top_profile_switcher_pill"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (isDependent) colors.accent else colors.tabActiveBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = activeProfile.initials,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDependent) Color.White else colors.tabActiveIcon
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = activeProfile.pillDisplayName,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = colors.inkPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.width(2.dp))
        Icon(
            imageVector = Icons.Rounded.KeyboardArrowDown,
            contentDescription = "Switch family profile or open menu",
            tint = colors.inkSecondary,
            modifier = Modifier.size(16.dp)
        )
    }
}

@Composable
fun DependentViewingBanner(
    activeProfile: FamilyProfile,
    onSwitchBackToSelf: () -> Unit,
    onOpenSwitcher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(colors.accent.copy(alpha = 0.14f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("dependent_viewing_banner"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onOpenSwitcher)
        ) {
            Icon(
                imageVector = Icons.Outlined.Person,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Viewing: ${activeProfile.bannerDisplayName}'s Health (${activeProfile.relationship})",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "Back to Self",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.accent,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(MedZRadii.chip))
                .background(colors.cardSurface)
                .clickable(onClick = onSwitchBackToSelf)
                .padding(horizontal = 10.dp, vertical = 6.dp)
                .testTag("dependent_banner_switch_self")
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionBottomSheet(
    activeProfileName: String,
    onDismiss: () -> Unit,
    onScanRx: () -> Unit,
    onAnalyzeLabReport: () -> Unit,
    onLogVital: () -> Unit,
    onLogSymptom: () -> Unit,
    onOpenEmergencyId: () -> Unit
) {
    val colors = MedZTheme.colors
    var showLogChooser by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Quick Actions",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Text(
                text = "Adding to $activeProfileName's profile",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )

            QuickActionTile(
                icon = Icons.Outlined.DocumentScanner,
                title = "Scan Rx",
                subtitle = "Prescription camera OCR & daily schedule",
                containerColor = colors.bentoMint,
                tint = colors.inkPrimary,
                testTag = "quick_action_scan_rx",
                onClick = {
                    onDismiss()
                    onScanRx()
                }
            )
            QuickActionTile(
                icon = Icons.Outlined.Biotech,
                title = "Analyze Lab Report",
                subtitle = "Upload report & extract key biomarkers in Vault",
                containerColor = colors.bentoSky,
                tint = colors.inkPrimary,
                testTag = "quick_action_analyze_lab",
                onClick = {
                    onDismiss()
                    onAnalyzeLabReport()
                }
            )
            QuickActionTile(
                icon = Icons.Outlined.MonitorHeart,
                title = "Log Vital / Symptom",
                subtitle = if (showLogChooser) "Choose what to log below" else "Record blood pressure, HR, sleep, or 10s symptom mood",
                containerColor = colors.bentoButter,
                tint = colors.inkPrimary,
                testTag = "quick_action_log_vital_symptom",
                onClick = { showLogChooser = !showLogChooser }
            )
            if (showLogChooser) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onDismiss()
                            onLogSymptom()
                        },
                        shape = RoundedCornerShape(MedZRadii.chip),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_action_choose_symptom")
                    ) {
                        Icon(Icons.Outlined.Mood, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Symptom / Mood", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onLogVital()
                        },
                        shape = RoundedCornerShape(MedZRadii.chip),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.tabActiveBg,
                            contentColor = colors.tabActiveIcon
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("quick_action_choose_vital")
                    ) {
                        Icon(Icons.Outlined.MonitorHeart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Log Vitals", fontWeight = FontWeight.Bold)
                    }
                }
            }
            QuickActionTile(
                icon = Icons.Outlined.LocalHospital,
                title = "Emergency Medical ID",
                subtitle = "Offline wallet card, ICE call & scannable QR • Saved offline",
                containerColor = colors.danger.copy(alpha = 0.12f),
                tint = colors.danger,
                testTag = "quick_action_emergency_id",
                onClick = {
                    onDismiss()
                    onOpenEmergencyId()
                }
            )
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    containerColor: Color,
    tint: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        containerColor = containerColor,
        cornerRadius = 20.dp,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = title, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountFamilyMenuSheet(
    familyState: FamilyProfilesState,
    visualTheme: MedZVisualTheme,
    hasAppPin: Boolean,
    onDismiss: () -> Unit,
    onSwitchProfile: (String) -> Unit,
    onAddMember: (name: String, relationship: String, age: Int?, dob: String?, bloodGroup: String?) -> Unit,
    onUpdateMember: (profileId: String, name: String, relationship: String, age: Int?, dob: String?, bloodGroup: String?) -> Unit,
    onDeleteMember: (String) -> Unit,
    onOpenEmergencyId: () -> Unit,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onSetAppPin: (String?) -> Unit,
    onOpenFullSettings: () -> Unit
) {
    val colors = MedZTheme.colors
    var editingProfile by remember { mutableStateOf<FamilyProfile?>(null) }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var deleteCandidate by remember { mutableStateOf<FamilyProfile?>(null) }
    var showPinDialog by remember { mutableStateOf(false) }
    var newPinText by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 22.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Family Profiles & Menu",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .background(colors.tabActiveBg)
                        .clickable {
                            editingProfile = null
                            showAddMemberDialog = true
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                        .testTag("add_family_member_button"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add family member",
                        tint = colors.tabActiveIcon,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Add Member",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.tabActiveIcon
                    )
                }
            }

            // 1. Family Profile List (strictly isolated per profile)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                familyState.profiles.forEach { profile ->
                    val isSelected = profile.id == familyState.activeProfileId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (isSelected) colors.accent.copy(alpha = 0.14f) else colors.iconButtonBg.copy(alpha = 0.65f))
                            .border(
                                width = if (isSelected) 1.5.dp else 0.dp,
                                color = if (isSelected) colors.accent else Color.Transparent,
                                shape = RoundedCornerShape(18.dp)
                            )
                            .clickable {
                                onSwitchProfile(profile.id)
                                onDismiss()
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp)
                            .testTag("family_profile_row_${profile.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) colors.accent else colors.tabActiveBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = profile.initials,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) Color.White else colors.tabActiveIcon
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = profile.bannerDisplayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.inkPrimary
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                SourceBadge(
                                    label = profile.relationship,
                                    containerColor = colors.cardSurface,
                                    contentColor = colors.inkSecondary
                                )
                            }
                            val meta = listOfNotNull(
                                profile.dob?.takeIf { it.isNotBlank() } ?: profile.age?.let { "$it yrs" },
                                profile.bloodGroup?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ").ifBlank { if (profile.isDefault) "Default profile" else "Empty vault ready" }
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Outlined.CheckCircle,
                                contentDescription = "Active profile",
                                tint = colors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        if (!profile.isDefault) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable {
                                        editingProfile = profile
                                        showAddMemberDialog = true
                                    }
                                    .padding(8.dp)
                                    .testTag("edit_family_member_${profile.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = "Edit ${profile.bannerDisplayName}",
                                    tint = colors.inkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(CircleShape)
                                    .clickable { deleteCandidate = profile }
                                    .padding(8.dp)
                                    .testTag("delete_family_member_${profile.id}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = "Delete ${profile.bannerDisplayName}",
                                    tint = colors.danger,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 2. Offline Emergency Medical ID Card Shortcut
            MedZCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("menu_emergency_id_button"),
                containerColor = colors.danger.copy(alpha = 0.12f),
                cornerRadius = 18.dp,
                onClick = {
                    onDismiss()
                    onOpenEmergencyId()
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LocalHospital,
                        contentDescription = "Emergency Medical ID",
                        tint = colors.danger,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Emergency Medical ID & QR",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.CloudOff,
                                contentDescription = null,
                                tint = colors.statusGood,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Saved for offline access",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkSecondary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.divider)

            // 3. Light Accent Theme Switcher (Minimal Orange / Pastel)
            Text(
                text = "Light Theme Accent",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            MedZSegmentedControl(
                options = MedZVisualTheme.entries.map { it.label },
                selectedIndex = MedZVisualTheme.entries.indexOf(visualTheme),
                onSelect = { idx -> onSelectVisualTheme(MedZVisualTheme.entries[idx]) }
            )

            // 4. App Lock PIN Toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(colors.iconButtonBg.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = colors.inkPrimary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Biometric / 4-Digit App Lock",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = if (hasAppPin) "PIN lock enabled" else "Require PIN on launch",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary
                    )
                }
                Switch(
                    checked = hasAppPin,
                    onCheckedChange = { enabled ->
                        if (enabled) {
                            newPinText = ""
                            showPinDialog = true
                        } else {
                            onSetAppPin(null)
                        }
                    },
                    colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                )
            }

            // 5. Open Full Profile & Account Settings
            OutlinedButton(
                onClick = {
                    onDismiss()
                    onOpenFullSettings()
                },
                shape = RoundedCornerShape(MedZRadii.chip),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("menu_open_full_profile_button")
            ) {
                Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Full Medical Profile & Account Settings", fontWeight = FontWeight.SemiBold)
            }
        }
    }

    if (showAddMemberDialog) {
        AddEditFamilyMemberDialog(
            existing = editingProfile,
            onDismiss = { showAddMemberDialog = false },
            onSave = { name, relationship, age, dob, bloodGroup ->
                val target = editingProfile
                if (target != null) {
                    onUpdateMember(target.id, name, relationship, age, dob, bloodGroup)
                } else {
                    onAddMember(name, relationship, age, dob, bloodGroup)
                }
                showAddMemberDialog = false
            }
        )
    }

    if (deleteCandidate != null) {
        val candidate = deleteCandidate!!
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete ${candidate.bannerDisplayName}'s Profile?") },
            text = {
                Text("All vitals, medications, lab records, symptom logs, Emergency ID cache, and AI chat history for ${candidate.bannerDisplayName} will be permanently deleted.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteMember(candidate.id)
                        deleteCandidate = null
                    },
                    modifier = Modifier.testTag("confirm_delete_family_member")
                ) {
                    Text("Delete", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text("Set 4-Digit App PIN") },
            text = {
                OutlinedTextField(
                    value = newPinText,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) newPinText = it },
                    label = { Text("4-digit PIN") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newPinText.length == 4) {
                            onSetAppPin(newPinText)
                            showPinDialog = false
                        }
                    },
                    enabled = newPinText.length == 4
                ) { Text("Save PIN", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditFamilyMemberDialog(
    existing: FamilyProfile?,
    onDismiss: () -> Unit,
    onSave: (name: String, relationship: String, age: Int?, dob: String?, bloodGroup: String?) -> Unit
) {
    var name by remember(existing) { mutableStateOf(existing?.name.orEmpty()) }
    var relationship by remember(existing) { mutableStateOf(existing?.relationship ?: "Mom") }
    var ageText by remember(existing) { mutableStateOf(existing?.age?.toString().orEmpty()) }
    var dobText by remember(existing) { mutableStateOf(existing?.dob.orEmpty()) }
    var bloodGroup by remember(existing) { mutableStateOf(existing?.bloodGroup.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing != null) "Edit Family Profile" else "Add Family Member") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name *") },
                    placeholder = { Text("e.g., Sunita, Rajesh") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("family_member_name_input")
                )
                Text("Relationship", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FamilyRelationships.PRESETS.filter { it != "Self" }.forEach { rel ->
                        PillChip(
                            label = rel,
                            selected = relationship == rel,
                            onClick = { relationship = rel }
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { if (it.length <= 3 && it.all { c -> c.isDigit() }) ageText = it },
                        label = { Text("Age") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dobText,
                        onValueChange = { dobText = it },
                        label = { Text("DOB (optional)") },
                        placeholder = { Text("YYYY-MM-DD") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                Text("Blood Group", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-").forEach { bg ->
                        PillChip(
                            label = bg,
                            selected = bloodGroup == bg,
                            onClick = { bloodGroup = if (bloodGroup == bg) "" else bg }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        name.trim(),
                        relationship,
                        ageText.toIntOrNull(),
                        dobText.trim().takeIf { it.isNotBlank() },
                        bloodGroup.trim().takeIf { it.isNotBlank() }
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_family_member_button")
            ) {
                Text(if (existing != null) "Save" else "Add Profile", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
