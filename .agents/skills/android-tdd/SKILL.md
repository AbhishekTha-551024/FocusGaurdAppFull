---
name: android-tdd
description: Writes and runs JVM unit tests for FocusGuard pure Kotlin policies, use cases, ViewModels, and time-sensitive logic using injected Clock and Flow testing. Use whenever creating or modifying domain policies, use cases, time limits, schedules, or ViewModels.
---

# Android TDD (FocusGuard)

Follow `AGENTS.md` and `docs/PROTECTIONS.md` for every test.

## Rules
1. **Pure Domain First:** Domain policies and use cases must be pure Kotlin (no Android framework classes, no `System.currentTimeMillis()`, no `Log`).
2. **Injected Clock:** Always pass a fake/test `Clock` into time-dependent policies (time limits, schedules, uptime ledger, launcher-hold timers) and advance time deterministically in tests.
3. **Never Test Privacy Violating Inputs Literally:** For keyword/adult/URL screening tests, use synthetic/harmless test tokens (never real sensitive URLs or personal data).
4. **No Flaky Sleeps:** Use `kotlinx.coroutines.test.runTest` and `advanceTimeBy` instead of `Thread.sleep`.

## Workflow
1. Write or update the failing JVM test first for the new behavior or regression bug.
2. Run the scoped test class:
   `./gradlew testDebugUnitTest --tests "<package>.<TestClassName>" --no-daemon`
3. Implement the minimal domain/use-case change to make the test pass.
4. Cover edge cases:
   - Boundary times (0 ms, exact limit, midnight rollover, clock jump/tamper).
   - Null/empty inputs and rapid repeated events.
   - Emergency numbers (`112`/`100`) and authorized exit paths never blocked.
5. Re-run the scoped test and report exact pass/fail counts.
