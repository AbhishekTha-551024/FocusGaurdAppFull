package com.focusguard.app.utils

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AppIconLoader @Inject constructor(
    @ApplicationContext private val context: Context
) {

    private data class IconKey(val packageName: String, val sizePx: Int)

    private val cache = lazy {
        val memoryClass = context.getSystemService(ActivityManager::class.java)?.memoryClass ?: FALLBACK_MEMORY_CLASS
        val maxBytes = (memoryClass * BYTES_PER_MIB / HEAP_FRACTION_DIVISOR)
            .coerceIn(BYTES_PER_MIB, MAX_CACHE_BYTES)
        object : LruCache<IconKey, Bitmap>(maxBytes) {
            override fun sizeOf(key: IconKey, value: Bitmap): Int = value.allocationByteCount
        }
    }

    fun getCachedIcon(packageName: String, sizePx: Int): ImageBitmap? =
        if (cache.isInitialized()) cache.value.get(IconKey(packageName, sizePx))?.asImageBitmap() else null

    suspend fun loadIcon(packageName: String, sizePx: Int): ImageBitmap? {
        require(sizePx > 0)
        val key = IconKey(packageName, sizePx)
        return withContext(Dispatchers.IO) {
            try {
                val iconCache = cache.value
                val bitmap = iconCache.get(key) ?: drawableToBitmap(
                    context.packageManager.getApplicationIcon(packageName),
                    sizePx
                ).also { iconCache.put(key, it) }
                bitmap.asImageBitmap()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                null
            }
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(bitmap))
        return bitmap
    }

    private companion object {
        const val FALLBACK_MEMORY_CLASS = 128
        const val BYTES_PER_MIB = 1024 * 1024
        const val HEAP_FRACTION_DIVISOR = 64
        const val MAX_CACHE_BYTES = 8 * BYTES_PER_MIB
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface AppIconLoaderEntryPoint {
    fun appIconLoader(): AppIconLoader
}
