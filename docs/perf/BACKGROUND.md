# Background work audit

The Vivo baseline attributed 5.91 seconds of CPU to the process over five minutes. Individual costs below describe operations from source. Per-mechanism CPU and wakeup counts require device measurements.

| Mechanism | Interval | Purpose and cost | Decision |
|---|---|---|---|
| ChallengeRepositoryImpl | 5 s after unlock | Reconciles pending changes, up to 60 reconciliation calls in a five-minute idle sample | Profile alongside the one-time apply worker before replacing polling |
| PendingChangeApplyWorker | Scheduled deadline | Applies an authorized delayed change through WorkManager | Keep deadline delivery and recovery |
| UsagePollingWorker | 15 min | Audits usage totals through the OS | Keep pending measured cost |
| BatteryHealthWorker | 15 min, 5 min flex | Checks device health through WorkManager | Keep |
| BrowserHeartbeatTracker | 500 ms on Reels/Shorts, 1 s on browsers | Reads the active UI on relevant packages | Keep for surfaces without a reliable transition event |
| ForegroundSessionTracker | Adaptive, 1 s call recheck | Evaluates elapsed use and call exceptions | Keep deadline and foreground transitions |
| FocusSessionService | Adaptive to remaining session time | Updates the foreground notification and checks expiry | Keep |
| DeviceAdminManager | 30 s | Refreshes device-admin state | Keep pending call-site measurements |
| OverlayHoldWatcher | 500 ms while held | Inspects foreground windows to release the shield | Keep multi-window coverage |
| Launcher rechecks and overlay retries | Bounded after an attempt | Reinspect popup and verify attachment | Keep |
| AccessibilityStateObserver | 1.2 s delayed recheck | Confirms service state following a change | Keep |
| CeStorageGate, preference hydration, schedule cache and commitment restore | 500 ms while storage is locked, otherwise per retry policy | Wait for storage and recover cached state | Keep |
| App blocker daily count | Room invalidation until midnight, then 1.5 s restart delay | Refreshes observed daily total | Keep |
| Standard, mindful and session overlay timers | 0.5–1 s while composed, plus transition delays | Display countdown and dismissal state | Keep |
| Session HUD, typing challenge, support dialog, protection card | Second or minute boundary while composed | Refresh visible time values | Keep |
| PartnershipRepository | Auth changes and two Firestore snapshot streams | Tracks owner and partner query results, including new invitations | Keep discovery and listener cleanup |
| TimeLimitClock and preference mirrors | At ledger updates and preference changes | Persist tamper evidence and cached protection state | Keep durability |
| Startup sweep, onboarding deadline, audio restoration, mindful timeout and overlay mounting | One-shot or bounded retry | Delayed UI, protection, or recovery actions | Keep |

The source search found no direct AlarmManager scheduling in the app package. WorkManager's underlying OS scheduling is accounted for separately from app-owned timers.
