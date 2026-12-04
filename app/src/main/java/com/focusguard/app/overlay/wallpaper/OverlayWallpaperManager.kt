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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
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

    private val wallpaperRevision = MutableStateFlow(0L)
    val wallpaperSnapshot: StateFlow<Bitmap?> = wallpaperRevision
        .map { loadFromDisk() }
        .stateIn(
            scope = CoroutineScope(SupervisorJob() + ioDispatcher),
            started = SharingStarted.WhileSubscribed(replayExpirationMillis = 0),
            initialValue = null
        )

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val wallpaperFile: File get() = File(context.filesDir, WALLPAPER_FILENAME)

    suspend fun decodePreviewFromUri(uri: Uri): Bitmap? = withContext(ioDispatcher) {
        val tempFile = File(context.cacheDir, "${TEMP_IMPORT_FILENAME}_preview")
        try {
            val stream = context.contentResolver.openInputStream(uri) ?: run {
                _lastError.value = "Cannot open selected photo stream"
                return@withContext null
            }
            if (!WallpaperStreamStager.stageToFile(stream, tempFile)) {
                _lastError.value = "Unable to process selected photo format"
                return@withContext null
            }
            _lastError.value = null
            decodeNormalizedBitmap(tempFile)
        } catch (e: Exception) {
            _lastError.value = e.localizedMessage ?: "Failed to import photo"
            Log.e(TAG, "Exception decoding preview wallpaper", e)
            null
        } finally {
            if (tempFile.exists()) tempFile.delete()
        }
    }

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
        val finalBitmap = decodeNormalizedBitmap(sourceFile) ?: return null
        val destFile = wallpaperFile
        val pendingFile = File(context.filesDir, "$WALLPAPER_FILENAME.pending")
        FileOutputStream(pendingFile).use { out ->
            check(finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out))
        }
        check(pendingFile.renameTo(destFile)) { "Unable to commit imported wallpaper" }

        wallpaperRevision.update { it + 1 }
        Log.i(TAG, "Wallpaper successfully saved to private storage: ${destFile.absolutePath}")
        return destFile.absolutePath
    }

    private fun decodeNormalizedBitmap(sourceFile: File): Bitmap? {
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

        return if (rotationDegrees != 0f) {
            val matrix = Matrix().apply { postRotate(rotationDegrees) }
            val rotated = Bitmap.createBitmap(
                rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true
            )
            if (rotated != rawBitmap) rawBitmap.recycle()
            rotated
        } else {
            rawBitmap
        }
    }

    /**
     * Deletes the saved wallpaper, clears the cache, and updates the snapshot.
     */
    fun clearWallpaper() {
        _lastError.value = null
        val file = wallpaperFile
        if (file.exists()) {
            file.delete()
            Log.i(TAG, "Wallpaper cleared from private storage.")
        }
        wallpaperRevision.update { it + 1 }
    }

    fun clearError() {
        _lastError.value = null
    }

    private fun loadFromDisk(): Bitmap? {
        val file = wallpaperFile
        if (!file.exists()) return null

        return try {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 1
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load wallpaper bitmap from disk", e)
            null
        }
    }
}
