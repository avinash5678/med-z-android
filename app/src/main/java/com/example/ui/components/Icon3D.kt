package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme

enum class Icon3DName(val orange: Int, val pastel: Int) {
    WATCH(R.drawable.medz_watch, R.drawable.medz_watch),
    SCAN_RX(R.drawable.medz_scan_rx, R.drawable.medz_scan_rx_pastel),
    TRACK_HEALTH(R.drawable.medz_track_health, R.drawable.medz_track_health_pastel),
    MEDICINES(R.drawable.medz_medicines, R.drawable.medz_medicines_pastel),
    LAB_TESTS(R.drawable.medz_lab_tests, R.drawable.medz_lab_tests_pastel),
    HEALTH_CONNECT(R.drawable.medz_health_connect, R.drawable.medz_health_connect_pastel),
    BLUETOOTH_LE(R.drawable.medz_bluetooth_le, R.drawable.medz_bluetooth_le_pastel),
    DOCTOR_VISIT_BRIEF(R.drawable.medz_doctor_visit_brief, R.drawable.medz_doctor_visit_brief_pastel)
}

@Composable
fun Icon3D(
    name: Icon3DName,
    modifier: Modifier,
    theme: MedZVisualTheme = MedZTheme.colors.visualTheme,
    interactions: MutableInteractionSource? = null
) {
    val assets = LocalContext.current.assets
    val custom = remember(assets, name) {
        val files = runCatching { assets.list("") }.getOrNull().orEmpty()
        val key = name.name.lowercase()
        listOf("$key.png", "$key.webp").firstOrNull { it in files }
    }
    val source = interactions ?: remember { MutableInteractionSource() }
    val hover by source.collectIsHoveredAsState()
    val press by source.collectIsPressedAsState()
    var touched by remember { mutableStateOf(false) }
    val lift by animateFloatAsState(if (press || touched) -1f else if (hover) 1f else 0f, label = "iconTilt")
    val art = modifier.then(if (interactions != null) Modifier else Modifier.hoverable(source).pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            touched = true
            try { waitForUpOrCancellation() } finally { touched = false }
        }
    }).graphicsLayer {
        cameraDistance = 500f * density
        rotationX = -8f * lift
        rotationY = 12f * lift
        translationY = -2f * density * lift
        scaleX = 1f + .06f * lift
        scaleY = scaleX
    }
    val fallback = painterResource(if (theme == MedZVisualTheme.PASTEL) name.pastel else name.orange)
    if (custom == null) Image(fallback, null, art)
    else AsyncImage("file:///android_asset/$custom", null, art, placeholder = fallback, error = fallback)
}
