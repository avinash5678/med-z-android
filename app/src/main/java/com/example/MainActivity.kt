package com.example

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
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
import com.example.ui.theme.MedZDarkMode
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.ThemePreferences
import com.example.ui.viewmodel.AuthViewModel
import com.example.util.configureAppCheck
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Mandated App Check initialization passing launch intent
        configureAppCheck(this, intent)

        // STEP 2: Edge-to-edge system insets
        enableEdgeToEdge()

        // STEP 3: Initialize UI
        setContent {
            val context = LocalContext.current
            val themePrefs = remember(context) { ThemePreferences(context) }
            val visualTheme by themePrefs.visualTheme.collectAsState()
            val darkMode by themePrefs.darkMode.collectAsState()

            MyApplicationTheme(
                visualTheme = visualTheme,
                darkModePreference = darkMode
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MedZAppRoot(
                        visualTheme = visualTheme,
                        darkMode = darkMode,
                        onSelectVisualTheme = { themePrefs.setVisualTheme(it) },
                        onToggleVisualTheme = { themePrefs.toggleVisualTheme() },
                        onSelectDarkMode = { themePrefs.setDarkMode(it) },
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
    darkMode: MedZDarkMode,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onToggleVisualTheme: () -> Unit,
    onSelectDarkMode: (MedZDarkMode) -> Unit,
    onScreenshotProtectionChanged: (Boolean) -> Unit
) {
    val auth = Firebase.auth
    var currentUser by remember { mutableStateOf(auth.currentUser) }
    val context = LocalContext.current
    val authRepository = remember(context) { AuthRepository(context) }
    val authViewModel = remember(authRepository) { AuthViewModel(authRepository) }
    val authUiState by authViewModel.uiState.collectAsState()

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { fa ->
            currentUser = fa.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose {
            auth.removeAuthStateListener(listener)
        }
    }

    if (currentUser == null) {
        SignInScreen(
            authState = authUiState,
            onSignInClick = { activity ->
                authViewModel.signInWithGoogle(activity)
            }
        )
    } else {
        val uid = currentUser!!.uid
        key(uid) {
            MedZNavHost(
                currentUserId = uid,
                visualTheme = visualTheme,
                darkMode = darkMode,
                onSelectVisualTheme = onSelectVisualTheme,
                onToggleVisualTheme = onToggleVisualTheme,
                onSelectDarkMode = onSelectDarkMode,
                onScreenshotProtectionChanged = onScreenshotProtectionChanged,
                onSignOut = {
                    authViewModel.signOut()
                }
            )
        }
    }
}
