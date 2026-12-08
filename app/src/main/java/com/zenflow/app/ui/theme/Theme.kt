package com.zenflow.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// "Growth" Botanical Theme Palette
val ZenBackground = Color(0xFFF1F3EE)      // Soft botanical alabaster
val ZenSurface = Color(0xFFFFFFFF)         // Crisp white card surface
val ZenSurfaceVariant = Color(0xFFE4EAE0)  // Muted eucalyptus-linen tint
val ZenTextPrimary = Color(0xFF2B352D)     // Deep botanical charcoal
val ZenTextMuted = Color(0xFF667067)       // Muted sage-grey
val ZenTerracotta = Color(0xFF6B5344)      // Warm earth brown accent
val ZenForest = Color(0xFF4B694E)          // Primary moss / eucalyptus green
val ZenMint = Color(0xFFB4CCB5)            // Soft botanical sage-mint
val ZenSage = Color(0xFF7D9B7F)            // Muted sage green
val ZenOlive = Color(0xFF3E5942)           // Deep leaf green
val ZenGold = Color(0xFFB5935B)            // Warm sand gold
val ZenRose = Color(0xFFB56969)            // Muted dusty rose
val ZenBorder = Color(0xFFD9E0D4)          // Subtle botanical border

// Soft botanical & warm linen card tints
val PastelCoral = Color(0xFFEBD9CE)        // Warm sand-beige
val PastelHoney = Color(0xFFEFE6D2)        // Soft oat linen
val PastelMint = Color(0xFFDCE7DC)         // Pale eucalyptus
val PastelSky = Color(0xFFDCE5E2)          // Misty sage
val PastelLavender = Color(0xFFE5E1DF)     // Warm stone

private val ZenLightColorScheme = lightColorScheme(
    primary = ZenForest,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE7DC),
    onPrimaryContainer = ZenTextPrimary,
    secondary = ZenTerracotta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBE2DA),
    onSecondaryContainer = ZenTextPrimary,
    tertiary = ZenSage,
    onTertiary = Color.White,
    background = ZenBackground,
    onBackground = ZenTextPrimary,
    surface = ZenSurface,
    onSurface = ZenTextPrimary,
    surfaceVariant = ZenSurfaceVariant,
    onSurfaceVariant = ZenTextMuted,
    error = ZenRose,
    onError = Color.White,
    outline = ZenBorder
)

private val ZenTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 34.sp,
        color = ZenTextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        color = ZenTextPrimary
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = ZenTextPrimary
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = ZenTextPrimary
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = ZenTextMuted
    )
)

@Composable
fun ZenFlowTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZenLightColorScheme,
        typography = ZenTypography,
        content = content
    )
}
