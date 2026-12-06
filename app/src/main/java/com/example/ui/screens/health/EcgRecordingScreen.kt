package com.example.ui.screens.health

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AnimatedVitalNumber
import com.example.ui.components.CircularProgressRing
import com.example.ui.components.EcgWaveformCanvas
import com.example.ui.components.RoundIconButton
import com.example.ui.theme.MedZRadii
import com.example.ui.theme.MedZTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Interactive 30-second manual Pulse Cadence Timer modeled after Reference 2 (left screen).
 * Computes real BPM and R-R intervals (ms) strictly from the user's actual timed pulse taps.
 * Never animates a synthetic ECG waveform when idle—plots a flat baseline until real taps are recorded.
 */
@Composable
fun EcgRecordingScreen(
    onBack: () -> Unit,
    onSaveBpm: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MedZTheme.colors
    val haptic = LocalHapticFeedback.current

    val totalSeconds = 30
    var elapsedSeconds by remember { mutableIntStateOf(0) }
    var isRunning by remember { mutableStateOf(false) }
    var wavePhase by remember { mutableFloatStateOf(0f) }
    var savedConfirmation by remember { mutableStateOf(false) }

    val tapTimestamps = remember { mutableStateListOf<Long>() }
    val rrIntervalsMs = remember { mutableStateListOf<Int>() }

    // Computed real BPM from recent R-R intervals
    val computedBpm: Int? = remember(rrIntervalsMs.size) {
        if (rrIntervalsMs.isEmpty()) null
        else {
            val avgRr = rrIntervalsMs.takeLast(8).average()
            if (avgRr > 0) (60_000.0 / avgRr).roundToInt().coerceIn(35, 220) else null
        }
    }

    // 1-second session countdown timer (no fake waveform animation loop)
    LaunchedEffect(isRunning) {
        while (isRunning && elapsedSeconds < totalSeconds) {
            delay(1000L)
            elapsedSeconds += 1
            if (elapsedSeconds >= totalSeconds) {
                isRunning = false
            }
        }
    }

    val remaining = (totalSeconds - elapsedSeconds).coerceAtLeast(0)
    val timeLabel = String.format(Locale.US, "00:%02d", remaining)
    val progress = elapsedSeconds.toFloat() / totalSeconds.toFloat()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RoundIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.testTag("ecg_back_button")
                )
                Text(
                    text = "Pulse Timer",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = colors.inkPrimary
                )
                RoundIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Reset recording",
                    onClick = {
                        isRunning = false
                        elapsedSeconds = 0
                        tapTimestamps.clear()
                        rrIntervalsMs.clear()
                        savedConfirmation = false
                    },
                    modifier = Modifier.testTag("ecg_reset_button")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mandatory Non-Medical Diagnosis Disclosure Pill
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(MedZRadii.chip))
                    .background(colors.cardSurface)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("ecg_not_medical_disclaimer"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Manual tap counter • Not a medical diagnosis or real ECG",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.inkSecondary
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Huge BPM readout
            if (computedBpm != null) {
                AnimatedVitalNumber(
                    targetValue = computedBpm,
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 68.sp),
                    color = colors.inkPrimary
                )
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp, lineHeight = 68.sp),
                    color = colors.inkPrimary
                )
            }
            Text(
                text = "bpm",
                style = MaterialTheme.typography.titleMedium,
                color = colors.inkSecondary
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Real R-R interval ms header ticks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                val recentThree = rrIntervalsMs.takeLast(3)
                if (recentThree.isEmpty()) {
                    Text(
                        text = "Beat intervals (ms) appear only as you tap your real pulse",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.inkMuted
                    )
                } else {
                    recentThree.forEach { ms ->
                        Text(
                            text = "$ms ms",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.inkSecondary,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Flat baseline when idle; plots beat cadence strictly when real taps are captured
            EcgWaveformCanvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp),
                lineColor = colors.accent,
                phase = wavePhase,
                cycles = 2.4f,
                strokeWidth = 2.4.dp,
                showCursorDot = computedBpm != null,
                showBaseline = false,
                isFlatLine = rrIntervalsMs.isEmpty()
            )

            Spacer(modifier = Modifier.weight(1f))

            // Circular Orange Progress Timer with Pause/Play
            CircularProgressRing(
                progress = if (progress == 0f && !isRunning) 0.04f else progress,
                timeLabel = timeLabel,
                isRunning = isRunning,
                onTogglePause = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    if (elapsedSeconds >= totalSeconds) {
                        elapsedSeconds = 0
                        tapTimestamps.clear()
                        rrIntervalsMs.clear()
                    }
                    isRunning = !isRunning
                },
                accentColor = colors.accent,
                modifier = Modifier.testTag("ecg_progress_ring")
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Place two fingers on your wrist or neck and tap in rhythm with each heartbeat.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp)
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Real Pulse Tapper Button + Save Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        if (!isRunning && elapsedSeconds < totalSeconds) {
                            isRunning = true
                        }
                        val now = System.currentTimeMillis()
                        val prev = tapTimestamps.lastOrNull()
                        if (prev != null) {
                            val delta = (now - prev).toInt()
                            if (delta in 260..2000) {
                                rrIntervalsMs.add(delta)
                            }
                        }
                        tapTimestamps.add(now)
                        wavePhase = (wavePhase + 0.14f) % 1f
                    },
                    shape = RoundedCornerShape(MedZRadii.chip),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("ecg_tap_beat_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Tap Beat (${tapTimestamps.size})",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (computedBpm != null && rrIntervalsMs.size >= 2) {
                    OutlinedButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            isRunning = false
                            onSaveBpm(computedBpm)
                            savedConfirmation = true
                        },
                        shape = RoundedCornerShape(MedZRadii.chip),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("ecg_save_bpm_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (savedConfirmation) "Saved" else "Save",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}
