package com.freelauncher.app.data.service

import android.app.ActivityManager
import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache

/**
 * Byte-bounded rendered icon LRU cache (#12), keyed by (packageName, sizePx, styleTag).
 * Automatically resizes between 1–8 MiB based on device RAM and clears on memory pressure.
 */
object RenderedIconCache {

    private const val ONE_MIB = 1024 * 1024
    private const val DEFAULT_MAX_BYTES = 4 * ONE_MIB

    @Volatile
    private var maxBudgetBytes: Int = DEFAULT_MAX_BYTES

    @Volatile
    private var cache: LruCache<String, Bitmap> = createCache(DEFAULT_MAX_BYTES)

    private fun createCache(maxBytes: Int): LruCache<String, Bitmap> =
        object : LruCache<String, Bitmap>(maxBytes.coerceAtLeast(ONE_MIB)) {
            override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount.coerceAtLeast(1)
        }

    fun configureForDevice(context: Context, autoOptimize: Boolean = true) {
        val targetBytes = if (!autoOptimize) {
            DEFAULT_MAX_BYTES
        } else {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val memClassMb = am?.memoryClass ?: 256
            val isLowRam = am?.isLowRamDevice == true
            when {
                isLowRam || memClassMb <= 128 -> 2 * ONE_MIB
                memClassMb >= 512 -> 8 * ONE_MIB
                memClassMb >= 256 -> 6 * ONE_MIB
                else -> 4 * ONE_MIB
            }
        }
        if (targetBytes != maxBudgetBytes) {
            maxBudgetBytes = targetBytes
            cache = createCache(targetBytes)
        }
    }

    fun key(packageName: String, sizePx: Int, styleTag: String = "default"): String =
        "$packageName|$sizePx|$styleTag"

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        if (!bitmap.isRecycled) {
            cache.put(key, bitmap)
        }
    }

    fun clear() {
        cache.evictAll()
    }

    fun onTrimMemory(level: Int) {
        when {
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL ||
                level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> {
                cache.evictAll()
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW ||
                level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> {
                cache.trimToSize(maxBudgetBytes / 4)
            }
            level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> {
                cache.trimToSize(maxBudgetBytes / 2)
            }
        }
    }

    data class Snapshot(val usedBytes: Int, val maxBytes: Int, val itemCount: Int)

    fun snapshot(): Snapshot = Snapshot(
        usedBytes = cache.size(),
        maxBytes = maxBudgetBytes,
        itemCount = cache.snapshot().size
    )
}
