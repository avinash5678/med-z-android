package com.example.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class MedZVisualTheme(val label: String) {
    PASTEL("Pastel"),
    MINIMAL_ORANGE("Minimal Orange")
}

enum class MedZDarkMode(val label: String) {
    SYSTEM("Auto"),
    LIGHT("Light"),
    DARK("Dark")
}

object MedZSpacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 32.dp
}

object MedZRadii {
    val chip = 999.dp
    val tile = 24.dp
    val card = 28.dp
    val hero = 32.dp
    val tabBar = 36.dp
}

@Immutable
data class MedZPalette(
    val visualTheme: MedZVisualTheme,
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasBottom: Color,
    val cardSurface: Color,
    val cardGlass: Color,
    val cardNeutral: Color,
    val bentoMint: Color,
    val bentoSky: Color,
    val bentoButter: Color,
    val bentoGray: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val iconButtonBg: Color,
    val tabBarBg: Color,
    val tabActiveBg: Color,
    val tabActiveIcon: Color,
    val tabInactiveIcon: Color,
    val divider: Color,
    val danger: Color,
    val statusGood: Color,
    val statusCaution: Color
) {
    val backgroundBrush: Brush
        get() = Brush.verticalGradient(listOf(canvasTop, canvasBottom))
}

private fun pastelLightPalette() = MedZPalette(
    visualTheme = MedZVisualTheme.PASTEL,
    isDark = false,
    canvasTop = PastelCanvas,
    canvasBottom = PastelCanvas,
    cardSurface = PastelGray,
    cardGlass = Color(0xEBF7F7F7),
    cardNeutral = PastelGray,
    bentoMint = PastelMint,
    bentoSky = PastelSky,
    bentoButter = PastelButter,
    bentoGray = PastelGray,
    accent = OrangeAccent,
    accentSoft = OrangeSoftLight,
    onAccent = Color.White,
    inkPrimary = InkBlack,
    inkSecondary = InkSecondaryLight,
    inkMuted = InkMutedLight,
    iconButtonBg = PastelGray,
    tabBarBg = Color(0xF2FFFFFF),
    tabActiveBg = InkBlack,
    tabActiveIcon = Color.White,
    tabInactiveIcon = InkMutedLight,
    divider = Color(0xFFEAEAEF),
    danger = ClinicalRed,
    statusGood = ClinicalGreen,
    statusCaution = ClinicalAmber
)

private fun minimalOrangeLightPalette() = MedZPalette(
    visualTheme = MedZVisualTheme.MINIMAL_ORANGE,
    isDark = false,
    canvasTop = MinimalBgTop,
    canvasBottom = MinimalBgBottom,
    cardSurface = MinimalGlassLight,
    cardGlass = Color(0xD9FFFFFF),
    cardNeutral = Color(0xE6FFFFFF),
    bentoMint = Color(0xE6FFFFFF),
    bentoSky = Color(0xE6FFFFFF),
    bentoButter = OrangeSoftLight,
    bentoGray = Color(0xCCFFFFFF),
    accent = OrangeAccent,
    accentSoft = OrangeSoftLight,
    onAccent = Color.White,
    inkPrimary = InkBlack,
    inkSecondary = InkSecondaryLight,
    inkMuted = InkMutedLight,
    iconButtonBg = Color(0xE6FFFFFF),
    tabBarBg = Color(0xEDFFFFFF),
    tabActiveBg = InkBlack,
    tabActiveIcon = Color.White,
    tabInactiveIcon = InkMutedLight,
    divider = Color(0xFFE0E0E5),
    danger = ClinicalRed,
    statusGood = ClinicalGreen,
    statusCaution = ClinicalAmber
)

private fun pastelDarkPalette() = MedZPalette(
    visualTheme = MedZVisualTheme.PASTEL,
    isDark = true,
    canvasTop = TrueBlack,
    canvasBottom = TrueBlack,
    cardSurface = DarkCard,
    cardGlass = Color(0xE61C1C1E),
    cardNeutral = DarkCard,
    bentoMint = PastelMintDark,
    bentoSky = PastelSkyDark,
    bentoButter = PastelButterDark,
    bentoGray = DarkCard,
    accent = OrangeAccentDark,
    accentSoft = OrangeSoftDark,
    onAccent = Color.White,
    inkPrimary = InkWhite,
    inkSecondary = InkSecondaryDark,
    inkMuted = InkMutedDark,
    iconButtonBg = DarkCard,
    tabBarBg = Color(0xEB1C1C1E),
    tabActiveBg = InkWhite,
    tabActiveIcon = InkBlack,
    tabInactiveIcon = InkMutedDark,
    divider = Color(0xFF2C2C2E),
    danger = ClinicalRedDark,
    statusGood = ClinicalGreenDark,
    statusCaution = Color(0xFFFBBF24)
)

private fun minimalOrangeDarkPalette() = MedZPalette(
    visualTheme = MedZVisualTheme.MINIMAL_ORANGE,
    isDark = true,
    canvasTop = TrueBlack,
    canvasBottom = DarkBgBottom,
    cardSurface = DarkCard,
    cardGlass = Color(0xE61C1C1E),
    cardNeutral = DarkCard,
    bentoMint = DarkCard,
    bentoSky = DarkCard,
    bentoButter = OrangeSoftDark,
    bentoGray = DarkCardElevated,
    accent = OrangeAccentDark,
    accentSoft = OrangeSoftDark,
    onAccent = Color.White,
    inkPrimary = InkWhite,
    inkSecondary = InkSecondaryDark,
    inkMuted = InkMutedDark,
    iconButtonBg = DarkCard,
    tabBarBg = Color(0xEB1C1C1E),
    tabActiveBg = InkWhite,
    tabActiveIcon = InkBlack,
    tabInactiveIcon = InkMutedDark,
    divider = Color(0xFF2C2C2E),
    danger = ClinicalRedDark,
    statusGood = ClinicalGreenDark,
    statusCaution = Color(0xFFFBBF24)
)

val LocalMedZColors = staticCompositionLocalOf { pastelLightPalette() }

object MedZTheme {
    val colors: MedZPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalMedZColors.current
}

class ThemePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("medz_theme_prefs", Context.MODE_PRIVATE)

    private val _visualTheme = MutableStateFlow(readVisualTheme())
    val visualTheme: StateFlow<MedZVisualTheme> = _visualTheme.asStateFlow()

    private val _darkMode = MutableStateFlow(readDarkMode())
    val darkMode: StateFlow<MedZDarkMode> = _darkMode.asStateFlow()

    private fun readVisualTheme(): MedZVisualTheme {
        val raw = prefs.getString("visual_theme", MedZVisualTheme.PASTEL.name)
        return MedZVisualTheme.entries.firstOrNull { it.name == raw } ?: MedZVisualTheme.PASTEL
    }

    private fun readDarkMode(): MedZDarkMode {
        val raw = prefs.getString("dark_mode", MedZDarkMode.SYSTEM.name)
        return MedZDarkMode.entries.firstOrNull { it.name == raw } ?: MedZDarkMode.SYSTEM
    }

    fun setVisualTheme(theme: MedZVisualTheme) {
        prefs.edit().putString("visual_theme", theme.name).apply()
        _visualTheme.value = theme
    }

    fun toggleVisualTheme() {
        val next = if (_visualTheme.value == MedZVisualTheme.PASTEL) {
            MedZVisualTheme.MINIMAL_ORANGE
        } else {
            MedZVisualTheme.PASTEL
        }
        setVisualTheme(next)
    }

    fun setDarkMode(mode: MedZDarkMode) {
        prefs.edit().putString("dark_mode", mode.name).apply()
        _darkMode.value = mode
    }
}

@Composable
fun MyApplicationTheme(
    visualTheme: MedZVisualTheme = MedZVisualTheme.PASTEL,
    darkModePreference: MedZDarkMode = MedZDarkMode.SYSTEM,
    darkTheme: Boolean = when (darkModePreference) {
        MedZDarkMode.SYSTEM -> isSystemInDarkTheme()
        MedZDarkMode.LIGHT -> false
        MedZDarkMode.DARK -> true
    },
    content: @Composable () -> Unit
) {
    val palette = when {
        darkTheme && visualTheme == MedZVisualTheme.PASTEL -> pastelDarkPalette()
        darkTheme && visualTheme == MedZVisualTheme.MINIMAL_ORANGE -> minimalOrangeDarkPalette()
        visualTheme == MedZVisualTheme.PASTEL -> pastelLightPalette()
        else -> minimalOrangeLightPalette()
    }

    val colorScheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.inkPrimary,
            secondary = palette.bentoMint,
            onSecondary = palette.inkPrimary,
            secondaryContainer = palette.bentoSky,
            onSecondaryContainer = palette.inkPrimary,
            tertiary = palette.bentoButter,
            background = palette.canvasTop,
            onBackground = palette.inkPrimary,
            surface = palette.cardSurface,
            onSurface = palette.inkPrimary,
            surfaceVariant = DarkCardElevated,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.divider,
            error = palette.danger,
            onError = Color.White,
            errorContainer = Color(0xFF451212),
            onErrorContainer = Color(0xFFFCA5A5)
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            primaryContainer = palette.accentSoft,
            onPrimaryContainer = palette.inkPrimary,
            secondary = palette.bentoMint,
            onSecondary = palette.inkPrimary,
            secondaryContainer = palette.bentoSky,
            onSecondaryContainer = palette.inkPrimary,
            tertiary = palette.bentoButter,
            background = palette.canvasTop,
            onBackground = palette.inkPrimary,
            surface = palette.cardSurface,
            onSurface = palette.inkPrimary,
            surfaceVariant = PastelGray,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.divider,
            error = palette.danger,
            onError = Color.White,
            errorContainer = Color(0xFFFEE2E2),
            onErrorContainer = Color(0xFF991B1B)
        )
    }

    CompositionLocalProvider(LocalMedZColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
