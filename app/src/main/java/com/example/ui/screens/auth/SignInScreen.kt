package com.example.ui.screens.auth

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.repository.EmailOtp
import com.example.data.repository.PasswordAction
import com.example.ui.components.MedZBrandLogo
import com.example.ui.theme.MedZTheme
import com.example.ui.viewmodel.AuthUiState
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.FirebaseAuthException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private fun authError(e: Exception): String = when (e) {
    is CancellationException -> throw e
    is FirebaseNetworkException -> "Check your connection and try again."
    is FirebaseTooManyRequestsException -> "Too many attempts. Wait a while before trying again."
    is FirebaseAuthException -> when (e.errorCode) {
        "ERROR_EMAIL_ALREADY_IN_USE", "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ->
            "Try signing in with your original method or reset your password."
        "ERROR_WEAK_PASSWORD" -> "Choose a stronger password with a mix of letters, numbers and symbols."
        "ERROR_INVALID_EMAIL" -> "Enter a valid email address."
        "ERROR_OPERATION_NOT_ALLOWED" -> "Password sign-in is unavailable. Try Google or an email code."
        "ERROR_USER_DISABLED" -> "Account disabled. Contact support."
        "ERROR_INVALID_CREDENTIAL", "ERROR_WRONG_PASSWORD", "ERROR_USER_NOT_FOUND", "ERROR_INVALID_LOGIN_CREDENTIALS" ->
            "Check your email and password or use Forgot password."
        else -> "Couldn’t complete this request. Try again or sign in another way."
    }
    else -> "Couldn’t connect to Med Z. Please try again."
}

@Composable
private fun AuthPage(title: String, subtitle: String, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(modifier.fillMaxSize().background(MedZTheme.colors.backgroundBrush)
        .safeDrawingPadding().imePadding(), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MedZBrandLogo(size = 40.dp, cornerRadius = 12.dp, modifier = Modifier.testTag("sign_in_brand_logo"))
                Text("Med Z", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                    color = MedZTheme.colors.inkPrimary)
                Spacer(Modifier.weight(1f))
                Image(painterResource(R.drawable.img_heart_hero_1796569738601), null,
                    Modifier.size(88.dp, 64.dp).clip(RoundedCornerShape(22.dp)), contentScale = ContentScale.Crop)
            }
            Surface(shape = RoundedCornerShape(28.dp), color = scheme.surface, shadowElevation = 2.dp) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold)
                    Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                    content()
                }
            }
        }
    }
}

@Composable
private fun Notice(text: String, error: Boolean = true) {
    Text(text, Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = if (error) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun PrimaryAction(label: String, busy: Boolean, click: () -> Unit) {
    Button(onClick = click, enabled = !busy, modifier = Modifier.fillMaxWidth().heightIn(min = 54.dp),
        shape = RoundedCornerShape(16.dp)) {
        if (busy) {
            CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
            Spacer(Modifier.width(10.dp))
        }
        Text(if (busy) "Please wait…" else label, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun SignInScreen(
    authState: AuthUiState,
    onEmailSignIn: suspend (AuthCredential) -> Unit,
    onSignInClick: (Activity) -> Unit,
    onPassword: suspend (PasswordAction, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val activity = LocalContext.current as? Activity
    val scope = rememberCoroutineScope()
    var mode by rememberSaveable { mutableStateOf(PasswordAction.Login) }
    var otp by remember { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember(mode, otp) { mutableStateOf("") }
    var confirm by remember(mode, otp) { mutableStateOf("") }
    var visible by remember(mode, otp) { mutableStateOf(false) }
    var submitting by remember { mutableStateOf(false) }
    var error by remember(mode, otp) { mutableStateOf<String?>(null) }
    var resetSent by rememberSaveable(mode) { mutableStateOf(false) }
    var googleAttempt by remember(mode, otp) { mutableStateOf(false) }
    val busy = submitting || authState is AuthUiState.Loading
    val create = mode == PasswordAction.Create
    val reset = mode == PasswordAction.Reset
    if (otp) {
        Box(modifier.fillMaxSize().background(MedZTheme.colors.backgroundBrush).safeDrawingPadding().imePadding()
            .padding(16.dp), contentAlignment = Alignment.Center) {
            Surface(Modifier.widthIn(max = 480.dp), shape = MaterialTheme.shapes.extraLarge) {
                EmailOtpForm(null, { otp = false }, onEmailSignIn)
            }
        }
        return
    }
    BackHandler(create || reset) { if (!busy) mode = PasswordAction.Login }
    val action = when (mode) {
        PasswordAction.Create -> "Create account"
        PasswordAction.Reset -> "Send reset link"
        PasswordAction.Login -> "Sign in"
    }
    fun submit() {
        if (busy) return
        googleAttempt = false
        val address = email.trim()
        error = when {
            !EmailOtp.validAddress(address) -> "Enter a valid email address."
            !reset && password.isEmpty() -> "Enter your password."
            create && password.length < 8 -> "Use at least 8 characters."
            create && password != confirm -> "Passwords don’t match."
            else -> null
        }
        if (error != null) return
        submitting = true
        scope.launch {
            try {
                onPassword(mode, address, password)
                resetSent = reset
            } catch (e: Exception) {
                if (reset && e is FirebaseAuthException && e.errorCode == "ERROR_USER_NOT_FOUND") resetSent = true
                else error = authError(e)
            } finally {
                submitting = false
            }
        }
    }
    AuthPage(
        when { create -> "Create your account"; reset -> "Reset password"; else -> "Welcome back" },
        when {
            create -> "Use an email you can verify to keep your health records private."
            reset -> "Enter your account email to request a password reset link."
            else -> "Sign in to your Med Z health journal."
        }, modifier
    ) {
        if (resetSent) {
            Notice("If this address is eligible, a reset link is on its way. Check your inbox and spam folder.", false)
            TextButton(onClick = { resetSent = false }) { Text("Use another email") }
        } else {
            OutlinedTextField(email, { email = it; error = null; googleAttempt = false },
                Modifier.fillMaxWidth().testTag("auth_email"), enabled = !busy, singleLine = true,
                label = { Text("Email address") }, leadingIcon = { Icon(Icons.Outlined.Email, null) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email))
            if (!reset) {
                val mask = if (visible) VisualTransformation.None else PasswordVisualTransformation()
                OutlinedTextField(password, { password = it; error = null; googleAttempt = false },
                    Modifier.fillMaxWidth().testTag("auth_password"), enabled = !busy, singleLine = true,
                    label = { Text("Password") }, leadingIcon = { Icon(Icons.Outlined.Lock, null) },
                    visualTransformation = mask, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                if (visible) "Hide password" else "Show password")
                        }
                    })
                if (create) {
                    Text("Use at least 8 characters.", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(confirm, { confirm = it; error = null },
                        Modifier.fillMaxWidth().testTag("auth_confirm"), enabled = !busy, singleLine = true,
                        label = { Text("Confirm password") }, visualTransformation = mask,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password))
                } else {
                    TextButton({ mode = PasswordAction.Reset }, Modifier.align(Alignment.End), enabled = !busy) {
                        Text("Forgot password?")
                    }
                }
            }
            error?.let { Notice(it) }
            if (googleAttempt) (authState as? AuthUiState.Unauthenticated)?.errorMessage?.let { Notice(it) }
            PrimaryAction(action, busy, ::submit)
        }
        if (create || reset) {
            TextButton({ mode = PasswordAction.Login }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Back to sign in") }
        } else {
            TextButton({ mode = PasswordAction.Create }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Create account") }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HorizontalDivider(Modifier.weight(1f))
                Text("or", style = MaterialTheme.typography.labelMedium)
                HorizontalDivider(Modifier.weight(1f))
            }
            OutlinedButton({ otp = true }, Modifier.fillMaxWidth().testTag("email_sign_in_button"), enabled = !busy) {
                Icon(Icons.Outlined.MarkEmailRead, null)
                Spacer(Modifier.width(8.dp))
                Text("Use an email code")
            }
            OutlinedButton({
                activity?.let { error = null; googleAttempt = true; onSignInClick(it) }
            }, Modifier.fillMaxWidth().testTag("google_sign_in_button"), enabled = !busy && activity != null) {
                Text("Continue with Google")
            }
        }
    }
}

@Composable
internal fun VerifyEmailScreen(
    email: String,
    send: suspend () -> Unit,
    refresh: suspend () -> Boolean,
    logout: () -> Unit,
    restored: Boolean = false
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var sent by rememberSaveable { mutableStateOf(false) }
    var cooldown by rememberSaveable { mutableIntStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    suspend fun requestLink() {
        busy = true
        error = null
        try {
            send()
            sent = true
            cooldown = 60
        } catch (e: Exception) {
            error = authError(e)
        } finally {
            busy = false
        }
    }

    suspend fun checkVerification() {
        busy = true
        error = null
        try {
            if (!refresh()) error = "Waiting for verification. Open the link and try again."
        } catch (e: Exception) {
            error = authError(e)
        } finally {
            busy = false
        }
    }

    LaunchedEffect(Unit) {
        if (restored) checkVerification() else if (!sent) requestLink()
    }
    LaunchedEffect(cooldown) {
        if (cooldown > 0) {
            delay(1000)
            cooldown--
        }
    }
    AuthPage("Verify your email", "Open the verification link for $email, then return here.") {
        if (sent) Notice("Link sent. Check your spam folder too.", false)
        error?.let { Notice(it) }
        PrimaryAction("I’ve verified my email", busy) {
            scope.launch { checkVerification() }
        }
        TextButton({ scope.launch { requestLink() } }, enabled = !busy && cooldown == 0) {
            Text(if (cooldown > 0) "Resend in ${cooldown}s" else "Send verification link")
        }
        TextButton(logout, enabled = !busy) { Text("Sign out") }
    }
}
