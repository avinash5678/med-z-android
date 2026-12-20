package com.example.ui.screens.assistant

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.MedZBrandLogo
import com.example.ui.components.MedZCard
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.AssistantMessageUi
import com.example.util.AttachableContextItem
import com.example.util.ChatMarkdownBlock
import com.example.util.MarkdownChatFormatter
import com.example.util.MarkdownSpan
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.PI
import kotlin.math.sin

private val UserBubbleShape = RoundedCornerShape(
    topStart = 20.dp,
    topEnd = 20.dp,
    bottomStart = 20.dp,
    bottomEnd = 6.dp
)

private val AiBubbleShape = RoundedCornerShape(
    topStart = 20.dp,
    topEnd = 20.dp,
    bottomStart = 6.dp,
    bottomEnd = 20.dp
)

@Composable
internal fun AssistantIosHeader(
    hasMessages: Boolean,
    attachedCount: Int,
    isStreaming: Boolean,
    onOpenContextPicker: () -> Unit,
    onClearChat: () -> Unit,
    topRightProfileAction: @Composable () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val headerBg = colors.tabBarBg

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = headerBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    MedZBrandLogo(
                        size = 38.dp,
                        cornerRadius = 11.dp,
                        contentDescription = "Med Z AI",
                        modifier = Modifier.testTag("assistant_header_brand_logo")
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Ask Med Z",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp
                            ),
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = when {
                                isStreaming -> "AI Health Companion • Replying…"
                                attachedCount > 0 -> "AI Health Companion • $attachedCount record${if (attachedCount > 1) "s" else ""} attached"
                                else -> "AI Health Companion • Informational Only"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isStreaming) colors.accent else colors.inkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onOpenContextPicker,
                        modifier = Modifier.testTag("assistant_context_privacy_row")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Shield,
                            contentDescription = if (attachedCount > 0) "Edit attached context ($attachedCount)" else "Attach private vault context",
                            tint = if (attachedCount > 0) colors.statusGood else colors.inkSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    if (hasMessages) {
                        IconButton(
                            onClick = onClearChat,
                            modifier = Modifier.testTag("assistant_clear_history_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Clear / New Chat",
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    topRightProfileAction()
                }
            }
            HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
        }
    }
}

@Composable
internal fun AssistantEmergencyCard(
    message: String,
    onCallEmergency: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    MedZCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("assistant_emergency_banner"),
        containerColor = colors.danger.copy(alpha = 0.13f),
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
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onCallEmergency,
                    shape = RoundedCornerShape(MedZRadii.chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.danger,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.Phone, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Call 112 / Emergency", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.height(48.dp)
                ) {
                    Text("Dismiss", color = colors.inkSecondary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssistantEmptyState(
    suggestions: List<String>,
    onSelectPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 36.dp, bottom = 12.dp)
            .testTag("assistant_empty_state"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        MedZBrandLogo(
            size = 76.dp,
            cornerRadius = 22.dp,
            contentDescription = "Med Z Health Companion",
            modifier = Modifier.testTag("assistant_empty_brand_logo")
        )

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 12.dp)
        ) {
            Text(
                text = "How can I help today?",
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.3).sp
                ),
                color = colors.inkPrimary,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Ask about symptoms, medications, or attach saved lab reports and vitals using + below.",
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 21.sp),
                color = colors.inkSecondary,
                textAlign = TextAlign.Center
            )
        }

        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            suggestions.take(4).forEachIndexed { idx, prompt ->
                Surface(
                    shape = RoundedCornerShape(MedZRadii.chip),
                    color = colors.cardSurface,
                    border = BorderStroke(0.75.dp, colors.divider),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .clickable { onSelectPrompt(prompt) }
                        .testTag("assistant_empty_suggestion_$idx")
                ) {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.inkPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun ImmutableMessageBubble(
    message: AssistantMessageUi,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val isUser = message.isUser
    val hasSharedContext = isUser && (message.contextLabels.isNotEmpty() || !message.contextSummary.isNullOrBlank())
    var expandedContext by remember(message.stableId) { mutableStateOf(false) }
    var copiedJustNow by remember(message.stableId) { mutableStateOf(false) }

    LaunchedEffect(copiedJustNow) {
        if (copiedJustNow) {
            delay(1800L)
            copiedJustNow = false
        }
    }

    val aiSurfaceColor = Color(0xFFFFFFFF)
    val userBubbleColor = colors.accent

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val bubbleMaxWidth = (maxWidth * 0.78f).coerceAtLeast(240.dp)

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
        ) {
            if (hasSharedContext) {
                Row(
                    modifier = Modifier
                        .padding(bottom = 4.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(MedZRadii.chip))
                        .background(colors.cardSurface)
                        .border(0.75.dp, colors.divider, RoundedCornerShape(MedZRadii.chip))
                        .clickable { expandedContext = !expandedContext }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                        .testTag("chat_context_shared_badge"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Shield,
                        contentDescription = null,
                        tint = colors.statusGood,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "Context shared (${message.contextLabels.size.coerceAtLeast(1)})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.inkPrimary
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Icon(
                        imageVector = if (expandedContext) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (expandedContext) "Collapse shared context" else "Expand shared context",
                        tint = colors.inkSecondary,
                        modifier = Modifier.size(14.dp)
                    )
                }

                AnimatedVisibility(visible = expandedContext) {
                    Surface(
                        modifier = Modifier
                            .widthIn(max = bubbleMaxWidth)
                            .padding(bottom = 6.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = colors.cardSurface,
                        border = BorderStroke(0.75.dp, colors.divider)
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "Read-only records shared with this prompt:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = colors.inkSecondary
                            )
                            val detailText = message.contextSummary?.takeIf { it.isNotBlank() }
                                ?: message.contextLabels.joinToString("\n• ", prefix = "• ")
                            Text(
                                text = detailText,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.inkPrimary
                            )
                        }
                    }
                }
            }

            if (isUser) {
                Surface(
                    modifier = Modifier.widthIn(max = bubbleMaxWidth),
                    shape = UserBubbleShape,
                    color = userBubbleColor,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineHeight = 22.sp
                        ),
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 11.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.widthIn(max = bubbleMaxWidth),
                    horizontalAlignment = Alignment.Start
                ) {
                    Surface(
                        shape = AiBubbleShape,
                        color = aiSurfaceColor,
                        border = BorderStroke(0.75.dp, colors.divider.copy(alpha = 0.7f)),
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp
                    ) {
                        FormattedMarkdownBody(
                            markdown = message.content,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp)
                        )
                    }

                    // Subtle iOS-style copy response pill with 48.dp touch target
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(MedZRadii.chip))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                clipboard.setText(AnnotatedString(message.content))
                                copiedJustNow = true
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("assistant_copy_button_${message.stableId}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (copiedJustNow) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                            contentDescription = if (copiedJustNow) "Copied response" else "Copy response",
                            tint = if (copiedJustNow) colors.statusGood else colors.inkMuted,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (copiedJustNow) "Copied" else "Copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (copiedJustNow) colors.statusGood else colors.inkMuted
                        )
                    }
                }
            }
        }
    }
}

/**
 * Collects streamingText in its own leaf composable so parent LazyColumn completed bubbles NEVER recompose.
 */
@Composable
internal fun StreamingAssistantRow(
    streamingTextFlow: StateFlow<String>,
    modifier: Modifier = Modifier
) {
    val partialText by streamingTextFlow.collectAsState()
    val colors = MedZTheme.colors
    val aiSurfaceColor = Color(0xFFFFFFFF)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val bubbleMaxWidth = (maxWidth * 0.78f).coerceAtLeast(240.dp)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start
        ) {
            Surface(
                modifier = Modifier.widthIn(max = bubbleMaxWidth),
                shape = AiBubbleShape,
                color = aiSurfaceColor,
                border = BorderStroke(0.75.dp, colors.divider.copy(alpha = 0.7f)),
                tonalElevation = 0.dp,
                shadowElevation = 0.dp
            ) {
                if (partialText.isBlank()) {
                    TypingDotsIndicator(
                        dotColor = colors.inkSecondary,
                        modifier = Modifier
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("assistant_typing_indicator")
                    )
                } else {
                    FormattedMarkdownBody(
                        markdown = partialText,
                        modifier = Modifier.padding(horizontal = 15.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TypingDotsIndicator(
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "ios_typing_dots")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1050, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "typing_phase"
    )
    val maxBouncePx = with(LocalDensity.current) { 3.5.dp.toPx() }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (idx in 0 until 3) {
            val offsetPhase = phase - idx * 0.9f
            val wave = ((sin(offsetPhase) + 1f) * 0.5f)
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .graphicsLayer {
                        translationY = -wave * maxBouncePx
                        alpha = 0.35f + wave * 0.65f
                    }
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
    }
}

@Composable
internal fun FormattedMarkdownBody(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val blocks = remember(markdown) { MarkdownChatFormatter.parseBlocks(markdown) }
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        lineHeight = 22.sp,
        color = colors.inkPrimary
    )
    val codeBg = Color(0xFFE5E5EA)

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is ChatMarkdownBlock.Heading -> {
                    val text = remember(block.spans, colors.inkPrimary) {
                        buildSpanAnnotatedString(block.spans, codeBg)
                    }
                    Text(
                        text = text,
                        style = when (block.level) {
                            1 -> MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, lineHeight = 24.sp)
                            else -> MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, lineHeight = 21.sp)
                        },
                        color = colors.inkPrimary
                    )
                }

                is ChatMarkdownBlock.Paragraph -> {
                    val text = remember(block.spans, colors.inkPrimary) {
                        buildSpanAnnotatedString(block.spans, codeBg)
                    }
                    Text(text = text, style = bodyStyle)
                }

                is ChatMarkdownBlock.Bullet -> {
                    val text = remember(block.spans, colors.inkPrimary) {
                        buildSpanAnnotatedString(block.spans, codeBg)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = "•",
                            style = bodyStyle.copy(fontWeight = FontWeight.Bold),
                            color = colors.accent
                        )
                        Text(
                            text = text,
                            style = bodyStyle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is ChatMarkdownBlock.Numbered -> {
                    val text = remember(block.spans, colors.inkPrimary) {
                        buildSpanAnnotatedString(block.spans, codeBg)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = block.numberLabel,
                            style = bodyStyle.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent
                        )
                        Text(
                            text = text,
                            style = bodyStyle,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is ChatMarkdownBlock.CompactTable -> {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.cardSurface.copy(alpha = 0.7f),
                        border = BorderStroke(0.75.dp, colors.divider),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                block.headers.forEach { h ->
                                    Text(
                                        text = h,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.inkPrimary,
                                        modifier = Modifier.widthIn(min = 68.dp)
                                    )
                                }
                            }
                            HorizontalDivider(thickness = 0.75.dp, color = colors.divider)
                            block.rows.forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    row.forEach { cell ->
                                        Text(
                                            text = cell,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.inkSecondary,
                                            modifier = Modifier.widthIn(min = 68.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildSpanAnnotatedString(
    spans: List<MarkdownSpan>,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    spans.forEach { span ->
        when {
            span.isCode -> {
                pushStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        background = codeBg
                    )
                )
                append(span.text)
                pop()
            }
            span.isBold -> {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(span.text)
                pop()
            }
            span.isItalic -> {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(span.text)
                pop()
            }
            else -> append(span.text)
        }
    }
}

/**
 * Isolated composer child composable so typing in the input field NEVER triggers recompositions on the LazyColumn!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssistantFloatingComposer(
    isStreaming: Boolean,
    selectedContextItems: List<AttachableContextItem>,
    suggestedPrompts: List<String>,
    showSuggestionsRow: Boolean,
    dictatedTextSignal: Pair<Int, String>?,
    onOpenContextPicker: () -> Unit,
    onRemoveContextItem: (String) -> Unit,
    onAttachPrescription: () -> Unit,
    onLaunchVoiceDictation: () -> Unit,
    onSendMessage: (String) -> Unit,
    onStopGeneration: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val haptic = LocalHapticFeedback.current
    var inputText by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(dictatedTextSignal) {
        val text = dictatedTextSignal?.second
        if (!text.isNullOrBlank()) {
            inputText = text
        }
    }

    val isImeVisible = WindowInsets.isImeVisible
    val frostedBg = colors.tabBarBg
    val pillSurface = Color(0xFFFFFFFF)

    fun submitCurrent() {
        val trimmed = inputText.trim()
        if (trimmed.isNotEmpty() && !isStreaming) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            inputText = ""
            onSendMessage(trimmed)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = frostedBg,
        tonalElevation = 0.dp,
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(bottom = if (isImeVisible) 4.dp else 82.dp)
        ) {
            HorizontalDivider(thickness = 0.75.dp, color = colors.divider)

            // Context-aware suggestion chips when user attached records or chat has history
            if (showSuggestionsRow && suggestedPrompts.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(suggestedPrompts, key = { it }) { prompt ->
                        Surface(
                            shape = RoundedCornerShape(MedZRadii.chip),
                            color = colors.cardSurface,
                            border = BorderStroke(0.75.dp, colors.divider),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .clickable {
                                    if (!isStreaming) onSendMessage(prompt)
                                }
                        ) {
                            Text(
                                text = prompt,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Medium,
                                color = colors.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            // Attached context pills bar (only visible when items attached or toggled)
            if (selectedContextItems.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("assistant_attach_context_bar"),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(selectedContextItems, key = { it.id }) { attached ->
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(MedZRadii.chip))
                                .background(colors.accent.copy(alpha = 0.14f))
                                .border(0.75.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(MedZRadii.chip))
                                .clickable { onRemoveContextItem(attached.id) }
                                .padding(start = 10.dp, end = 8.dp, top = 6.dp, bottom = 6.dp)
                                .testTag("attached_context_chip_${attached.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = attached.chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove ${attached.chipLabel}",
                                tint = colors.accent,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            // Floating iOS Pill Input Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // "+" Attach Health Context button
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(
                            if (selectedContextItems.isNotEmpty()) colors.accent.copy(alpha = 0.16f)
                            else pillSurface
                        )
                        .border(
                            0.75.dp,
                            if (selectedContextItems.isNotEmpty()) colors.accent else colors.divider,
                            CircleShape
                        )
                        .clickable(onClick = onOpenContextPicker)
                        .testTag("assistant_attach_context_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Attach Context",
                        tint = if (selectedContextItems.isNotEmpty()) colors.accent else colors.inkPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Auto-expanding 1-to-4-line iOS Pill Input Container
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(24.dp),
                    color = pillSurface,
                    border = BorderStroke(0.75.dp, colors.divider),
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (inputText.isEmpty()) {
                                Text(
                                    text = if (selectedContextItems.isNotEmpty()) {
                                        "Ask about attached records..."
                                    } else {
                                        "Message Med Z..."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.inkMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = inputText,
                                onValueChange = { inputText = it },
                                textStyle = TextStyle(
                                    color = colors.inkPrimary,
                                    fontSize = 15.sp,
                                    lineHeight = 20.sp
                                ),
                                cursorBrush = SolidColor(colors.accent),
                                maxLines = 4,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(onSend = { submitCurrent() }),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onPreviewKeyEvent { event ->
                                        if (event.type == KeyEventType.KeyDown &&
                                            event.key == Key.Enter &&
                                            !event.isShiftPressed
                                        ) {
                                            submitCurrent()
                                            true
                                        } else {
                                            false
                                        }
                                    }
                                    .testTag("assistant_message_input")
                            )
                        }

                        IconButton(
                            onClick = onAttachPrescription,
                            modifier = Modifier.testTag("assistant_attach_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AttachFile,
                                contentDescription = "Scan prescription",
                                tint = colors.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Right circular iOS Action Button: Stop (when streaming) -> Send ↑ (when text) -> Mic (when empty)
                when {
                    isStreaming -> {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.inkPrimary)
                                .clickable(onClick = onStopGeneration)
                                .testTag("assistant_stop_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Stop generating",
                                tint = colors.canvasTop,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    inputText.isNotBlank() -> {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(colors.accent)
                                .clickable { submitCurrent() }
                                .testTag("assistant_send_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ArrowUpward,
                                contentDescription = "Send message",
                                tint = Color.White,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }

                    else -> {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(pillSurface)
                                .border(0.75.dp, colors.divider, CircleShape)
                                .clickable(onClick = onLaunchVoiceDictation)
                                .testTag("assistant_mic_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Mic,
                                contentDescription = "Voice input",
                                tint = colors.inkPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            Text(
                text = "Informational only — not medical advice. Call 112 / 108 in emergencies.",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = colors.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 4.dp)
            )
        }
    }
}
