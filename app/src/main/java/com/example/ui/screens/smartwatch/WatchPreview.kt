package com.example.ui.screens.smartwatch

import android.annotation.SuppressLint
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.R
import com.example.data.model.HealthMetric
import com.example.data.model.MetricSource
import com.example.ui.components.motionAllowed
import com.example.ui.theme.MedZTheme
import com.example.ui.theme.MedZVisualTheme
import com.example.wearables.BleConnectionStatus
import com.example.wearables.BleUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

internal fun List<HealthMetric>.watchSteps(today: String): Int? = asSequence()
    .filter { it.source == MetricSource.HEALTH_CONNECT && it.date == today && (it.steps ?: -1) >= 0 }
    .maxByOrNull { it.effectiveRecordedAtMs }?.steps

@Composable
private fun watchClock(pattern: String): String {
    val text by produceState("") {
        while (true) {
            value = SimpleDateFormat(pattern, Locale.US).format(Date())
            delay(60_000 - System.currentTimeMillis() % 60_000)
        }
    }
    return text
}

@Composable
internal fun todaySteps(metrics: List<HealthMetric>): Int? {
    val date = watchClock("yyyy-MM-dd")
    return remember(metrics, date) { if (date.isEmpty()) null else metrics.watchSteps(date) }
}

internal val BleUiState.watchBpm: Int?
    get() = liveBpm?.takeIf { connectionStatus == BleConnectionStatus.STREAMING && it > 0 }

internal class WatchPreview {
    var turn by mutableFloatStateOf(0f)
    val drag = Modifier.pointerInput(this) {
        detectHorizontalDragGestures(
            onDragEnd = { turn = 0f },
            onDragCancel = { turn = 0f }
        ) { _, delta -> turn = (turn + 2f * delta / size.width).coerceIn(-1f, 1f) }
    }
}

@Composable
private fun Standby(preview: WatchPreview, ble: BleUiState, steps: Int?, small: Boolean = false) {
    val rotation by animateFloatAsState(preview.turn * 35f, label = "watchTurn")
    val time = watchClock("HH:mm")
    val face = if (ble.isScanning) "◎" else (ble.watchBpm ?: steps)?.toString() ?: time
    Box(Modifier.fillMaxSize().graphicsLayer { rotationY = rotation }, contentAlignment = Alignment.Center) {
        Image(painterResource(R.drawable.medz_watch), null, Modifier.fillMaxSize())
        Text(face, color = Color(0xFFB5C2D5), fontSize = if (small) 5.sp else 14.sp,
            fontWeight = FontWeight.Bold, maxLines = 1,
            modifier = Modifier.offset(x = if (small) (-3).dp else (-9).dp, y = if (small) (-1).dp else (-3).dp)
                .graphicsLayer { rotationZ = -12f })
    }
}

@Composable
internal fun WatchThumbnail(preview: WatchPreview, ble: BleUiState, steps: Int?) {
    Box(Modifier.size(44.dp, 53.dp).then(preview.drag)) {
        Standby(preview, ble, steps, small = true)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun WatchModel(preview: WatchPreview, ble: BleUiState, connected: Boolean, steps: Int?) {
    val state by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val quiet = !motionAllowed()
    val pastel = MedZTheme.colors.visualTheme == MedZVisualTheme.PASTEL
    val host = LocalView.current
    val supported = remember(host) {
        host.isHardwareAccelerated && (Build.VERSION.SDK_INT < 26 || WebView.getCurrentWebViewPackage() != null)
    }
    var visible by remember { mutableStateOf(false) }
    Box(Modifier.size(125.dp, 150.dp).onGloballyPositioned { visible = !it.boundsInWindow().isEmpty }) {
        var ready by remember(state) { mutableStateOf(false) }
        if (supported && state == Lifecycle.State.RESUMED) {
            var web by remember { mutableStateOf<WebView?>(null) }
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { context ->
                    WebView(context).apply {
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        importantForAccessibility = android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO
                        settings.apply {
                            javaScriptEnabled = true
                            allowFileAccess = false
                            allowContentAccess = false
                            blockNetworkLoads = true
                        }
                        webChromeClient = object : WebChromeClient() {
                            override fun onReceivedTitle(view: WebView, title: String?) {
                                if (title == "Watch ready") ready = true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView, url: String) {
                                web = view
                            }
                        }
                        loadUrl("file:///android_asset/watch/index.html")
                    }
                },
                onRelease = { view ->
                    web = null
                    preview.turn = 0f
                    var destroyed = false
                    val destroy = Runnable {
                        if (!destroyed) view.destroy()
                        destroyed = true
                    }
                    val main = Handler(Looper.getMainLooper())
                    main.postDelayed(destroy, 500)
                    view.evaluateJavascript("window.disposeWatch?.()") {
                        main.removeCallbacks(destroy)
                        destroy.run()
                    }
                }
            )
            LaunchedEffect(web, visible, quiet, pastel, ble.isScanning, connected, ble.watchBpm, steps) {
                val view = web ?: return@LaunchedEffect
                val args = "$visible,$quiet,$pastel,${ble.isScanning},$connected,${ble.watchBpm},$steps"
                view.evaluateJavascript("window.setWatch?.($args)", null)
            }
            LaunchedEffect(web) {
                val view = web ?: return@LaunchedEffect
                snapshotFlow { preview.turn }.collect { view.evaluateJavascript("window.turnWatch?.($it)", null) }
            }
        }
        if (!ready) Standby(preview, ble, steps)
        // Compose arbitrates horizontal gestures, leaving vertical drags to the LazyColumn.
        Box(Modifier.matchParentSize().then(preview.drag))
    }
}
