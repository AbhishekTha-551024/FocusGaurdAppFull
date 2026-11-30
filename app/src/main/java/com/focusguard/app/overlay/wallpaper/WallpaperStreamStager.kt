package com.focusguard.app.overlay.wallpaper

import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

internal object WallpaperStreamStager {
    fun stageToFile(input: InputStream, destFile: File): Boolean {
        return try {
            destFile.parentFile?.mkdirs()
            input.use { src ->
                FileOutputStream(destFile).use { out ->
                    src.copyTo(out)
                }
            }
            destFile.exists() && destFile.length() > 0L
        } catch (_: Exception) {
            if (destFile.exists()) destFile.delete()
            false
        }
    }
}
