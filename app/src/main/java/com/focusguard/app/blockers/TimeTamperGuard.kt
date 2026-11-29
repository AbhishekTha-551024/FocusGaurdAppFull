package com.focusguard.app.blockers

import android.content.Context
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import com.focusguard.app.domain.policy.TimeSample
import com.focusguard.app.domain.policy.TimeTamperPolicy
import com.focusguard.app.domain.policy.TimeTamperVerdict
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * TimeTamperGuard:
 * Clock Rollback & Manual Time Manipulation Shield.
 *
 * Delegates evaluation to pure-Kotlin [TimeTamperPolicy] using monotonic
 * `SystemClock.elapsedRealtime()` + `Settings.Global.BOOT_COUNT` + `AUTO_TIME`.
 * Automatic NTP syncs and travel timezone hops do not false-trigger; manual jumps
 * when auto-time is off are caught even if `ACTION_TIME_CHANGED` fires.
 */
object TimeTamperGuard {
    private const val TAG = "TimeTamperGuard"

    private val baselineSample = AtomicReference<TimeSample?>(null)
    private val isTamperFlagged = AtomicBoolean(false)

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
    }

    private fun readCurrentSample(
        isAutoTimeOverride: Boolean? = null,
        isAutoTzOverride: Boolean? = null
    ): TimeSample {
        val ctx = appContext
        val bootCount = if (ctx != null) readBootCount(ctx) else -1
        val autoTime = isAutoTimeOverride ?: if (ctx != null) readGlobalFlag(ctx, Settings.Global.AUTO_TIME) else true
        val autoTz = isAutoTzOverride ?: if (ctx != null) readGlobalFlag(ctx, Settings.Global.AUTO_TIME_ZONE) else true
        return TimeSample(
            wallMs = System.currentTimeMillis(),
            elapsedRealtimeMs = SystemClock.elapsedRealtime(),
            bootCount = bootCount,
            isAutoTimeEnabled = autoTime,
            isAutoTimeZoneEnabled = autoTz
        )
    }

    fun onSystemTimeOrTimeZoneChanged(context: Context? = null, isTimeZoneOnly: Boolean = false) {
        if (context != null && appContext == null) appContext = context.applicationContext
        val current = readCurrentSample()
        val eval = TimeTamperPolicy.onSystemBroadcast(
            baseline = baselineSample.get(),
            current = current,
            wasTampered = isTamperFlagged.get(),
            isTimeZoneOnly = isTimeZoneOnly
        )
        baselineSample.set(eval.updatedBaseline)
        if (eval.isTampered) {
            isTamperFlagged.set(true)
            Log.e(TAG, "CRITICAL: Manual clock tamper detected on broadcast (${eval.verdict})")
        } else {
            Log.i(TAG, "Time/timezone broadcast handled cleanly (${eval.verdict}, autoTime=${current.isAutoTimeEnabled}).")
        }
    }

    fun checkAndValidateTime(): Boolean {
        val current = readCurrentSample()
        val eval = TimeTamperPolicy.evaluate(
            baseline = baselineSample.get(),
            current = current,
            wasTampered = isTamperFlagged.get()
        )
        baselineSample.set(eval.updatedBaseline)
        if (eval.verdict == TimeTamperVerdict.TAMPERED_ROLLBACK ||
            eval.verdict == TimeTamperVerdict.TAMPERED_MANUAL_JUMP
        ) {
            Log.e(TAG, "CRITICAL: Clock tamper detected (${eval.verdict})")
        }
        isTamperFlagged.set(eval.isTampered)
        return eval.isTampered
    }

    fun isTampered(): Boolean = isTamperFlagged.get()

    fun resetTamperFlag() {
        baselineSample.set(readCurrentSample())
        isTamperFlagged.set(false)
        Log.i(TAG, "TimeTamperGuard flag reset.")
    }

    fun readBootCount(context: Context): Int = try {
        Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT, -1)
    } catch (_: Exception) {
        -1
    }

    private fun readGlobalFlag(context: Context, key: String): Boolean = try {
        Settings.Global.getInt(context.contentResolver, key, 1) == 1
    } catch (_: Exception) {
        true
    }
}
