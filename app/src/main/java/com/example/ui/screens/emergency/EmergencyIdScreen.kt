package com.example.ui.screens.emergency

import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.rememberCoroutineScope
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import com.example.ui.components.ink
import com.example.ui.components.glassClick
import com.example.ui.components.glass
import com.example.ui.components.GlassButton
import com.example.ui.components.Glass
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.ui.components.MedZBrandLogo
import com.example.ui.components.MedZCard
import com.example.ui.components.PillChip
import com.example.ui.components.RoundIconButton
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.util.EmergencyContactEntry
import com.example.util.EmergencyIdCache
import com.example.util.EmergencyIdSerializer
import com.example.util.EmergencyMedicalIdData
import com.example.util.EmergencyQrHelper
import com.example.util.ExternalUrlHelper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmergencyIdScreen(
    emergencyIdCache: EmergencyIdCache,
    onBack: () -> Unit,
    onCallEmergency: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val context = LocalContext.current
    val data by emergencyIdCache.state.collectAsState()
    var showEditSheet by remember { mutableStateOf(false) }

    val qrPayload = remember(data) {
        EmergencyIdSerializer.buildQrPlainTextPayload(data)
    }
    val scope = rememberCoroutineScope()
    val saveSvg = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/svg+xml")) { uri ->
        if (uri != null) scope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val output = context.contentResolver.openOutputStream(uri) ?: throw java.io.IOException()
                    output.bufferedWriter().use {
                        it.write(EmergencyQrHelper.emergencyCardSvg(qrPayload))
                    }
                }
            } catch (e: java.io.IOException) {
                Toast.makeText(context, "Could not write the QR card", Toast.LENGTH_SHORT).show()
            } catch (e: SecurityException) {
                Toast.makeText(context, "Choose a writable destination", Toast.LENGTH_SHORT).show()
            }
        }
    }
    val qrBitmap = remember(qrPayload) {
        EmergencyQrHelper.createQrBitmap(qrPayload, sizePx = 560)
    }
    val qrImageBitmap = remember(qrBitmap) { qrBitmap.asImageBitmap() }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("emergency_id_screen_list"),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 40.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Top Bar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        RoundIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            modifier = Modifier.testTag("emergency_id_back_button")
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Emergency Medical ID",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkPrimary
                            )
                            Text(
                                text = "${data.relationship} • ${data.fullName.ifBlank { "Tap Edit to complete" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkSecondary
                            )
                        }
                    }

                    RoundIconButton(
                        icon = Icons.Outlined.Edit,
                        contentDescription = "Edit Emergency Medical ID",
                        onClick = { showEditSheet = true },
                        modifier = Modifier.testTag("emergency_id_edit_button")
                    )
                }
            }

            // Offline Status Indicator Banner
            if (data.isEmpty) {
                item { Text("Complete Medical ID to create an offline emergency card.") }
                return@LazyColumn
            }
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .background(colors.statusGood.copy(alpha = 0.14f))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                        .testTag("emergency_offline_status_badge"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.CloudOff,
                        contentDescription = "Offline ready",
                        tint = colors.statusGood,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Available offline",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                }
            }

            // Crisp High-Contrast Wallet-Style Emergency Card + QR Code
            item {
                MedZCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.5.dp,
                            color = colors.danger.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(MedZRadii.card)
                        )
                        .testTag("emergency_wallet_card"),
                    containerColor = Color.White,
                    cornerRadius = MedZRadii.card
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Emergency Crimson Header
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .glass(Glass.Alert, RoundedCornerShape(0.dp))
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    MedZBrandLogo(
                                        size = 24.dp,
                                        cornerRadius = 7.dp,
                                        contentDescription = null,
                                        modifier = Modifier.testTag("emergency_id_brand_logo")
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "EMERGENCY MEDICAL ID",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Glass.Alert.ink
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = data.fullName.ifBlank { data.relationship },
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Glass.Alert.ink
                                )
                                Text(
                                    text = listOfNotNull(
                                        data.relationship,
                                        data.ageOrDob.takeIf { it.isNotBlank() }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Glass.Alert.ink
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color.White)
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "BLOOD",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.danger
                                )
                                Text(
                                    text = data.bloodGroup.ifBlank { "—" },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = colors.danger
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            EmergencyFieldRow(
                                label = "KNOWN ALLERGIES",
                                value = data.allergies.ifBlank { "Not specified" },
                                valueColor = if (data.allergies.isNotBlank()) colors.danger else colors.inkMuted
                            )
                            HorizontalDivider(color = colors.divider)

                            EmergencyFieldRow(
                                label = "CHRONIC CONDITIONS",
                                value = data.chronicConditions.ifBlank { "None listed" },
                                valueColor = if (data.chronicConditions.isNotBlank()) colors.inkPrimary else colors.inkMuted
                            )
                            HorizontalDivider(color = colors.divider)

                            EmergencyFieldRow(
                                label = "CURRENT ACTIVE MEDICATIONS",
                                value = data.activeMedications.ifBlank { "None listed" },
                                valueColor = if (data.activeMedications.isNotBlank()) colors.inkPrimary else colors.inkMuted
                            )
                            HorizontalDivider(color = colors.divider)

                            Text(
                                text = "EMERGENCY CONTACTS (1-TAP CALL)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkSecondary
                            )
                            if (data.emergencyContacts.isEmpty()) {
                                Text(
                                    text = "No emergency contacts saved yet. Tap Edit above to add.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.inkMuted
                                )
                            } else {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    data.emergencyContacts.forEachIndexed { idx, contact ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .background(colors.iconButtonBg.copy(alpha = 0.75f))
                                                .padding(horizontal = 12.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = contact.name.ifBlank { "Emergency Contact" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = colors.inkPrimary
                                                )
                                                Text(
                                                    text = contact.phone.ifBlank { "No phone number" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = colors.inkSecondary
                                                )
                                            }
                                            if (contact.hasValidPhone) {
                                                Row(
                                                    modifier = Modifier
                                                        .minimumInteractiveComponentSize()
                                                        .glassClick(Glass.Alert) {
                                                            if (!ExternalUrlHelper.dialPhone(context, contact.cleanPhone)) {
                                                                onCallEmergency(contact.cleanPhone)
                                                            }
                                                        }
                                                        .padding(horizontal = 14.dp, vertical = 8.dp)
                                                        .testTag("emergency_call_contact_$idx"),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Outlined.Phone,
                                                        contentDescription = "Call ${contact.name}",
                                                        tint = Glass.Alert.ink,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "Call",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.Bold,
                                                        color = Glass.Alert.ink
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            HorizontalDivider(color = colors.divider)

                            // Offline Scannable QR Code Section
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFFE5E7EB), RoundedCornerShape(20.dp))
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCode2,
                                        contentDescription = null,
                                        tint = Color(0xFF111827),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Offline Scannable Emergency QR",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF111827)
                                    )
                                }
                                Spacer(modifier = Modifier.height(10.dp))
                                Image(
                                    bitmap = qrImageBitmap,
                                    contentDescription = "Offline Emergency Medical ID QR Code",
                                    modifier = Modifier
                                        .size(204.dp)
                                        .testTag("emergency_qr_image")
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "Scan with any phone camera to view blood group, allergies, meds & ICE contact — no app or internet required.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF4B5563),
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            // Wallet Actions: Download / Save Image, Print Wallet Card, Share
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        GlassButton(
                            onClick = {
                                val cardBitmap = EmergencyQrHelper.renderWalletCardBitmap(data, qrBitmap)
                                EmergencyQrHelper.saveCardToGallery(
                                    context = context,
                                    bitmap = cardBitmap,
                                    filePrefix = data.fullName.ifBlank { data.relationship }
                                ).onSuccess { savedUri ->
                                    if (savedUri != null) {
                                        Toast.makeText(
                                            context,
                                            "Saved to Pictures/MedZ for lock screen or wallet",
                                            Toast.LENGTH_LONG
                                        ).show()
                                    }
                                }.onFailure { err ->
                                    Toast.makeText(
                                        context,
                                        err.localizedMessage ?: "Could not save card image",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("emergency_save_card_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save Card Image", fontWeight = FontWeight.Bold)
                        }

                        GlassButton(
                            variant = Glass.Clear,
                            onClick = {
                                val cardBitmap = EmergencyQrHelper.renderWalletCardBitmap(data, qrBitmap)
                                EmergencyQrHelper.printWalletCard(
                                    context = context,
                                    bitmap = cardBitmap,
                                    jobName = "Med Z Emergency ID (${data.fullName.ifBlank { data.relationship }})"
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("emergency_print_card_button")
                        ) {
                            Icon(Icons.Outlined.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Print Wallet Card", fontWeight = FontWeight.Bold)
                        }
                    }

                    GlassButton(
                        variant = Glass.Clear,
                        onClick = { saveSvg.launch("medz-emergency.svg") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save QR Card as SVG") }

                    GlassButton(
                        variant = Glass.Clear,
                        onClick = {
                            val cardBitmap = EmergencyQrHelper.renderWalletCardBitmap(data, qrBitmap)
                            EmergencyQrHelper.shareCardImage(context, cardBitmap)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("emergency_share_card_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Share Emergency QR Card", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Informational Emergency Disclaimer
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(colors.statusCaution.copy(alpha = 0.12f))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = colors.statusCaution,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "For emergency reference only — keep details up to date.",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary
                    )
                }
            }
        }
    }

    if (showEditSheet) {
        EditEmergencyIdBottomSheet(
            initial = data,
            onDismiss = { showEditSheet = false },
            onSave = { updated ->
                emergencyIdCache.save(updated)
                showEditSheet = false
            }
        )
    }
}

@Composable
private fun EmergencyFieldRow(
    label: String,
    value: String,
    valueColor: Color
) {
    val colors = MedZTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = colors.inkSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun EditEmergencyIdBottomSheet(
    initial: EmergencyMedicalIdData,
    onDismiss: () -> Unit,
    onSave: (EmergencyMedicalIdData) -> Unit
) {
    val colors = MedZTheme.colors
    var fullName by remember(initial) { mutableStateOf(initial.fullName) }
    var ageOrDob by remember(initial) { mutableStateOf(initial.ageOrDob) }
    var bloodGroup by remember(initial) { mutableStateOf(initial.bloodGroup) }
    var allergies by remember(initial) { mutableStateOf(initial.allergies) }
    var chronicConditions by remember(initial) { mutableStateOf(initial.chronicConditions) }
    var activeMeds by remember(initial) { mutableStateOf(initial.activeMedications) }
    var contact1Name by remember(initial) { mutableStateOf(initial.emergencyContacts.getOrNull(0)?.name.orEmpty()) }
    var contact1Phone by remember(initial) { mutableStateOf(initial.emergencyContacts.getOrNull(0)?.phone.orEmpty()) }
    var contact2Name by remember(initial) { mutableStateOf(initial.emergencyContacts.getOrNull(1)?.name.orEmpty()) }
    var contact2Phone by remember(initial) { mutableStateOf(initial.emergencyContacts.getOrNull(1)?.phone.orEmpty()) }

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
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Edit Emergency Medical ID",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Text(
                text = "Saved directly on device for instant offline access and wallet QR generation.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = ageOrDob,
                onValueChange = { ageOrDob = it },
                label = { Text("Age or Date of Birth") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Blood Group",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-").forEach { bg ->
                    PillChip(
                        label = bg,
                        selected = bloodGroup.equals(bg, ignoreCase = true),
                        onClick = { bloodGroup = bg }
                    )
                }
            }

            OutlinedTextField(
                value = allergies,
                onValueChange = { allergies = it },
                label = { Text("Known Allergies") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = chronicConditions,
                onValueChange = { chronicConditions = it },
                label = { Text("Chronic Conditions") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = activeMeds,
                onValueChange = { activeMeds = it },
                label = { Text("Current Active Medications") },
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.accent),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Primary Emergency Contact",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = contact1Name,
                    onValueChange = { contact1Name = it },
                    label = { Text("Contact Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = contact1Phone,
                    onValueChange = { contact1Phone = it },
                    label = { Text("Phone (+91...)") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            Text(
                text = "Secondary Emergency Contact (Optional)",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = colors.inkPrimary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = contact2Name,
                    onValueChange = { contact2Name = it },
                    label = { Text("Contact Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = contact2Phone,
                    onValueChange = { contact2Phone = it },
                    label = { Text("Phone") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )
            }

            GlassButton(
                onClick = {
                    val contacts = buildList {
                        if (contact1Name.isNotBlank() || contact1Phone.isNotBlank()) {
                            add(EmergencyContactEntry(contact1Name.trim(), contact1Phone.trim()))
                        }
                        if (contact2Name.isNotBlank() || contact2Phone.isNotBlank()) {
                            add(EmergencyContactEntry(contact2Name.trim(), contact2Phone.trim()))
                        }
                    }
                    onSave(
                        initial.copy(
                            fullName = fullName.trim(),
                            ageOrDob = ageOrDob.trim(),
                            bloodGroup = bloodGroup.trim(),
                            allergies = allergies.trim(),
                            chronicConditions = chronicConditions.trim(),
                            activeMedications = activeMeds.trim(),
                            emergencyContacts = contacts
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_emergency_id_button")
            ) {
                Text("Save Offline Emergency ID", fontWeight = FontWeight.Bold)
            }
        }
    }
}
