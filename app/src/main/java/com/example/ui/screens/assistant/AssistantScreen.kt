package com.example.ui.screens.assistant

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Mood
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.ErrorRetryCard
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.AssistantViewModel
import com.example.util.AppSettingsState
import com.example.util.AttachableContextItem
import com.example.util.ContextCategory
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.util.Locale

private val SuggestedHealthPrompts = listOf(
    "Explain my latest lab report",
    "Check a medication's side effects",
    "Prepare questions for my doctor visit",
    "How to improve sleep & HRV"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel,
    settings: AppSettingsState,
    onToggleShareContext: (Boolean) -> Unit,
    onCallEmergency: (String) -> Unit,
    onAttachPrescription: () -> Unit = {},
    topRightProfileAction: @Composable () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsState()
    val colors = MedZTheme.colors
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()

    var voiceStatusNotice by remember { mutableStateOf<String?>(null) }
    var dictatedSignal by remember { mutableStateOf<Pair<Int, String>?>(null) }
    var dictateCounter by remember { mutableIntStateOf(0) }
    var showClearDialog by remember { mutableStateOf(false) }
    var showContextPickerSheet by remember { mutableStateOf(false) }

    var headerHeightPx by remember { mutableIntStateOf(0) }
    var composerHeightPx by remember { mutableIntStateOf(0) }

    val listState = rememberLazyListState()
    val nearBottomThresholdPx = remember(density) { with(density) { 60.dp.roundToPx() } }

    // Derived check with zero pixel-by-pixel state churn on parent
    val isNearBottom by remember(nearBottomThresholdPx) {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            if (totalItems == 0) return@derivedStateOf true
            val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull() ?: return@derivedStateOf true
            if (lastVisible.index < totalItems - 1) return@derivedStateOf false
            val itemBottom = lastVisible.offset + lastVisible.size
            (itemBottom - layoutInfo.viewportEndOffset) <= nearBottomThresholdPx
        }
    }

    var autoStickToBottom by remember { mutableStateOf(true) }

    // Pause auto-scroll immediately when the user scrolls up; re-enable when returning near bottom
    LaunchedEffect(listState) {
        snapshotFlow { listState.isScrollInProgress to isNearBottom }
            .distinctUntilChanged()
            .collect { (scrolling, nearBottom) ->
                if (scrolling && !nearBottom) {
                    autoStickToBottom = false
                } else if (nearBottom) {
                    autoStickToBottom = true
                }
            }
    }

    // Smooth auto-scroll on new messages when user is at bottom
    LaunchedEffect(state.messages.size, state.isStreaming) {
        val total = listState.layoutInfo.totalItemsCount
        if (total > 0 && autoStickToBottom) {
            listState.animateScrollToItem(total - 1)
        }
    }

    // Follow streaming text cleanly ONLY when autoStickToBottom is active
    LaunchedEffect(viewModel, state.isStreaming) {
        if (state.isStreaming) {
            viewModel.streamingText.collect { text ->
                if (autoStickToBottom && text.isNotEmpty()) {
                    val total = listState.layoutInfo.totalItemsCount
                    if (total > 0) {
                        listState.scrollToItem(total - 1, scrollOffset = Int.MAX_VALUE / 2)
                    }
                }
            }
        }
    }

    val selectedContextItems = state.selectedContextItems
    val suggestedPrompts = remember(selectedContextItems) {
        state.dynamicSuggestions.ifEmpty { SuggestedHealthPrompts }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                dictateCounter += 1
                dictatedSignal = dictateCounter to spoken
                voiceStatusNotice = null
            }
        }
    }

    val headerHeightDp = with(density) { headerHeightPx.toDp() }
    val composerHeightDp = with(density) { composerHeightPx.toDp() }
    val showScrollToBottomButton = (state.messages.isNotEmpty() || state.isStreaming) && !isNearBottom

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
    ) {
        // 1. Full-bleed LazyColumn gliding cleanly behind translucent top header and floating pill composer
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("assistant_messages_list"),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = (headerHeightDp + 12.dp).coerceAtLeast(88.dp),
                bottom = (composerHeightDp + 16.dp).coerceAtLeast(180.dp)
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.emergencyAlertMessage != null) {
                item(key = "emergency_banner", contentType = "emergency") {
                    AssistantEmergencyCard(
                        message = state.emergencyAlertMessage ?: "",
                        onCallEmergency = { onCallEmergency("112") },
                        onDismiss = { viewModel.dismissEmergencyBanner() }
                    )
                }
            }

            if (state.messages.isEmpty() && !state.isStreaming) {
                item(key = "empty_state", contentType = "empty") {
                    AssistantEmptyState(
                        suggestions = suggestedPrompts,
                        onSelectPrompt = { prompt ->
                            autoStickToBottom = true
                            viewModel.sendMessage(prompt)
                        }
                    )
                }
            } else {
                items(
                    items = state.messages,
                    key = { it.stableId },
                    contentType = { if (it.isUser) "user" else "model" }
                ) { msg ->
                    ImmutableMessageBubble(message = msg)
                }
            }

            if (state.isStreaming) {
                item(key = "streaming_assistant_row", contentType = "streaming") {
                    StreamingAssistantRow(streamingTextFlow = viewModel.streamingText)
                }
            }

            if (state.errorMessage != null) {
                item(key = "error_retry", contentType = "error") {
                    ErrorRetryCard(
                        message = state.errorMessage ?: "Unable to reach Med Z AI.",
                        onRetry = { viewModel.clearError() }
                    )
                }
            }

            if (voiceStatusNotice != null) {
                item(key = "voice_notice", contentType = "notice") {
                    Text(
                        text = voiceStatusNotice!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkSecondary,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            }
        }

        // 2. Sticky Frosted-Glass iOS Top Header
        AssistantIosHeader(
            hasMessages = state.messages.isNotEmpty(),
            attachedCount = selectedContextItems.size,
            isStreaming = state.isStreaming,
            onOpenContextPicker = { showContextPickerSheet = true },
            onClearChat = { showClearDialog = true },
            topRightProfileAction = topRightProfileAction,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .onSizeChanged { headerHeightPx = it.height }
        )

        // 3. Sleek Floating Circular "↓" Scroll-to-Bottom Button (GPU-only scale + fade)
        AnimatedVisibility(
            visible = showScrollToBottomButton,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = composerHeightDp + 12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = colors.cardSurface.copy(alpha = 0.96f),
                border = BorderStroke(0.75.dp, colors.divider),
                tonalElevation = 2.dp,
                shadowElevation = 4.dp,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable {
                        autoStickToBottom = true
                        scope.launch {
                            val total = listState.layoutInfo.totalItemsCount
                            if (total > 0) {
                                listState.animateScrollToItem(total - 1)
                            }
                        }
                    }
                    .testTag("assistant_scroll_to_bottom_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = "Scroll to latest message",
                        tint = colors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 4. Isolated Floating iOS Pill Composer (typing NEVER recomposes LazyColumn!)
        AssistantFloatingComposer(
            isStreaming = state.isStreaming,
            selectedContextItems = selectedContextItems,
            suggestedPrompts = suggestedPrompts,
            showSuggestionsRow = state.messages.isNotEmpty() || selectedContextItems.isNotEmpty(),
            dictatedTextSignal = dictatedSignal,
            onOpenContextPicker = { showContextPickerSheet = true },
            onRemoveContextItem = viewModel::removeContextItem,
            onAttachPrescription = onAttachPrescription,
            onLaunchVoiceDictation = {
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
                } catch (_: Exception) {
                    voiceStatusNotice = "Voice dictation is unavailable on this device."
                }
            },
            onSendMessage = { prompt ->
                autoStickToBottom = true
                viewModel.sendMessage(prompt)
            },
            onStopGeneration = { viewModel.stopGeneration() },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged { composerHeightPx = it.height }
        )
    }

    if (showContextPickerSheet) {
        ContextPickerBottomSheet(
            availableItems = state.availableContextItems,
            selectedIds = state.selectedContextIds,
            onToggleItem = viewModel::toggleContextItem,
            onClearAll = viewModel::clearSelectedContext,
            onDismiss = { showContextPickerSheet = false }
        )
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Start New Chat?") },
            text = { Text("This clears all saved Ask Med Z messages for this profile.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        viewModel.clearChatHistory()
                    }
                ) {
                    Text("Clear Chat", color = colors.danger, fontWeight = FontWeight.Bold)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContextPickerBottomSheet(
    availableItems: List<AttachableContextItem>,
    selectedIds: Set<String>,
    onToggleItem: (String) -> Unit,
    onClearAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = MedZTheme.colors
    val grouped = remember(availableItems) { availableItems.groupBy { it.category } }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = colors.cardSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Attach Health Context",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = colors.inkPrimary
                    )
                    Text(
                        text = "Select real records from your vault to share with this message only.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary
                    )
                }
                if (selectedIds.isNotEmpty()) {
                    TextButton(onClick = onClearAll) {
                        Text("Clear", color = colors.accent, fontWeight = FontWeight.Bold)
                    }
                }
            }

            ContextCategory.entries.forEach { category ->
                val items = grouped[category].orEmpty()
                val icon = categoryIcon(category)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = category.title,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = colors.inkPrimary
                        )
                    }

                    if (items.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.iconButtonBg.copy(alpha = 0.55f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = colors.inkMuted,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = category.emptyHint,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.inkMuted
                            )
                        }
                    } else {
                        items.forEach { item ->
                            val isSelected = item.id in selectedIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        if (isSelected) colors.accent.copy(alpha = 0.14f)
                                        else colors.iconButtonBg.copy(alpha = 0.7f)
                                    )
                                    .clickable { onToggleItem(item.id) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("context_picker_item_${item.id}"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isSelected) Icons.Outlined.CheckCircle else Icons.Outlined.RadioButtonUnchecked,
                                    contentDescription = if (isSelected) "Selected" else "Not selected",
                                    tint = if (isSelected) colors.accent else colors.inkSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.chipLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.inkPrimary
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.inkSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.divider)

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(MedZRadii.chip),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.tabActiveBg,
                    contentColor = colors.tabActiveIcon
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("context_picker_done_button")
            ) {
                Text(
                    text = if (selectedIds.isEmpty()) "Done (Keep Private)" else "Attach ${selectedIds.size} Item${if (selectedIds.size == 1) "" else "s"}",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

private fun categoryIcon(category: ContextCategory): ImageVector = when (category) {
    ContextCategory.LAB_REPORTS -> Icons.Outlined.Description
    ContextCategory.MEDICATIONS -> Icons.Outlined.Medication
    ContextCategory.VITALS_7D -> Icons.Outlined.MonitorHeart
    ContextCategory.SYMPTOMS_7D -> Icons.Outlined.Mood
}
