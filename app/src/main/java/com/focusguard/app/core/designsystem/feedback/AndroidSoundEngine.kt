package com.focusguard.app.core.designsystem.feedback

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.SystemClock
import com.focusguard.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Low-latency SoundPool UI feedback engine using USAGE_ASSISTANCE_SONIFICATION
 * so music playback is never ducked or paused, while respecting silent/vibrate modes.
 */
@Singleton
class AndroidSoundEngine @Inject constructor(
    @ApplicationContext private val context: Context
) : SoundEngine {

    private val audioManager: AudioManager? by lazy {
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    }

    private val soundExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    @Volatile
    private var cachedRingerMode: Int = AudioManager.RINGER_MODE_NORMAL
    @Volatile
    private var lastRingerCheckMs: Long = 0L

    private val soundPool: SoundPool by lazy {
        SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
            .apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        readySampleIds[sampleId] = true
                    }
                }
            }
    }

    private val preloaded = AtomicBoolean(false)
    private val cueToSampleId = ConcurrentHashMap<TactileCue, Int>()
    private val readySampleIds = ConcurrentHashMap<Int, Boolean>()

    override fun preload() {
        if (!preloaded.compareAndSet(false, true)) return
        val pool = soundPool
        cueToSampleId[TactileCue.MINOR_TICK] = pool.load(context, R.raw.fg_tick_minor, 1)
        cueToSampleId[TactileCue.TOGGLE_OFF] = cueToSampleId[TactileCue.MINOR_TICK]!!
        cueToSampleId[TactileCue.MAJOR_TICK] = pool.load(context, R.raw.fg_tick_major, 1)
        cueToSampleId[TactileCue.TOGGLE_ON] = cueToSampleId[TactileCue.MAJOR_TICK]!!
        cueToSampleId[TactileCue.PRESET_SNAP] = pool.load(context, R.raw.fg_preset_snap, 1)
        cueToSampleId[TactileCue.BOUNDARY_BUMP] = pool.load(context, R.raw.fg_boundary_bump, 1)
        cueToSampleId[TactileCue.LOCK_CONFIRM] = pool.load(context, R.raw.fg_lock_confirm, 1)
    }

    override fun play(cue: TactileCue) {
        if (!preloaded.get()) {
            preload()
        }
        val sampleId = cueToSampleId[cue] ?: return
        if (readySampleIds[sampleId] != true) return

        val volume = when (cue) {
            TactileCue.MINOR_TICK -> 0.42f
            TactileCue.TOGGLE_OFF -> 0.50f
            TactileCue.MAJOR_TICK, TactileCue.TOGGLE_ON -> 0.65f
            TactileCue.PRESET_SNAP -> 0.72f
            TactileCue.BOUNDARY_BUMP -> 0.68f
            TactileCue.LOCK_CONFIRM -> 0.85f
        }
        soundExecutor.execute {
            val nowMs = SystemClock.elapsedRealtime()
            if (nowMs - lastRingerCheckMs > 400L) {
                cachedRingerMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
                lastRingerCheckMs = nowMs
            }
            if (cachedRingerMode == AudioManager.RINGER_MODE_NORMAL) {
                soundPool.play(sampleId, volume, volume, 1, 0, 1.0f)
            }
        }
    }

    override fun release() {
        readySampleIds.clear()
        cueToSampleId.clear()
        if (preloaded.compareAndSet(true, false)) {
            soundPool.release()
        }
    }
}
