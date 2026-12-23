package com.example.ui.screens.auth

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassButton
import com.example.data.repository.EmailOtp
import com.google.firebase.auth.AuthCredential
import com.google.firebase.functions.FirebaseFunctionsException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun EmailOtpForm(
    accountEmail: String?,
    onDismiss: () -> Unit,
    onVerify: suspend (AuthCredential) -> Unit
) {
    val scope = rememberCoroutineScope()
    var address by remember { mutableStateOf(accountEmail ?: "") }
    var code by remember { mutableStateOf("") }
    var challenge by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var pendingCheck by remember { mutableStateOf<Boolean?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var remaining by remember { mutableIntStateOf(0) }
    val email = address.trim()
    val sent = challenge != null

    LaunchedEffect(challenge) {
        if (challenge == null) return@LaunchedEffect
        val deadline = SystemClock.elapsedRealtime() + 60_000
        do {
            delay(1000)
            remaining = ((deadline - SystemClock.elapsedRealtime() + 999) / 1000).toInt().coerceAtLeast(0)
        } while (remaining > 0)
    }

    fun submit(verifying: Boolean, proof: String) {
        if (busy) return
        pendingCheck = null
        val id = challenge
        busy = true
        error = null
        scope.launch {
            try {
                if (!verifying) {
                    challenge = EmailOtp.send(email, proof)
                    code = ""
                    remaining = 60
                } else {
                    onVerify(EmailOtp.verify(email, checkNotNull(id), code, proof))
                    onDismiss()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = when ((e as? FirebaseFunctionsException)?.code) {
                    FirebaseFunctionsException.Code.RESOURCE_EXHAUSTED -> "Too many requests. Try again later."
                    FirebaseFunctionsException.Code.INVALID_ARGUMENT -> "Check your email address."
                    FirebaseFunctionsException.Code.UNAUTHENTICATED -> "Security check failed. Try again with a fresh check."
                    FirebaseFunctionsException.Code.UNAVAILABLE -> "Email verification is unavailable. Try again later."
                    FirebaseFunctionsException.Code.PERMISSION_DENIED -> "Invalid or expired code. Use the latest code or request another."
                    else -> "Could not complete email verification. Check your connection and try again."
                }
            } finally {
                busy = false
            }
        }
    }

    val form: @Composable () -> Unit = {
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(if (accountEmail == null) "Sign in with email" else "Verify account deletion",
                style = MaterialTheme.typography.titleLarge)
            val verifying = pendingCheck
            if (verifying != null) {
                TurnstileChallenge(
                    verifying = verifying,
                    onCancel = { pendingCheck = null; error = it },
                    onProof = { submit(verifying, it) }
                )
                return@Column
            }
            if (accountEmail == null && !sent) {
                Text("Enter your email to receive a six-digit sign-in code.")
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it; error = null },
                    label = { Text("Email address") },
                    placeholder = { Text("you@example.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    enabled = !busy
                )
            } else {
                Text(if (sent) "Code sent to $email. It expires in 5 minutes." else "Send a verification code to $email to confirm deletion.")
            }
            if (sent) {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it.filter { c -> c in '0'..'9' }.take(6); error = null },
                    label = { Text("6-digit email code") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    enabled = !busy,
                    singleLine = true
                )
                TextButton(enabled = !busy && remaining == 0, onClick = { pendingCheck = false }) {
                    Text(if (remaining > 0) "Resend in ${remaining}s" else "Resend code")
                }
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            GlassButton(
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && if (sent) code.length == 6 else EmailOtp.validAddress(email),
                onClick = { pendingCheck = sent }
            ) {
                Text(when {
                    busy -> "Please wait…"
                    !sent -> "Send code"
                    accountEmail != null -> "Verify and delete"
                    else -> "Sign in"
                })
            }
            TextButton(enabled = !busy, onClick = onDismiss) { Text("Cancel") }
        }
    }
    if (accountEmail == null) {
        BackHandler { if (!busy) onDismiss() }
        form()
    } else {
        Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
            Surface(shape = MaterialTheme.shapes.extraLarge, content = form)
        }
    }
}
