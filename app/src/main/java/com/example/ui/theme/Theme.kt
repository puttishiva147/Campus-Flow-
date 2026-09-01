package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val AppleColorScheme = darkColorScheme(
    primary = ApplePrimary,
    onPrimary = Color(0xFF0C0C0E),
    primaryContainer = Color(0xFF28241D),
    onPrimaryContainer = ApplePrimary,
    secondary = AppleSecondary,
    onSecondary = Color(0xFF0C0C0E),
    secondaryContainer = Color(0xFF28241D),
    onSecondaryContainer = AppleSecondary,
    tertiary = AppleTertiary,
    onTertiary = Color(0xFF0C0C0E),
    background = AppleBackground,
    surface = AppleSurface,
    surfaceTint = Color.Transparent, // Disables default Material white surface tint overlay
    onBackground = AppleTextPrimary,
    onSurface = AppleTextPrimary,
    surfaceVariant = AppleCardBg,
    onSurfaceVariant = AppleTextSecondary,
    outline = AppleBorderLight
)

@Composable
fun CampusFlowTheme(
    darkTheme: Boolean = true, // Always enforce flagship luxury dark theme
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AppleColorScheme,
        typography = Typography,
        content = content
    )
}
