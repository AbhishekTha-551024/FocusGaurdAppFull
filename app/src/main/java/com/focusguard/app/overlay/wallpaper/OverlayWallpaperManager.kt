package com.focusguard.app.overlay.wallpaper

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Log
import com.focusguard.app.core.di.IoDispatcher
import com.focusguard.app.domain.policy.WallpaperGeometryPolicy
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "OverlayWallpaperMgr"
private const val WALLPAPER_FILENAME = "overlay_wallpaper.jpg"
private const val TEMP_IMPORT_FILENAME = "temp_wallpaper_import"
private const val JPEG_QUALITY = 90

@Singleton
class OverlayWallpaperManager @Inject constructor(
    @ApplicationContext private val context: Context,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher
) {

    private val _wallpaperSnapshot = MutableStateFlow<Bitmap?>(null)
    val wallpaperSnapshot: StateFlow<Bitmap?> = _wallpaperSnapshot.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    @Volatile
    private var cachedBitmap: Bitmap? = null
    private val wallpaperFile: File get() = File(context.filesDir, WALLPAPER_FILENAME)

    init {
        // Hydrate initial snapshot synchronously / fast if file exists
        loadFromDiskInternal()
    }

    /**
     * Synchronously returns the cached or decoded bitmap.
     * Guaranteed zero-allocation fast path once hydrated.
     */
    fun getBitmapOrNull(): Bitmap? {
        val current = cachedBitmap
        if (current != null && !current.isRecycled) return current
        return loadFromDiskInternal()
    }

    /**
     * Returns true if a custom wallpaper file is saved in app-private storage.
     */
    fun hasWallpaper(): Boolean = wallpaperFile.exists()

    /**
     * Copies the picked gallery URI to app-private storage, downsamples,
     * corrects EXIF rotation, and saves as normalized JPEG.
     * Executes off the main thread.
     */
    suspend fun saveFromUri(uri: Uri): String? = withContext(ioDispatcher) {
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: run {
                    _lastError.value = "Cannot open selected photo stream"
                    Log.e(TAG, "ContentResolver returned a null wallpaper stream")
                    return@withContext null
                }
            val result = saveFromInputStream(stream)
            if (result == null) {
                _lastError.value = "Unable to process selected photo format"
            } else {
                _lastError.value = null
            }
            result
        } catch (e: Exception) {
            _lastError.value = e.localizedMessage ?: "Failed to import photo"
            Log.e(TAG, "Exception saving wallpaper from URI", e)
            null
        }
    }

    /**
     * Imports from an InputStream by safely staging it in a private cache file first,
     * ensuring single-pass stream consumption, format resilience (PNG/JPG/WebP),
     * and proper EXIF rotation.
     */
    fun saveFromInputStream(stream: InputStream): String? {
        val tempFile = File(context.cacheDir, TEMP_IMPORT_FILENAME)
        return try {
            if (!WallpaperStreamStager.stageToFile(stream, tempFile)) {
                Log.e(TAG, "Failed staging empty or unreadable wallpaper stream")
                return null
            }
            processAndPersistFile(tempFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed staging wallpaper stream", e)
            null
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

    /**
     * Downsamples, rotates according to EXIF, and compresses to internal storage.
     */
    private fun processAndPersistFile(sourceFile: File): String? {
        if (!sourceFile.exists() || sourceFile.length() == 0L) return null

        val orientation = try {
            val exif = ExifInterface(sourceFile.absolutePath)
            exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (e: Exception) {
            Log.w(TAG, "Could not read EXIF from image: ${e.message}")
            ExifInterface.ORIENTATION_NORMAL
        }

        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(sourceFile.absolutePath, boundsOpts)
        if (!WallpaperGeometryPolicy.isValidDimensions(boundsOpts.outWidth, boundsOpts.outHeight)) {
            Log.e(TAG, "Invalid image bounds: ${boundsOpts.outWidth}x${boundsOpts.outHeight}")
            return null
        }

        val displayMetrics = context.resources.displayMetrics
        val targetDimension = maxOf(displayMetrics.widthPixels, displayMetrics.heightPixels)
        val sampleSize = WallpaperGeometryPolicy.calculateSampleSize(
            width = boundsOpts.outWidth,
            height = boundsOpts.outHeight,
            maxDimension = targetDimension
        )

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val rawBitmap = BitmapFactory.decodeFile(sourceFile.absolutePath, decodeOpts) ?: return null

        val rotationDegrees = WallpaperGeometryPolicy.rotationDegreesForExifOrientation(orientation)

        val finalBitmap = if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(
                rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
            )
            if (rotated != rawBitmap) rawBitmap.recycle()
            rotated
        } else {
            rawBitmap
        }

        val destFile = wallpaperFile
        val pendingFile = File(context.filesDir, "$WALLPAPER_FILENAME.pending")
        FileOutputStream(pendingFile).use { out ->
            check(finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out))
        }
        check(pendingFile.renameTo(destFile)) { "Unable to commit imported wallpaper" }

        cachedBitmap = finalBitmap
        _wallpaperSnapshot.value = finalBitmap
        Log.i(TAG, "Wallpaper successfully saved to private storage: ${destFile.absolutePath}")
        return destFile.absolutePath
    }

    /**
     * Deletes the saved wallpaper, clears the cache, and updates the snapshot.
     */
    fun clearWallpaper() {
        cachedBitmap = null
        _wallpaperSnapshot.value = null
        _lastError.value = null
        val file = wallpaperFile
        if (file.exists()) {
            file.delete()
            Log.i(TAG, "Wallpaper cleared from private storage.")
        }
    }

    /**
     * Invalidates in-memory cache and reloads from disk.
     */
    fun invalidateCache() {
        cachedBitmap = null
        loadFromDiskInternal()
    }

    fun clearError() {
        _lastError.value = null
    }

    private fun loadFromDiskInternal(): Bitmap? {
        val file = wallpaperFile
        if (!file.exists()) {
            cachedBitmap = null
            _wallpaperSnapshot.value = null
            return null
        }

        return try {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 1
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.also {
                cachedBitmap = it
                _wallpaperSnapshot.value = it
                Log.d(TAG, "Wallpaper loaded from disk: ${file.absolutePath}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load wallpaper bitmap from disk", e)
            null
        }
    }
}
