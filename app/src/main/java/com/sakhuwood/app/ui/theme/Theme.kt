package com.sakhuwood.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object AppColors {
    val Bg = Color(0xFFFAF6F0)
    val Surface = Color(0xFFFFFFFF)
    val Warm = Color(0xFFF3EADC)
    val WarmCard = Color(0xFFFCFAF7)
    val TabBar = Color(0xFFEFE4D4)
    val Chip = Color(0xFFF0E2CF)
    val Ink = Color(0xFF241911)
    val Muted = Color(0xFF655344)
    val WoodDark = Color(0xFF4A2C18)
    val WoodMid = Color(0xFF7C4A26)
    val WoodLight = Color(0xFFB97A45)
    val WoodFill = Color(0xFFDAB993)
    val Accent = Color(0xFFA64B1E)
    val AccentDark = Color(0xFF883B15)
    val Border = Color(0xFFE3D5C3)
    val InputBorder = Color(0xFFD7C5AE)
    val Gold = Color(0xFFE4C4A2)
    val Peach = Color(0xFFFFD7A8)
    val SoftOrange = Color(0xFFFFF7ED)
    val WhatsApp = Color(0xFF1F7A3E)
    val Danger = Color(0xFFB91C1C)

    // Architectural CAD Drafting Palette (crisp high-contrast light blueprint)
    val CadBg = Color(0xFFFDFBF7)
    val CadRulerBg = Color(0xFFF0EAE0)
    val CadRulerBorder = Color(0xFFD4C6B4)
    val CadGridMinor = Color(0xFFEDE4D7)
    val CadGridMajor = Color(0xFFD8C9B5)
    val CadFloorLine = Color(0xFFA68666)
    val CadSnapEnd = Color(0xFF16A34A)      // Emerald green (Endpoint □)
    val CadSnapMid = Color(0xFF0284C7)      // Crisp cyan-blue (Midpoint △)
    val CadSnapInt = Color(0xFF0D9488)      // Teal (Intersection ✕)
    val CadSnapOnBar = Color(0xFFD97706)    // Amber (T-Joint ◇)
    val CadTrackGuide = Color(0xFF0EA5E9)   // Polar / OTRACK ray
    val CadJointConnected = Color(0xFF15803D)
    val CadJointJunction = Color(0xFF0F766E)
    val CadJointOpen = Color(0xFFEA580C)
    val CadClosedFill = Color(0x16B97A45)
    val CadPreview = Color(0xFF0369A1)
    val CadSelected = Color(0xFFEA580C)
}

private val SakhuColorScheme = lightColorScheme(
    primary = AppColors.WoodDark,
    onPrimary = Color.White,
    primaryContainer = AppColors.Warm,
    onPrimaryContainer = AppColors.WoodDark,
    secondary = AppColors.Accent,
    onSecondary = Color.White,
    secondaryContainer = AppColors.SoftOrange,
    onSecondaryContainer = AppColors.AccentDark,
    background = AppColors.Bg,
    onBackground = AppColors.Ink,
    surface = AppColors.Surface,
    onSurface = AppColors.Ink,
    surfaceVariant = AppColors.WarmCard,
    onSurfaceVariant = AppColors.Muted,
    outline = AppColors.Border,
    error = AppColors.Danger,
)

private val SakhuTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Black,
        fontSize = 20.sp,
        color = AppColors.WoodDark,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 15.sp,
        color = AppColors.Ink,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        color = AppColors.Ink,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        color = AppColors.Muted,
    ),
)

@Composable
fun SakhuWoodTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SakhuColorScheme,
        typography = SakhuTypography,
        content = content,
    )
}
