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

enum class LauncherThemeMode(
    val id: String,
    val displayName: String,
    val isDark: Boolean,
    val category: String = "Ricing",
    val tagline: String = "Rich dark surface"
) {
    OLED_BLACK("oled_black", "OLED Pure Black", true, "OLED", "True 0-nit black for AMOLED battery savings"),
    MATERIAL_YOU("material_you", "Material You", true, "Dynamic", "Live colors extracted from your wallpaper"),
    MATERIAL_3_EXPRESSIVE("material_3", "M3 Expressive", true, "Dynamic", "Deep Google sapphire tonal containers"),
    GLASSMORPHISM("glassmorphism", "Liquid Cyan Glass", true, "Atmospheric", "Luminous ice-cyan borders & translucent depth"),
    CHARCOAL("charcoal", "Charcoal Studio", true, "OLED", "Refined low-glare graphite surfaces"),
    CATPPUCCIN_MOCHA("catppuccin_mocha", "Catppuccin Mocha", true, "Ricing", "Warm lavender & pastel mauve developer palette"),
    CATPPUCCIN_MACCHIATO("catppuccin_macchiato", "Catppuccin Macchiato", true, "Ricing", "Soft twilight indigo with periwinkle highlights"),
    NORD("nord", "Nord Frost", true, "Ricing", "Arctic fjord slate with glacial teal accents"),
    TOKYO_NIGHT("tokyo_night", "Tokyo Night", true, "Ricing", "Neon skyline midnight & electric cobalt"),
    TOKYO_STORM("tokyo_storm", "Tokyo Storm", true, "Ricing", "Soft blue storm clouds & vibrant violet trim"),
    GRUVBOX_DARK("gruvbox_dark", "Gruvbox Dark", true, "Ricing", "Retro warm ember & golden ochre contrast"),
    ROSE_PINE("rose_pine", "Rosé Pine", true, "Ricing", "Soho dusk, rose gold & iris accents"),
    DRACULA("dracula", "Dracula", true, "Ricing", "Velvet charcoal with magenta & purple"),
    EVERFOREST("everforest", "Everforest Dark", true, "Ricing", "Organic sage moss over deep forest slate"),
    SYNTHWAVE("synthwave", "Synthwave Dusk", true, "Atmospheric", "Neon hot-pink & sunset cyan over deep plum"),
    SOLARIZED_DARK("solarized_dark", "Solarized Abyss", true, "Ricing", "Precision ocean teal with amber cyan contrast"),
    MONOKAI_PRO("monokai_pro", "Monokai Pro", true, "Ricing", "Crisp obsidian charcoal with citrus lime & coral"),
    AURORA_MIDNIGHT("aurora_midnight", "Aurora Midnight", true, "Atmospheric", "Boreal emerald glow & starlight sapphire"),
    FOREST_GLASS("forest_glass", "Alpine Pine", true, "Atmospheric", "Deep conifer green with crisp mint accents"),
    SAND_WARM("sand_warm", "Warm Espresso", true, "OLED", "Roasted cocoa dark with champagne gold")
}

enum class DesignElementStyle(val id: String, val displayName: String, val subtitle: String) {
    MINIMAL_FLAT("minimal_flat", "Minimal Flat", "Clean high-contrast minimalist surfaces"),
    MATERIAL_3("material_3", "Material 3 Expressive", "Tonal containers, pill contours & M3 elevation"),
    GLASSMORPHISM("glassmorphism", "Glassmorphism / Liquid Glass", "Translucent optical glass with chromatic specular rims");

    companion object {
        fun fromId(id: String): DesignElementStyle {
            return entries.find { it.id == id || it.name.equals(id, ignoreCase = true) } ?: GLASSMORPHISM
        }
    }
}

enum class LiquidGlassPreset(
    val id: String,
    val displayName: String,
    val fillAlpha: Float,
    val borderAlpha: Float,
    val specularIntensity: Float,
    val innerShadowAlpha: Float = 0.22f,
    val tintStrength: Float = 0.28f,
    val subtitle: String = ""
) {
    LIQUID("liquid", "Liquid Glass", 0.22f, 0.52f, 0.42f, 0.20f, 0.34f, "Optical refraction sheen + chromatic edge rim"),
    FROSTED("frosted", "Frosted Glass", 0.44f, 0.36f, 0.24f, 0.28f, 0.22f, "Milky diffusion veil with soft satin border"),
    CRYSTAL("crystal", "Crystal Prism", 0.16f, 0.68f, 0.60f, 0.14f, 0.42f, "Ultra-clear pane with bright diamond rim highlights"),
    SMOKE("smoke", "Obsidian Smoke", 0.62f, 0.34f, 0.22f, 0.44f, 0.18f, "Dark smoked tint for vivid legibility over bright wallpapers"),
    OPAQUE("opaque", "Opaque Tonal", 0.88f, 0.28f, 0.12f, 0.18f, 0.24f, "Solid elevated card surface tinted cleanly by theme"),
    M3_EXPRESSIVE("m3_expressive", "M3 Expressive", 0.94f, 0.24f, 0.0f, 0.0f, 0.22f, "Bold Orion-style Material 3 Expressive tonal cards with 28dp contours"),
    PLAIN("plain", "Plain Minimal", 0.14f, 0.16f, 0.0f, 0.0f, 0.08f, "Whisper-light contour with zero glare");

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
    tertiary = Color(0xFFB4C6E7),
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
    tertiary = Color(0xFFA0B3D6),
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
    tertiary = Color(0xFF7DD3FC),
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
    tertiary = Color(0xFF7DD3FC),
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
    tertiary = Color(0xFFA6E3A1),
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
    tertiary = Color(0xFF8BD5CA),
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
    tertiary = Color(0xFFA3BE8C),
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
    tertiary = Color(0xFF7DCFFF),
    background = Color(0xFF1A1B26),
    onBackground = Color(0xFFC0CAF5),
    surface = Color(0xFF16161E),
    onSurface = Color(0xFFC0CAF5),
    surfaceVariant = Color(0xFF24283B),
    onSurfaceVariant = Color(0xFF9AA5CE),
    outline = Color(0xFF414868)
)

val TokyoStormColorScheme = darkColorScheme(
    primary = Color(0xFF7DCFFF),
    onPrimary = Color(0xFF1D202F),
    primaryContainer = Color(0xFF292E42),
    onPrimaryContainer = Color(0xFFC0CAF5),
    secondary = Color(0xFF9D7CD8),
    onSecondary = Color(0xFF1D202F),
    tertiary = Color(0xFF73DACA),
    background = Color(0xFF24283B),
    onBackground = Color(0xFFC0CAF5),
    surface = Color(0xFF1F2335),
    onSurface = Color(0xFFC0CAF5),
    surfaceVariant = Color(0xFF2F354C),
    onSurfaceVariant = Color(0xFFA9B1D6),
    outline = Color(0xFF4E5678)
)

val GruvboxDarkColorScheme = darkColorScheme(
    primary = Color(0xFFFABD2F),
    onPrimary = Color(0xFF282828),
    primaryContainer = Color(0xFF3C3836),
    onPrimaryContainer = Color(0xFFEBDBB2),
    secondary = Color(0xFF83A598),
    onSecondary = Color(0xFF282828),
    tertiary = Color(0xFFB8BB26),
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
    tertiary = Color(0xFF9CCFD8),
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
    tertiary = Color(0xFF8BE9FD),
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
    tertiary = Color(0xFFDBBC7F),
    background = Color(0xFF2D353B),
    onBackground = Color(0xFFD3C6AA),
    surface = Color(0xFF232A2E),
    onSurface = Color(0xFFD3C6AA),
    surfaceVariant = Color(0xFF3D484D),
    onSurfaceVariant = Color(0xFF9DA9A0),
    outline = Color(0xFF56635F)
)

val SynthwaveColorScheme = darkColorScheme(
    primary = Color(0xFFFF7EDB),
    onPrimary = Color(0xFF241B2F),
    primaryContainer = Color(0xFF34294F),
    onPrimaryContainer = Color(0xFFFBEAFF),
    secondary = Color(0xFF36F9F6),
    onSecondary = Color(0xFF141022),
    tertiary = Color(0xFFFEDE5D),
    background = Color(0xFF1A1426),
    onBackground = Color(0xFFF3E8FF),
    surface = Color(0xFF221A33),
    onSurface = Color(0xFFF3E8FF),
    surfaceVariant = Color(0xFF312748),
    onSurfaceVariant = Color(0xFFC2B2E0),
    outline = Color(0xFF5E4B8B)
)

val SolarizedDarkColorScheme = darkColorScheme(
    primary = Color(0xFF2AA198),
    onPrimary = Color(0xFF00212B),
    primaryContainer = Color(0xFF073642),
    onPrimaryContainer = Color(0xFFEEE8D5),
    secondary = Color(0xFF268BD2),
    onSecondary = Color(0xFF00212B),
    tertiary = Color(0xFFB58900),
    background = Color(0xFF002B36),
    onBackground = Color(0xFFEEE8D5),
    surface = Color(0xFF00212B),
    onSurface = Color(0xFFEEE8D5),
    surfaceVariant = Color(0xFF073642),
    onSurfaceVariant = Color(0xFF93A1A1),
    outline = Color(0xFF2F5B66)
)

val MonokaiProColorScheme = darkColorScheme(
    primary = Color(0xFFA9DC76),
    onPrimary = Color(0xFF221F22),
    primaryContainer = Color(0xFF3A3639),
    onPrimaryContainer = Color(0xFFFCFCFA),
    secondary = Color(0xFFFFD866),
    onSecondary = Color(0xFF221F22),
    tertiary = Color(0xFFFF6188),
    background = Color(0xFF2D2A2E),
    onBackground = Color(0xFFFCFCFA),
    surface = Color(0xFF221F22),
    onSurface = Color(0xFFFCFCFA),
    surfaceVariant = Color(0xFF403E41),
    onSurfaceVariant = Color(0xFFC1C0C0),
    outline = Color(0xFF5B595C)
)

val AuroraMidnightColorScheme = darkColorScheme(
    primary = Color(0xFF5EEAD4),
    onPrimary = Color(0xFF071E22),
    primaryContainer = Color(0xFF112A36),
    onPrimaryContainer = Color(0xFFE2FBF7),
    secondary = Color(0xFF60A5FA),
    onSecondary = Color(0xFF06162A),
    tertiary = Color(0xFFA7F3D0),
    background = Color(0xFF08101C),
    onBackground = Color(0xFFE2ECF8),
    surface = Color(0xFF0D1726),
    onSurface = Color(0xFFE2ECF8),
    surfaceVariant = Color(0xFF17253B),
    onSurfaceVariant = Color(0xFF9FB4CC),
    outline = Color(0xFF2D415E)
)

val ForestGlassColorScheme = darkColorScheme(
    primary = Color(0xFF86EFAC),
    onPrimary = Color(0xFF0A2416),
    primaryContainer = Color(0xFF183324),
    onPrimaryContainer = Color(0xFFE3FAEC),
    secondary = Color(0xFF52B788),
    onSecondary = Color(0xFF081F13),
    tertiary = Color(0xFFBEF264),
    background = Color(0xFF0C1812),
    onBackground = Color(0xFFE4EFE7),
    surface = Color(0xFF122119),
    onSurface = Color(0xFFE4EFE7),
    surfaceVariant = Color(0xFF1D3227),
    onSurfaceVariant = Color(0xFF9FB8A8),
    outline = Color(0xFF335241)
)

val SandWarmColorScheme = darkColorScheme(
    primary = Color(0xFFE6C28B),
    onPrimary = Color(0xFF241A10),
    primaryContainer = Color(0xFF33281E),
    onPrimaryContainer = Color(0xFFF6EDE2),
    secondary = Color(0xFFD49A6A),
    onSecondary = Color(0xFF24170D),
    tertiary = Color(0xFFF3D5A5),
    background = Color(0xFF16110D),
    onBackground = Color(0xFFF3EAE0),
    surface = Color(0xFF1E1712),
    onSurface = Color(0xFFF3EAE0),
    surfaceVariant = Color(0xFF2D231B),
    onSurfaceVariant = Color(0xFFBBA997),
    outline = Color(0xFF4B3C2F)
)

@Composable
fun FreeLauncherTheme(
    themeMode: LauncherThemeMode = LauncherThemeMode.OLED_BLACK,
    launcherFont: LauncherFont = LauncherFont.MONOSPACE,
    designElementStyle: DesignElementStyle = DesignElementStyle.GLASSMORPHISM,
    liquidGlassPreset: LiquidGlassPreset = LiquidGlassPreset.LIQUID,
    accentPreset: ThemeAccentPreset = ThemeAccentPreset.DEFAULT,
    contrastMode: ThemeContrastMode = ThemeContrastMode.BALANCED,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val dynamicScheme = if (themeMode == LauncherThemeMode.MATERIAL_YOU && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else null

    val (colorScheme, surfaceTokens) = AetherThemeEngine.resolve(
        baseMode = themeMode,
        accentPreset = accentPreset,
        contrastMode = contrastMode,
        glassPreset = liquidGlassPreset,
        dynamicScheme = dynamicScheme
    )
    val typography = getTypographyForFont(launcherFont)

    CompositionLocalProvider(
        LocalLauncherFont provides launcherFont,
        LocalDesignElementStyle provides designElementStyle,
        LocalLiquidGlassPreset provides liquidGlassPreset,
        LocalAetherSurfaceTokens provides surfaceTokens
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            content = content
        )
    }
}
