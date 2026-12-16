package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

fun getThemeColorScheme(themeName: String, darkTheme: Boolean): ColorScheme {
    val (primary, primaryLight, secondary, secondaryLight) = when (themeName) {
        "RoyalBlue" -> Quad(RoyalBluePrimary, RoyalBlueLight, SkyAccent, SkyLight)
        "Emerald" -> Quad(EmeraldPrimary, EmeraldLight, MintAccent, MintLight)
        "Purple" -> Quad(PurplePrimary, PurpleLight, MagentaAccent, PinkLight)
        "Sunset" -> Quad(AmberPrimary, AmberLight, OrangeAccent, CoralLight)
        else -> Quad(NavyPrimary, NavyLight, GoldAccent, GoldLight) // Navy (Default)
    }

    return if (darkTheme) {
        darkColorScheme(
            primary = secondaryLight,
            onPrimary = Color.Black,
            primaryContainer = primaryLight,
            onPrimaryContainer = Color.White,
            secondary = secondary,
            onSecondary = Color.White,
            background = DarkBackground,
            onBackground = Color.White,
            surface = DarkSurface,
            onSurface = Color.White,
            surfaceVariant = DarkCard,
            onSurfaceVariant = Color.LightGray
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryLight,
            onPrimaryContainer = Color.White,
            secondary = secondary,
            onSecondary = Color.White,
            background = SlateBackground,
            onBackground = Color(0xFF0F172A),
            surface = SlateSurface,
            onSurface = Color(0xFF0F172A),
            surfaceVariant = SlateCard,
            onSurfaceVariant = Color(0xFF475569)
        )
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun QuantumTheme(
    appTheme: String = "Navy",
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> getThemeColorScheme(appTheme, darkTheme)
    }

    MaterialTheme(colorScheme = colorScheme, typography = Typography, content = content)
}


