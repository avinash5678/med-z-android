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
import com.example.ui.screens.auth.VerifyEmailScreen
import com.example.ui.screens.auth.allowedChallengeUrl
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

    @Test fun turnstileAllowsOnlyHostedPageAndCloudflareFrames() {
        val page = "https://auth.med-z.store/challenge?action=otp_send"
        val script = "https://challenges.cloudflare.com/turnstile/v0/api.js"
        check(allowedChallengeUrl(Uri.parse(page), page, true))
        check(allowedChallengeUrl(Uri.parse(script), page, false))
        check(!allowedChallengeUrl(Uri.parse(script), page, true))
        check(!allowedChallengeUrl(Uri.parse(page + "&redirect=1"), page, true))
        for (url in listOf("http://challenges.cloudflare.com", "https://challenges.cloudflare.com.example",
            "https://challenges.cloudflare.com@other.example", "file:///local", "javascript:void(0)")) {
            check(!allowedChallengeUrl(Uri.parse(url), page, false))
        }
    }

    @Test fun emailSignInRequiresAnAddressAndCanReturnToGoogle() {
        var googleSelected = false
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                SignInScreen(AuthUiState.Unauthenticated(), { error("Unexpected email verification") },
                    { googleSelected = true }, { _, _, _ -> error("Unexpected password request") })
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

    @Test fun passwordCreationAndRecovery() {
        val calls = mutableListOf<String>()
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                SignInScreen(AuthUiState.Unauthenticated(), {}, {}, { action, email, password ->
                    check(email == "test@example.org")
                    if (action.name == "Reset") check(password.isEmpty())
                    calls.add(action.name)
                })
            }
        }
        fun tap(text: String) = rule.onNodeWithText(text).performScrollTo().performClick()
        tag("auth_email").performTextReplacement("test@example.org")
        tap("Create account")
        tag("auth_password").performTextReplacement("example123")
        tap("Create account")
        rule.onNodeWithText("Passwords don’t match.").assertExists()
        tag("auth_confirm").performTextReplacement("example123")
        tap("Create account")
        tap("Back to sign in")
        tag("auth_password").performTextReplacement("example123")
        tap("Sign in")
        tap("Forgot password?")
        tap("Send reset link")
        rule.onNodeWithText("Use another email").assertExists()
        rule.runOnIdle { check(calls == listOf("Create", "Login", "Reset")) }
    }

    @Test fun unverifiedUserCanRetryOrSignOut() {
        var sends = 0
        var signedOut = false
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                VerifyEmailScreen("test@example.org", { sends++ }, { false }, { signedOut = true })
            }
        }
        rule.onNodeWithText("I’ve verified my email").performScrollTo().performClick()
        rule.onNodeWithText("Waiting for verification. Open the link and try again.").assertExists()
        rule.onNodeWithText("Sign out").performScrollTo().performClick()
        rule.runOnIdle { check(sends == 1 && signedOut) }
    }

    @Test fun restoredSessionChecksVerificationWithoutSendingMail() {
        var checks = 0
        var sends = 0
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                VerifyEmailScreen("test@example.org", { sends++ }, { checks++; true }, {}, restored = true)
            }
        }
        rule.runOnIdle { check(checks == 1 && sends == 0) }
    }

    @Test
    @Config(qualifiers = "w487dp-h1060dp-port-mdpi")
    fun dashboardUsesTallViewport() {
        launch()
        tag("home_heart_hero_stage").assertIsDisplayed()
        checkDock("home_screen_list")
        val last = bounds("bento_medical_vault")
        val gap = bounds("home_screen_list").bottom - last.bottom
        check(gap in 0f..24f) { "Gap below shortcuts: $gap" }
        check(last.top == bounds("bento_labs_&_doctors").top)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-port-mdpi")
    fun dashboardScrollsOnCompactPhone() {
        launch()
        tag("home_heart_hero_stage").assertIsDisplayed()
        tag("home_screen_list").performScrollToKey("home_bento_grid")
        tag("bento_medical_vault").performScrollTo().assertIsDisplayed()
        checkDock("home_screen_list")
    }

    @Test fun dashboardWatchRanges() {
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                com.example.ui.screens.smartwatch.WatchActivity(emptyList())
            }
        }
        rule.onNodeWithText("7 days").assertIsSelected()
        rule.onNodeWithText("30 days").performClick().assertIsSelected()
        rule.onNodeWithText("No saved watch readings in the last 30 days.").assertIsDisplayed()
    }

    @Test fun dashboardWatchAveragesRecordedSamples() {
        val now = System.currentTimeMillis()
        val readings = listOf(70, 80).map {
            com.example.data.model.HealthMetric(heartRate = it, recordedAtMs = now)
        }
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                com.example.ui.screens.smartwatch.WatchActivity(readings)
            }
        }
        rule.onNodeWithText("75").assertIsDisplayed()
        rule.onNodeWithText("30 days").performClick()
        rule.onNodeWithContentDescription("75 bpm", substring = true).assertExists()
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
