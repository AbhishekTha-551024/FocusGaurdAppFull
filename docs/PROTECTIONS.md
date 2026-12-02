# Protections: must never regress

Read this before changing accessibility handling, guards, overlays, Deep Focus, or launcher/Settings handlers.

## Protected behaviors
| Area | What must keep working |
|---|---|
| Uninstall protection | Launcher long-press popup and drag (`LauncherEventHandler`, `LauncherTargetResolver`, `LauncherPopupDetector`), App Info, force stop / clear data, uninstall dialogs |
| Device admin | Deactivation guard (`FocusGuardDeviceAdminReceiver`, `ShouldBlockDeviceAdminDeactivationUseCase`; no `lockNow`) |
| Accessibility | Disable guard on the detail page and toggle (`ShouldBlockAccessibilityDetailAccessUseCase`, `AccessibilityDisablePolicy`) |
| Content | Reels/Shorts blocking (`ReelBlocker`); browser guard (unsupported browsers, incognito, `ShouldBlockBrowserUseCase`); keyword/adult screening (`KeywordBlocker`, `EvaluateAdultContentUseCase`) |
| Limits | App block, daily time limits (`TimeLimitEvaluator`), schedules (`ScheduleEvaluator`) |
| Deep Focus | Lockdown kiosk (`SessionLockActivity`, `SessionBlockManager`, `FocusSessionService`, `DeepFocusStateMachine`), allowed-apps whitelist (must NOT send `HOME`) |
| Windows | Split-screen / floating / multi-window inspection (`MultiWindowGuard`) |
| Time | Clock-tamper & date-time settings protection (`TimeTamperGuard`, `ShouldBlockDateTimeSettingsUseCase`, `SystemClock.elapsedRealtime()`) |

## Timing-sensitive & locked invariants
- Launcher hold detection keeps bounded re-checks (`120 / 280 / 500 ms`) and multi-window scan.
- **Navigation order:** Eligible app block & confirmed FocusGuard launcher target -> `BACK -> overlay -> HOME`. Settings/installer tamper -> `BACK -> HOME -> delayed-overlay`. Deep Focus -> NO `HOME`.
- **First check:** Skip `com.focusguard.app`. Never run Room/DataStore queries on the accessibility thread.
- NEVER drop events a feature needs just to save CPU.

## Runtime shape (verified in `app/src/main/java/com/focusguard/app/`)
`service/FocusGuardAccessibilityService` -> `AccessibilityEventRouter` -> guard pipelines (`ActiveOverlayGuard`, `LauncherEventHandler`, `SettingsEventHandler`, `KeyEventHandler`, `TargetAppPipeline`, `TimeLimitEvaluator`, `ScheduleEvaluator`, `ReelBlocker`, `KeywordBlocker`, `EvaluateAdultContentUseCase`, `MultiWindowGuard`, `TimeTamperGuard`, `AntiClonerEngine`) -> `BlockTrigger` -> `overlay/manager/BlockOverlayManager` (`TYPE_ACCESSIBILITY_OVERLAY`, driven by `domain/model/BlockReason`).
Other parts: Deep Focus (`feature/session/ui/SessionLockActivity`, `SessionBlockManager`, `service/FocusSessionService`), `tracker/BrowserUrlTracker`, `UsageStatsReader`, `worker/` (`AccessibilityHealthWorker`, `BatteryHealthWorker`, `PendingChangeApplyWorker`), `receiver/` (`FocusGuardDeviceAdminReceiver`, `BootReceiver`, `NewAppInstallReceiver`, `PackageRemovedReceiver`), `sync/CloudSyncEngine`.

## Gate thresholds
- `scripts\protection_audit.ps1`: `H >= 95%`, `N = 0` false blocks, `A` passes, `D` shows no `lockNow`.
- `scripts\feature_audit.ps1`: all green.
- Timing tests: 5 runs (smoke); if a set fails, repeat only that set 5 more times for flakiness. Use `-Full` only when asked.

## Decisions already made
- Standard protection level: no Device Owner provisioning flow, no ADB setup required for end users.
- No Recovery Mode, no BootCover, no `lockNow()`.
- **Local VPN/DNS layer is REMOVED:** `AdultContentVpnService` / `VpnService` is not present in `service/` or `AndroidManifest.xml`; adult-content screening runs in-process via `EvaluateAdultContentUseCase`, `AdultDomainRegistry`, `BrowserUrlTracker`, and `SearchNormalizer`.

## Known OS limits (do not promise otherwise)
Safe Mode, factory reset, ADB, another device, DoH inside apps, OEM background kill.
