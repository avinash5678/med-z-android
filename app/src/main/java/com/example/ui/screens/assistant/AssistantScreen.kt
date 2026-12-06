package com.example.ui.screens.assistant

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessage
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorRetryCard
import com.example.ui.components.MedZCard
import com.example.ui.components.PillChip
import com.example.ui.components.RoundIconButton
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.AssistantViewModel
import com.example.util.AppSettingsState
import java.util.Locale

private val SuggestedHealthPrompts = listOf(
    "What is a healthy resting heart rate?",
    "How to prepare for a fasting lipid panel?",
    "Explain my blood pressure numbers",
    "Tips to improve HRV and sleep quality"
)

@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    settings: AppSettingsState,
    onToggleShareContext: (Boolean) -> Unit,
    onCallEmergency: (String) -> Unit,
    onAttachPrescription: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = MedZTheme.colors
    val haptic = LocalHapticFeedback.current
    var inputText by remember { mutableStateOf("") }
    var voiceStatusNotice by remember { mutableStateOf<String?>(null) }
    var showClearDialog by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                inputText = spoken
                voiceStatusNotice = null
            }
        }
    }

    LaunchedEffect(state.messages.size, state.streamingPartialText.length) {
        val total = state.messages.size + if (state.isStreaming) 1 else 0
        if (total > 0) {
            listState.animateScrollToItem(total - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Editorial Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Ask Med Z",
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                Text(
                    text = "AI healthcare companion",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (state.messages.isNotEmpty()) {
                    RoundIconButton(
                        icon = Icons.Outlined.DeleteOutline,
                        contentDescription = "Clear chat history",
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("assistant_clear_history_button")
                    )
                }
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(colors.bentoMint),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = "Med Z AI",
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Opt-In Real Health Context Sharing Pill (OFF by default for privacy)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 2.dp)
                .clip(RoundedCornerShape(MedZRadii.chip))
                .background(colors.cardSurface)
                .clickable { onToggleShareContext(!settings.aiShareHealthContext) }
                .padding(horizontal = 14.dp, vertical = 6.dp)
                .testTag("assistant_context_optin_row"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = Icons.Outlined.Shield,
                    contentDescription = null,
                    tint = if (settings.aiShareHealthContext) colors.statusGood else colors.inkSecondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (settings.aiShareHealthContext) {
                        "Sharing latest vitals & allergies with AI"
                    } else {
                        "Health data private (opt-in to share vitals)"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }
            Switch(
                checked = settings.aiShareHealthContext,
                onCheckedChange = onToggleShareContext
            )
        }

        // Immediate Emergency Red-Flag Alert Banner
        if (state.emergencyAlertMessage != null) {
            MedZCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("assistant_emergency_banner"),
                containerColor = colors.danger.copy(alpha = if (colors.isDark) 0.25f else 0.14f),
                cornerRadius = 20.dp
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Outlined.WarningAmber,
                            contentDescription = "Emergency alert",
                            tint = colors.danger,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Possible Emergency Detected",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.danger
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = state.emergencyAlertMessage ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onCallEmergency("911") },
                            shape = RoundedCornerShape(MedZRadii.chip),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.danger,
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Outlined.Phone, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Call 911 / Emergency", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                        TextButton(onClick = { viewModel.dismissEmergencyBanner() }) {
                            Text("Dismiss", color = colors.inkSecondary)
                        }
                    }
                }
            }
        }

        // Chat Feed
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("assistant_messages_list"),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.messages.isEmpty() && !state.isStreaming) {
                item {
                    EmptyStateCard(
                        title = "How can I help with your health today?",
                        subtitle = "Ask about symptoms, lab test preparation, medications, or heart vitals.",
                        showIllustration = true
                    )
                }
            } else {
                items(state.messages, key = { it.id.ifBlank { it.hashCode() } }) { msg ->
                    ChatBubble(message = msg)
                }
            }

            if (state.isStreaming) {
                item {
                    StreamingBubble(partialText = state.streamingPartialText)
                }
            }

            if (state.errorMessage != null) {
                item {
                    ErrorRetryCard(
                        message = state.errorMessage ?: "Unable to reach Med Z AI.",
                        onRetry = { viewModel.clearError() }
                    )
                }
            }

            if (voiceStatusNotice != null) {
                item {
                    Text(
                        text = voiceStatusNotice!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // Suggested Prompt Chips
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SuggestedHealthPrompts) { prompt ->
                PillChip(
                    label = prompt,
                    selected = false,
                    onClick = {
                        if (!state.isStreaming) {
                            viewModel.sendMessage(prompt)
                        }
                    }
                )
            }
        }

        // Rounded Composer Row (Attachment + Text Field + Mic + Send)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RoundIconButton(
                icon = Icons.Outlined.AttachFile,
                contentDescription = "Scan or attach prescription",
                onClick = onAttachPrescription,
                size = 44.dp,
                modifier = Modifier.testTag("assistant_attach_button")
            )

            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = "Ask a health question...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.inkMuted
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("assistant_message_input"),
                shape = RoundedCornerShape(MedZRadii.chip),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.cardSurface,
                    unfocusedContainerColor = colors.cardSurface,
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = colors.inkPrimary,
                    unfocusedTextColor = colors.inkPrimary
                ),
                singleLine = false,
                maxLines = 3
            )

            if (inputText.isBlank()) {
                RoundIconButton(
                    icon = Icons.Outlined.Mic,
                    contentDescription = "Voice input",
                    onClick = {
                        try {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Ask Med Z...")
                            }
                            speechLauncher.launch(intent)
                        } catch (e: Exception) {
                            voiceStatusNotice = "Voice dictation is unavailable on this device."
                        }
                    },
                    size = 44.dp,
                    modifier = Modifier.testTag("assistant_mic_button")
                )
            } else {
                RoundIconButton(
                    icon = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send message",
                    onClick = {
                        if (inputText.isNotBlank() && !state.isStreaming) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            val query = inputText.trim()
                            inputText = ""
                            viewModel.sendMessage(query)
                        }
                    },
                    containerColor = colors.tabActiveBg,
                    iconTint = colors.tabActiveIcon,
                    size = 44.dp,
                    modifier = Modifier.testTag("assistant_send_button")
                )
            }
        }

        // Thin Disclaimer Footer + Space for Floating Pill Tab Bar
        Text(
            text = "For educational information only — not medical advice. Call 911/112 in emergencies.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.inkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 2.dp, bottom = 96.dp)
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Chat History?") },
            text = { Text("This permanently deletes all saved Ask Med Z messages from your account.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        viewModel.clearChatHistory()
                    }
                ) {
                    Text("Delete All", color = colors.danger, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun ChatBubble(message: ChatMessage) {
    val colors = MedZTheme.colors
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        MedZCard(
            modifier = Modifier.widthIn(max = 310.dp),
            containerColor = if (isUser) colors.tabActiveBg else colors.cardSurface,
            cornerRadius = 24.dp
        ) {
            Text(
                text = message.content,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isUser) colors.tabActiveIcon else colors.inkPrimary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

@Composable
private fun StreamingBubble(partialText: String) {
    val colors = MedZTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start
    ) {
        MedZCard(
            modifier = Modifier.widthIn(max = 310.dp),
            containerColor = colors.cardSurface,
            cornerRadius = 24.dp
        ) {
            if (partialText.isBlank()) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        color = colors.accent,
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Med Z is thinking...",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
            } else {
                Text(
                    text = partialText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.inkPrimary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}
