package com.example.ui.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.repository.AiRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.DiscoveryRepository
import com.example.data.repository.FirestoreRepository
import com.example.ui.screens.assistant.AssistantScreen
import com.example.ui.screens.discovery.DiscoveryScreen
import com.example.ui.screens.health.HealthTrackerScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.prescriptions.PrescriptionHistoryScreen
import com.example.ui.screens.prescriptions.ScanPrescriptionScreen
import com.example.ui.screens.profile.ProfileScreen
import com.example.ui.screens.records.RecordsScreen
import com.example.ui.theme.VioletContainer
import com.example.ui.theme.VioletPrimary
import com.example.ui.viewmodel.AssistantViewModel
import com.example.ui.viewmodel.DiscoveryViewModel
import com.example.ui.viewmodel.HealthViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.PrescriptionViewModel
import com.example.ui.viewmodel.ProfileViewModel
import com.example.ui.viewmodel.RecordsViewModel

@Composable
fun MedZNavHost(
    currentUserId: String,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val navController = rememberNavController()
    val context = LocalContext.current

    // Initialize repositories
    val firestoreRepository = remember(currentUserId) { FirestoreRepository(context) }
    val authRepository = remember { AuthRepository(context) }
    val aiRepository = remember { AiRepository() }
    val discoveryRepository = remember { DiscoveryRepository() }

    // Initialize ViewModels scoped to authenticated user
    val homeViewModel = remember(currentUserId) { HomeViewModel(currentUserId, firestoreRepository) }
    val assistantViewModel = remember(currentUserId) { AssistantViewModel(currentUserId, aiRepository, firestoreRepository) }
    val healthViewModel = remember(currentUserId) { HealthViewModel(currentUserId, firestoreRepository) }
    val prescriptionViewModel = remember(currentUserId) { PrescriptionViewModel(currentUserId, aiRepository, firestoreRepository) }
    val recordsViewModel = remember(currentUserId) { RecordsViewModel(currentUserId, firestoreRepository) }
    val discoveryViewModel = remember { DiscoveryViewModel(discoveryRepository, aiRepository) }
    val profileViewModel = remember(currentUserId) { ProfileViewModel(currentUserId, firestoreRepository, authRepository) }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    // Check if bottom bar should be shown
    val showBottomBar = BottomNavItems.any { it.route == currentRoute }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    modifier = Modifier
                        .windowInsetsPadding(WindowInsets.navigationBars)
                        .testTag("med_z_bottom_navigation"),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp
                ) {
                    BottomNavItems.forEach { screen ->
                        val selected = currentRoute == screen.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (currentRoute != screen.route) {
                                    navController.navigate(screen.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            },
                            icon = {
                                val icon = if (selected) screen.selectedIcon else screen.unselectedIcon
                                if (icon != null) {
                                    Icon(
                                        imageVector = icon,
                                        contentDescription = screen.title
                                    )
                                }
                            },
                            label = {
                                Text(
                                    text = screen.title,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = VioletPrimary,
                                selectedTextColor = VioletPrimary,
                                indicatorColor = VioletContainer,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.testTag("nav_item_${screen.route}")
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // Home Destination
            composable(Screen.Home.route) {
                val dashboardData by homeViewModel.uiState.collectAsState()
                HomeScreen(
                    dashboardData = dashboardData,
                    onNavigateToAssistant = {
                        navController.navigate(Screen.Assistant.route)
                    },
                    onNavigateToScan = {
                        navController.navigate(Screen.ScanPrescription.route)
                    },
                    onNavigateToHealth = {
                        navController.navigate(Screen.Health.route)
                    },
                    onNavigateToMedicines = {
                        discoveryViewModel.setTab(com.example.ui.viewmodel.DiscoveryTab.MEDICINES)
                        navController.navigate(Screen.MedicineDiscovery.route)
                    },
                    onNavigateToLabTests = {
                        discoveryViewModel.setTab(com.example.ui.viewmodel.DiscoveryTab.LAB_TESTS)
                        navController.navigate(Screen.LabTestDiscovery.route)
                    },
                    onNavigateToRecords = {
                        navController.navigate(Screen.Records.route)
                    },
                    onNavigateToProfile = {
                        navController.navigate(Screen.Profile.route)
                    },
                    onNavigateToPrescriptionHistory = {
                        navController.navigate(Screen.PrescriptionHistory.route)
                    }
                )
            }

            // AI Assistant Destination
            composable(Screen.Assistant.route) {
                AssistantScreen(viewModel = assistantViewModel)
            }

            // Health Tracker Destination
            composable(Screen.Health.route) {
                HealthTrackerScreen(viewModel = healthViewModel)
            }

            // Health Records Destination
            composable(Screen.Records.route) {
                RecordsScreen(viewModel = recordsViewModel)
            }

            // Profile Destination
            composable(Screen.Profile.route) {
                ProfileScreen(
                    viewModel = profileViewModel,
                    onSignOutComplete = onSignOut
                )
            }

            // Sub-screen: Scan Prescription
            composable(Screen.ScanPrescription.route) {
                BackHandler {
                    navController.popBackStack()
                }
                ScanPrescriptionScreen(
                    viewModel = prescriptionViewModel,
                    onSavedSuccessfully = {
                        navController.navigate(Screen.PrescriptionHistory.route) {
                            popUpTo(Screen.ScanPrescription.route) { inclusive = true }
                        }
                    }
                )
            }

            // Sub-screen: Prescription History
            composable(Screen.PrescriptionHistory.route) {
                BackHandler {
                    navController.popBackStack()
                }
                PrescriptionHistoryScreen(
                    viewModel = prescriptionViewModel,
                    onNavigateToScan = {
                        navController.navigate(Screen.ScanPrescription.route)
                    }
                )
            }

            // Sub-screen: Medicine Discovery
            composable(Screen.MedicineDiscovery.route) {
                BackHandler {
                    navController.popBackStack()
                }
                DiscoveryScreen(
                    viewModel = discoveryViewModel,
                    onAskAboutItem = { query ->
                        assistantViewModel.sendMessage(query)
                        navController.navigate(Screen.Assistant.route)
                    }
                )
            }

            // Sub-screen: Lab Tests Discovery
            composable(Screen.LabTestDiscovery.route) {
                BackHandler {
                    navController.popBackStack()
                }
                DiscoveryScreen(
                    viewModel = discoveryViewModel,
                    onAskAboutItem = { query ->
                        assistantViewModel.sendMessage(query)
                        navController.navigate(Screen.Assistant.route)
                    }
                )
            }
        }
    }
}
