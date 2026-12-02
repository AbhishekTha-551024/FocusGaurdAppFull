package com.focusguard.app.feature.settings.data.repository

import com.focusguard.app.core.database.dao.PendingChangeDao
import com.focusguard.app.core.database.entity.PendingChangeEntity
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.DelayStatus
import com.focusguard.app.core.model.PendingStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DelayChangeCoordinatorTest {

    @Test
    fun requestAndWallClockForwardWithoutUptime_staysPending() = runTest {
        val harness = CoordinatorHarness()

        val initial = harness.coordinator.requestDelayChange(
            changeType = ChangeType.UNINSTALL_REQUEST,
            targetId = "uninstall_protection",
            targetName = "Uninstall Protection",
            targetPayload = "false"
        )
        assertTrue(initial is DelayStatus.Pending)
        assertEquals(24L * 3_600_000L, (initial as DelayStatus.Pending).remainingMs)

        // Wall clock jumps +48h while monotonic uptime only advances +1h.
        harness.wallClockMs += 48L * 3_600_000L
        harness.uptimeMs += 3_600_000L
        harness.coordinator.reconcilePendingChanges()

        assertEquals(0, harness.appliedIds.size)
        val after = harness.coordinator.evaluateDelayStatus(
            ChangeType.UNINSTALL_REQUEST,
            "uninstall_protection"
        ) as DelayStatus.Pending
        assertEquals(23L * 3_600_000L, after.remainingMs)
    }

    @Test
    fun duplicateRequest_keepsOriginalTimerAndDoesNotReset() = runTest {
        val harness = CoordinatorHarness()
        val first = harness.coordinator.requestDelayChange(
            ChangeType.UNBLOCK_APP,
            "com.instagram.android",
            "Instagram"
        ) as DelayStatus.Pending

        harness.uptimeMs += 5L * 3_600_000L
        val second = harness.coordinator.requestDelayChange(
            ChangeType.UNBLOCK_APP,
            "com.instagram.android",
            "Instagram"
        ) as DelayStatus.Pending

        assertEquals(first.request.id, second.request.id)
        assertEquals(first.request.requestedAtUptimeMs, second.request.requestedAtUptimeMs)
        assertEquals(19L * 3_600_000L, second.remainingMs)
        assertEquals(1, harness.scheduledCalls.size)
    }

    @Test
    fun twoTargetsIndependent_andCancelRemovesOnlySelected() = runTest {
        val harness = CoordinatorHarness()
        val first = harness.coordinator.requestDelayChange(
            ChangeType.UNBLOCK_APP,
            "com.target.one",
            "Target One"
        ) as DelayStatus.Pending
        harness.uptimeMs += 1_000L
        val second = harness.coordinator.requestDelayChange(
            ChangeType.DISABLE_SCHEDULE,
            "42",
            "Work Schedule"
        ) as DelayStatus.Pending

        harness.coordinator.cancelPendingChange(first.request.id)
        assertEquals(listOf(first.request.id), harness.cancelledWorkIds)
        assertEquals(
            DelayStatus.NoRequest,
            harness.coordinator.evaluateDelayStatus(ChangeType.UNBLOCK_APP, "com.target.one")
        )
        assertTrue(
            harness.coordinator.evaluateDelayStatus(ChangeType.DISABLE_SCHEDULE, "42") is DelayStatus.Pending
        )

        harness.uptimeMs += 24L * 3_600_000L
        harness.coordinator.reconcilePendingChanges()
        assertEquals(listOf(second.request.id), harness.appliedIds)
    }

    @Test
    fun concurrentWorkerAndReconcile_appliesExactlyOnce() = runTest {
        val harness = CoordinatorHarness()
        val status = harness.coordinator.requestDelayChange(
            ChangeType.CHANGE_CHALLENGE_TYPE,
            "challenge_type",
            "Accountability Challenge",
            "TYPING|sentence|24"
        ) as DelayStatus.Pending

        harness.uptimeMs += 24L * 3_600_000L
        val entity = harness.dao.getById(status.request.id)!!

        listOf(
            async { harness.coordinator.reconcilePendingChanges() },
            async { harness.coordinator.reconcilePendingChanges() },
            async { harness.coordinator.applyPendingChange(entity) }
        ).awaitAll()

        assertEquals(listOf(status.request.id), harness.appliedIds)
        assertEquals(0, harness.dao.getAllPending().size)
    }

    @Test
    fun retryableApply_unclaimsRowForNextReconcile() = runTest {
        val harness = CoordinatorHarness()
        harness.nextOutcome = PendingChangeApplyOutcome.RETRYABLE

        val pending = harness.coordinator.requestDelayChange(
            ChangeType.CHANGE_CHALLENGE_TYPE,
            "partner-1",
            "Accountability Partner",
            "REVOKE_PARTNER"
        ) as DelayStatus.Pending

        harness.uptimeMs += 24L * 3_600_000L
        harness.coordinator.reconcilePendingChanges()
        assertEquals(0, harness.appliedIds.size)
        assertEquals(1, harness.dao.getAllPending().size)

        harness.nextOutcome = PendingChangeApplyOutcome.APPLIED
        harness.coordinator.reconcilePendingChanges()
        assertEquals(listOf(pending.request.id), harness.appliedIds)
        assertEquals(0, harness.dao.getAllPending().size)
    }

    @Test
    fun reconcileWithRescheduleUnmatured_schedulesRemainingDelayWithoutReplace() = runTest {
        val harness = CoordinatorHarness()
        val pending = harness.coordinator.requestDelayChange(
            ChangeType.UNINSTALL_REQUEST,
            "uninstall_protection",
            "Uninstall Protection",
            "false"
        ) as DelayStatus.Pending
        harness.scheduledCalls.clear()

        harness.uptimeMs += 2L * 3_600_000L
        harness.coordinator.reconcilePendingChanges(rescheduleUnmatured = true)

        assertEquals(1, harness.scheduledCalls.size)
        val call = harness.scheduledCalls.single()
        assertEquals(pending.request.id, call.changeId)
        assertEquals(22L * 3_600_000L, call.delayMs)
        assertEquals(false, call.replace)
        assertEquals(false, call.appendIfRunning)
    }

    @Test
    fun reconcileFromWorker_usesAppendIfRunningForUnmaturedDelay() = runTest {
        val harness = CoordinatorHarness()
        val pending = harness.coordinator.requestDelayChange(
            ChangeType.UNINSTALL_REQUEST,
            "uninstall_protection",
            "Uninstall Protection",
            "false"
        ) as DelayStatus.Pending
        harness.scheduledCalls.clear()

        harness.uptimeMs += 30 * 60_000L
        harness.coordinator.reconcilePendingChanges(rescheduleUnmatured = true, fromWorker = true)

        val call = harness.scheduledCalls.single()
        assertEquals(pending.request.id, call.changeId)
        assertEquals(false, call.replace)
        assertEquals(true, call.appendIfRunning)
    }

    @Test
    fun cancellationDuringApply_unclaimsRowAndRethrows() = runTest {
        val harness = CoordinatorHarness()
        harness.throwOnApply = CancellationException("worker cancelled")
        harness.coordinator.requestDelayChange(
            ChangeType.UNBLOCK_APP,
            "com.example.app",
            "Example"
        )
        harness.uptimeMs += 24L * 3_600_000L

        var caughtCancellation = false
        try {
            harness.coordinator.reconcilePendingChanges()
        } catch (_: CancellationException) {
            caughtCancellation = true
        }

        assertTrue(caughtCancellation)
        assertEquals(1, harness.dao.getAllPending().size)
    }

    private class CoordinatorHarness {
        var uptimeMs: Long = 10_000L
        var wallClockMs: Long = 1_700_000_000_000L
        var nextOutcome: PendingChangeApplyOutcome = PendingChangeApplyOutcome.APPLIED
        var throwOnApply: Throwable? = null
        val appliedIds = mutableListOf<Long>()
        val scheduledCalls = mutableListOf<ScheduledCall>()
        val cancelledWorkIds = mutableListOf<Long>()
        val dao = FakePendingChangeDao()

        val coordinator = DelayChangeCoordinator(
            pendingChangeDao = dao,
            currentUptimeMs = { uptimeMs },
            checkpointUptimeMs = { uptimeMs },
            delayHours = { 24 },
            overrideDelayMs = { null },
            wallClockNowMs = { wallClockMs },
            scheduleWork = { delayMs, changeId, replace, appendIfRunning ->
                scheduledCalls += ScheduledCall(delayMs, changeId, replace, appendIfRunning)
            },
            cancelWork = { id -> cancelledWorkIds += id },
            applyEntity = { entity ->
                throwOnApply?.let { throw it }
                if (nextOutcome == PendingChangeApplyOutcome.APPLIED) {
                    appliedIds += entity.id
                }
                nextOutcome
            },
            onEventApplied = {},
            onEventCancelled = {}
        )
    }

    private data class ScheduledCall(
        val delayMs: Long,
        val changeId: Long,
        val replace: Boolean,
        val appendIfRunning: Boolean
    )

    private class FakePendingChangeDao : PendingChangeDao {
        private var nextId = 1L
        private val items = LinkedHashMap<Long, PendingChangeEntity>()
        private val flow = MutableStateFlow<List<PendingChangeEntity>>(emptyList())

        private fun syncFlow() {
            flow.value = items.values.filter { it.status == PendingStatus.PENDING }
        }

        override fun watchPendingChanges(): Flow<List<PendingChangeEntity>> = flow

        override suspend fun getAllPending(): List<PendingChangeEntity> =
            items.values.filter { it.status == PendingStatus.PENDING }.toList()

        override suspend fun findPendingByTarget(
            changeType: ChangeType,
            targetId: String
        ): PendingChangeEntity? = items.values.firstOrNull {
            it.status == PendingStatus.PENDING &&
                it.changeType == changeType &&
                it.targetId == targetId
        }

        override suspend fun getDuePendingChanges(currentTime: Long): List<PendingChangeEntity> =
            items.values.filter {
                it.status == PendingStatus.PENDING &&
                    it.scheduledApplyAt != null &&
                    it.scheduledApplyAt <= currentTime
            }

        override suspend fun getById(id: Long): PendingChangeEntity? = items[id]

        override suspend fun insert(entity: PendingChangeEntity): Long {
            val id = if (entity.id == 0L) nextId++ else entity.id
            items[id] = entity.copy(id = id)
            syncFlow()
            return id
        }

        override suspend fun update(entity: PendingChangeEntity) {
            items[entity.id] = entity
            syncFlow()
        }

        override suspend fun deleteById(id: Long) {
            items.remove(id)
            syncFlow()
        }

        override suspend fun updateStatus(id: Long, status: PendingStatus) {
            items[id]?.let { items[id] = it.copy(status = status) }
            syncFlow()
        }

        override suspend fun claimForApply(id: Long): Int {
            val current = items[id] ?: return 0
            if (current.status != PendingStatus.PENDING) return 0
            items[id] = current.copy(status = PendingStatus.APPLIED)
            syncFlow()
            return 1
        }

        override suspend fun unclaimPending(id: Long) {
            val current = items[id] ?: return
            if (current.status == PendingStatus.APPLIED) {
                items[id] = current.copy(status = PendingStatus.PENDING)
                syncFlow()
            }
        }

        override suspend fun deleteAllPending() {
            items.entries.removeIf { it.value.status == PendingStatus.PENDING }
            syncFlow()
        }

        override suspend fun deleteApplied() {
            items.entries.removeIf {
                it.value.status == PendingStatus.APPLIED || it.value.status == PendingStatus.CANCELLED
            }
            syncFlow()
        }
    }
}
