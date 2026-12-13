package com.freelauncher.app.ui.util

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SearchBarBlurConfig(
    val blurEnabled: Boolean = true,
    val blurRadiusPx: Int = 85,
    val tintAlpha: Float = 0.30f,
    val preset: String = "frosted" // "frosted", "liquid", "prism", "vapor", "clear", "dark"
)

object SearchBarBlurStore {
    private const val PREFS_NAME = "aether_search_bar_prefs"
    private const val KEY_BLUR_ENABLED = "blur_enabled"
    private const val KEY_BLUR_RADIUS = "blur_radius_px"
    private const val KEY_TINT_ALPHA = "tint_alpha"
    private const val KEY_PRESET = "preset"

    private var flow: MutableStateFlow<SearchBarBlurConfig>? = null

    fun observe(context: Context): StateFlow<SearchBarBlurConfig> {
        val existing = flow
        if (existing != null) return existing.asStateFlow()
        synchronized(this) {
            val again = flow
            if (again != null) return again.asStateFlow()
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val initial = SearchBarBlurConfig(
                blurEnabled = prefs.getBoolean(KEY_BLUR_ENABLED, true),
                blurRadiusPx = prefs.getInt(KEY_BLUR_RADIUS, 85).coerceIn(16, 160),
                tintAlpha = prefs.getFloat(KEY_TINT_ALPHA, 0.30f).coerceIn(0.05f, 0.75f),
                preset = prefs.getString(KEY_PRESET, "frosted") ?: "frosted"
            )
            val created = MutableStateFlow(initial)
            flow = created
            return created.asStateFlow()
        }
    }

    fun update(context: Context, transform: (SearchBarBlurConfig) -> SearchBarBlurConfig) {
        val stateFlow = flow ?: run {
            observe(context)
            flow!!
        }
        val next = transform(stateFlow.value).let {
            it.copy(
                blurRadiusPx = it.blurRadiusPx.coerceIn(16, 160),
                tintAlpha = it.tintAlpha.coerceIn(0.05f, 0.75f)
            )
        }
        stateFlow.value = next
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_BLUR_ENABLED, next.blurEnabled)
            .putInt(KEY_BLUR_RADIUS, next.blurRadiusPx)
            .putFloat(KEY_TINT_ALPHA, next.tintAlpha)
            .putString(KEY_PRESET, next.preset)
            .apply()
    }
}

@Composable
fun SearchBarGlassBackdrop(
    config: SearchBarBlurConfig,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    // Use dark-neutral glass tint (never Color.White) so Samsung SemBlurInfo never turns milky white
    val tintColor = Color(0xFF16131C).copy(alpha = config.tintAlpha.coerceIn(0.05f, 0.75f))
    val sheenAlpha = when (config.preset) {
        "liquid" -> 0.16f
        "prism" -> 0.12f
        "vapor" -> 0.12f
        "clear" -> 0.06f
        "dark" -> 0.04f
        else -> 0.10f
    }

    Box(modifier = modifier.clip(RoundedCornerShape(cornerRadius))) {
        if (config.blurEnabled) {
            LiveBlurGlassBackdrop(
                cornerRadius = cornerRadius,
                tintColor = tintColor,
                blurRadiusPx = config.blurRadiusPx.coerceIn(16, 160),
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(tintColor)
            )
        }
        if (config.preset == "prism") {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.10f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    if (config.preset == "vapor") {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.12f),
                                Color.White.copy(alpha = 0.02f),
                                Color.White.copy(alpha = 0.07f)
                            )
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = sheenAlpha),
                                Color.Transparent
                            )
                        )
                    }
                )
        )
    }
}
