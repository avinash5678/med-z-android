package com.example.ui.screens.profile

import android.content.Context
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
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Security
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
import androidx.compose.ui.unit.dp
import com.example.data.model.UserProfile
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.MedZCard
import com.example.ui.components.MedZSegmentedControl
import com.example.ui.components.RoundIconButton
import com.example.ui.components.UserAvatar
import com.example.ui.theme.MedZDarkMode
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.viewmodel.ProfileViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    visualTheme: MedZVisualTheme,
    darkMode: MedZDarkMode,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onSelectDarkMode: (MedZDarkMode) -> Unit,
    onOpenEcgRecording: () -> Unit,
    onSignOutComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = MedZTheme.colors
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("medz_notification_prefs", Context.MODE_PRIVATE) }

    var medRemindersEnabled by remember { mutableStateOf(prefs.getBoolean("med_reminders", true)) }
    var vitalsRemindersEnabled by remember { mutableStateOf(prefs.getBoolean("vitals_reminders", true)) }
    var showEditSheet by remember { mutableStateOf(false) }
    var showSignOutDialog by remember { mutableStateOf(false) }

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

            if (state.errorMessage != null) {
                item {
                    ErrorRetryCard(
                        message = state.errorMessage ?: "Could not load profile.",
                        onRetry = { viewModel.refresh() }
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
                            photoUrl = state.photoUrl,
                            displayName = profile?.fullName ?: "Med Z",
                            size = 64.dp
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile?.fullName?.takeIf { it.isNotBlank() } ?: "Med Z Member",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            if (!profile?.email.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = profile?.email.orEmpty(),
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

            // 3. Heart Measurement Feature Shortcut (ECG Recording Screen)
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
                                .background(if (colors.isDark) Color.White.copy(alpha = 0.14f) else Color.White),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.FavoriteBorder,
                                contentDescription = "ECG Recording",
                                tint = colors.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ECG Recording",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "30-second live pulse waveform & R-R timer",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Launch ECG Recording",
                            tint = colors.inkPrimary
                        )
                    }
                }
            }

            // 4. Appearance & Theme Toggle (Pastel vs Minimal Orange + Auto/Light/Dark)
            item {
                SectionLabel("Appearance")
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
                                text = "Visual Style",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkSecondary
                            )
                            MedZSegmentedControl(
                                options = listOf("Pastel", "Minimal Orange"),
                                selectedIndex = if (visualTheme == MedZVisualTheme.PASTEL) 0 else 1,
                                onSelect = { idx ->
                                    onSelectVisualTheme(
                                        if (idx == 0) MedZVisualTheme.PASTEL else MedZVisualTheme.MINIMAL_ORANGE
                                    )
                                }
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Dark Mode",
                                style = MaterialTheme.typography.labelLarge,
                                color = colors.inkSecondary
                            )
                            MedZSegmentedControl(
                                options = listOf("Auto", "Light", "Dark"),
                                selectedIndex = when (darkMode) {
                                    MedZDarkMode.SYSTEM -> 0
                                    MedZDarkMode.LIGHT -> 1
                                    MedZDarkMode.DARK -> 2
                                },
                                onSelect = { idx ->
                                    onSelectDarkMode(
                                        when (idx) {
                                            0 -> MedZDarkMode.SYSTEM
                                            1 -> MedZDarkMode.LIGHT
                                            else -> MedZDarkMode.DARK
                                        }
                                    )
                                }
                            )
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
                            value = profile?.allergies?.takeIf { it.isNotBlank() } ?: "None recorded"
                        )
                    }
                }
            }

            // 6. Emergency Contact (Real data OR thoughtful empty state — NO Jane Doe)
            item {
                SectionLabel("Emergency Contact")
                Spacer(modifier = Modifier.height(8.dp))
                val emergency = profile?.emergencyContact?.takeIf { it.isNotBlank() }
                if (emergency == null) {
                    EmptyStateCard(
                        title = "No emergency contact set",
                        subtitle = "Add a trusted family member or clinician number for quick access.",
                        actionLabel = "Add Contact",
                        onActionClick = { showEditSheet = true },
                        showIllustration = false
                    )
                } else {
                    MedZCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = colors.bentoButter,
                        cornerRadius = MedZRadii.card,
                        onClick = { showEditSheet = true }
                    ) {
                        GroupedProfileRow(
                            icon = Icons.Outlined.ContactEmergency,
                            label = "Primary Contact",
                            value = emergency
                        )
                    }
                }
            }

            // 7. Notifications & Privacy / Security
            item {
                SectionLabel("Preferences & Security")
                Spacer(modifier = Modifier.height(8.dp))
                MedZCard(
                    modifier = Modifier.fillMaxWidth(),
                    containerColor = colors.cardSurface,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Medication Reminders",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = "Active prescription alerts",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            Switch(
                                checked = medRemindersEnabled,
                                onCheckedChange = {
                                    medRemindersEnabled = it
                                    prefs.edit().putBoolean("med_reminders", it).apply()
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = null,
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Daily Vitals Check-in",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = colors.inkPrimary
                                )
                                Text(
                                    text = "Keep weekly trends up to date",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkSecondary
                                )
                            }
                            Switch(
                                checked = vitalsRemindersEnabled,
                                onCheckedChange = {
                                    vitalsRemindersEnabled = it
                                    prefs.edit().putBoolean("vitals_reminders", it).apply()
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = colors.accent)
                            )
                        }

                        HorizontalDivider(color = colors.divider, modifier = Modifier.padding(horizontal = 18.dp))

                        GroupedProfileRow(
                            icon = Icons.Outlined.Security,
                            label = "Privacy & Security",
                            value = "Google Sign-In • Private Cloud Vault"
                        )
                    }
                }
            }

            // 8. Red Sign Out Row
            item {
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
            }
        }
    }

    if (showEditSheet) {
        EditProfileBottomSheet(
            profile = profile,
            isSaving = state.isSaving,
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
