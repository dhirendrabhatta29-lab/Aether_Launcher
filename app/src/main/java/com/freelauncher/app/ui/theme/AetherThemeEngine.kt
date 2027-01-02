package com.freelauncher.app.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance

/**
 * Color accent override applied across any base theme so users can personalize
 * primary, secondary, tertiary, container, and rim highlights without losing
 * the signature surface tone of their chosen base theme.
 */
enum class ThemeAccentPreset(
    val id: String,
    val label: String,
    val swatch: Color,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val tertiary: Color
) {
    DEFAULT("default", "Auto", Color(0xFF7CACF8), Color(0xFF7CACF8), Color(0xFF0A192F), Color(0xFFA8C7FA), Color(0xFF7DD3FC)),
    SAPPHIRE("sapphire", "Sapphire", Color(0xFF60A5FA), Color(0xFF60A5FA), Color(0xFF061B3A), Color(0xFF93C5FD), Color(0xFF38BDF8)),
    EMERALD("emerald", "Emerald", Color(0xFF4ADE80), Color(0xFF4ADE80), Color(0xFF052E16), Color(0xFF86EFAC), Color(0xFF2DD4BF)),
    AMBER("amber", "Amber", Color(0xFFFBBF24), Color(0xFFFBBF24), Color(0xFF332000), Color(0xFFFDE68A), Color(0xFFFB923C)),
    ROSE("rose", "Rose", Color(0xFFFB7185), Color(0xFFFB7185), Color(0xFF3B0814), Color(0xFFFDA4AF), Color(0xFFF472B6)),
    VIOLET("violet", "Violet", Color(0xFFC084FC), Color(0xFFC084FC), Color(0xFF260E42), Color(0xFFD8B4FE), Color(0xFFA78BFA)),
    CYAN("cyan", "Cyan", Color(0xFF22D3EE), Color(0xFF22D3EE), Color(0xFF04262E), Color(0xFF67E8F9), Color(0xFF38BDF8)),
    CORAL("coral", "Coral", Color(0xFFFF7A59), Color(0xFFFF7A59), Color(0xFF3A1006), Color(0xFFFFB4A1), Color(0xFFFBBF24)),
    MONO("mono", "Silver", Color(0xFFE2E8F0), Color(0xFFE2E8F0), Color(0xFF0F172A), Color(0xFFCBD5E1), Color(0xFF94A3B8));

    companion object {
        fun fromId(id: String?): ThemeAccentPreset {
            return entries.find { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) } ?: DEFAULT
        }
    }
}

/**
 * Controls background contrast, surface elevation separation, and accent saturation.
 */
enum class ThemeContrastMode(val id: String, val label: String, val subtitle: String) {
    SOFT("soft", "Soft Mist", "Gentle muted cards & low glare"),
    BALANCED("balanced", "Balanced", "Crisp hierarchy for glass & wallpaper"),
    VIVID("vivid", "Vivid", "Saturated accents & sharper card contrast"),
    AMOLED("amoled", "AMOLED", "True pitch-black canvas with luminous accents");

    companion object {
        fun fromId(id: String?): ThemeContrastMode {
            return entries.find { it.id.equals(id, ignoreCase = true) || it.name.equals(id, ignoreCase = true) } ?: BALANCED
        }
    }
}

@Immutable
data class AetherSurfaceTokens(
    val glassFillTop: Color,
    val glassFillBottom: Color,
    val glassAccentTint: Color,
    val rimStart: Color,
    val rimMid: Color,
    val rimEnd: Color,
    val specularColor: Color,
    val positiveContainer: Color,
    val positiveOnContainer: Color,
    val negativeContainer: Color,
    val negativeOnContainer: Color,
    val elevatedCardSurface: Color
)

val LocalAetherSurfaceTokens = compositionLocalOf {
    AetherSurfaceTokens(
        glassFillTop = Color(0x28FFFFFF),
        glassFillBottom = Color(0x66181E2C),
        glassAccentTint = Color(0x247CACF8),
        rimStart = Color(0x70FFFFFF),
        rimMid = Color(0x24FFFFFF),
        rimEnd = Color(0x457CACF8),
        specularColor = Color(0x48FFFFFF),
        positiveContainer = Color(0xFF0E2B20),
        positiveOnContainer = Color(0xFF6EE7B7),
        negativeContainer = Color(0xFF3A141A),
        negativeOnContainer = Color(0xFFFCA5A5),
        elevatedCardSurface = Color(0xFF1A2232)
    )
}

/**
 * Resolves the active Material 3 [ColorScheme] plus [AetherSurfaceTokens] by blending the selected
 * base palette, [ThemeAccentPreset], [ThemeContrastMode], and [LiquidGlassPreset].
 */
object AetherThemeEngine {

    fun baseSchemeFor(mode: LauncherThemeMode, dynamicScheme: ColorScheme?): ColorScheme = when (mode) {
        LauncherThemeMode.OLED_BLACK -> OledColorScheme
        LauncherThemeMode.MATERIAL_YOU -> dynamicScheme ?: Material3ExpressiveColorScheme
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
        LauncherThemeMode.SYNTHWAVE -> SynthwaveColorScheme
        LauncherThemeMode.SOLARIZED_DARK -> SolarizedDarkColorScheme
        LauncherThemeMode.MONOKAI_PRO -> MonokaiProColorScheme
        LauncherThemeMode.TOKYO_STORM -> TokyoStormColorScheme
        LauncherThemeMode.AURORA_MIDNIGHT -> AuroraMidnightColorScheme
        LauncherThemeMode.FOREST_GLASS -> ForestGlassColorScheme
        LauncherThemeMode.SAND_WARM -> SandWarmColorScheme
    }

    fun paletteDots(mode: LauncherThemeMode, dynamicScheme: ColorScheme? = null): List<Color> {
        val s = baseSchemeFor(mode, dynamicScheme)
        return listOf(s.background, s.surfaceVariant, s.primary, s.secondary)
    }

    fun resolve(
        baseMode: LauncherThemeMode,
        accentPreset: ThemeAccentPreset,
        contrastMode: ThemeContrastMode,
        glassPreset: LiquidGlassPreset,
        dynamicScheme: ColorScheme?
    ): Pair<ColorScheme, AetherSurfaceTokens> {
        val base = baseSchemeFor(baseMode, dynamicScheme)

        val resolvedPrimary: Color
        val resolvedOnPrimary: Color
        val resolvedSecondary: Color
        val resolvedTertiary: Color
        if (accentPreset == ThemeAccentPreset.DEFAULT) {
            resolvedPrimary = base.primary
            resolvedOnPrimary = base.onPrimary
            resolvedSecondary = base.secondary
            resolvedTertiary = if (base.tertiary == base.primary) lerp(base.primary, base.secondary, 0.55f) else base.tertiary
        } else {
            resolvedPrimary = if (contrastMode == ThemeContrastMode.VIVID) {
                lerp(accentPreset.primary, Color.White, 0.08f)
            } else {
                accentPreset.primary
            }
            resolvedOnPrimary = accentPreset.onPrimary
            resolvedSecondary = lerp(accentPreset.secondary, base.onSurfaceVariant, if (contrastMode == ThemeContrastMode.SOFT) 0.35f else 0.12f)
            resolvedTertiary = accentPreset.tertiary
        }

        val bg: Color
        val surface: Color
        val surfaceVariant: Color
        val outline: Color
        when (contrastMode) {
            ThemeContrastMode.AMOLED -> {
                bg = Color(0xFF000000)
                surface = Color(0xFF06070A)
                surfaceVariant = lerp(Color(0xFF101218), resolvedPrimary, 0.08f)
                outline = lerp(Color(0xFF282C38), resolvedPrimary, 0.22f)
            }
            ThemeContrastMode.SOFT -> {
                bg = lerp(base.background, Color(0xFF1F2430), 0.16f)
                surface = lerp(base.surface, Color(0xFF242938), 0.18f)
                surfaceVariant = lerp(base.surfaceVariant, bg, 0.22f)
                outline = base.outline.copy(alpha = 0.65f)
            }
            ThemeContrastMode.VIVID -> {
                bg = lerp(base.background, Color.Black, 0.18f)
                surface = lerp(base.surface, resolvedPrimary, 0.05f)
                surfaceVariant = lerp(base.surfaceVariant, resolvedPrimary, 0.12f)
                outline = lerp(base.outline, resolvedPrimary, 0.38f)
            }
            ThemeContrastMode.BALANCED -> {
                bg = base.background
                surface = base.surface
                surfaceVariant = if (accentPreset == ThemeAccentPreset.DEFAULT) {
                    base.surfaceVariant
                } else {
                    lerp(base.surfaceVariant, resolvedPrimary, 0.10f)
                }
                outline = if (accentPreset == ThemeAccentPreset.DEFAULT) {
                    base.outline
                } else {
                    lerp(base.outline, resolvedPrimary, 0.24f)
                }
            }
        }

        val containerFill = lerp(surfaceVariant, resolvedPrimary, if (contrastMode == ThemeContrastMode.VIVID) 0.30f else 0.22f)
        val onContainer = lerp(base.onSurface, Color.White, 0.35f)
        val secondaryContainer = lerp(surfaceVariant, resolvedSecondary, 0.22f)

        val scheme = base.copy(
            primary = resolvedPrimary,
            onPrimary = resolvedOnPrimary,
            primaryContainer = containerFill,
            onPrimaryContainer = onContainer,
            secondary = resolvedSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onContainer,
            tertiary = resolvedTertiary,
            tertiaryContainer = lerp(surfaceVariant, resolvedTertiary, 0.22f),
            onTertiaryContainer = onContainer,
            background = bg,
            surface = surface,
            surfaceVariant = surfaceVariant,
            outline = outline
        )

        val tintAmt = glassPreset.tintStrength.coerceIn(0f, 0.6f)
        val isDark = bg.luminance() < 0.5f
        val specularBase = if (isDark) Color.White else Color.White.copy(alpha = 0.92f)
        val tokens = AetherSurfaceTokens(
            glassFillTop = when (glassPreset) {
                LiquidGlassPreset.CRYSTAL -> specularBase.copy(alpha = 0.28f)
                LiquidGlassPreset.SMOKE -> Color(0xFF0A0D14).copy(alpha = 0.74f)
                LiquidGlassPreset.OPAQUE -> lerp(surfaceVariant, resolvedPrimary, 0.10f).copy(alpha = 0.92f)
                LiquidGlassPreset.M3_EXPRESSIVE -> lerp(surfaceVariant, resolvedPrimary, 0.16f)
                LiquidGlassPreset.PLAIN -> surfaceVariant.copy(alpha = 0.22f)
                LiquidGlassPreset.FROSTED -> lerp(specularBase, surfaceVariant, 0.52f).copy(alpha = 0.44f)
                LiquidGlassPreset.LIQUID -> lerp(specularBase, resolvedPrimary, 0.16f).copy(alpha = 0.22f)
            },
            glassFillBottom = when (glassPreset) {
                LiquidGlassPreset.CRYSTAL -> lerp(surface, resolvedPrimary, 0.18f).copy(alpha = 0.30f)
                LiquidGlassPreset.SMOKE -> Color(0xFF05070B).copy(alpha = 0.86f)
                LiquidGlassPreset.OPAQUE -> lerp(surface, bg, 0.20f).copy(alpha = 0.96f)
                LiquidGlassPreset.M3_EXPRESSIVE -> lerp(surface, resolvedPrimary, 0.12f)
                LiquidGlassPreset.PLAIN -> surface.copy(alpha = 0.28f)
                LiquidGlassPreset.FROSTED -> lerp(surface, surfaceVariant, 0.42f).copy(alpha = 0.60f)
                LiquidGlassPreset.LIQUID -> lerp(surface, resolvedPrimary, tintAmt * 0.48f).copy(alpha = 0.46f)
            },
            glassAccentTint = resolvedPrimary.copy(alpha = (glassPreset.tintStrength * 0.42f).coerceIn(0.03f, 0.26f)),
            rimStart = specularBase.copy(alpha = glassPreset.borderAlpha.coerceIn(0.10f, 0.84f)),
            rimMid = resolvedPrimary.copy(alpha = (glassPreset.borderAlpha * 0.58f).coerceIn(0.06f, 0.50f)),
            rimEnd = resolvedTertiary.copy(alpha = (glassPreset.borderAlpha * 0.44f).coerceIn(0.05f, 0.42f)),
            specularColor = specularBase.copy(alpha = (glassPreset.specularIntensity * 0.46f).coerceIn(0f, 0.40f)),
            positiveContainer = if (isDark) Color(0xFF0F2D21) else Color(0xFFD1FAE5),
            positiveOnContainer = if (isDark) Color(0xFF6EE7B7) else Color(0xFF065F46),
            negativeContainer = if (isDark) Color(0xFF3E161D) else Color(0xFFFEE2E2),
            negativeOnContainer = if (isDark) Color(0xFFFCA5A5) else Color(0xFF991B1B),
            elevatedCardSurface = lerp(surface, surfaceVariant, 0.55f)
        )

        return scheme to tokens
    }
}
