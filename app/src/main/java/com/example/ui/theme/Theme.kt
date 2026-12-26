package com.example.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Single Quantum Investment Premium Corporate theme.
 * Theme selection and system dark-mode overrides are intentionally disabled
 * so Admin and Member screens share one consistent visual identity.
 */
fun getThemeColorScheme(themeName: String = "PremiumCorporate", darkTheme: Boolean = false): ColorScheme =
    lightColorScheme(
        primary = NavyPrimary,
        onPrimary = Color.White,
        primaryContainer = NavyLight,
        onPrimaryContainer = Color.White,
        secondary = GoldAccent,
        onSecondary = Color(0xFF172033),
        secondaryContainer = Color(0xFFF4E9D2),
        onSecondaryContainer = Color(0xFF493716),
        tertiary = EmeraldPaid,
        onTertiary = Color.White,
        background = SlateBackground,
        onBackground = Color(0xFF172033),
        surface = SlateSurface,
        onSurface = Color(0xFF172033),
        surfaceVariant = SlateCard,
        onSurfaceVariant = Color(0xFF526078),
        outline = Color(0xFFD5DCE7),
        outlineVariant = Color(0xFFE5EAF1),
        error = RedUnpaid,
        onError = Color.White
    )

@Composable
fun QuantumTheme(
    appTheme: String = "PremiumCorporate",
    darkTheme: Boolean = false,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = getThemeColorScheme(),
        typography = Typography,
        content = content
    )
}
