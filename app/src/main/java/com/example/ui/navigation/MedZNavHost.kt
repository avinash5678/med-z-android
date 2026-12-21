package com.example.ui.navigation

import androidx.compose.ui.platform.LocalDensity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.cancel
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.repository.AiRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.HealthDataRepository
import com.example.data.repository.HealthStore
import com.example.data.repository.LocalFamilyDataRepository
import com.example.ui.components.AccountFamilyMenuSheet
import com.example.ui.components.AppLockOverlay
import com.example.ui.components.DependentViewingBanner
import com.example.ui.components.FloatingPillTabBar
import com.example.ui.components.recordBackdrop
import com.example.ui.components.rememberGlassBackdrop
import com.example.ui.components.MedZNavigationRail
import com.example.ui.components.ProfileSwitcherChip
import com.example.ui.components.QuickActionBottomSheet
import com.example.ui.screens.assistant.AssistantScreen
import com.example.ui.screens.discovery.DiscoveryScreen
import com.example.ui.screens.emergency.EmergencyIdScreen
import com.example.ui.screens.health.EcgRecordingScreen
import com.example.ui.screens.health.HealthTrackerScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.onboarding.OnboardingScreen
import com.example.ui.screens.prescriptions.PrescriptionHistoryScreen
import com.example.ui.screens.prescriptions.ScanPrescriptionScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.records.RecordsScreen
import com.example.ui.screens.smartwatch.SmartwatchScreen
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.viewmodel.AssistantViewModel
import com.example.ui.viewmodel.DiscoveryTab
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.HealthViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.PrescriptionViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.example.ui.viewmodel.RecordsViewModel
import com.example.ui.viewmodel.SmartwatchViewModel
import com.example.util.AppPreferences
import com.example.util.ClinicalEvaluator
import com.example.util.EmergencyIdCache
import com.example.util.ExternalUrlHelper
import com.example.util.FamilyProfile
import com.example.util.FamilyProfileManager
import com.example.wearables.BleConnectionStatus

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedZNavHost(
    currentUserId: String,
    visualTheme: MedZVisualTheme,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onToggleVisualTheme: () -> Unit,
    onScreenshotProtectionChanged: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    // Family profile registry (safely migrates existing data into default "Self" profile)
    val familyProfileManager = remember(currentUserId) { FamilyProfileManager(context, currentUserId) }
    val familyState by familyProfileManager.state.collectAsState()
    androidx.compose.runtime.key(currentUserId, familyState.activeProfile.id) {
        ProfileNavHost(familyProfileManager, familyState, currentUserId, visualTheme,
            onSelectVisualTheme, onToggleVisualTheme, onScreenshotProtectionChanged, onSignOut, modifier)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileNavHost(
    familyProfileManager: FamilyProfileManager,
    familyState: com.example.util.FamilyProfilesState,
    currentUserId: String,
    visualTheme: MedZVisualTheme,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onToggleVisualTheme: () -> Unit,
    onScreenshotProtectionChanged: (Boolean) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activeProfile = familyState.activeProfile
    val activeProfileId = activeProfile.id
    val navController = rememberNavController()

    // Account-level preferences (PIN lock, screenshot protection, Self onboarding)
    val accountPreferences = remember(currentUserId) { AppPreferences(context, currentUserId) }
    val accountSettings by accountPreferences.state.collectAsState()

    // Profile-scoped preferences (watch config, med schedule, symptom journal, unit prefs)
    val activeAppPreferences = remember(currentUserId, activeProfileId) {
        if (activeProfile.isDefault) {
            accountPreferences
        } else {
            AppPreferences(
                context = context,
                userId = FamilyProfileManager.appPreferencesStorageId(currentUserId, activeProfileId),
                defaultOnboardingCompleted = true
            )
        }
    }
    val settings by activeAppPreferences.state.collectAsState()

    val firestoreRepository = remember(currentUserId) { FirestoreRepository(context, currentUserId) }
    val activeDataRepository: HealthDataRepository = remember(currentUserId, activeProfileId) {
        if (activeProfile.isDefault) {
            firestoreRepository
        } else {
            LocalFamilyDataRepository(context, currentUserId, activeProfile)
        }
    }
    val emergencyIdCache = remember(currentUserId, activeProfileId) {
        EmergencyIdCache(context, currentUserId, activeProfile)
    }

    val authRepository = remember { AuthRepository(context) }
    val aiRepository = remember { AiRepository() }
    val discoveryRepository = remember { DiscoveryRepository() }

    // Single Source of Truth HealthStore strictly isolated to (authUserId, activeProfileId)
    val activeScopeKey = "$currentUserId::$activeProfileId"
    val healthStore = remember(activeScopeKey) {
        HealthStore(currentUserId, activeDataRepository)
    }
    DisposableEffect(healthStore) {
        onDispose { healthStore.close() }
    }

    // Apply saved screenshot protection setting on launch
    LaunchedEffect(accountSettings.screenshotProtection) {
        onScreenshotProtectionChanged(accountSettings.screenshotProtection)
    }

    val homeViewModel = remember(activeScopeKey) { HomeViewModel(healthStore) }
    val assistantViewModel = remember(activeScopeKey) {
        AssistantViewModel(currentUserId, aiRepository, activeDataRepository, healthStore, activeAppPreferences)
    }
    val healthViewModel = remember(activeScopeKey) {
        HealthViewModel(currentUserId, activeDataRepository, healthStore)
    }
    val prescriptionViewModel = remember(activeScopeKey) {
        PrescriptionViewModel(currentUserId, aiRepository, activeDataRepository)
    }
    val recordsViewModel = remember(activeScopeKey) {
        RecordsViewModel(currentUserId, activeDataRepository, healthStore)
    }
    val discoveryViewModel = remember(activeScopeKey) { DiscoveryViewModel(discoveryRepository, aiRepository) }
    val profileViewModel = remember(activeScopeKey) {
        ProfileViewModel(currentUserId, activeDataRepository, authRepository, healthStore, activeAppPreferences)
    }
    val smartwatchViewModel = remember(activeScopeKey) {
        SmartwatchViewModel(context, currentUserId, activeDataRepository, activeAppPreferences)
    }
    DisposableEffect(smartwatchViewModel) {
        onDispose {
            smartwatchViewModel.close()
            listOf(homeViewModel, assistantViewModel, healthViewModel, prescriptionViewModel,
                recordsViewModel, discoveryViewModel, profileViewModel).forEach { it.viewModelScope.cancel() }
        }
    }
    LaunchedEffect(activeScopeKey) {
        smartwatchViewModel.syncOnOpenIfEnabled()
    }

    val sharedHealthState by healthStore.state.collectAsState()
    val profileControls by profileViewModel.controls.collectAsState()
    val ble by smartwatchViewModel.bleState.collectAsState()
    val connectedWatch by remember(smartwatchViewModel) {
        derivedStateOf {
            if (ble.connectionStatus == BleConnectionStatus.CONNECTED || ble.connectionStatus == BleConnectionStatus.STREAMING)
                ble.connectedDeviceName ?: "BLE Live" else null
        }
    }
    val watchUiState by smartwatchViewModel.uiState.collectAsState()
    var isPinUnlocked by remember(currentUserId) { mutableStateOf(!accountSettings.hasAppPin) }

    // Keep offline Emergency Medical ID cache & Self metadata synced with live state
    LaunchedEffect(sharedHealthState, settings.scheduledMedications, activeProfileId) {
        emergencyIdCache.syncFromLiveState(sharedHealthState, settings.scheduledMedications)
        if (activeProfile.isDefault) {
            familyProfileManager.syncSelfMetadataFromCloud(
                age = sharedHealthState.userProfile?.age,
                bloodGroup = sharedHealthState.userProfile?.bloodGroup
            )
        }
    }

    val watchStatusSummary = remember(
        connectedWatch,
        watchUiState.healthConnectStatus,
        settings.watchLastSyncMs,
        settings.pairedBleName
    ) {
        when {
            connectedWatch != null -> connectedWatch!!
            watchUiState.healthConnectStatus.hasAnyForegroundReadPermission && settings.watchLastSyncMs > 0L ->
                "Synced ${ClinicalEvaluator.relativeTimeLabel(settings.watchLastSyncMs)}"
            watchUiState.healthConnectStatus.hasAnyForegroundReadPermission -> "Health Connect ready"
            !settings.pairedBleName.isNullOrBlank() -> settings.pairedBleName!!
            else -> "Connect watch"
        }
    }

    fun dialPhoneNumber(number: String) {
        ExternalUrlHelper.dialPhone(context, number)
    }

    // Gate 1: Local 4-Digit PIN Lock (account-level security)
    if (accountSettings.hasAppPin && !isPinUnlocked) {
        AppLockOverlay(
            onVerifyPin = { pin -> accountPreferences.verifyAppPin(pin) },
            onUnlocked = { isPinUnlocked = true }
        )
        return
    }

    // Gate 2: First-Time Onboarding & Privacy Consent (only for default Self profile)
    if (activeProfile.isDefault && !accountSettings.onboardingCompleted) {
        OnboardingScreen(
            initialName = sharedHealthState.fullDisplayName,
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
                        accountPreferences.markOnboardingCompleted(consentAccepted = true)
                    }
                )
            },
            onSkip = {
                accountPreferences.markOnboardingCompleted(consentAccepted = true)
            }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = BottomNavItems.any { it.route == currentRoute }

    var showProfileMenuSheet by remember { mutableStateOf(false) }
    var showQuickActionSheet by remember { mutableStateOf(false) }
    var openAddRecordSignal by remember { mutableIntStateOf(0) }
    var openLogVitalsSignal by remember { mutableIntStateOf(0) }
    var openLogSymptomSignal by remember { mutableIntStateOf(0) }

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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useSideRail = maxWidth >= 700.dp && showBottomBar

        Column(modifier = Modifier.fillMaxSize()) {
            if (familyState.isViewingDependent) {
                DependentViewingBanner(
                    activeProfile = activeProfile,
                    onSwitchBackToSelf = { familyProfileManager.switchProfile(FamilyProfile.DEFAULT_SELF_ID) },
                    onOpenSwitcher = { showProfileMenuSheet = true }
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (useSideRail) {
                    MedZNavigationRail(
                        items = BottomNavItems,
                        currentRoute = currentRoute,
                        onSelect = { screen -> navigateTopLevel(screen.route) },
                        onQuickActionClick = { showQuickActionSheet = true }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val isImeVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                    val dockVisible = showBottomBar && !useSideRail && !isImeVisible
                    val backdrop = rememberGlassBackdrop(dockVisible)
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Home.route,
                        modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 760.dp).fillMaxSize().recordBackdrop(backdrop)
                    ) {
                        composable(Screen.Home.route) {
                            HomeScreen(
                                state = sharedHealthState,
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
                                    discoveryViewModel.setTab(DiscoveryTab.LABS)
                                    navController.navigate(Screen.LabTestDiscovery.route)
                                },
                                onNavigateToRecords = { navigateTopLevel(Screen.Records.route) },
                                onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                                onNavigateToPrescriptionHistory = { navController.navigate(Screen.PrescriptionHistory.route) },
                                watchStatusSummary = watchStatusSummary,
                                onNavigateToSmartwatch = { navController.navigate(Screen.Smartwatch.route) },
                                appPreferences = activeAppPreferences,
                                liveWatchBpmFlow = smartwatchViewModel.liveHeartRateStream,
                                topRightProfileAction = {
                                    ProfileSwitcherChip(
                                        activeProfile = activeProfile,
                                        onClick = { showProfileMenuSheet = true }
                                    )
                                }
                            )
                        }

                        composable(Screen.Assistant.route) {
                            key(activeScopeKey) {
                                AssistantScreen(
                                    viewModel = assistantViewModel,
                                    showBottomDock = !useSideRail,
                                    settings = settings,
                                    onToggleShareContext = { activeAppPreferences.setAiShareHealthContext(it) },
                                    onCallEmergency = ::dialPhoneNumber,
                                    onAttachPrescription = { navController.navigate(Screen.ScanPrescription.route) },
                                    topRightProfileAction = {
                                        ProfileSwitcherChip(
                                            activeProfile = activeProfile,
                                            onClick = { showProfileMenuSheet = true }
                                        )
                                    }
                                )
                            }
                        }

                        composable(Screen.Health.route) {
                            HealthTrackerScreen(
                                viewModel = healthViewModel,
                                settings = settings,
                                onOpenEcgRecording = { navController.navigate(Screen.EcgRecording.route) },
                                onOpenSmartwatch = { navController.navigate(Screen.Smartwatch.route) },
                                overrideState = sharedHealthState,
                                liveWatchBpmFlow = smartwatchViewModel.liveHeartRateStream,
                                appPreferences = activeAppPreferences,
                                openLogVitalsSignal = openLogVitalsSignal,
                                openLogSymptomSignal = openLogSymptomSignal,
                                onLogVitalsSignalConsumed = { openLogVitalsSignal = 0 },
                                onLogSymptomSignalConsumed = { openLogSymptomSignal = 0 },
                                topRightProfileAction = {
                                    ProfileSwitcherChip(
                                        activeProfile = activeProfile,
                                        onClick = { showProfileMenuSheet = true }
                                    )
                                }
                            )
                        }

                        composable(Screen.Records.route) {
                            RecordsScreen(
                                viewModel = recordsViewModel,
                                onNavigateToScan = { navController.navigate(Screen.ScanPrescription.route) },
                                onNavigateToAssistant = { navigateTopLevel(Screen.Assistant.route) },
                                onNavigateToEcg = { navController.navigate(Screen.EcgRecording.route) },
                                onNavigateToLabsAndDoctors = {
                                    discoveryViewModel.clearBookingLabTests()
                                    discoveryViewModel.setTab(DiscoveryTab.LABS)
                                    navController.navigate(Screen.LabTestDiscovery.route)
                                },
                                onNavigateToDrugLabGuides = {
                                    discoveryViewModel.setTab(DiscoveryTab.MEDICINES)
                                    navController.navigate(Screen.MedicineDiscovery.route)
                                },
                                onNavigateToPrescriptionHistory = {
                                    navController.navigate(Screen.PrescriptionHistory.route)
                                },
                                onBookLabTests = { tests ->
                                    discoveryViewModel.openLabsForTests(tests)
                                    navController.navigate(Screen.LabTestDiscovery.route)
                                },
                                openAddRecordSignal = openAddRecordSignal,
                                onAddRecordSignalConsumed = { openAddRecordSignal = 0 },
                                topRightProfileAction = {
                                    ProfileSwitcherChip(
                                        activeProfile = activeProfile,
                                        onClick = { showProfileMenuSheet = true }
                                    )
                                },
                                appPreferences = activeAppPreferences
                            )
                        }

                        composable(Screen.Profile.route) {
                            BackHandler { navController.popBackStack() }
                            ProfileScreen(
                                viewModel = profileViewModel,
                                appPreferences = activeAppPreferences,
                                visualTheme = visualTheme,
                                onSelectVisualTheme = onSelectVisualTheme,
                                onScreenshotProtectionChanged = { enabled ->
                                    accountPreferences.setScreenshotProtection(enabled)
                                    onScreenshotProtectionChanged(enabled)
                                },
                                onCallEmergency = ::dialPhoneNumber,
                                onOpenEcgRecording = { navController.navigate(Screen.EcgRecording.route) },
                                onOpenSmartwatch = { navController.navigate(Screen.Smartwatch.route) },
                                onOpenEmergencyId = { navController.navigate(Screen.EmergencyId.route) },
                                isViewingDependent = familyState.isViewingDependent,
                                onSwitchBackToSelf = {
                                    familyProfileManager.switchProfile(FamilyProfile.DEFAULT_SELF_ID)
                                },
                                watchStatusSummary = watchStatusSummary,
                                onSignOutComplete = {
                                    smartwatchViewModel.cancelBackgroundSync()
                                    smartwatchViewModel.disconnectBleWatch()
                                    onSignOut()
                                }
                            )
                        }

                        composable(Screen.EmergencyId.route) {
                            BackHandler { navController.popBackStack() }
                            EmergencyIdScreen(
                                emergencyIdCache = emergencyIdCache,
                                onBack = { navController.popBackStack() },
                                onCallEmergency = ::dialPhoneNumber
                            )
                        }

                        composable(Screen.Smartwatch.route) {
                            BackHandler { navController.popBackStack() }
                            SmartwatchScreen(
                                viewModel = smartwatchViewModel,
                                sharedHealthState = sharedHealthState,
                                onBack = { navController.popBackStack() }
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
                                appPreferences = activeAppPreferences,
                                onSavedSuccessfully = {
                                    navController.navigate(Screen.PrescriptionHistory.route) {
                                        popUpTo(Screen.ScanPrescription.route) { inclusive = true }
                                    }
                                },
                                onBookLabTests = { tests ->
                                    discoveryViewModel.openLabsForTests(tests)
                                    navController.navigate(Screen.LabTestDiscovery.route)
                                }
                            )
                        }

                        composable(Screen.PrescriptionHistory.route) {
                            BackHandler { navController.popBackStack() }
                            PrescriptionHistoryScreen(
                                viewModel = prescriptionViewModel,
                                appPreferences = activeAppPreferences,
                                userAllergies = sharedHealthState.userProfile?.allergies,
                                onNavigateToScan = { navController.navigate(Screen.ScanPrescription.route) },
                                onBookLabTests = { tests ->
                                    discoveryViewModel.openLabsForTests(tests)
                                    navController.navigate(Screen.LabTestDiscovery.route)
                                }
                            )
                        }

                        composable(Screen.MedicineDiscovery.route) {
                            BackHandler { navController.popBackStack() }
                            DiscoveryScreen(
                                viewModel = discoveryViewModel,
                                appPreferences = activeAppPreferences,
                                onBack = { navController.popBackStack() },
                                onBookCareAppointment = { name, spec, clinic ->
                                    recordsViewModel.requestAppointmentPrefill(name, spec, clinic)
                                    navigateTopLevel(Screen.Records.route)
                                },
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
                                appPreferences = activeAppPreferences,
                                onBack = { navController.popBackStack() },
                                onBookCareAppointment = { name, spec, clinic ->
                                    recordsViewModel.requestAppointmentPrefill(name, spec, clinic)
                                    navigateTopLevel(Screen.Records.route)
                                },
                                onAskAboutItem = { query ->
                                    assistantViewModel.sendMessage(query)
                                    navigateTopLevel(Screen.Assistant.route)
                                }
                            )
                        }
                    }

                    // Floating Translucent 4-Tab + Center '+' Pill Bar (auto-hides cleanly when soft keyboard is open)
                    androidx.compose.animation.AnimatedVisibility(
                        visible = dockVisible,
                        enter = fadeIn() + slideInVertically { it / 2 },
                        exit = fadeOut() + slideOutVertically { it / 2 },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        FloatingPillTabBar(
                            backdrop = backdrop,
                            items = BottomNavItems,
                            currentRoute = currentRoute,
                            onSelect = { screen -> navigateTopLevel(screen.route) },
                            onQuickActionClick = { showQuickActionSheet = true }
                        )
                    }
                }
            }
        }

        if (showQuickActionSheet) {
            QuickActionBottomSheet(
                activeProfileName = activeProfile.bannerDisplayName,
                onDismiss = { showQuickActionSheet = false },
                onScanRx = { navController.navigate(Screen.ScanPrescription.route) },
                onAnalyzeLabReport = {
                    openAddRecordSignal++
                    navigateTopLevel(Screen.Records.route)
                },
                onLogVital = {
                    openLogVitalsSignal++
                    navigateTopLevel(Screen.Health.route)
                },
                onLogSymptom = {
                    openLogSymptomSignal++
                    navigateTopLevel(Screen.Health.route)
                },
                onOpenEmergencyId = {
                    navController.navigate(Screen.EmergencyId.route)
                }
            )
        }

        if (showProfileMenuSheet) {
            AccountFamilyMenuSheet(
                familyState = familyState,
                visualTheme = visualTheme,
                hasAppPin = accountSettings.hasAppPin,
                onDismiss = { showProfileMenuSheet = false },
                onSwitchProfile = { profileId ->
                    familyProfileManager.switchProfile(profileId)
                },
                onAddMember = { name, relationship, age, dob, bloodGroup ->
                    familyProfileManager.addMember(
                        name = name,
                        relationship = relationship,
                        age = age,
                        dob = dob,
                        bloodGroup = bloodGroup,
                        switchToNew = true
                    )
                },
                onUpdateMember = { profileId, name, relationship, age, dob, bloodGroup ->
                    familyProfileManager.updateMember(profileId, name, relationship, age, dob, bloodGroup)
                },
                onDeleteMember = { profileId ->
                    familyProfileManager.deleteMember(profileId)
                },
                onOpenEmergencyId = {
                    navController.navigate(Screen.EmergencyId.route)
                },
                onSelectVisualTheme = onSelectVisualTheme,
                onSetAppPin = { pin ->
                    if (pin != null) {
                        accountPreferences.setAppPin(pin)
                        isPinUnlocked = true
                    } else {
                        accountPreferences.clearAppPin()
                    }
                },
                onOpenFullSettings = {
                    navController.navigate(Screen.Profile.route)
                }
            )
        }
    }
}
