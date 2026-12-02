package com.cvgai.app.core.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val LightColors = lightColorScheme(
    primary = BluePrimary,
    onPrimary = androidx.compose.ui.graphics.Color.White,
    primaryContainer = ContainerLight,
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF001C33),
    background = SurfaceLight,
    onBackground = androidx.compose.ui.graphics.Color(0xFF1A1C1E),
    surface = SurfaceLight,
    onSurface = androidx.compose.ui.graphics.Color(0xFF1A1C1E),
    surfaceVariant = ContainerLight,
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFF3F4750),
    error = androidx.compose.ui.graphics.Color(0xFFB3261E),
    tertiary = WarningLight
)

private val DarkColors = darkColorScheme(
    primary = BluePrimaryDark,
    onPrimary = OnBlueDark,
    primaryContainer = ContainerDark,
    onPrimaryContainer = androidx.compose.ui.graphics.Color(0xFFD3E4FF),
    background = SurfaceDark,
    onBackground = androidx.compose.ui.graphics.Color(0xFFE2E2E6),
    surface = SurfaceDark,
    onSurface = androidx.compose.ui.graphics.Color(0xFFE2E2E6),
    surfaceVariant = ContainerDark,
    onSurfaceVariant = androidx.compose.ui.graphics.Color(0xFFC0C7D0),
    error = androidx.compose.ui.graphics.Color(0xFFFFB4AB),
    tertiary = WarningDark
)

private val AppTypography = Typography(
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 18.sp, lineHeight = 26.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 17.sp, lineHeight = 26.sp),
    bodyMedium = TextStyle(fontSize = 15.sp, lineHeight = 23.sp),
    labelLarge = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun CVGAITheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
