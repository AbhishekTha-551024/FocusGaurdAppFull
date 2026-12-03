package com.focusguard.app.service.utils

import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.util.Log
import com.focusguard.app.core.datastore.DirectBootStorage
import com.focusguard.app.core.di.IoDispatcher
import com.focusguard.app.receiver.FocusGuardDeviceAdminReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

private const val ADMIN_TAG = "FocusGuardService"

private fun readAdminDeCache(context: Context): Boolean = try {
    DirectBootStorage.deCache(context).getBoolean(DeviceAdminManager.KEY_DEVICE_ADMIN_ACTIVE, false)
} catch (_: Exception) {
    false
}

private fun writeAdminDeCache(context: Context, active: Boolean) {
    try {
        DirectBootStorage.deCache(context).edit()
            .putBoolean(DeviceAdminManager.KEY_DEVICE_ADMIN_ACTIVE, active)
            .apply()
    } catch (e: Exception) {
        Log.w(ADMIN_TAG, "Failed to persist device admin DE cache: ${e.message}")
    }
}

private fun queryDeviceAdminActive(context: Context): Boolean = try {
    val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
    val adminComponent = ComponentName(context, FocusGuardDeviceAdminReceiver::class.java)
    dpm?.isAdminActive(adminComponent) ?: false
} catch (e: Exception) {
    Log.e(ADMIN_TAG, "Error checking device admin state", e)
    false
}

@Singleton
class DeviceAdminManager internal constructor(
    private val readDeCache: () -> Boolean,
    private val writeDeCache: (Boolean) -> Unit,
    private val readRawAdmin: () -> Boolean,
    private val ioDispatcher: CoroutineDispatcher
) {
    @Inject
    constructor(
        @ApplicationContext context: Context,
        @IoDispatcher ioDispatcher: CoroutineDispatcher
    ) : this(
        readDeCache = { readAdminDeCache(context) },
        writeDeCache = { active -> writeAdminDeCache(context, active) },
        readRawAdmin = { queryDeviceAdminActive(context) },
        ioDispatcher = ioDispatcher
    )

    private val cachedDeviceAdminActive = AtomicBoolean(false)
    private var adminRefreshJob: Job? = null

    init {
        preWarmFromDeCache()
    }

    /** Pre-warms the in-memory flag from DE storage with zero Binder IPC. */
    fun preWarmFromDeCache() {
        cachedDeviceAdminActive.set(readDeCache())
    }

    /**
     * Zero-latency device admin check -- reads only from the pre-warmed AtomicBoolean cache.
     * Never makes a Binder IPC call on the hot accessibility-event path (AGENTS Rule 5).
     */
    fun isDeviceAdminActive(): Boolean = cachedDeviceAdminActive.get()

    /** Raw Binder IPC call -- only used to populate/refresh the cache, NOT on the hot path. */
    fun isDeviceAdminActiveRaw(): Boolean = readRawAdmin()

    fun updateCache(isActive: Boolean) {
        val previous = cachedDeviceAdminActive.getAndSet(isActive)
        if (previous != isActive) {
            Log.d(TAG, "Device admin cache explicitly updated: $isActive")
        }
        writeDeCache(isActive)
    }

    fun refreshCache() {
        updateCache(readRawAdmin())
    }

    fun startPeriodicRefresh(scope: CoroutineScope) {
        adminRefreshJob?.cancel()
        adminRefreshJob = scope.launch(ioDispatcher) {
            refreshCache()
            while (isActive) {
                delay(REFRESH_INTERVAL_MS)
                refreshCache()
                Log.d(TAG, "Device admin cache refreshed: ${cachedDeviceAdminActive.get()}")
            }
        }
    }

    fun stopPeriodicRefresh() {
        adminRefreshJob?.cancel()
        adminRefreshJob = null
    }

    companion object {
        private const val TAG = ADMIN_TAG
        private const val REFRESH_INTERVAL_MS = 30_000L
        const val KEY_DEVICE_ADMIN_ACTIVE = "device_admin_active"
    }
}

