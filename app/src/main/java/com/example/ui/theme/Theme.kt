package com.example.ui.theme

import android.content.Context
import androidx.compose.material3.MaterialTheme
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
    MINIMAL_ORANGE("Minimal Orange"),
    PASTEL("Soft Pastel")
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
    val tile = 22.dp
    val card = 26.dp
    val hero = 28.dp
    val tabBar = 36.dp
}

@Immutable
data class MedZPalette(
    val visualTheme: MedZVisualTheme,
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
    val signal: Color get() = if (visualTheme == MedZVisualTheme.PASTEL) PastelAccent else OrangeAccent
    val backgroundBrush: Brush
        get() = Brush.verticalGradient(listOf(canvasTop, canvasBottom))
}

private fun minimalOrangeLightPalette() = MedZPalette(
    visualTheme = MedZVisualTheme.MINIMAL_ORANGE,
    canvasTop = IosGroupedBg,
    canvasBottom = IosGroupedBg,
    cardSurface = IosCardSurface,
    cardGlass = IosTranslucentWhite,
    cardNeutral = IosCardSurface,
    bentoMint = IosCardSurface,
    bentoSky = IosCardSurface,
    bentoButter = OrangeSoftLight,
    bentoGray = IosCardSurface,
    accent = OrangeInk,
    accentSoft = OrangeSoftLight,
    onAccent = Color.White,
    inkPrimary = InkBlack,
    inkSecondary = InkSecondaryLight,
    inkMuted = InkMutedLight,
    iconButtonBg = IosCardSurface,
    tabBarBg = IosCardSurface,
    tabActiveBg = InkBlack,
    tabActiveIcon = Color.White,
    tabInactiveIcon = InkSecondaryLight,
    divider = IosHairlineBorder,
    danger = ClinicalRed,
    statusGood = ClinicalGreen,
    statusCaution = ClinicalAmber
)

private fun pastelLightPalette() = MedZPalette(
    visualTheme = MedZVisualTheme.PASTEL,
    canvasTop = Color(0xFFF8F9FA),
    canvasBottom = Color(0xFFF8F9FA),
    cardSurface = IosPillSurface,
    cardGlass = IosTranslucentWhite,
    cardNeutral = IosPillSurface,
    bentoMint = PastelMint,
    bentoSky = PastelSky,
    bentoButter = PastelButter,
    bentoGray = IosPillSurface,
    accent = PastelAccent,
    accentSoft = PastelSoftLight,
    onAccent = Color.White,
    inkPrimary = InkBlack,
    inkSecondary = InkSecondaryLight,
    inkMuted = InkMutedLight,
    iconButtonBg = IosPillSurface,
    tabBarBg = IosCardSurface,
    tabActiveBg = InkBlack,
    tabActiveIcon = Color.White,
    tabInactiveIcon = InkSecondaryLight,
    divider = IosHairlineBorder,
    danger = ClinicalRed,
    statusGood = ClinicalGreen,
    statusCaution = ClinicalAmber
)

val LocalMedZColors = staticCompositionLocalOf { minimalOrangeLightPalette() }

object MedZTheme {
    val colors: MedZPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalMedZColors.current
}

class ThemePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("medz_theme_prefs", Context.MODE_PRIVATE)

    private val _visualTheme = MutableStateFlow(migrateAndReadVisualTheme())
    val visualTheme: StateFlow<MedZVisualTheme> = _visualTheme.asStateFlow()

    private fun migrateAndReadVisualTheme(): MedZVisualTheme {
        val raw = runCatching { prefs.getString("visual_theme", null) }.getOrNull()
        val normalized = raw?.trim()?.lowercase()
        val resolved = when (normalized) {
            "pastel" -> MedZVisualTheme.PASTEL
            "minimal_orange", "minimal-orange", "dark", null, "" -> MedZVisualTheme.MINIMAL_ORANGE
            else -> MedZVisualTheme.entries.firstOrNull { it.name.equals(raw, ignoreCase = true) }
                ?: MedZVisualTheme.MINIMAL_ORANGE
        }
        // Clean up any legacy dark_mode key and persist migrated theme
        if (prefs.contains("dark_mode") || raw != resolved.name) {
            prefs.edit()
                .remove("dark_mode")
                .putString("visual_theme", resolved.name)
                .apply()
        }
        return resolved
    }

    fun setVisualTheme(theme: MedZVisualTheme) {
        prefs.edit()
            .remove("dark_mode")
            .putString("visual_theme", theme.name)
            .apply()
        _visualTheme.value = theme
    }

    fun toggleVisualTheme() {
        val next = if (_visualTheme.value == MedZVisualTheme.MINIMAL_ORANGE) {
            MedZVisualTheme.PASTEL
        } else {
            MedZVisualTheme.MINIMAL_ORANGE
        }
        setVisualTheme(next)
    }
}

@Composable
fun MyApplicationTheme(
    visualTheme: MedZVisualTheme = MedZVisualTheme.MINIMAL_ORANGE,
    content: @Composable () -> Unit
) {
    val palette = when (visualTheme) {
        MedZVisualTheme.MINIMAL_ORANGE -> minimalOrangeLightPalette()
        MedZVisualTheme.PASTEL -> pastelLightPalette()
    }

    val colorScheme = lightColorScheme(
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
        surfaceVariant = IosPillSurface,
        onSurfaceVariant = palette.inkSecondary,
        outline = IosHairlineBorder,
        error = palette.danger,
        onError = Color.White,
        errorContainer = Color(0xFFFEE2E2),
        onErrorContainer = Color(0xFF991B1B)
    )

    CompositionLocalProvider(LocalMedZColors provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
