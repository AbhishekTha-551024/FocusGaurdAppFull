package com.focusguard.app.service.utils

import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.focusguard.app.BuildConfig
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AccessibilityPerfMonitor @Inject constructor() {
    private val eventCounts = linkedMapOf<Int, Long>()
    private val stageSamples = linkedMapOf<String, MutableList<Long>>()
    private var intervalStartedMs = SystemClock.elapsedRealtime()
    private var interestingEvents = 0L
    private var irrelevantEvents = 0L
    private var rootCalls = 0L
    private var nodeVisits = 0L
    private var windowScans = 0L
    private var currentEventNodes = 0L
    private var completedEvents = 0L

    fun beginEvent(event: AccessibilityEvent?) {
        if (!BuildConfig.DEBUG || event == null) return
        currentEventNodes = 0L
        eventCounts[event.eventType] = (eventCounts[event.eventType] ?: 0L) + 1L
    }

    fun classifyPackage(interesting: Boolean) {
        if (!BuildConfig.DEBUG) return
        if (interesting) interestingEvents++ else irrelevantEvents++
    }

    fun endEvent() {
        if (!BuildConfig.DEBUG) return
        completedEvents++
        nodeVisits += currentEventNodes
        emitIfDue()
    }

    fun recordRootCall(rootPresent: Boolean) {
        if (!BuildConfig.DEBUG) return
        rootCalls++
        if (rootPresent) currentEventNodes++
    }

    fun recordNodeVisits(count: Int) {
        if (BuildConfig.DEBUG && count > 0) currentEventNodes += count
    }

    fun recordWindowScan() {
        if (BuildConfig.DEBUG) windowScans++
    }

    inline fun <T> measure(stage: String, block: () -> T): T {
        if (!BuildConfig.DEBUG) return block()
        val started = System.nanoTime()
        return try {
            block()
        } finally {
            recordStage(stage, System.nanoTime() - started)
        }
    }

    fun recordStage(stage: String, elapsedNs: Long) {
        if (!BuildConfig.DEBUG) return
        val samples = stageSamples.getOrPut(stage) { ArrayList(MAX_SAMPLES_PER_STAGE) }
        if (samples.size < MAX_SAMPLES_PER_STAGE) samples += elapsedNs
    }

    private fun emitIfDue() {
        val now = SystemClock.elapsedRealtime()
        val elapsedMs = now - intervalStartedMs
        if (elapsedMs < REPORT_INTERVAL_MS) return
        val elapsedSeconds = elapsedMs.coerceAtLeast(1L) / 1_000.0
        val totalPackages = interestingEvents + irrelevantEvents
        val eventRates = eventCounts.entries.joinToString(",") { (type, count) ->
            "${eventName(type)}=${format(count / elapsedSeconds)}"
        }
        val stages = stageSamples.entries.joinToString(",") { (name, samples) ->
            "$name=${formatNs(percentile(samples, 50))}/${formatNs(percentile(samples, 95))}"
        }
        val interestingShare = if (totalPackages == 0L) 0.0 else interestingEvents * 100.0 / totalPackages
        val irrelevantShare = if (totalPackages == 0L) 0.0 else irrelevantEvents * 100.0 / totalPackages
        val nodesPerEvent = if (completedEvents == 0L) 0.0 else nodeVisits.toDouble() / completedEvents
        Log.i(
            TAG,
            "window=${elapsedMs}ms eps={$eventRates} pkgSharePct=interesting:${format(interestingShare)},irrelevant:${format(irrelevantShare)} " +
                "stageUs.p50/p95={$stages} rootCalls=$rootCalls nodeVisitsLowerBoundPerEvent=${format(nodesPerEvent)} " +
                "windowScansLowerBound=$windowScans"
        )
        reset(now)
    }

    private fun reset(now: Long) {
        intervalStartedMs = now
        eventCounts.clear()
        stageSamples.clear()
        interestingEvents = 0L
        irrelevantEvents = 0L
        rootCalls = 0L
        nodeVisits = 0L
        windowScans = 0L
        completedEvents = 0L
        currentEventNodes = 0L
    }

    companion object {
        private const val TAG = "FG:Perf"
        private const val REPORT_INTERVAL_MS = 60_000L
        private const val MAX_SAMPLES_PER_STAGE = 4_096

        internal fun percentile(values: List<Long>, percentile: Int): Long {
            if (values.isEmpty()) return 0L
            val sorted = values.sorted()
            val index = kotlin.math.ceil(percentile / 100.0 * sorted.size).toInt().coerceIn(1, sorted.size) - 1
            return sorted[index]
        }

        private fun eventName(type: Int): String = when (type) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "state"
            AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "content"
            AccessibilityEvent.TYPE_VIEW_CLICKED -> "click"
            AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> "longClick"
            AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> "text"
            AccessibilityEvent.TYPE_WINDOWS_CHANGED -> "windows"
            else -> "type$type"
        }

        private fun format(value: Double): String = String.format(Locale.US, "%.2f", value)
        private fun formatNs(value: Long): String = format(value / 1_000.0)
    }
}
