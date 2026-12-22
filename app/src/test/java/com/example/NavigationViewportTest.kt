package com.example

import android.net.Uri
import com.example.data.model.Prescription
import com.example.data.model.RecommendedLabTest
import com.example.ui.viewmodel.PrescriptionScanState
import com.example.ui.viewmodel.PrescriptionViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.robolectric.annotation.Implements
import org.robolectric.annotation.Implementation
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.ui.navigation.MedZNavHost
import com.example.ui.navigation.Screen
import com.example.ui.screens.auth.SignInScreen
import com.example.ui.viewmodel.AuthUiState
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.util.FamilyProfileManager
import com.google.firebase.FirebaseApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-mdpi")
class NavigationViewportTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun launch(route: String = "/", theme: MedZVisualTheme = MedZVisualTheme.MINIMAL_ORANGE) {
        val context = rule.activity.applicationContext
        FirebaseApp.initializeApp(context)
        if (runCatching { androidx.work.WorkManager.getInstance(context) }.isFailure) {
            androidx.work.WorkManager.initialize(context, androidx.work.Configuration.Builder().build())
        }
        // Empty local profile keeps navigation tests offline and isolated from Firestore.
        val uid = "navigation-test"
        FamilyProfileManager(context, uid).addMember("Member", "Family", null, null, null)
        rule.activity.intent.data = Uri.parse("medz://app$route")
        rule.setContent {
            MyApplicationTheme(theme) {
                MedZNavHost(uid, theme, {}, {}, {})
            }
        }
    }

    private fun tag(name: String) = rule.onNodeWithTag(name, useUnmergedTree = true)
    private fun tab(screen: Screen) = tag("nav_item_${screen.route}").performClick()
    private fun tile(name: String) = rule.onNodeWithText(name).performScrollTo().performClick()
    private fun back() = rule.onNodeWithContentDescription("Back").performClick()
    private fun bounds(name: String) = tag(name).fetchSemanticsNode().boundsInRoot

    private fun checkDock(list: String) {
        tag(list).assertIsDisplayed()
        check(bounds(list).bottom <= bounds("med_z_bottom_navigation").top)
    }

    @Test fun emailSignInRequiresAnAddressAndCanReturnToGoogle() {
        var googleSelected = false
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                SignInScreen(AuthUiState.Unauthenticated(), { error("Unexpected email verification") }, { googleSelected = true })
            }
        }
        tag("email_sign_in_button").performScrollTo()
        tag("email_sign_in_button").performClick()
        val email = rule.onNode(hasSetTextAction())
        email.performTextReplacement("9876543210")
        rule.onNodeWithText("Send code").assertIsNotEnabled()
        email.performTextReplacement("test@example.org")
        rule.onNodeWithText("Send code").assertIsEnabled()
        rule.onNodeWithText("Cancel").performClick()
        tag("google_sign_in_button").performScrollTo().performClick()
        rule.runOnIdle { check(googleSelected) }
    }

    @Test fun homeLinksAndTabClearance() {
        launch()
        checkDock("home_screen_list")
        tile("Health Analysis")
        checkDock("health_tracker_list")
        tag("health_smartwatch_shortcut").performClick()
        checkDock("smartwatch_screen_list")
        tab(Screen.Home)
        tile("Smartwatch")
        checkDock("smartwatch_screen_list")
        tab(Screen.Home)
        tile("Medicines & Order")
        tag("scan_new_rx_button").performClick()
        tag("capture_prescription").assertIsDisplayed()
        back()
        checkDock("medicines_list")
        tab(Screen.Home)
        tile("Scan Rx")
        tag("prescription_upload_card").assertIsDisplayed()
        back()
        tile("Labs & Doctors")
        tag("labs_appointments").performClick()
        tag("records_book_appointment_button").assertIsDisplayed()
        back()
        tag("discovery_screen_list").assertIsDisplayed()
        back()
        tile("Medical Vault")
        tag("records_screen_list").assertIsDisplayed()
        back()
        rule.onNodeWithContentDescription("Profile & Emergency ID").performClick()
        tag("profile_emergency_id_card").assertIsDisplayed()
        back()
        tab(Screen.Assistant)
        val messages = bounds("assistant_messages_list")
        val input = bounds("assistant_message_input")
        check(bounds("assistant_header_brand_logo").bottom <= messages.top)
        check(messages.bottom <= input.top && input.bottom < bounds("med_z_bottom_navigation").top)
    }

    @Implements(PrescriptionViewModel::class, isInAndroidSdk = false)
    class SavedScan {
        private val result = MutableStateFlow(PrescriptionScanState(savedPrescription = Prescription(
            recommendedLabTests = listOf(RecommendedLabTest("A/B & C"), RecommendedLabTest("D + E"))
        )))
        @Implementation fun getScanState(): StateFlow<PrescriptionScanState> = result
    }

    @Test
    @Config(shadows = [SavedScan::class], instrumentedPackages = ["com.example.ui.viewmodel"])
    fun savedScanHandoffs() {
        launch("/scan-rx")
        tag("book_all_lab_tests_button").performScrollTo().performClick()
        rule.onNodeWithText("Booking for: A/B & C, D + E").assertIsDisplayed()
        back()
        tag("book_lab_test_button_1").performScrollTo().performClick()
        rule.onNodeWithText("Booking for: D + E").assertIsDisplayed()
        tag("clear_labs_booking_context").performClick()
        tag("labs_booking_context_banner").assertDoesNotExist()
        back()
        rule.onNodeWithText("Order / Manage Medicines").performScrollTo().performClick()
        checkDock("medicines_list")
    }

    @Test fun directLabsLinkHasNoBookingContextAndBackReturnsHome() {
        launch("/labs", MedZVisualTheme.PASTEL)
        tag("labs_appointments").assertIsDisplayed()
        tag("labs_booking_context_banner").assertDoesNotExist()
        back()
        checkDock("home_screen_list")
    }
}
