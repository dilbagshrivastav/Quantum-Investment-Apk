package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

val LocalQuantumDesignStyle = staticCompositionLocalOf { "Premium Corporate" }

@Composable
fun Modifier.quantumSurfaceModifier(): Modifier {
    val style = LocalQuantumDesignStyle.current
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    return when (style) {
        "Glassmorphism" -> this.shadow(16.dp, RoundedCornerShape(26.dp)).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(listOf(Color.White.copy(alpha = if (dark) .13f else .72f), Color(0xFF78B9FF).copy(alpha = .10f)))).border(1.dp, Color.White.copy(alpha = if (dark) 0.28f else 0.85f), RoundedCornerShape(26.dp))
        "Liquid Clay" -> this.shadow(14.dp, RoundedCornerShape(34.dp)).clip(RoundedCornerShape(34.dp)).background(Brush.linearGradient(listOf(Color(0xFFB8A8FF).copy(alpha=.30f), Color(0xFF8DD8E8).copy(alpha=.24f), Color(0xFFFFB9D4).copy(alpha=.18f))))
        "Neumorphism" -> this.shadow(7.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp)).border(1.dp, if (dark) Color.White.copy(alpha=.05f) else Color.White.copy(alpha=.8f), RoundedCornerShape(20.dp))
        "Claymorphism" -> this.shadow(18.dp, RoundedCornerShape(30.dp)).clip(RoundedCornerShape(30.dp)).background(Brush.linearGradient(listOf(Color.White.copy(alpha=.55f), Color(0xFFFFD9B4).copy(alpha=.20f)))).border(1.dp, Color.White.copy(alpha=.85f), RoundedCornerShape(30.dp))
        "Maximalism" -> this.shadow(9.dp, RoundedCornerShape(10.dp)).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(listOf(Color(0xFFFF6B6B).copy(alpha=.16f), Color(0xFF9B5DE5).copy(alpha=.15f), Color(0xFF00BBF9).copy(alpha=.13f)))).border(2.dp, Color(0xFFE65A45), RoundedCornerShape(10.dp))
        "Spatial UI" -> this.shadow(16.dp, RoundedCornerShape(32.dp)).clip(RoundedCornerShape(32.dp)).border(1.dp, Color.White.copy(alpha=.35f), RoundedCornerShape(32.dp))
        else -> this.clip(RoundedCornerShape(24.dp))
    }
}

fun getThemeColorScheme(themeName: String, darkTheme: Boolean): ColorScheme {
    val (primary, primaryLight, secondary, secondaryLight) = when (themeName) {
        "RoyalBlue" -> Quad(RoyalBluePrimary, RoyalBlueLight, SkyAccent, SkyLight)
        "Emerald" -> Quad(EmeraldPrimary, EmeraldLight, MintAccent, MintLight)
        "Purple" -> Quad(PurplePrimary, PurpleLight, MagentaAccent, PinkLight)
        "Sunset" -> Quad(AmberPrimary, AmberLight, OrangeAccent, CoralLight)
        else -> Quad(NavyPrimary, NavyLight, GoldAccent, GoldLight)
    }
    return if (darkTheme) darkColorScheme(
        primary = secondaryLight, onPrimary = Color.Black,
        primaryContainer = primaryLight, onPrimaryContainer = Color.White,
        secondary = secondary, onSecondary = Color.White,
        background = DarkBackground, onBackground = Color.White,
        surface = DarkSurface, onSurface = Color.White,
        surfaceVariant = DarkCard, onSurfaceVariant = Color.LightGray
    ) else lightColorScheme(
        primary = primary, onPrimary = Color.White,
        primaryContainer = primaryLight, onPrimaryContainer = Color.White,
        secondary = secondary, onSecondary = Color.White,
        background = SlateBackground, onBackground = Color(0xFF0F172A),
        surface = SlateSurface, onSurface = Color(0xFF0F172A),
        surfaceVariant = SlateCard, onSurfaceVariant = Color(0xFF475569)
    )
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun QuantumTheme(
    appTheme: String = "Navy",
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    designStyle: String = "Premium Corporate",
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        else -> getThemeColorScheme(appTheme, darkTheme)
    }
    val radius = when (designStyle) {
        "Glassmorphism" -> 28.dp
        "Liquid Clay" -> 34.dp
        "Neumorphism" -> 20.dp
        "Claymorphism" -> 30.dp
        "Maximalism" -> 10.dp
        "Bento Grid" -> 24.dp
        "Spatial UI" -> 32.dp
        else -> 20.dp
    }
    val styledScheme = when (designStyle) {
        "Glassmorphism" -> colorScheme.copy(background = if (darkTheme) Color(0xFF101827) else Color(0xFFE8F0FA), surface = if (darkTheme) Color(0xCC26364B) else Color(0xCCFFFFFF), surfaceVariant = if (darkTheme) Color(0x88465A73) else Color(0xBBDCE7F5))
        "Liquid Clay" -> colorScheme.copy(background = if (darkTheme) Color(0xFF17152A) else Color(0xFFF0EDFF), surface = if (darkTheme) Color(0xFF302B4A) else Color(0xFFFFFBFF), surfaceVariant = if (darkTheme) Color(0xFF40385D) else Color(0xFFE2DCFF))
        "Neumorphism" -> colorScheme.copy(background = if (darkTheme) Color(0xFF202633) else Color(0xFFE7EBF2), surface = if (darkTheme) Color(0xFF252D3B) else Color(0xFFE7EBF2), surfaceVariant = if (darkTheme) Color(0xFF303A4B) else Color(0xFFDCE2EB))
        "Claymorphism" -> colorScheme.copy(background = if (darkTheme) Color(0xFF182431) else Color(0xFFEAF4F6), surface = if (darkTheme) Color(0xFF294052) else Color(0xFFF8FFFF), surfaceVariant = if (darkTheme) Color(0xFF36566B) else Color(0xFFD7EBF0))
        "Maximalism" -> colorScheme.copy(primary = if (darkTheme) Color(0xFFFFB84D) else Color(0xFF7C2D12), secondary = if (darkTheme) Color(0xFFFF5D8F) else Color(0xFFB4235A), background = if (darkTheme) Color(0xFF201326) else Color(0xFFFFF1E8), surface = if (darkTheme) Color(0xFF35203E) else Color(0xFFFFFBF6))
        "Bento Grid" -> colorScheme.copy(background = if (darkTheme) Color(0xFF111827) else Color(0xFFF3F6FB), surface = if (darkTheme) Color(0xFF1F2937) else Color(0xFFFFFFFF), surfaceVariant = if (darkTheme) Color(0xFF334155) else Color(0xFFE5ECF5))
        "Spatial UI" -> colorScheme.copy(background = if (darkTheme) Color(0xFF0D1B2A) else Color(0xFFEAF2F8), surface = if (darkTheme) Color(0xFF1B3448) else Color(0xFFF8FCFF), surfaceVariant = if (darkTheme) Color(0xFF294A62) else Color(0xFFD8E8F2))
        else -> colorScheme
    }
    val appShapes = Shapes(
        extraSmall = RoundedCornerShape((radius.value * 0.45f).dp),
        small = RoundedCornerShape((radius.value * 0.65f).dp),
        medium = RoundedCornerShape(radius),
        large = RoundedCornerShape((radius.value * 1.15f).dp),
        extraLarge = RoundedCornerShape((radius.value * 1.35f).dp)
    )
    CompositionLocalProvider(LocalQuantumDesignStyle provides designStyle) {
        MaterialTheme(colorScheme = styledScheme, typography = Typography, shapes = appShapes, content = content)
    }
}
