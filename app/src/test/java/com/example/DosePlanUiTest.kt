package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.ui.screens.prescriptions.DailyPlan
import com.example.ui.screens.prescriptions.MedicineEditor
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.theme.MyApplicationTheme
import com.example.util.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w390dp-h844dp-port-mdpi")
class DosePlanUiTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    @Test fun reviewReminderAndCorrectWithoutDoubleLogging() {
        val prefs = AppPreferences(rule.activity, "ui-" + System.nanoTime())
        val slot = DoseSlot.MORNING
        val item = ScheduledMedication(name = "Sample", slots = listOf(slot), minutes = mapOf(slot to 480))
        prefs.addScheduledMedications(listOf(item))
        rule.activity.intent.putExtra(DoseAlerts.REVIEW, PlannedDose(item, slot).key(doseDay()))
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    DailyPlan(listOf(item), prefs, null) {}
                }
            }
        }
        rule.onNodeWithText("Yes, taken").performClick()
        rule.onNodeWithText("Mark taken").assertDoesNotExist()
        rule.onNodeWithText("Missed").assertDoesNotExist()
        rule.runOnIdle { check(prefs.getDoseLogStatus(item.id, slot) == DoseLogStatus.TAKEN) }
        rule.onNodeWithText("Correct log").performScrollTo().performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.runOnIdle { check(prefs.getDoseLogStatus(item.id, slot) == DoseLogStatus.TAKEN) }
        rule.onNodeWithText("Correct log").performScrollTo().performClick()
        rule.onNodeWithText("Clear entry").performClick()
        rule.onNodeWithText("Mark taken").assertExists()
        rule.runOnIdle { check(prefs.getDoseLogStatus(item.id, slot) == null) }
    }

    @Test fun cannotSaveAnUnconfirmedTime() {
        val prefs = AppPreferences(rule.activity, "manual-" + System.nanoTime())
        val item = ScheduledMedication(name = "Sample", slots = listOf(DoseSlot.MORNING))
        rule.setContent {
            MyApplicationTheme(MedZVisualTheme.MINIMAL_ORANGE) {
                var editing by remember { mutableStateOf(false) }
                val active = listOf(item)
                if (editing) MedicineEditor(item, active, prefs) { editing = false }
                else Column(Modifier.verticalScroll(rememberScrollState())) {
                    DailyPlan(active, prefs, null) { editing = true }
                }
            }
        }
        rule.onNodeWithText("Edit").performScrollTo().performClick()
        rule.onNodeWithText("Set time").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Save schedule").assertIsNotEnabled()
    }
}
