package com.freelauncher.app.ui.util

import android.content.Context
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import org.json.JSONObject
import java.util.Locale

data class LawniconPathCmd(
    val d: String,
    val isFill: Boolean,
    val strokeWidth: Float
)

data class LawniconVectorData(
    val commands: List<LawniconPathCmd>
)

object LawniconsQuickIconRegistry {
    @Volatile
    private var loaded = false
    private var iconMap: Map<String, LawniconVectorData> = emptyMap()

    private fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(this) {
            if (loaded) return
            try {
                val raw = context.assets.open("lawnicons_quick.json").bufferedReader().use { it.readText() }
                val root = JSONObject(raw)
                val pathsObj = root.getJSONObject("paths")
                val iconsObj = root.getJSONObject("icons")

                val parsedDrawables = HashMap<String, LawniconVectorData>(pathsObj.length())
                val pathKeys = pathsObj.keys()
                while (pathKeys.hasNext()) {
                    val drw = pathKeys.next()
                    val arr = pathsObj.getJSONArray(drw)
                    val cmds = ArrayList<LawniconPathCmd>(arr.length())
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        cmds.add(
                            LawniconPathCmd(
                                d = item.getString("d"),
                                isFill = item.optBoolean("f", false),
                                strokeWidth = item.optDouble("sw", 12.0).toFloat()
                            )
                        )
                    }
                    parsedDrawables[drw] = LawniconVectorData(cmds)
                }

                val map = HashMap<String, LawniconVectorData>(iconsObj.length())
                val iconKeys = iconsObj.keys()
                while (iconKeys.hasNext()) {
                    val key = iconKeys.next()
                    val drw = iconsObj.getString(key)
                    val vec = parsedDrawables[drw]
                    if (vec != null) {
                        map[key.lowercase(Locale.ROOT)] = vec
                    }
                }
                iconMap = map
            } catch (_: Throwable) {
                iconMap = emptyMap()
            } finally {
                loaded = true
            }
        }
    }

    fun resolve(context: Context, keyOrPackage: String): LawniconVectorData? {
        ensureLoaded(context)
        return iconMap[keyOrPackage.lowercase(Locale.ROOT)]
    }
}

@Composable
fun LawniconGlyph(
    iconData: LawniconVectorData,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val compiledPaths: List<Pair<Path, LawniconPathCmd>> = remember(iconData) {
        iconData.commands.mapNotNull { cmd ->
            try {
                PathParser().parsePathString(cmd.d).toPath() to cmd
            } catch (_: Throwable) {
                null
            }
        }
    }

    Canvas(modifier = modifier) {
        val scaleFactor = size.minDimension / 192f
        scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero) {
            compiledPaths.forEach { (path, cmd) ->
                if (cmd.isFill) {
                    drawPath(path = path, color = tint, style = Fill)
                } else {
                    drawPath(
                        path = path,
                        color = tint,
                        style = Stroke(
                            width = cmd.strokeWidth.coerceIn(6f, 18f),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                }
            }
        }
    }
}
