package com.freelauncher.app.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class LauncherThemeMode(val id: String, val displayName: String, val isDark: Boolean) {
    OLED_BLACK("oled_black", "OLED Pure Black", true),
    MATERIAL_YOU("material_you", "Material You (Dynamic Colors)", true),
    MATERIAL_3_EXPRESSIVE("material_3", "Material 3 Expressive", true),
    GLASSMORPHISM("glassmorphism", "Liquid Glassmorphism", true),
    CHARCOAL("charcoal", "Charcoal Dark", true)
}

enum class DesignElementStyle(val id: String, val displayName: String, val subtitle: String) {
    MINIMAL_FLAT("minimal_flat", "Minimal Flat", "Clean high-contrast minimalist surfaces"),
    MATERIAL_3("material_3", "Material 3 Expressive", "Tonal containers, pill contours & M3 elevation"),
    GLASSMORPHISM("glassmorphism", "Glassmorphism / Liquid Glass", "Translucent frosted cards with specular border highlights");

    companion object {
        fun fromId(id: String): DesignElementStyle {
            return entries.find { it.id == id || it.name.equals(id, ignoreCase = true) } ?: GLASSMORPHISM
        }
    }
}

enum class LiquidGlassPreset(val id: String, val displayName: String, val fillAlpha: Float, val borderAlpha: Float, val specularIntensity: Float) {
    LIQUID("liquid", "Liquid Glass", 0.22f, 0.45f, 0.35f),
    FROSTED("frosted", "Frosted Glass", 0.38f, 0.32f, 0.20f),
    OPAQUE("opaque", "Opaque Tonal", 0.72f, 0.22f, 0.10f),
    PLAIN("plain", "Plain Minimal", 0.14f, 0.15f, 0.0f);

    companion object {
        fun fromId(id: String): LiquidGlassPreset {
            return entries.find { it.id == id || it.name.equals(id, ignoreCase = true) } ?: LIQUID
        }
    }
}

val LocalDesignElementStyle = compositionLocalOf { DesignElementStyle.GLASSMORPHISM }
val LocalLiquidGlassPreset = compositionLocalOf { LiquidGlassPreset.LIQUID }

val OledColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    primaryContainer = OledCard,
    onPrimaryContainer = Color.White,
    secondary = OledOnMuted,
    onSecondary = Color.Black,
    background = OledBackground,
    onBackground = OledOnBackground,
    surface = OledSurface,
    onSurface = OledOnBackground,
    surfaceVariant = OledCard,
    onSurfaceVariant = OledOnMuted,
    outline = OledBorder
)

val CharcoalColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = CharcoalBackground,
    primaryContainer = CharcoalCard,
    onPrimaryContainer = CharcoalOnBackground,
    secondary = CharcoalOnMuted,
    onSecondary = Color.White,
    background = CharcoalBackground,
    onBackground = CharcoalOnBackground,
    surface = CharcoalSurface,
    onSurface = CharcoalOnBackground,
    surfaceVariant = CharcoalCard,
    onSurfaceVariant = CharcoalOnMuted,
    outline = CharcoalBorder
)

val Material3ExpressiveColorScheme = darkColorScheme(
    primary = M3DarkPrimary,
    onPrimary = M3DarkOnPrimary,
    primaryContainer = M3DarkPrimaryContainer,
    onPrimaryContainer = M3DarkOnPrimaryContainer,
    secondary = M3DarkSecondary,
    onSecondary = Color.Black,
    background = M3DarkBackground,
    onBackground = Color.White,
    surface = M3DarkSurface,
    onSurface = Color.White,
    surfaceVariant = M3DarkCard,
    onSurfaceVariant = M3DarkSecondary,
    outline = M3DarkBorder
)

val GlassmorphismColorScheme = darkColorScheme(
    primary = GlassPrimary,
    onPrimary = GlassOnPrimary,
    primaryContainer = GlassPrimaryContainer,
    onPrimaryContainer = GlassOnPrimaryContainer,
    secondary = GlassSecondary,
    onSecondary = Color.Black,
    background = GlassBackground,
    onBackground = Color.White,
    surface = GlassSurface,
    onSurface = Color.White,
    surfaceVariant = GlassCard,
    onSurfaceVariant = GlassSecondary,
    outline = GlassBorder
)

@Composable
fun FreeLauncherTheme(
    themeMode: LauncherThemeMode = LauncherThemeMode.OLED_BLACK,
    launcherFont: LauncherFont = LauncherFont.MONOSPACE,
    designElementStyle: DesignElementStyle = DesignElementStyle.GLASSMORPHISM,
    liquidGlassPreset: LiquidGlassPreset = LiquidGlassPreset.LIQUID,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val colorScheme: ColorScheme = when (themeMode) {
        LauncherThemeMode.OLED_BLACK -> OledColorScheme
        LauncherThemeMode.MATERIAL_YOU -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                dynamicDarkColorScheme(context)
            } else {
                Material3ExpressiveColorScheme
            }
        }
        LauncherThemeMode.MATERIAL_3_EXPRESSIVE -> Material3ExpressiveColorScheme
        LauncherThemeMode.GLASSMORPHISM -> GlassmorphismColorScheme
        LauncherThemeMode.CHARCOAL -> CharcoalColorScheme
    }
    val typography = getTypographyForFont(launcherFont)

    CompositionLocalProvider(
        LocalLauncherFont provides launcherFont,
        LocalDesignElementStyle provides designElementStyle,
        LocalLiquidGlassPreset provides liquidGlassPreset
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
