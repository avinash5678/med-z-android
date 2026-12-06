package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.ui.components.FloatingPillTabBar
import com.example.ui.screens.assistant.AssistantScreen
import com.example.ui.screens.discovery.DiscoveryScreen
import com.example.ui.screens.health.EcgRecordingScreen
import com.example.ui.screens.health.HealthTrackerScreen
import com.example.ui.screens.home.HomeScreen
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

@Composable
fun MedZNavHost(
    currentUserId: String,
    visualTheme: MedZVisualTheme,
    darkMode: MedZDarkMode,
    onSelectVisualTheme: (MedZVisualTheme) -> Unit,
    onToggleVisualTheme: () -> Unit,
    onSelectDarkMode: (MedZDarkMode) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    val firestoreRepository = remember(currentUserId) { FirestoreRepository(context) }
    val authRepository = remember { AuthRepository(context) }
    val aiRepository = remember { AiRepository() }
    val discoveryRepository = remember { DiscoveryRepository() }

    val homeViewModel = remember(currentUserId) { HomeViewModel(currentUserId, firestoreRepository) }
    val assistantViewModel = remember(currentUserId) { AssistantViewModel(currentUserId, aiRepository, firestoreRepository) }
    val healthViewModel = remember(currentUserId) { HealthViewModel(currentUserId, firestoreRepository) }
    val prescriptionViewModel = remember(currentUserId) { PrescriptionViewModel(currentUserId, aiRepository, firestoreRepository) }
    val recordsViewModel = remember(currentUserId) { RecordsViewModel(currentUserId, firestoreRepository) }
    val discoveryViewModel = remember { DiscoveryViewModel(discoveryRepository, aiRepository) }
    val profileViewModel = remember(currentUserId) { ProfileViewModel(currentUserId, firestoreRepository, authRepository) }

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
                val dashboardData by homeViewModel.uiState.collectAsState()
                HomeScreen(
                    dashboardData = dashboardData,
                    onToggleTheme = onToggleVisualTheme,
                    onRetry = { homeViewModel.refresh() },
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
                    onAttachPrescription = { navController.navigate(Screen.ScanPrescription.route) }
                )
            }

            composable(Screen.Health.route) {
                HealthTrackerScreen(
                    viewModel = healthViewModel,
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
                    visualTheme = visualTheme,
                    darkMode = darkMode,
                    onSelectVisualTheme = onSelectVisualTheme,
                    onSelectDarkMode = onSelectDarkMode,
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
