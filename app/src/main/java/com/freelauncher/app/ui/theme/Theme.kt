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
    CHARCOAL("charcoal", "Charcoal Dark", true),
    CATPPUCCIN_MOCHA("catppuccin_mocha", "Catppuccin Mocha", true),
    CATPPUCCIN_MACCHIATO("catppuccin_macchiato", "Catppuccin Macchiato", true),
    NORD("nord", "Nord Frost", true),
    TOKYO_NIGHT("tokyo_night", "Tokyo Night", true),
    GRUVBOX_DARK("gruvbox_dark", "Gruvbox Dark", true),
    ROSE_PINE("rose_pine", "Rosé Pine", true),
    DRACULA("dracula", "Dracula", true),
    EVERFOREST("everforest", "Everforest Dark", true)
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

val CatppuccinMochaColorScheme = darkColorScheme(
    primary = Color(0xFFCBA6F7),
    onPrimary = Color(0xFF1E1E2E),
    primaryContainer = Color(0xFF313244),
    onPrimaryContainer = Color(0xFFCDD6F4),
    secondary = Color(0xFF89B4FA),
    onSecondary = Color(0xFF1E1E2E),
    background = Color(0xFF1E1E2E),
    onBackground = Color(0xFFCDD6F4),
    surface = Color(0xFF181825),
    onSurface = Color(0xFFCDD6F4),
    surfaceVariant = Color(0xFF313244),
    onSurfaceVariant = Color(0xFFA6ADC8),
    outline = Color(0xFF585B70)
)

val CatppuccinMacchiatoColorScheme = darkColorScheme(
    primary = Color(0xFFC6A0F6),
    onPrimary = Color(0xFF24273A),
    primaryContainer = Color(0xFF363A4F),
    onPrimaryContainer = Color(0xFFCAD3F5),
    secondary = Color(0xFF8AADF4),
    onSecondary = Color(0xFF24273A),
    background = Color(0xFF24273A),
    onBackground = Color(0xFFCAD3F5),
    surface = Color(0xFF1E2030),
    onSurface = Color(0xFFCAD3F5),
    surfaceVariant = Color(0xFF363A4F),
    onSurfaceVariant = Color(0xFFA5ADCB),
    outline = Color(0xFF5B6078)
)

val NordColorScheme = darkColorScheme(
    primary = Color(0xFF88C0D0),
    onPrimary = Color(0xFF2E3440),
    primaryContainer = Color(0xFF3B4252),
    onPrimaryContainer = Color(0xFFECEFF4),
    secondary = Color(0xFF81A1C1),
    onSecondary = Color(0xFF2E3440),
    background = Color(0xFF2E3440),
    onBackground = Color(0xFFECEFF4),
    surface = Color(0xFF242933),
    onSurface = Color(0xFFECEFF4),
    surfaceVariant = Color(0xFF3B4252),
    onSurfaceVariant = Color(0xFFD8DEE9),
    outline = Color(0xFF4C566A)
)

val TokyoNightColorScheme = darkColorScheme(
    primary = Color(0xFF7AA2F7),
    onPrimary = Color(0xFF1A1B26),
    primaryContainer = Color(0xFF24283B),
    onPrimaryContainer = Color(0xFFC0CAF5),
    secondary = Color(0xFFBB9AF7),
    onSecondary = Color(0xFF1A1B26),
    background = Color(0xFF1A1B26),
    onBackground = Color(0xFFC0CAF5),
    surface = Color(0xFF16161E),
    onSurface = Color(0xFFC0CAF5),
    surfaceVariant = Color(0xFF24283B),
    onSurfaceVariant = Color(0xFF9AA5CE),
    outline = Color(0xFF414868)
)

val GruvboxDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFABD2F),
    onPrimary = Color(0xFF282828),
    primaryContainer = Color(0xFF3C3836),
    onPrimaryContainer = Color(0xFFEBDBB2),
    secondary = Color(0xFF83A598),
    onSecondary = Color(0xFF282828),
    background = Color(0xFF282828),
    onBackground = Color(0xFFEBDBB2),
    surface = Color(0xFF1D2021),
    onSurface = Color(0xFFEBDBB2),
    surfaceVariant = Color(0xFF3C3836),
    onSurfaceVariant = Color(0xFFD5C4A1),
    outline = Color(0xFF665C54)
)

val RosePineColorScheme = darkColorScheme(
    primary = Color(0xFFEBBCBA),
    onPrimary = Color(0xFF191724),
    primaryContainer = Color(0xFF26233A),
    onPrimaryContainer = Color(0xFFE0DEF4),
    secondary = Color(0xFFC4A7E7),
    onSecondary = Color(0xFF191724),
    background = Color(0xFF191724),
    onBackground = Color(0xFFE0DEF4),
    surface = Color(0xFF1F1D2E),
    onSurface = Color(0xFFE0DEF4),
    surfaceVariant = Color(0xFF26233A),
    onSurfaceVariant = Color(0xFF908CAA),
    outline = Color(0xFF524F67)
)

val DraculaColorScheme = darkColorScheme(
    primary = Color(0xFFBD93F9),
    onPrimary = Color(0xFF282A36),
    primaryContainer = Color(0xFF44475A),
    onPrimaryContainer = Color(0xFFF8F8F2),
    secondary = Color(0xFFFF79C6),
    onSecondary = Color(0xFF282A36),
    background = Color(0xFF282A36),
    onBackground = Color(0xFFF8F8F2),
    surface = Color(0xFF21222C),
    onSurface = Color(0xFFF8F8F2),
    surfaceVariant = Color(0xFF44475A),
    onSurfaceVariant = Color(0xFFBFBFBF),
    outline = Color(0xFF6272A4)
)

val EverforestColorScheme = darkColorScheme(
    primary = Color(0xFFA7C080),
    onPrimary = Color(0xFF2D353B),
    primaryContainer = Color(0xFF3D484D),
    onPrimaryContainer = Color(0xFFD3C6AA),
    secondary = Color(0xFF83C092),
    onSecondary = Color(0xFF2D353B),
    background = Color(0xFF2D353B),
    onBackground = Color(0xFFD3C6AA),
    surface = Color(0xFF232A2E),
    onSurface = Color(0xFFD3C6AA),
    surfaceVariant = Color(0xFF3D484D),
    onSurfaceVariant = Color(0xFF9DA9A0),
    outline = Color(0xFF56635F)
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
        LauncherThemeMode.CATPPUCCIN_MOCHA -> CatppuccinMochaColorScheme
        LauncherThemeMode.CATPPUCCIN_MACCHIATO -> CatppuccinMacchiatoColorScheme
        LauncherThemeMode.NORD -> NordColorScheme
        LauncherThemeMode.TOKYO_NIGHT -> TokyoNightColorScheme
        LauncherThemeMode.GRUVBOX_DARK -> GruvboxDarkColorScheme
        LauncherThemeMode.ROSE_PINE -> RosePineColorScheme
        LauncherThemeMode.DRACULA -> DraculaColorScheme
        LauncherThemeMode.EVERFOREST -> EverforestColorScheme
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
