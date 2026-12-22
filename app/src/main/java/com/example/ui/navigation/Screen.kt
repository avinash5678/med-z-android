package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.Watch
import androidx.compose.ui.graphics.vector.ImageVector

enum class Screen(val route: String, val title: String, val icon: ImageVector? = null) {
    Home("/", "Home", Icons.Outlined.Home),
    Health("/health", "Health", Icons.Outlined.MonitorHeart),
    Medicines("/medicines", "Meds", Icons.Outlined.Medication),
    Smartwatch("/watch", "Watch", Icons.Outlined.Watch),
    Assistant("/ask", "Ask AI", Icons.Outlined.AutoAwesome),
    ScanPrescription("/scan-rx", "Scan Rx"),
    Labs("/labs", "Labs & Doctors"),
    Records("/vault", "Medical Vault"),
    Profile("/profile", "Profile & Emergency ID"),
    EmergencyId("emergency_id", "Emergency ID"),
    EcgRecording("ecg_recording", "Pulse Timer")
}

val BottomNavItems = Screen.entries.filter { it.icon != null }
