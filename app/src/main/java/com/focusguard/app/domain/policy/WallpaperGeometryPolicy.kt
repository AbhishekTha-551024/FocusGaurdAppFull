package com.focusguard.app.domain.policy

/**
 * Pure Kotlin policy for image downsampling and EXIF orientation normalization.
 * Zero Android dependencies so it runs directly on the JVM.
 */
object WallpaperGeometryPolicy {
    const val DEFAULT_MAX_DIMENSION_PX = 1920

    // Standard EXIF orientation tag values
    const val EXIF_NORMAL = 1
    const val EXIF_ROTATE_180 = 3
    const val EXIF_ROTATE_90 = 6
    const val EXIF_ROTATE_270 = 8

    fun isValidDimensions(width: Int, height: Int): Boolean = width > 0 && height > 0

    fun calculateSampleSize(
        width: Int,
        height: Int,
        maxDimension: Int = DEFAULT_MAX_DIMENSION_PX
    ): Int {
        if (width <= 0 || height <= 0 || maxDimension <= 0) return 1
        var sampleSize = 1
        while ((width / sampleSize) > maxDimension || (height / sampleSize) > maxDimension) {
            sampleSize *= 2
        }
        return sampleSize
    }

    fun rotationDegreesForExifOrientation(orientation: Int): Float = when (orientation) {
        EXIF_ROTATE_90 -> 90f
        EXIF_ROTATE_180 -> 180f
        EXIF_ROTATE_270 -> 270f
        else -> 0f
    }
}
