package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.example.ui.components.Glass
import com.example.ui.components.style
import com.example.ui.theme.*
import org.junit.Assert.assertTrue
import org.junit.Test

class SoftglassTest {
    @Test
    fun glassLabelsMeetAAOnLightSurfaces() {
        for (theme in MedZVisualTheme.entries) {
            val surfaces = if (theme == MedZVisualTheme.PASTEL)
                listOf(Color.White, IosPillSurface, PastelMint, PastelSky, PastelButter)
            else listOf(Color.White, IosGroupedBg, OrangeSoftLight)
            for (variant in Glass.entries) {
                val style = variant.style(theme)
                for (background in surfaces) {
                    for (tint in listOf(style.top, style.bottom)) {
                        val ratio = (tint.compositeOver(background).luminance() + .05f) / (style.ink.luminance() + .05f)
                        assertTrue("$theme $variant on $background has contrast $ratio", ratio >= 4.5f)
                    }
                }
            }
        }
    }
}
