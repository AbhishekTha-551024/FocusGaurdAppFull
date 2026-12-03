package com.focusguard.app.service.utils

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DeviceAdminManagerTest {

    @Test
    fun `pre-warms from DE cache on init and never invokes Binder IPC on event path`() = runTest {
        var dePersisted = true
        var rawCalls = 0
        val dispatcher = StandardTestDispatcher(testScheduler)
        val manager = DeviceAdminManager(
            readDeCache = { dePersisted },
            writeDeCache = { dePersisted = it },
            readRawAdmin = {
                rawCalls++
                true
            },
            ioDispatcher = dispatcher
        )

        assertTrue(manager.isDeviceAdminActive())
        assertEquals(0, rawCalls)

        manager.updateCache(false)
        assertFalse(manager.isDeviceAdminActive())
        assertFalse(dePersisted)
        assertEquals(0, rawCalls)
    }

    @Test
    fun `startPeriodicRefresh reconciles off main thread and updates DE cache`() = runTest {
        var dePersisted = false
        var rawValue = true
        var rawCalls = 0
        val dispatcher = StandardTestDispatcher(testScheduler)
        val manager = DeviceAdminManager(
            readDeCache = { dePersisted },
            writeDeCache = { dePersisted = it },
            readRawAdmin = {
                rawCalls++
                rawValue
            },
            ioDispatcher = dispatcher
        )

        assertFalse(manager.isDeviceAdminActive())
        assertEquals(0, rawCalls)

        val refreshScope = TestScope(dispatcher)
        manager.startPeriodicRefresh(refreshScope)
        runCurrent()

        assertEquals(1, rawCalls)
        assertTrue(manager.isDeviceAdminActive())
        assertTrue(dePersisted)

        rawValue = false
        advanceTimeBy(30_000L)
        runCurrent()

        assertEquals(2, rawCalls)
        assertFalse(manager.isDeviceAdminActive())
        assertFalse(dePersisted)
        manager.stopPeriodicRefresh()
    }
}
