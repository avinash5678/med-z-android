package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Reference 1: Pastel Bento Palette
val PastelMint = Color(0xFFCFE8BC)
val PastelSky = Color(0xFFBDE7F0)
val PastelButter = Color(0xFFFBE38A)
val PastelGray = Color(0xFFF4F4F4)
val PastelCanvas = Color(0xFFFFFFFF)

// Reference 1: Dark Mode (desaturated deep tones on true black)
val PastelMintDark = Color(0xFF283A22)
val PastelSkyDark = Color(0xFF1F363D)
val PastelButterDark = Color(0xFF3D341C)
val PastelGrayDark = Color(0xFF1C1C1E)

// Reference 2: Minimal Orange Palette
val MinimalBgTop = Color(0xFFF7F7F7)
val MinimalBgBottom = Color(0xFFE4E5E6)
val MinimalGlassLight = Color(0xEBFFFFFF)
val OrangeAccent = Color(0xFFF26B1D)
val OrangeAccentDark = Color(0xFFFF7D33)
val OrangeSoftLight = Color(0xFFFFEFE6)
val OrangeSoftDark = Color(0xFF3A2114)

// Editorial Neutral Ink & Dark Surfaces
val InkBlack = Color(0xFF111111)
val InkSecondaryLight = Color(0xFF6E6E73)
val InkMutedLight = Color(0xFF9A9AA0)
val TrueBlack = Color(0xFF000000)
val DarkBgBottom = Color(0xFF121214)
val DarkCard = Color(0xFF1C1C1E)
val DarkCardElevated = Color(0xFF262629)
val InkWhite = Color(0xFFF5F5F7)
val InkSecondaryDark = Color(0xFFA1A1A6)
val InkMutedDark = Color(0xFF636366)

// Clinical Semantic Colors
val ClinicalGreen = Color(0xFF1E8E4E)
val ClinicalGreenDark = Color(0xFF4ADE80)
val ClinicalAmber = Color(0xFFD97706)
val ClinicalRed = Color(0xFFDC2626)
val ClinicalRedDark = Color(0xFFF87171)
val ClinicalBlue = Color(0xFF2563EB)

// Legacy aliases preserved for sub-screens transitioning to MedZTheme tokens
val VioletPrimary = OrangeAccent
val VioletPrimaryDark = Color(0xFFD4560F)
val VioletPrimaryLight = Color(0xFFFF8847)
val VioletContainer = OrangeSoftLight
val OnVioletContainer = InkBlack
val MedicalTeal = ClinicalGreen
val MedicalTealContainer = PastelMint
val MedicalBlue = ClinicalBlue
val MedicalBlueContainer = PastelSky
val MedicalAmber = ClinicalAmber
val MedicalAmberContainer = PastelButter
val MedicalRose = ClinicalRed
val MedicalRoseContainer = Color(0xFFFFE4E6)
val BackgroundLight = MinimalBgTop
val SurfaceLight = PastelCanvas
val SurfaceVariantLight = PastelGray
val OutlineLight = Color(0xFFE5E5EA)
val OutlineVariantLight = Color(0xFFD1D1D6)
val TextPrimaryLight = InkBlack
val TextSecondaryLight = InkSecondaryLight
val TextTertiaryLight = InkMutedLight
val VioletDarkPrimary = OrangeAccentDark
val BackgroundDark = TrueBlack
val SurfaceDark = DarkCard
val SurfaceVariantDark = DarkCardElevated
