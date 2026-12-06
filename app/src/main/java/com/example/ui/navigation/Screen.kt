package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.FolderShared
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Person
import androidx.compose.ui.graphics.vector.ImageVector

sealed class Screen(
    val route: String,
    val title: String,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null
) {
    data object Home : Screen(
        route = "home",
        title = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    )

    data object Assistant : Screen(
        route = "assistant",
        title = "Ask Med Z",
        selectedIcon = Icons.Filled.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome
    )

    data object Health : Screen(
        route = "health",
        title = "Health",
        selectedIcon = Icons.Filled.MonitorHeart,
        unselectedIcon = Icons.Outlined.MonitorHeart
    )

    data object Records : Screen(
        route = "records",
        title = "Records",
        selectedIcon = Icons.Filled.FolderShared,
        unselectedIcon = Icons.Outlined.FolderShared
    )

    data object Profile : Screen(
        route = "profile",
        title = "Profile",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person
    )

    // Additional sub-routes
    data object ScanPrescription : Screen(
        route = "scan_prescription",
        title = "Scan Prescription"
    )

    data object PrescriptionHistory : Screen(
        route = "prescription_history",
        title = "Prescription History"
    )

    data object MedicineDiscovery : Screen(
        route = "medicine_discovery",
        title = "Find Medicines"
    )

    data object LabTestDiscovery : Screen(
        route = "lab_test_discovery",
        title = "Lab Tests"
    )

    data object BookAppointment : Screen(
        route = "book_appointment",
        title = "Book Appointment"
    )

    data object LogVitals : Screen(
        route = "log_vitals",
        title = "Track Vitals"
    )
}

val BottomNavItems = listOf(
    Screen.Home,
    Screen.Assistant,
    Screen.Health,
    Screen.Records,
    Screen.Profile
)
