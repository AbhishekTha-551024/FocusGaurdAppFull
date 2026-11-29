package com.focusguard.app.overlay.wallpaper

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

class WallpaperStreamStagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun stagesValidFakeStreamBytesToPrivateTempFile() {
        val payload = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 1, 2, 3, 4)
        val dest = tempFolder.newFile("staged_wallpaper.tmp")
        val ok = WallpaperStreamStager.stageToFile(ByteArrayInputStream(payload), dest)
        assertTrue(ok)
        assertTrue(dest.exists())
        assertArrayEquals(payload, dest.readBytes())
    }

    @Test
    fun emptyStreamReturnsFalse() {
        val dest = tempFolder.newFile("empty_wallpaper.tmp")
        val ok = WallpaperStreamStager.stageToFile(ByteArrayInputStream(ByteArray(0)), dest)
        assertFalse(ok)
    }

    @Test
    fun failingStreamCleansUpTempFileAndReturnsFalse() {
        val brokenStream = object : InputStream() {
            override fun read(): Int = throw IOException("Simulated stream read error")
        }
        val dest = tempFolder.newFile("broken_wallpaper.tmp")
        val ok = WallpaperStreamStager.stageToFile(brokenStream, dest)
        assertFalse(ok)
        assertFalse(dest.exists())
    }
}
