package com.example

import android.graphics.Color
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.data.repository.AuthRepository
import com.example.ui.navigation.MedZNavHost
import com.example.ui.screens.auth.SignInScreen
import com.example.ui.screens.auth.VerifyEmailScreen
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemePreferences
import com.example.ui.viewmodel.AuthViewModel
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandated App Check initialization passing launch intent
        configureAppCheck(this, intent)

        // STEP 2: Edge-to-edge system insets locked to crisp Light Mode status/nav bar styling
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        // STEP 3: Initialize UI
        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context) }
            val visualTheme by themePrefs.visualTheme.collectAsState()

            MyApplicationTheme(visualTheme = visualTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MedZAppRoot(
                        visualTheme = visualTheme,
                        onSelectVisualTheme = { themePrefs.setVisualTheme(it) },
                        onScreenshotProtectionChanged = { enabled ->
                            if (enabled) {
                                window.setFlags(
                                    WindowManager.LayoutParams.FLAG_SECURE,
                                    WindowManager.LayoutParams.FLAG_SECURE
                                )
                            } else {
                                window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun MedZAppRoot(
    visualTheme: MedZVisualTheme,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onScreenshotProtectionChanged: (Boolean) -> Unit
) {
    var attempt by remember { mutableStateOf(0) }
    val auth = remember(attempt) { runCatching { Firebase.auth }.getOrNull() }
    if (auth == null) {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            com.example.ui.components.GlassButton(onClick = { attempt++ }) {
                androidx.compose.material3.Text("Firebase unavailable · Reload")
            }
        }
        return
    }
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    var restoredUid by remember { mutableStateOf(auth.currentUser?.uid) }
    var verified by remember { mutableStateOf(auth.currentUser?.isEmailVerified == true) }
    val context = LocalContext.current
    val authRepository = remember(context) { AuthRepository(context) }
    val authViewModel = remember(authRepository) { AuthViewModel(authRepository) }
    val authUiState by authViewModel.uiState.collectAsState()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            if (fa.currentUser?.isEmailVerified != true) com.example.util.DoseAlerts.stop(context)
            currentUser = fa.currentUser
            if (fa.currentUser?.uid != restoredUid) restoredUid = null
            verified = fa.currentUser?.isEmailVerified == true
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        SignInScreen(
            authState = authUiState,
            onEmailSignIn = authRepository::signInWithEmail,
            onPassword = authRepository::passwordAction,
            onSignInClick = { activity ->
                authViewModel.signInWithGoogle(activity)
            }
        )
    } else if (!verified) {
        val user = currentUser!!
        key(user.uid) {
            VerifyEmailScreen(
                email = user.email.orEmpty(),
                restored = restoredUid == user.uid,
                send = { user.sendEmailVerification().await() },
                refresh = { authRepository.refreshVerification(user).also { if (it) verified = true } },
                logout = { authViewModel.signOut() }
            )
        }
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            MedZNavHost(
                currentUserId = uid,
                visualTheme = visualTheme,
                onSelectVisualTheme = onSelectVisualTheme,
                onScreenshotProtectionChanged = onScreenshotProtectionChanged,
                onSignOut = {
                    authViewModel.signOut()
                }
            )
        }
    }
}
