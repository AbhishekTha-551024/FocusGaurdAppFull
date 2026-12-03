package com.focusguard.app.domain.policy

import com.focusguard.app.core.model.ActiveChallengeState
import com.focusguard.app.core.model.ChallengeType
import com.focusguard.app.core.model.ChangeType
import com.focusguard.app.core.model.DelayRequestRecord
import com.focusguard.app.core.model.DelayStatus
import com.focusguard.app.core.model.DelaySubmitResult
import com.focusguard.app.core.model.PendingStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DelayChallengePolicyTest {

    private val hourMs = 60L * 60L * 1_000L
    private val delay24hMs = 24L * hourMs

    private fun record(
        id: Long = 1L,
        changeType: ChangeType = ChangeType.UNINSTALL_REQUEST,
        targetId: String = "uninstall_protection",
        requestedAtUptimeMs: Long? = 10_000L,
        requiredDelayMs: Long? = delay24hMs,
        status: PendingStatus = PendingStatus.PENDING
    ) = DelayRequestRecord(
        id = id,
        changeType = changeType,
        targetId = targetId,
        targetName = targetId,
        requestedAtUptimeMs = requestedAtUptimeMs,
        requiredDelayMs = requiredDelayMs,
        status = status
    )

    /** Simulated monotonic uptime ledger surviving reboot (ignores wall-clock jumps). */
    private class FakeUptimeLedger(initialTotalMs: Long = 0L) {
        var persistedTotalMs: Long = initialTotalMs
            private set
        private var bootElapsedMs: Long = 0L

        fun advanceAwake(ms: Long) {
            bootElapsedMs += ms
        }

        fun reboot(creditStepMs: Long = 60_000L) {
            persistedTotalMs += bootElapsedMs + creditStepMs
            bootElapsedMs = 0L
        }

        fun currentUptimeMs(): Long = persistedTotalMs + bootElapsedMs
    }

    @Test
    fun `evaluate table covers no request, pending, and matured`() {
        data class Case(
            val name: String,
            val rec: DelayRequestRecord?,
            val uptime: Long?,
            val expectedType: String,
            val expectedHhMm: String? = null
        )

        val cases = listOf(
            Case("null record -> NoRequest", null, 100_000L, "NoRequest"),
            Case("applied record -> NoRequest", record(status = PendingStatus.APPLIED), 10_000L + delay24hMs, "NoRequest"),
            Case("cancelled record -> NoRequest", record(status = PendingStatus.CANCELLED), 10_000L + delay24hMs, "NoRequest"),
            Case("0 elapsed -> Pending 24:00", record(), 10_000L, "Pending", "24:00"),
            Case("1h elapsed -> Pending 23:00", record(), 10_000L + hourMs, "Pending", "23:00"),
            Case("23h59m elapsed -> Pending 00:01", record(), 10_000L + delay24hMs - 60_000L, "Pending", "00:01"),
            Case("24h elapsed exact -> Matured", record(), 10_000L + delay24hMs, "Matured"),
            Case("25h elapsed -> Matured", record(), 10_000L + delay24hMs + hourMs, "Matured")
        )

        for (c in cases) {
            val status = DelayChallengePolicy.evaluate(c.rec, c.uptime)
            when (c.expectedType) {
                "NoRequest" -> assertTrue(c.name, status is DelayStatus.NoRequest)
                "Pending" -> {
                    assertTrue(c.name, status is DelayStatus.Pending)
                    assertEquals(c.name, c.expectedHhMm, (status as DelayStatus.Pending).formattedHhMm)
                }
                "Matured" -> assertTrue(c.name, status is DelayStatus.Matured)
            }
        }
    }

    @Test
    fun `wall clock plus 30h with ledger plus 1h is NOT matured`() {
        val ledger = FakeUptimeLedger(initialTotalMs = 5_000L)
        val req = record(requestedAtUptimeMs = ledger.currentUptimeMs(), requiredDelayMs = delay24hMs)
        // Wall clock jumped +30h (not passed to policy), while device uptime only advanced +1h
        ledger.advanceAwake(hourMs)
        val status = DelayChallengePolicy.evaluate(req, ledger.currentUptimeMs())
        assertTrue(status is DelayStatus.Pending)
        assertEquals("23:00", (status as DelayStatus.Pending).formattedHhMm)
    }

    @Test
    fun `wall clock rolled backward does not lengthen delay when ledger reaches 24h`() {
        val ledger = FakeUptimeLedger(initialTotalMs = 5_000L)
        val req = record(requestedAtUptimeMs = ledger.currentUptimeMs(), requiredDelayMs = delay24hMs)
        // Even if wall clock were rolled back -48h, ledger accrued 24h -> matured
        ledger.advanceAwake(delay24hMs)
        val status = DelayChallengePolicy.evaluate(req, ledger.currentUptimeMs())
        assertTrue(status is DelayStatus.Matured)
    }

    @Test
    fun `persisted ledger survives simulated reboot without resetting timer`() {
        val ledger = FakeUptimeLedger(initialTotalMs = 50_000L)
        val req = record(requestedAtUptimeMs = ledger.currentUptimeMs(), requiredDelayMs = delay24hMs)

        ledger.advanceAwake(10L * hourMs)
        ledger.reboot(creditStepMs = 60_000L) // +10h01m accrued, survived reboot
        val midStatus = DelayChallengePolicy.evaluate(req, ledger.currentUptimeMs())
        assertTrue(midStatus is DelayStatus.Pending)
        assertEquals("13:59", (midStatus as DelayStatus.Pending).formattedHhMm)

        ledger.advanceAwake(14L * hourMs)
        val endStatus = DelayChallengePolicy.evaluate(req, ledger.currentUptimeMs())
        assertTrue(endStatus is DelayStatus.Matured)
    }

    @Test
    fun `duplicate request returns existing record and never resets timer`() {
        val first = record(id = 1L, requestedAtUptimeMs = 10_000L)
        val duplicateCandidate = record(id = 2L, requestedAtUptimeMs = 999_999L)
        val result = DelayChallengePolicy.submitOrReuse(listOf(first), duplicateCandidate)
        assertTrue(result is DelaySubmitResult.Existing)
        val kept = (result as DelaySubmitResult.Existing).request
        assertEquals(1L, kept.id)
        assertEquals(10_000L, kept.requestedAtUptimeMs)
    }

    @Test
    fun `two targets are independent and cancel clears only target`() {
        val appA = record(id = 1L, changeType = ChangeType.UNBLOCK_APP, targetId = "com.example.a", requestedAtUptimeMs = 1_000L)
        val appB = record(id = 2L, changeType = ChangeType.UNBLOCK_APP, targetId = "com.example.b", requestedAtUptimeMs = 5_000L)

        val submitB = DelayChallengePolicy.submitOrReuse(listOf(appA), appB)
        assertTrue(submitB is DelaySubmitResult.Created)

        val queue = listOf(appA, appB)
        val afterCancelA = DelayChallengePolicy.cancel(queue, id = 1L)
        assertEquals(1, afterCancelA.size)
        assertNull(DelayChallengePolicy.findMatchingPending(afterCancelA, ChangeType.UNBLOCK_APP, "com.example.a"))
        assertEquals(2L, DelayChallengePolicy.findMatchingPending(afterCancelA, ChangeType.UNBLOCK_APP, "com.example.b")?.id)
    }

    @Test
    fun `corrupt or missing ledger data is always treated as NOT matured`() {
        val corruptCases = listOf(
            record(requestedAtUptimeMs = null) to 100_000L,
            record(requestedAtUptimeMs = -5L) to 100_000L,
            record(requiredDelayMs = null) to 100_000L + delay24hMs,
            record(requiredDelayMs = 0L) to 100_000L + delay24hMs,
            record(requiredDelayMs = -100L) to 100_000L + delay24hMs,
            record(requestedAtUptimeMs = 500_000L) to 100_000L, // uptime < requestedAt
            record() to null,
            record() to -1L
        )
        for ((rec, uptime) in corruptCases) {
            val status = DelayChallengePolicy.evaluate(rec, uptime)
            assertFalse("Corrupt data must never mature: $rec @ $uptime", status is DelayStatus.Matured)
            assertTrue(status is DelayStatus.Pending)
        }
    }

    @Test
    fun `double apply applies exactly once`() {
        val req = record(id = 42L, requestedAtUptimeMs = 1_000L, requiredDelayMs = 120_000L)
        var liveStatus = PendingStatus.PENDING
        var applyCount = 0

        val markApplied: (Long) -> Boolean = { id ->
            if (id == req.id && liveStatus == PendingStatus.PENDING) {
                liveStatus = PendingStatus.APPLIED
                true
            } else {
                false
            }
        }

        val firstAttempt = DelayChallengePolicy.claimMaturedForApply(req, 121_000L) { id ->
            val claimed = markApplied(id)
            if (claimed) applyCount++
            claimed
        }
        val secondAttempt = DelayChallengePolicy.claimMaturedForApply(req, 125_000L) { id ->
            val claimed = markApplied(id)
            if (claimed) applyCount++
            claimed
        }

        assertTrue(firstAttempt)
        assertFalse(secondAttempt)
        assertEquals(1, applyCount)
    }

    @Test
    fun `requiredDelayMs defaults to 24h and honors positive override`() {
        assertEquals(delay24hMs, DelayChallengePolicy.requiredDelayMs(24, null))
        assertEquals(hourMs, DelayChallengePolicy.requiredDelayMs(0, null))
        assertEquals(120_000L, DelayChallengePolicy.requiredDelayMs(24, 120_000L))
    }

    @Test
    fun `resolveEffectiveChallengeType coerces any pending delay key to DELAY`() {
        val pendingKeys = setOf(
            DelayChallengePolicy.pendingKey(ChangeType.CHANGE_CHALLENGE_TYPE, "remove_challenge"),
            DelayChallengePolicy.pendingKey(ChangeType.UNINSTALL_REQUEST, "uninstall_protection"),
            DelayChallengePolicy.pendingKey(ChangeType.UNBLOCK_APP, "com.example.app"),
            DelayChallengePolicy.pendingKey(ChangeType.DELETE_KEYWORD, "42"),
            DelayChallengePolicy.pendingKey(ChangeType.DISABLE_LIMIT, "com.example.limited"),
            DelayChallengePolicy.pendingKey(ChangeType.DISABLE_SCHEDULE, "9")
        )

        val cases = listOf(
            ActiveChallengeState(ChangeType.CHANGE_CHALLENGE_TYPE, "remove_challenge", "Challenge", "REMOVE_CHALLENGE", "remove"),
            ActiveChallengeState(ChangeType.UNINSTALL_REQUEST, "uninstall_protection", "Protection", "false", "turn off"),
            ActiveChallengeState(ChangeType.UNBLOCK_APP, "com.example.app", "Example", null, "unblock"),
            ActiveChallengeState(ChangeType.DELETE_KEYWORD, "42", "site.com", null, "delete"),
            ActiveChallengeState(ChangeType.DISABLE_LIMIT, "com.example.limited", "Limited", null, "remove"),
            ActiveChallengeState(ChangeType.DISABLE_SCHEDULE, "9", "Evening", null, "disable")
        )
        for (active in cases) {
            assertEquals(
                "Expected DELAY for ${active.changeType}:${active.targetId}",
                ChallengeType.DELAY,
                DelayChallengePolicy.resolveEffectiveChallengeType(ChallengeType.TYPING, active, pendingKeys)
            )
        }

        val unrelated = ActiveChallengeState(ChangeType.UNBLOCK_APP, "com.other.app", "Other", null, "unblock")
        assertEquals(
            ChallengeType.TYPING,
            DelayChallengePolicy.resolveEffectiveChallengeType(ChallengeType.TYPING, unrelated, pendingKeys)
        )
        assertEquals(
            ChallengeType.PARTNER,
            DelayChallengePolicy.resolveEffectiveChallengeType(ChallengeType.PARTNER, null, pendingKeys)
        )
    }

    @Test
    fun `pendingTargetTypes extracts active delay requests and ignores untracked or non-pending`() {
        val records = listOf(
            record(id = 1L, changeType = ChangeType.DISABLE_LIMIT, targetId = "com.a", requestedAtUptimeMs = 1_000L, requiredDelayMs = delay24hMs),
            record(id = 2L, changeType = ChangeType.LOWER_LIMIT, targetId = "com.b", requestedAtUptimeMs = 2_000L, requiredDelayMs = delay24hMs),
            record(id = 3L, changeType = ChangeType.DISABLE_LIMIT, targetId = "com.legacy", requestedAtUptimeMs = null, requiredDelayMs = null),
            record(id = 4L, changeType = ChangeType.DELETE_SCHEDULE, targetId = "7", requestedAtUptimeMs = 3_000L, requiredDelayMs = delay24hMs, status = PendingStatus.APPLIED),
            record(id = 5L, changeType = ChangeType.DISABLE_SCHEDULE, targetId = "8", requestedAtUptimeMs = 4_000L, requiredDelayMs = delay24hMs)
        )

        val limitsMap = DelayChallengePolicy.pendingTargetTypes(records, ChangeType.DISABLE_LIMIT, ChangeType.LOWER_LIMIT)
        assertEquals(mapOf("com.a" to ChangeType.DISABLE_LIMIT, "com.b" to ChangeType.LOWER_LIMIT), limitsMap)

        val schedMap = DelayChallengePolicy.pendingTargetTypes(records, ChangeType.DISABLE_SCHEDULE, ChangeType.DELETE_SCHEDULE)
        assertEquals(mapOf("8" to ChangeType.DISABLE_SCHEDULE), schedMap)
    }
}
