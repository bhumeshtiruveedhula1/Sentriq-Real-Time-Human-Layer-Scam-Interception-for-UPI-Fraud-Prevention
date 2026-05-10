package com.upiscamshield.phase1.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Brand colors for UPI Scam Shield
private val Primary = Color(0xFF6C63FF)
private val PrimaryVariant = Color(0xFF4FACFE)
private val Background = Color(0xFFF5F5F5)
private val Surface = Color.White
private val OnPrimary = Color.White
private val OnBackground = Color(0xFF1A1A2E)
private val ErrorColor = Color(0xFFCC1A0A)

private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    background = Background,
    surface = Surface,
    onBackground = OnBackground,
    error = ErrorColor
)

@Composable
fun UpiScamShieldTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        content = content
    )
}
