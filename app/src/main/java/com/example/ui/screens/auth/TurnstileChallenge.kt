package com.example.ui.screens.auth

import android.annotation.SuppressLint
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.delay
import org.json.JSONTokener
import java.io.ByteArrayInputStream

internal fun allowedChallengeUrl(uri: Uri, page: String, main: Boolean): Boolean {
    if (uri.toString() == page) return true
    if (main) return false
    return uri.toString() in setOf("about:blank", "about:srcdoc") ||
        (uri.scheme == "https" && uri.encodedAuthority == "challenges.cloudflare.com")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
internal fun TurnstileChallenge(
    verifying: Boolean,
    onCancel: (String?) -> Unit,
    onProof: (String) -> Unit
) {
    val action = if (verifying) "otp_verify" else "otp_send"
    val page = "https://auth.med-z.store/challenge?action=$action"
    var browser by remember { mutableStateOf<WebView?>(null) }
    var failed by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    val cancel by rememberUpdatedState(onCancel)
    val complete by rememberUpdatedState(onProof)

    Text("Complete the security check to continue.")
    AndroidView(
        modifier = Modifier.fillMaxWidth().height(190.dp),
        onReset = null,
        factory = { context ->
            FrameLayout(context).apply {
                try {
                    val web = WebView(context)
                    browser = web
                    addView(web)
                    web.settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        cacheMode = WebSettings.LOAD_NO_CACHE
                        setSupportMultipleWindows(false)
                    }
                    web.webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest) =
                            !allowedChallengeUrl(request.url, page, request.isForMainFrame)

                        override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                            if (allowedChallengeUrl(request.url, page, request.isForMainFrame)) null
                            else WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(byteArrayOf()))

                        override fun onReceivedHttpError(view: WebView, request: WebResourceRequest, response: WebResourceResponse) {
                            if (request.isForMainFrame) failed = true
                        }

                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
                            if (request.isForMainFrame) failed = true
                        }
                    }
                    web.loadUrl(page)
                } catch (_: RuntimeException) {
                    failed = true
                }
            }
        },
        onRelease = { frame ->
            finished = true
            frame.removeAllViews()
            browser?.destroy()
            browser = null
        }
    )
    // Read only the trusted top-level document. No native bridge is exposed to frames.
    LaunchedEffect(browser, failed) {
        val web = browser
        if (!failed && web == null) return@LaunchedEffect
        if (!failed && web != null) {
            repeat(240) {
                delay(500)
                if (finished) return@LaunchedEffect
                if (web.url == page) {
                    web.evaluateJavascript(
                        "location.href === '$page' && document.querySelector('[name=cf-turnstile-response]')?.value",
                    ) { raw ->
                        if (finished || web.url != page || raw.isNullOrBlank()) return@evaluateJavascript
                        val token = runCatching { JSONTokener(raw).nextValue() as? String }.getOrNull()
                        if (!token.isNullOrBlank() && token.length <= 2048) {
                            finished = true
                            complete(token)
                        }
                    }
                }
            }
        }
        if (!finished) {
            finished = true
            cancel("Security check unavailable or timed out. Check your connection and retry.")
        }
    }
    TextButton(onClick = {
        if (!finished) {
            finished = true
            cancel(null)
        }
    }) { Text("Cancel check") }
}
