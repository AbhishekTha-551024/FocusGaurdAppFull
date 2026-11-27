package com.focusguard.app.service.utils

import android.content.Context
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import com.focusguard.app.BuildConfig
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Debug-only lossless file + logcat tracer so OEM logcat rate limits (e.g. Vivo bbklog.adblimit)
 * cannot hide main-looper stalls or overlay lifecycle drops during verification runs.
 */
object DebugTraceLog {
    private const val TAG = "FG:Trace"
    private const val MAX_BYTES = 200_000L
    private val lock = Any()
    private val executor = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "fg-trace-watchdog").apply { isDaemon = true }
    }

    @Volatile
    private var logFile: File? = null

    fun init(context: Context) {
        if (!BuildConfig.DEBUG) return
        logFile = File(context.applicationContext.filesDir, "fg_trace.log")
    }

    fun d(msg: String) {
        if (!BuildConfig.DEBUG) return
        Log.w(TAG, msg)
        val line = "${SystemClock.elapsedRealtime()} | $msg\n"
        val file = logFile ?: return
        synchronized(lock) {
            try {
                if (file.exists() && file.length() > MAX_BYTES) {
                    file.writeText("--- truncated ---\n")
                }
                file.appendText(line)
            } catch (_: Throwable) {
            }
        }
    }

    fun armWatchdog(label: String): AtomicBoolean {
        val settled = AtomicBoolean(false)
        if (!BuildConfig.DEBUG) return settled
        for (delayMs in listOf(350L, 900L, 2000L)) {
            executor.schedule(
                {
                    if (!settled.get()) {
                        val stack = Looper.getMainLooper().thread.stackTrace
                            .take(14)
                            .joinToString(" <- ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                        d("WATCHDOG[$label] stalled >${delayMs}ms | mainStack=[$stack]")
                    }
                },
                delayMs,
                TimeUnit.MILLISECONDS
            )
        }
        return settled
    }
}
