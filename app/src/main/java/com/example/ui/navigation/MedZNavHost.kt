package com.example.ui.navigation

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.repository.AiRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.HealthStore
import com.example.ui.components.AppLockOverlay
import com.example.ui.components.FloatingPillTabBar
import com.example.ui.screens.assistant.AssistantScreen
import com.example.ui.screens.discovery.DiscoveryScreen
import com.example.ui.screens.health.EcgRecordingScreen
import com.example.ui.screens.health.HealthTrackerScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.prescriptions.PrescriptionHistoryScreen
import com.example.ui.screens.prescriptions.ScanPrescriptionScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.records.RecordsScreen
import com.example.ui.theme.MedZDarkMode
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.viewmodel.AssistantViewModel
import com.example.ui.viewmodel.DiscoveryTab
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.HealthViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.PrescriptionViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.example.ui.viewmodel.RecordsViewModel
import com.example.util.AppPreferences

@Composable
fun MedZNavHost(
    currentUserId: String,
    visualTheme: MedZVisualTheme,
    darkMode: MedZDarkMode,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onToggleVisualTheme: () -> Unit,
    onSelectDarkMode: (MedZDarkMode) -> Unit,
    onScreenshotProtectionChanged: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val appPreferences = remember(currentUserId) { AppPreferences(context, currentUserId) }
    val settings by appPreferences.state.collectAsState()

    val firestoreRepository = remember(currentUserId) { FirestoreRepository(context) }
    val authRepository = remember { AuthRepository(context) }
    val aiRepository = remember { AiRepository() }
    val discoveryRepository = remember { DiscoveryRepository() }

    // Single Source of Truth HealthStore scoped to this signed-in user
    val healthStore = remember(currentUserId) {
        HealthStore(context, currentUserId, firestoreRepository)
    }
    DisposableEffect(healthStore) {
        onDispose { healthStore.close() }
    }

    // Apply saved screenshot protection setting on launch
    LaunchedEffect(settings.screenshotProtection) {
        onScreenshotProtectionChanged(settings.screenshotProtection)
    }

    val homeViewModel = remember(currentUserId) { HomeViewModel(healthStore) }
    val assistantViewModel = remember(currentUserId) {
        AssistantViewModel(currentUserId, aiRepository, firestoreRepository, healthStore, appPreferences)
    }
    val healthViewModel = remember(currentUserId) {
        HealthViewModel(currentUserId, firestoreRepository, healthStore)
    }
    val prescriptionViewModel = remember(currentUserId) {
        PrescriptionViewModel(currentUserId, aiRepository, firestoreRepository)
    }
    val recordsViewModel = remember(currentUserId) {
        RecordsViewModel(currentUserId, firestoreRepository, healthStore)
    }
    val discoveryViewModel = remember { DiscoveryViewModel(discoveryRepository, aiRepository) }
    val profileViewModel = remember(currentUserId) {
        ProfileViewModel(currentUserId, firestoreRepository, authRepository, healthStore, appPreferences)
    }

    val sharedHealthState by healthStore.state.collectAsState()
    val profileControls by profileViewModel.controls.collectAsState()
    var isPinUnlocked by remember(currentUserId) { mutableStateOf(!settings.hasAppPin) }

    fun dialPhoneNumber(number: String) {
        val clean = number.filter { it.isDigit() || it == '+' }.ifBlank { "911" }
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
        runCatching { context.startActivity(dialIntent) }
    }

    // Gate 1: Local 4-Digit PIN Lock (if user enabled it in Profile)
    if (settings.hasAppPin && !isPinUnlocked) {
        AppLockOverlay(
            onVerifyPin = { pin -> appPreferences.verifyAppPin(pin) },
            onUnlocked = { isPinUnlocked = true }
        )
        return
    }

    // Gate 2: First-Time Onboarding & Privacy Consent (with Skip option)
    if (!settings.onboardingCompleted) {
        OnboardingScreen(
            initialName = sharedHealthState.fullDisplayName.takeIf { it != "Med Z Member" } ?: "",
            isSaving = profileControls.isSaving,
            onComplete = { fullName, age, gender, bloodGroup, allergies, emergency ->
                profileViewModel.updateProfile(
                    fullName = fullName,
                    phone = "",
                    age = age,
                    gender = gender,
                    bloodGroup = bloodGroup,
                    allergies = allergies,
                    emergencyContact = emergency,
                    onSuccess = {
                        appPreferences.markOnboardingCompleted(consentAccepted = true)
                    }
                )
            },
            onSkip = {
                appPreferences.markOnboardingCompleted(consentAccepted = true)
            }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = BottomNavItems.any { it.route == currentRoute }

    fun navigateTopLevel(route: String) {
        if (currentRoute != route) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.fillMaxSize()
        ) {
            composable(Screen.Home.route) {
                val state by homeViewModel.uiState.collectAsState()
                HomeScreen(
                    state = state,
                    onToggleTheme = onToggleVisualTheme,
                    onRetry = { homeViewModel.refresh() },
                    onCallEmergency = ::dialPhoneNumber,
                    onNavigateToAssistant = { navigateTopLevel(Screen.Assistant.route) },
                    onNavigateToScan = { navController.navigate(Screen.ScanPrescription.route) },
                    onNavigateToHealth = { navigateTopLevel(Screen.Health.route) },
                    onNavigateToEcg = { navController.navigate(Screen.EcgRecording.route) },
                    onNavigateToMedicines = {
                        discoveryViewModel.setTab(DiscoveryTab.MEDICINES)
                        navController.navigate(Screen.MedicineDiscovery.route)
                    },
                    onNavigateToLabTests = {
                        discoveryViewModel.setTab(DiscoveryTab.LAB_TESTS)
                        navController.navigate(Screen.LabTestDiscovery.route)
                    },
                    onNavigateToRecords = { navigateTopLevel(Screen.Records.route) },
                    onNavigateToProfile = { navigateTopLevel(Screen.Profile.route) },
                    onNavigateToPrescriptionHistory = { navController.navigate(Screen.PrescriptionHistory.route) }
                )
            }

            composable(Screen.Assistant.route) {
                AssistantScreen(
                    viewModel = assistantViewModel,
                    settings = settings,
                    onToggleShareContext = { appPreferences.setAiShareHealthContext(it) },
                    onCallEmergency = ::dialPhoneNumber,
                    onAttachPrescription = { navController.navigate(Screen.ScanPrescription.route) }
                )
            }

            composable(Screen.Health.route) {
                HealthTrackerScreen(
                    viewModel = healthViewModel,
                    settings = settings,
                    onOpenEcgRecording = { navController.navigate(Screen.EcgRecording.route) }
                )
            }

            composable(Screen.Records.route) {
                RecordsScreen(
                    viewModel = recordsViewModel,
                    onNavigateToScan = { navController.navigate(Screen.ScanPrescription.route) },
                    onNavigateToAssistant = { navigateTopLevel(Screen.Assistant.route) },
                    onNavigateToEcg = { navController.navigate(Screen.EcgRecording.route) }
                )
            }

            composable(Screen.Profile.route) {
                ProfileScreen(
                    viewModel = profileViewModel,
                    appPreferences = appPreferences,
                    visualTheme = visualTheme,
                    darkMode = darkMode,
                    onSelectVisualTheme = onSelectVisualTheme,
                    onSelectDarkMode = onSelectDarkMode,
                    onScreenshotProtectionChanged = onScreenshotProtectionChanged,
                    onCallEmergency = ::dialPhoneNumber,
                    onOpenEcgRecording = { navController.navigate(Screen.EcgRecording.route) },
                    onSignOutComplete = onSignOut
                )
            }

            composable(Screen.EcgRecording.route) {
                BackHandler { navController.popBackStack() }
                EcgRecordingScreen(
                    onBack = { navController.popBackStack() },
                    onSaveBpm = { bpm ->
                        healthViewModel.logHeartRateReading(bpm)
                    }
                )
            }

            composable(Screen.ScanPrescription.route) {
                BackHandler { navController.popBackStack() }
                ScanPrescriptionScreen(
                    viewModel = prescriptionViewModel,
                    userAllergies = sharedHealthState.userProfile?.allergies,
                    onSavedSuccessfully = {
                        navController.navigate(Screen.PrescriptionHistory.route) {
                            popUpTo(Screen.ScanPrescription.route) { inclusive = true }
                        }
                    }
                )
            }

            composable(Screen.PrescriptionHistory.route) {
                BackHandler { navController.popBackStack() }
                PrescriptionHistoryScreen(
                    viewModel = prescriptionViewModel,
                    appPreferences = appPreferences,
                    userAllergies = sharedHealthState.userProfile?.allergies,
                    onNavigateToScan = { navController.navigate(Screen.ScanPrescription.route) }
                )
            }

            composable(Screen.MedicineDiscovery.route) {
                BackHandler { navController.popBackStack() }
                DiscoveryScreen(
                    viewModel = discoveryViewModel,
                    onAskAboutItem = { query ->
                        assistantViewModel.sendMessage(query)
                        navigateTopLevel(Screen.Assistant.route)
                    }
                )
            }

            composable(Screen.LabTestDiscovery.route) {
                BackHandler { navController.popBackStack() }
                DiscoveryScreen(
                    viewModel = discoveryViewModel,
                    onAskAboutItem = { query ->
                        assistantViewModel.sendMessage(query)
                        navigateTopLevel(Screen.Assistant.route)
                    }
                )
            }
        }

        // Floating Translucent Pill Tab Bar
        AnimatedVisibility(
            visible = showBottomBar,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FloatingPillTabBar(
                items = BottomNavItems,
                currentRoute = currentRoute,
                onSelect = { screen -> navigateTopLevel(screen.route) }
            )
        }
    }
}
