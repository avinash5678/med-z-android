package com.example.ui.navigation

import androidx.compose.foundation.layout.navigationBarsPadding
import com.example.ui.theme.MedZTheme
import com.example.ui.components.RoundIconButton
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.Icons
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.background
import androidx.compose.animation.core.tween
import androidx.activity.compose.LocalActivity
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
import com.example.ui.screens.prescriptions.MedicinesScreen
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

private val DockHeight = 84.dp
internal val TabBottomPadding = 116.dp - DockHeight

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MedZNavHost(
    currentUserId: String,
    visualTheme: MedZVisualTheme,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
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
            onSelectVisualTheme, onScreenshotProtectionChanged, onSignOut, modifier)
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
    val profileViewModel = remember(activeScopeKey) {
        ProfileViewModel(
            currentUserId, activeDataRepository, authRepository, healthStore,
            accountPreferences, familyProfileManager
        )
    }
    val smartwatchViewModel = remember(activeScopeKey) {
        SmartwatchViewModel(context, currentUserId, activeDataRepository, activeAppPreferences)
    }
    DisposableEffect(smartwatchViewModel) {
        onDispose {
            smartwatchViewModel.close()
            listOf(homeViewModel, assistantViewModel, healthViewModel, prescriptionViewModel,
                recordsViewModel, profileViewModel).forEach { it.viewModelScope.cancel() }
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

    val medicines = sharedHealthState.activeSchedule(settings.scheduledMedications)
    LaunchedEffect(activeScopeKey, sharedHealthState.isLoading, medicines, settings.doseAlerts, settings.doseLogRevision, accountSettings.hasAppPin) {
        if (!sharedHealthState.isLoading || !settings.doseAlerts || medicines.isNotEmpty()) {
            com.example.util.DoseAlerts.sync(context, currentUserId, activeProfile, medicines, settings.doseAlerts)
        }
    }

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
                    saveState = showBottomBar
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val profileChip: @Composable () -> Unit = {
        ProfileSwitcherChip(activeProfile, onClick = { showProfileMenuSheet = true })
    }

    fun NavGraphBuilder.subPage(screen: Screen, content: @Composable (NavBackStackEntry) -> Unit) {
        composable(screen.route) { entry ->
            Column(Modifier.fillMaxSize()) {
                PageHeader(screen.title, profileChip) { navController.popBackStack() }
                content(entry)
            }
        }
    }

    fun openScanner() {
        if (prescriptionViewModel.scanState.value.savedPrescription != null) prescriptionViewModel.resetScan()
        navController.navigate(Screen.ScanPrescription.route)
    }

    fun bookTests(tests: List<String>) {
        navController.navigate(Screen.Labs.route)
        navController.currentBackStackEntry?.savedStateHandle?.set("tests", ArrayList(tests))
    }

    fun askAbout(query: String) {
        assistantViewModel.sendMessage(query)
        navigateTopLevel(Screen.Assistant.route)
    }

    // Only route names cross the intent boundary. Clinical context stays in the profile's back stack.
    val activity = LocalActivity.current
    LaunchedEffect(navController, currentRoute != null) {
        if (currentRoute == null) return@LaunchedEffect
        val uri = activity?.intent?.data ?: return@LaunchedEffect
        if (uri.scheme == "medz" && uri.host == "app") {
            activity.intent.data = null
            Screen.entries.firstOrNull { it.route.startsWith("/") && it.route == uri.path && it != Screen.Home }
                ?.let { navController.navigate(it.route) }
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
                    .then(if (familyState.isViewingDependent) Modifier.consumeWindowInsets(WindowInsets.statusBars) else Modifier)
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
                    // Reserve the dock outside the scroll viewport so text and taps never pass through it.
                    val dockInset = if (dockVisible && currentRoute != Screen.Assistant.route) {
                        Modifier.navigationBarsPadding().padding(bottom = DockHeight)
                    } else Modifier
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Home.route,
                        enterTransition = { fadeIn(tween(180)) + slideInVertically(tween(180)) { it / 40 } },
                        exitTransition = { fadeOut(tween(100)) },
                        modifier = Modifier.align(Alignment.TopCenter).widthIn(max = 760.dp).fillMaxSize()
                            .background(MedZTheme.colors.backgroundBrush).recordBackdrop(backdrop).then(dockInset)
                    ) {
                        composable(Screen.Home.route) {
                            HomeScreen(
                                state = sharedHealthState,
                                onQuickAction = { showQuickActionSheet = true },
                                onRetry = { homeViewModel.refresh() },
                                onCallEmergency = ::dialPhoneNumber,
                                onNavigateToScan = ::openScanner,
                                onNavigateToHealth = { navigateTopLevel(Screen.Health.route) },
                                onNavigateToEcg = { navController.navigate(Screen.EcgRecording.route) },
                                onNavigateToMedicines = { navigateTopLevel(Screen.Medicines.route) },
                                onNavigateToLabTests = { navController.navigate(Screen.Labs.route) },
                                onNavigateToRecords = { navController.navigate(Screen.Records.route) },
                                onNavigateToProfile = { navController.navigate(Screen.Profile.route) },
                                watchStatusSummary = watchStatusSummary,
                                onNavigateToSmartwatch = { navigateTopLevel(Screen.Smartwatch.route) },
                                appPreferences = activeAppPreferences,
                                liveWatchBpmFlow = smartwatchViewModel.liveHeartRateStream,
                                topRightProfileAction = profileChip
                            )
                        }

                        composable(Screen.Assistant.route) {
                            AssistantScreen(
                                viewModel = assistantViewModel,
                                showBottomDock = !useSideRail,
                                settings = settings,
                                onToggleShareContext = activeAppPreferences::setAiShareHealthContext,
                                onCallEmergency = ::dialPhoneNumber,
                                onAttachPrescription = ::openScanner,
                                topRightProfileAction = profileChip
                            )
                        }

                        composable(Screen.Health.route) {
                            HealthTrackerScreen(
                                viewModel = healthViewModel,
                                settings = settings,
                                onOpenEcgRecording = { navController.navigate(Screen.EcgRecording.route) },
                                onOpenSmartwatch = { navigateTopLevel(Screen.Smartwatch.route) },
                                overrideState = sharedHealthState,
                                liveWatchBpmFlow = smartwatchViewModel.liveHeartRateStream,
                                appPreferences = activeAppPreferences,
                                openLogVitalsSignal = openLogVitalsSignal,
                                openLogSymptomSignal = openLogSymptomSignal,
                                onLogVitalsSignalConsumed = { openLogVitalsSignal = 0 },
                                onLogSymptomSignalConsumed = { openLogSymptomSignal = 0 },
                                topRightProfileAction = profileChip,
                                watchConnected = connectedWatch != null || watchUiState.healthConnectStatus.hasAnyForegroundReadPermission
                            )
                        }

                        composable(Screen.Smartwatch.route) {
                            SmartwatchScreen(
                                viewModel = smartwatchViewModel,
                                sharedHealthState = sharedHealthState,
                                topRightProfileAction = profileChip
                            )
                        }

                        composable(Screen.Medicines.route) {
                            var guide by remember { mutableStateOf(false) }
                            BackHandler(guide) { guide = false }
                            Column {
                                PageHeader(if (guide) "Drug Reference Guide" else "Medicines & Order", profileChip,
                                    if (guide) ({ guide = false }) else null)
                                if (guide) {
                                    DiscoveryScreen(
                                        viewModel = viewModel {
                                            DiscoveryViewModel(discoveryRepository, aiRepository).apply {
                                                setTab(DiscoveryTab.MEDICINES)
                                            }
                                        },
                                        onAskAboutItem = ::askAbout
                                    )
                                } else {
                                    MedicinesScreen(
                                        state = sharedHealthState,
                                        viewModel = prescriptionViewModel,
                                        appPreferences = activeAppPreferences,
                                        userAllergies = sharedHealthState.userProfile?.allergies,
                                        onNavigateToScan = ::openScanner,
                                        onOpenGuide = { guide = true },
                                        onBookLabTests = ::bookTests
                                    )
                                }
                            }
                        }

                        subPage(Screen.ScanPrescription) {
                            ScanPrescriptionScreen(
                                activeMedicines = medicines,
                                viewModel = prescriptionViewModel,
                                userAllergies = sharedHealthState.userProfile?.allergies,
                                appPreferences = activeAppPreferences,
                                onSavedSuccessfully = { navigateTopLevel(Screen.Medicines.route) },
                                onBookLabTests = ::bookTests
                            )
                        }

                        subPage(Screen.Labs) { entry ->
                            val handle = entry.savedStateHandle
                            val discovery = viewModel<DiscoveryViewModel> {
                                DiscoveryViewModel(discoveryRepository, aiRepository).apply {
                                    openLabsForTests(handle.get<ArrayList<String>>("tests").orEmpty())
                                }
                            }
                            DiscoveryScreen(
                                viewModel = discovery,
                                recordsViewModel = recordsViewModel,
                                appPreferences = activeAppPreferences,
                                onClearBookingTests = {
                                    handle.remove<ArrayList<String>>("tests")
                                    discovery.clearBookingLabTests()
                                },
                                openAddRecordSignal = openAddRecordSignal,
                                onAddRecordSignalConsumed = { openAddRecordSignal = 0 },
                                onBookCareAppointment = { name, spec, clinic ->
                                    recordsViewModel.requestAppointmentPrefill(name, spec, clinic)
                                    navController.navigate(Screen.Records.route)
                                },
                                onOpenAppointments = {
                                    recordsViewModel.setCategoryFilter("All")
                                    recordsViewModel.setSearchQuery("")
                                    navController.navigate(Screen.Records.route)
                                },
                                onAskAboutItem = ::askAbout
                            )
                        }

                        subPage(Screen.Records) {
                            RecordsScreen(
                                viewModel = recordsViewModel,
                                onNavigateToScan = ::openScanner,
                                onNavigateToAssistant = { navigateTopLevel(Screen.Assistant.route) },
                                onNavigateToPrescriptionHistory = { navigateTopLevel(Screen.Medicines.route) },
                                appPreferences = activeAppPreferences
                            )
                        }

                        subPage(Screen.Profile) {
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
                                onOpenFamily = { showProfileMenuSheet = true },
                                onOpenEmergencyId = { navController.navigate(Screen.EmergencyId.route) },
                                isViewingDependent = familyState.isViewingDependent,
                                onSwitchBackToSelf = {
                                    familyProfileManager.switchProfile(FamilyProfile.DEFAULT_SELF_ID)
                                },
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

                        composable(Screen.EcgRecording.route) {
                            BackHandler { navController.popBackStack() }
                            EcgRecordingScreen(
                                onBack = { navController.popBackStack() },
                                onSaveBpm = { bpm ->
                                    healthViewModel.logHeartRateReading(bpm)
                                }
                            )
                        }

                    }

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
                            onSelect = { screen -> navigateTopLevel(screen.route) }
                        )
                    }
                }
            }
        }

        if (showQuickActionSheet) {
            QuickActionBottomSheet(
                activeProfileName = activeProfile.bannerDisplayName,
                onDismiss = { showQuickActionSheet = false },
                onScanRx = ::openScanner,
                onAnalyzeLabReport = {
                    openAddRecordSignal++
                    navController.navigate(Screen.Labs.route)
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
                    navController.navigate(Screen.Profile.route) { launchSingleTop = true }
                }
            )
        }
    }
}

@Composable
private fun PageHeader(title: String, profileChip: @Composable () -> Unit, onBack: (() -> Unit)? = null) {
    val colors = MedZTheme.colors
    Row(
        Modifier.fillMaxWidth().background(colors.canvasTop.copy(alpha = .97f))
            .statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (onBack != null) RoundIconButton(Icons.AutoMirrored.Rounded.ArrowBack, "Back", onBack)
        Text(title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium,
            color = colors.inkPrimary, fontWeight = FontWeight.Bold)
        profileChip()
    }
}
