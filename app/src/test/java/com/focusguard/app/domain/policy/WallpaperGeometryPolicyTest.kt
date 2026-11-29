package com.focusguard.app.domain.policy

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperGeometryPolicyTest {

    @Test
    fun invalidDimensionsAreRejected() {
        assertFalse(WallpaperGeometryPolicy.isValidDimensions(0, 1080))
        assertFalse(WallpaperGeometryPolicy.isValidDimensions(1920, 0))
        assertFalse(WallpaperGeometryPolicy.isValidDimensions(-100, 100))
        assertTrue(WallpaperGeometryPolicy.isValidDimensions(1080, 1920))
    }

    @Test
    fun sampleSizeDownsamplesHighResImagesToPowerOfTwo() {
        // 1920x1080 fits within 1920 -> sampleSize 1
        assertEquals(1, WallpaperGeometryPolicy.calculateSampleSize(1920, 1080, 1920))
        // 4000x3000 -> /2 = 2000 (>1920), /4 = 1000 -> sampleSize 4
        assertEquals(4, WallpaperGeometryPolicy.calculateSampleSize(4000, 3000, 1920))
        // 3840x2160 -> /2 = 1920 (<= 1920) -> sampleSize 2
        assertEquals(2, WallpaperGeometryPolicy.calculateSampleSize(3840, 2160, 1920))
    }

    @Test
    fun exifOrientationMapsToProperRotationDegrees() {
        assertEquals(0f, WallpaperGeometryPolicy.rotationDegreesForExifOrientation(WallpaperGeometryPolicy.EXIF_NORMAL), 0.01f)
        assertEquals(90f, WallpaperGeometryPolicy.rotationDegreesForExifOrientation(WallpaperGeometryPolicy.EXIF_ROTATE_90), 0.01f)
        assertEquals(180f, WallpaperGeometryPolicy.rotationDegreesForExifOrientation(WallpaperGeometryPolicy.EXIF_ROTATE_180), 0.01f)
        assertEquals(270f, WallpaperGeometryPolicy.rotationDegreesForExifOrientation(WallpaperGeometryPolicy.EXIF_ROTATE_270), 0.01f)
    }
}
