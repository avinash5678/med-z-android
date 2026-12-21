package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.theme.MedZVisualTheme
import com.example.ui.theme.ThemePreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemePreferencesUnitTest {

    @Test
    fun defaultsToMinimalOrangeAndExposesOnlyLightThemes() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("medz_theme_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        val themePrefs = ThemePreferences(context)
        assertEquals(MedZVisualTheme.MINIMAL_ORANGE, themePrefs.visualTheme.value)
        assertEquals(listOf("Minimal Orange", "Soft Pastel"), MedZVisualTheme.entries.map { it.label })
    }

    @Test
    fun migratesLegacyDarkPreferenceToMinimalOrange() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val rawPrefs = context.getSharedPreferences("medz_theme_prefs", Context.MODE_PRIVATE)
        rawPrefs.edit()
            .putString("visual_theme", "dark")
            .putString("dark_mode", "DARK")
            .commit()

        val themePrefs = ThemePreferences(context)
        assertEquals(MedZVisualTheme.MINIMAL_ORANGE, themePrefs.visualTheme.value)
        assertFalse(rawPrefs.contains("dark_mode"))
        assertEquals(MedZVisualTheme.MINIMAL_ORANGE.name, rawPrefs.getString("visual_theme", null))
    }

    @Test
    fun switchesAndPersistsBetweenMinimalOrangeAndPastel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("medz_theme_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        val themePrefs = ThemePreferences(context)
        themePrefs.setVisualTheme(MedZVisualTheme.PASTEL)
        assertEquals(MedZVisualTheme.PASTEL, ThemePreferences(context).visualTheme.value)

        themePrefs.toggleVisualTheme()
        assertEquals(MedZVisualTheme.MINIMAL_ORANGE, ThemePreferences(context).visualTheme.value)
    }
}
