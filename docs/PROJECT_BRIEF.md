# FocusGuard Project Brief

## 1. BUILD
- **Toolchain**: Kotlin `2.0.21`, AGP `8.5.2`, Gradle `9.7.1`, KSP `2.0.21-1.0.28`, `compileSdk 35`, `minSdk 26`, `targetSdk 35`, JVM `17`.
- **Modules**: Single Android Gradle module `:app` (`FocusGuard`), plus standalone `admin-panel/` (Vite `8.2.2` + React `19.2.8` + Firebase `12.18.0`, outside Gradle).
- **Key Dependencies** (`gradle/libs.versions.toml`): Compose BOM `2024.09.03` (`ui`, `ui-graphics`, `ui-tooling-preview`, `material3`, debug `ui-tooling`), Hilt `2.52`, Room `2.6.1` (`runtime`, `ktx`, `compiler`), DataStore `1.1.1` (`datastore-preferences`), WorkManager `2.9.1`, Firebase BOM `33.7.0` (`firebase-auth`, `firebase-firestore`), Google Services `4.4.2`, Coroutines `1.9.0`, Lifecycle `2.8.6`, Activity Compose `1.9.2`, Core KTX `1.13.1`, AppCompat `1.7.0`, SplashScreen `1.0.1`, SavedState `1.2.1`, Credentials `1.3.0`, GoogleID `1.1.1`, JUnit `4.13.2`.
- **Build Types / Flavors**: `debug` (`isDebuggable=true`, debug keystore), `release` (`isMinifyEnabled=true`, `isShrinkResources=true`, `proguard-android-optimize.txt` + `proguard-rules.pro` stripping `Log.v/d/i`); no product flavors.
- **Secrets / Config Presence**: `app/google-services.json` present; `local.properties` present; `app/debug.keystore` present; `support.master.secret` required at build time (`-Psupport.master.secret`, `FOCUSGUARD_SUPPORT_SECRET`, or `local.properties`).
- **Commands**:
  - Build: `.\gradlew.bat assembleDebug "-Psupport.master.secret=dev_placeholder"`
  - Unit tests: `.\gradlew.bat testDebugUnitTest "-Psupport.master.secret=dev_placeholder" --no-daemon`
  - Lint: `.\gradlew.bat lintDebug "-Psupport.master.secret=dev_placeholder" --no-daemon`

## 2. STRUCTURE
Single-module Android `:app` (518 `.kt` main files, 2 debug `.kt`, 97 unit test `.kt`) + standalone `admin-panel/`.
3-level packages under `app/src/main/java/com/focusguard/app/` (83 nodes, 518 files):
- `(root)` (1): `FocusGuardApplication` process init, direct-boot gate, worker scheduling
- `blockers` (13): In-process engines (`ReelBlocker`, `KeywordBlocker`, `AdultContentShield`, `AntiClonerEngine`, `MultiWindowGuard`, `SessionBlockManager`, `TimeTamperGuard`)
- `capability` (4): Runtime permission-to-capability checkers and JIT state resolvers
- `commitment` (2): Reinstall-persistent timed lock restore and mirror (`CommitmentRestoreEngine`)
- `core.common.constants` (3): Centralized timings, OEM package constants, notification IDs
- `core.common.privacy` (1): One-way email/device log redaction (`LogPrivacy`)
- `core.common.result` (1): Typed `AppResult` / `AppError` wrappers
- `core.common.validator` (1): Input sanitization and validation (`InputValidator`)
- `core.database` (3): `FocusGuardDatabase`, type converters, Room migrations 1->8
- `core.database.dao` (8): Room DAOs for blocklists, limits, schedules, events, partnerships
- `core.database.entity` (8): Room `@Entity` tables
- `core.datastore` (10): `FocusGuardPreferences` facade, split DataStore wrappers, DE cache, `UptimeLedger`
- `core.designsystem.components` (10): Shared UI components and `FocusDial` (`components/dial/`)
- `core.designsystem.feedback` (3): Haptics and sound tactile feedback engines
- `core.designsystem.icons` (1): Vector/drawable icon registry (`FgIcons`)
- `core.designsystem.motion` (1): Animation duration and reduced-motion tokens
- `core.designsystem.theme` (5): Color, typography, spacing tokens, theme, page background
- `core.di` (4): Hilt bindings for dispatchers, engine, feedback, rules
- `core.engine` (5): `BlockDecisionEngine`, `DefaultBlockDecisionEngine`, `RulesSnapshotHolder/Synchronizer`
- `core.engine.rules` (4): Priority-ordered `BlockerRule` implementations
- `core.model` (14): Shared app/auth/challenge/pending-change/rules snapshot models
- `core.startup` (2): `CeStorageGate` and `ProtectionStartupReadiness`
- `data.commitment` (1): Firestore `device_locks` commitment repository
- `data.identity` (1): `ANDROID_ID` device identity repository
- `data.repository` (7): `FocusGuardRepository` facade, `MindfulRepository`, `PartnershipRepository`, permission/app repos
- `di` (5): Hilt modules for DB, Firebase, commitment, protection, receivers
- `domain.dial` (2): Pure dial detent and feedback throttle policies
- `domain.model` (12): Pure `BlockReason`, `DeepFocusStateMachine`, `DomainSuffixTrie`, search/theme models
- `domain.policy` (15): Pure Kotlin guard, challenge, restore, and tamper policies
- `domain.presenter` (5): Maps `BlockReason` into UI-ready `BlockOverlayModel`
- `domain.repository` (4): Pure domain repository interfaces
- `domain.usecase` (10): Guard/content/uninstall/permission use cases
- `feature.appblocker.{data,domain,ui}` (2, 4, 9): App blocklist + auto-block newly installed apps
- `feature.auth.{data,domain,ui}` (2, 4, 9): Google Credential Manager + Firebase Auth login/account
- `feature.home.{data,domain,ui}` (2, 4, 10): Dashboard status, quick toggles, partner/dialog containers
- `feature.keywordblocker.{data,domain,ui}` (3, 6, 7): Blocked keywords and websites management
- `feature.mindful.{data,domain,ui}` (2, 6, 7): Mindful pause apps and allowance configuration
- `feature.schedules.{data,domain,ui}` (2, 8, 12): Time-window schedules and app exclusions
- `feature.session.{data,domain,ui}` (2, 4, 14): Deep Focus session setup, suitcase, `SessionLockActivity`
- `feature.settings.application` (1): `SettingsOverlayUseCase`
- `feature.settings.{data,domain,ui}` (5, 5, 35): Protection, feed, challenge, overlay, support-code repos/usecases/subpages
- `feature.timelimits.{data,domain,ui}` (2, 6, 12): Daily per-app usage limits
- `observer` (1): `AccessibilityStateObserver` monitoring `ENABLED_ACCESSIBILITY_SERVICES`
- `overlay.{deepfocus,manager,mindful,standard,wallpaper}` (3, 7, 4, 3, 2): `BlockOverlayManager` (`TYPE_ACCESSIBILITY_OVERLAY`), Compose overlay views, hold watcher, wallpaper stager
- `receiver` (3): `BootReceiver`, `FocusGuardDeviceAdminReceiver`, `NewAppInstallReceiver`
- `security` (3): Offline HMAC `SupportCodeEngine`, `AuthConfig`, `PresetIntent`
- `service` (3): `FocusGuardAccessibilityService`, `FocusSessionService`, `GuardTimestamps`
- `service.handlers` (37): Router pipelines, launcher/settings/installer/target handlers, tamper response
- `service.runtime` (7): `AccessibilityEventRouter`, lifecycle, sweep, multi-window helper, tamper delegate
- `service.utils` (19): `PackageClassifier`, `DeviceAdminManager`, `GlobalActionGate`, OEM/screen matchers, `DebugTraceLog`
- `sync` (10): `CloudSyncEngine`, `CloudSyncCoordinator`, per-domain Firestore sync adapters
- `tracker` (8): `BrowserUrlTracker`, omnibox/YouTube/chat/incognito extractors, `BrowserHeartbeatTracker`
- `ui.{block,capability,challenge,commitment,components,limits,navigation,onboarding,protection,theme}` (1,1,8,1,14,1,3,2,8,1): Top-level shell, `OnboardingActivity`, pager, challenges, OEM guidance, theme shim
- `usage` (4): `UsageStatsReader`, `TimeLimitEvaluator`, `TimeLimitClock`, `ScheduleEvaluator`
- `utils` (9): `OemCompatibility`, `SafeNodeUtils`, `LauncherDetector`, `AudioManagerHelper`, lifecycle helpers
- `worker` (4): `BatteryHealthWorker/Scheduler`, `PendingChangeApplyWorker`, `UsagePollingWorker`

15 largest `.kt` files (`app/src/main/java/com/focusguard/app/`):
1. `utils/OemCompatibility.kt` (558) | 2. `blockers/AntiClonerEngine.kt` (318) | 3. `data/repository/FocusGuardRepository.kt` (316) | 4. `feature/home/ui/components/HomeDialogsContainer.kt` (307) | 5. `feature/appblocker/data/repository/AppBlockerRepositoryImpl.kt` (300) | 6. `overlay/manager/BlockOverlayManager.kt` (299) | 7. `ui/onboarding/OnboardingActivity.kt` (299) | 8. `ui/navigation/MainContentPager.kt` (297) | 9. `service/handlers/LauncherPopupNodeMatcher.kt` (296) | 10. `utils/SafeNodeUtils.kt` (295) | 11. `service/runtime/AccessibilityEventRouter.kt` (295) | 12. `blockers/MultiWindowGuard.kt` (295) | 13. `service/handlers/LauncherEventHandler.kt` (294) | 14. `core/datastore/OnboardingPreferences.kt` (294) | 15. `overlay/mindful/MindfulIntentSelectionView.kt` (294)

## 3. ARCHITECTURE
- **Layers**: `ui` / `feature/*/ui` -> `domain/` + `feature/*/domain` -> `data/` + `feature/*/data` + `core/database` + `core/datastore`. ViewModels no longer inject DAOs directly; however, 5 `domain/` files still import `android.*` and several UI/State files still import Room `@Entity` types.
- **DI (18 Hilt `@Module`s)**: `core/di/{Coroutines,Engine,Feedback,Rules}Module`, `di/{CommitmentData,Database,Firebase,ProtectionData,Receiver}Module`, 8 `feature/*/data/di/*DataModule`s, `ui/challenge/TypingChallengeDependencies`.
- **State Storage**: Room (`focusguard.db`) stores rules, limits, schedules, mindful apps, partnerships, pending changes, security logs; DataStore (`focusguard_prefs`) stores preferences/auth/session/timed-lock config; SharedPreferences stores hot-path mirrors and ledgers (`focusguard_sync_cache`, `focusguard_de_cache` DE mirror + `UptimeLedger`, `focusguard_time_limit_ledger`, `focusguard_support_ledger`, `focusguard_typing_attempts`).
- **Navigation**: Single-activity state-driven Compose in `OnboardingActivity` (gate -> splash -> login/OEM/DeepFocus -> `MainShellContent` with 4-tab `HorizontalPager` + `AnimatedContent` for `SettingsSubPage`) plus `SessionLockActivity` for Deep Focus kiosk (no Navigation Compose).
- **Theme / Design System**: `core/designsystem/` (`theme/`, `motion/`, `icons/`, `feedback/`, `components/`), plus forwarding shim `ui/theme/Theme.kt`.

## 4. PROTECTION PIPELINE
- **Accessibility Config** (`res/xml/accessibility_service_config.xml` + `AccessibilityServiceLifecycle`): events `typeWindowStateChanged|typeWindowContentChanged|typeViewClicked|typeViewLongClicked|typeViewTextChanged|typeWindowsChanged`; feedback `feedbackGeneric`; flags `flagRetrieveInteractiveWindows|flagReportViewIds`; `canRetrieveWindowContent=true`, `canPerformGestures=true`; `notificationTimeout=70ms`.
- **Pipeline**:
  1. `service/FocusGuardAccessibilityService.kt`: receives OS accessibility/key events, delegates to `ServiceRuntime`, caps global actions via `GlobalActionGate`.
  2. `service/runtime/AccessibilityEventRouter.kt`: handles `TYPE_WINDOWS_CHANGED` (Deep Focus shade collapse, held-shield release, `MultiWindowGuard`), excludes self/IMEs, routes to guards.
  3. `service/handlers/ActiveOverlayGuard.kt`: while overlay is shown, releases held shield on foreground exit or blocks Settings/cloners/installer/launcher popup.
  4. `service/handlers/SystemGuardPipeline.kt`: applies dismiss cooldown, Deep Focus shade/recents collapse, transient system filter, `OemScanDetector`, and `AntiClonerEngine` package check.
  5. `service/handlers/WindowGuardPipeline.kt`: runs `MultiWindowGuard` and Deep Focus `SessionBlockManager` kiosk enforcement (no `HOME`).
  6. `service/handlers/LauncherEventHandler.kt` (+ `LauncherTargetResolver`, `LauncherPopupDetector`, `LauncherAttemptCoordinator`): classifies `FOCUSGUARD/OTHER/UNKNOWN`; blocks FocusGuard popup/drag/hide-apps.
  7. `service/handlers/PackageInstallerHandler.kt`: blocks FocusGuard uninstall dialogs via `ShouldBlockUninstallAttemptUseCase`.
  8. `service/handlers/SettingsEventHandler.kt` (+ `BatteryRestrictionGuardHandler`, `DateTimeSettingsGuardHandler`, `SettingsFeatureGuardHandler`): blocks FocusGuard A11y detail/toggle, Device Admin deactivation, App Info destructive clicks, battery restrict, date-time changes, hide-apps/dual-apps.
  9. `service/handlers/TargetAppPipeline.kt`: runs `HardBlockHandler` (`DefaultBlockDecisionEngine` + `ScheduleEvaluator` + fast caches), `MindfulPauseHandler`, `AutoBlockHandler`, `BrowserGuardHandler`, `ClonedAppScanHandler`, `ReelDetectionHandler`, `KeywordDetectionHandler` (`ContentViolationEvaluator`), `ScheduleLimitHandler`, `HeartbeatCoordinator`.
  10. `service/handlers/KeyEventHandler.kt`: blocks hardware nav/volume escape during active overlay/alert/Deep Focus (exempts calls).
  11. `service/handlers/BlockTrigger.kt` & `TamperResponseHandler.kt`: executes `BACK -> overlay -> HOME` (blocks/launcher) or `BACK -> HOME -> delayed-overlay` (tamper, subject to `TamperResponsePolicy`).
  12. `overlay/manager/BlockOverlayManager.kt`: maps `BlockReason` via `BlockReasonPresenter` and mounts `ComposeView` with `TYPE_ACCESSIBILITY_OVERLAY`.
- **`BlockReason` Types** (`domain/model/BlockReason.kt`): `UninstallProtection` (`LauncherLongPressPopup`, `LauncherDragUninstall`, `AppInfoScreen`, `UninstallDialog`, `SettingsForceStopOrClearData`), `DeviceAdminDeactivation`, `AccessibilityDisableAttempt`, `SettingsTamper` (`HideAppsBlocked`, `ClockTamperDetected`, `DateTimeSettingsBlocked`, `BatteryRestrictionBlocked`), `KeywordDetected`, `AdultSite`, `UnsupportedBrowser`, `IncognitoBlocked`, `ReelsOrShortsBlocked`, `HardBlockedApp`, `TimeLimitReached`, `ScheduleBlock`, `DeepFocusOrLockdown`, `MindfulPause`, `MindfulAllowanceEnded`, `AntiCloner`, `NewAppInstallBlock`, `OverlayPreview`.

## 5. FEATURES
| Feature | Main Classes | State Keys Used | Unit Tests |
|---|---|---|---|
| App block | `AppBlockerRepositoryImpl`, `HardBlockHandler`, `BlockedAppRule`, `AutoBlockHandler` | Room `blocked_apps`; `auto_block_new_apps`, `auto_block_enabled_timestamp`, `reviewed_packages` | yes |
| Time limits | `TimeLimitRepositoryImpl`, `TimeLimitEvaluator`, `TimeLimitClock`, `ScheduleLimitHandler` | Room `app_time_limits`; `focusguard_time_limit_ledger` (`ledger_day_key`, `ledger_max_wall_ms`, `ledger_usage_entries`) | yes |
| Schedules | `ScheduleRepositoryImpl`, `ScheduleEvaluator`, `ScheduleLimitHandler` | Room `focus_schedules` | yes |
| Deep Focus | `SessionBlockManager`, `SessionLockActivity`, `FocusSessionService`, `DeepFocusStateMachine` | `session_lock_active`, `session_*` ledger keys, `session_suitcase_packages`, `emergency_parachutes_count`, `last_parachute_regen_date`, `total_focus_*` | yes |
| Reels/Shorts | `ReelBlocker`, `ReelScreenMatcher`, `ReelDetectionHandler` | `shorts_reels_block_enabled`, `instagram_reels_block_enabled`, `facebook_reels_block_enabled`, `youtube_shorts_block_enabled` | yes |
| Browser guard | `BrowserUrlTracker`, `BrowserDiscoveryManager`, `BrowserGuardHandler`, `ShouldBlockBrowserUseCase` | `incognito_block_enabled`, `block_unsupported_browsers_enabled` | yes |
| Keyword/adult screening | `KeywordBlocker`, `AdultContentShield`, `AdultDomainRegistry`, `EvaluateAdultContentUseCase`, `ContentViolationEvaluator` | Room `blocked_keywords`; `adult_content_block_enabled`, `show_exact_matched_word` | yes |
| Uninstall protection | `LauncherEventHandler`, `SettingsEventHandler`, `PackageInstallerHandler`, `ProtectionRepositoryImpl`, `UptimeLedger`, `CommitmentRestoreEngine` | `uninstall_protection_enabled`, `uninstall_protection_expiry_timestamp`, `uninstall_protection_days`, DE mirror + `UptimeLedger` keys, `device_locks` | yes |
| Device admin guard | `FocusGuardDeviceAdminReceiver`, `DeviceAdminManager`, `SettingsEventHandler`, `ShouldBlockDeviceAdminDeactivationUseCase` | `uninstall_protection_enabled`, `adminActivationAllowedUntil`, `authorizedAdminTeardownUntil` | yes |
| Accessibility guard | `SettingsEventHandler`, `AccessibilityServiceScreenMatcher`, `AccessibilityStateObserver`, `ShouldBlockAccessibilityDetailAccessUseCase` | `onboarding_complete`, `uninstall_protection_enabled`, `oemScanSuppressUntilStatic` | yes |
| Date/time guard | `TimeTamperGuard`, `DateTimeSettingsGuardHandler`, `ShouldBlockDateTimeSettingsUseCase`, `UptimeLedger` | `TimeTamperGuard` atomics, `Settings.Global.AUTO_TIME`, `UptimeLedger` DE keys | yes |
| Boot/reboot protection | `BootReceiver`, `DirectBootStorage`, `AccessibilityServiceLifecycle`, `CeStorageGate` | `focusguard_de_cache` (`uninstall_protection_*`, `session_*`, `UptimeLedger`) | yes |
| Accountability partner | `PartnershipRepository`, `ChallengeRepositoryImpl`, `AccountabilitySync`, `PendingChangeApplyWorker` | Room `partnerships`, `pending_changes`; `challenge_type`, `commitment_sentence`, `time_delay_hours`, `is_challenge_active` | no |
| Cloud sync | `CloudSyncEngine`, `CloudSyncCoordinator`, `*Sync` adapters | `users/{uid}/*`, `device_locks/{deviceId}`, `SyncStatus` | yes |
| Auth | `AuthRepositoryImpl`, `AuthViewModel`, `AuthConfig` | `auth_user_id`, `auth_user_name`, `auth_user_email`, `auth_user_photo_url`, `auth_id_token`, `auth_is_logged_in`, `device_id` | no |

## 6. MANIFEST
- **Permissions**:
  - `PACKAGE_USAGE_STATS` (protected): Daily app time limits (`UsageStatsReader`, `UsagePollingWorker`).
  - `FOREGROUND_SERVICE` & `FOREGROUND_SERVICE_SPECIAL_USE`: Deep Focus countdown service (`FocusSessionService`).
  - `QUERY_ALL_PACKAGES`: App picker, browser discovery, cached app labels.
  - `RECEIVE_BOOT_COMPLETED`: Re-arm protection/workers/DPC policies (`BootReceiver`).
  - `POST_NOTIFICATIONS`: Deep Focus & battery-health alerts (`FocusSessionService`, `BatteryHealthWorker`).
  - `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`: Background survival check/prompt (`BatteryOptimizationHelper`).
  - `KILL_BACKGROUND_PROCESSES`: Dismiss/kill blocked apps & PiP (`BlockTrigger`, `ActiveOverlayGuard`, `ServiceWindowActions`).
  - `VIBRATE`: Tactile block confirmation (`ServiceWindowActions`, `AndroidHapticsEngine`).
  - `SYSTEM_ALERT_WINDOW`: OEM "Display over other apps" settings visibility & AppOps grant query.
  - `WRITE_SECURE_SETTINGS` (protected): Programmatic accessibility teardown (`AccessibilityServiceDisabler`) or optional Device Owner recovery.
  - `WAKE_LOCK`: Boot/WorkManager completion.
  - `INTERNET`: Firebase Auth & Firestore sync.
- **Components**:
  | Type | Class | Exported | Notable Attributes |
  |---|---|---|---|
  | `activity` | `.ui.onboarding.OnboardingActivity` | `true` | `MAIN/LAUNCHER`, `Theme.FocusGuard.Splash`, `adjustResize` |
  | `activity` | `.feature.session.ui.SessionLockActivity` | `false` | `singleTask`, `taskAffinity=.deepfocus`, `showWhenLocked`, `turnScreenOn`, `excludeFromRecents` |
  | `service` | `.service.FocusGuardAccessibilityService` | `true` | `BIND_ACCESSIBILITY_SERVICE`, `directBootAware="true"`, `@xml/accessibility_service_config` |
  | `service` | `.service.FocusSessionService` | `false` | `foregroundServiceType="specialUse"`, FGS subtype property |
  | `receiver` | `.receiver.FocusGuardDeviceAdminReceiver` | `true` | `BIND_DEVICE_ADMIN`, `@xml/device_admin_policies` |
  | `receiver` | `.receiver.NewAppInstallReceiver` | `true` | `PACKAGE_ADDED` (`package` scheme) |
  | `receiver` | `.receiver.BootReceiver` | `true` | `directBootAware="true"`, priority `999`, boot/unlock/replace/quickboot actions |
  | `activity` (debug) | `.debug.DesignGalleryActivity` | `true` | `app/src/debug/AndroidManifest.xml` |
- **`res/xml/` Configs**: `accessibility_service_config.xml`, `device_admin_policies.xml`.

## 7. BACKGROUND WORK
| Name | Trigger | Interval / Cadence | Purpose |
|---|---|---|---|
| `BatteryHealthWorker` | `BootReceiver` / `FocusGuardApplication` | 15m (5m flex) | Alerts if battery exemption revoked while protected |
| `UsagePollingWorker` | `FocusGuardApplication` | 15m | Audits `PACKAGE_USAGE_STATS` revocation when limits active |
| `PendingChangeApplyWorker` | Delay challenge scheduled | One-shot (`delayHours`) | Reconciles matured `pending_changes` |
| `FocusSessionService` | `START_SESSION` / `STOP_SESSION` | Adaptive (50ms–30s) | Foreground Deep Focus notification & session expiry |
| `BootReceiver` | Boot, unlock, package replace, quickboot | Event | Re-arms DPC policies, `BatteryHealthWorker`, reconciles pending changes |
| `NewAppInstallReceiver` | `PACKAGE_ADDED` (manifest + dynamic) | Event | Refreshes browsers; auto-blocks new installs if enabled |
| `FocusGuardDeviceAdminReceiver` | `DEVICE_ADMIN_*` actions | Event | Updates admin cache, applies DPC policies, logs disable |
| `ServiceReceiverManager` dynamic receivers | `onServiceConnected` | Event | Listens `TIME_CHANGED`/`TIMEZONE_CHANGED`, `ACTION_REFRESH_CACHES`, `USER_UNLOCKED` |
| `AccessibilityStateObserver` & `CapabilityManager` observer | `ENABLED_ACCESSIBILITY_SERVICES` URI | Event (+1.2s check) | Arms OEM scan suppression window, logs disable, refreshes UI state |
| `BrowserHeartbeatTracker` | Browser / Reels foreground | 500ms (Reels) / 1s (browsers) | Polls active UI for shorts, URLs, keywords, adult terms |
| `ForegroundSessionTracker` | Tracked app foreground | Adaptive (100ms–5s; 1s call) | Enforces real-time daily limits & schedule boundaries |
| `ChallengeRepositoryImpl` reconciliation loop | After `CeStorageGate` unlock | 5s loop | Polls and applies due `pending_changes` |
| `DeviceAdminManager` refresh loop | `onServiceConnected` | 30s loop | Refreshes `AtomicBoolean` Device Admin cache off-event-path |
| `OverlayHoldWatcher` | Held overlay mount | 500ms (1.5s grace, 2 misses) | Releases held shield when blocked app leaves foreground |
| `LauncherEventHandler` bounded recheck | Popup/drag/slot-miss | 120ms / 160ms / 220ms | Catches async launcher popup inflation |
| `ActiveWindowSweep` | `onServiceConnected` | 3s one-shot | Evaluates pre-existing foreground window (skips Settings) |
| **Alarms**: None (`AlarmManager` not used directly). | | | |

## 8. DATA
- **Room** (`focusguard.db`, **version 8**, migrations `MIGRATION_1_2`..`MIGRATION_7_8` present + tested):
  - Entities: `AppTimeLimitEntity`, `BlockedAppEntity`, `BlockedKeywordEntity`, `MindfulAppEntity`, `PartnershipEntity`, `PendingChangeEntity`, `ScheduleEntity`, `SecurityEvent`.
  - DAOs: `AppTimeLimitDao`, `BlockedAppDao`, `BlockedKeywordDao`, `MindfulDao`, `PartnershipDao`, `PendingChangeDao`, `ScheduleDao`, `SecurityEventDao`.
- **DataStore Key Groups** (`focusguard_prefs`): Onboarding/Auth (`onboarding_complete`, `oem_guidance_acknowledged`, `auth_*`, `device_id`, `support_*`), Protection/Challenge (`uninstall_protection_*`, `challenge_type`, `commitment_sentence`, `time_delay_hours`, `is_challenge_active`, `anti_cloning_shield_enabled`), Feed/Browser (`shorts_reels_*`, `instagram_reels_*`, `facebook_reels_*`, `youtube_shorts_*`, `auto_block_*`, `reviewed_packages`, `incognito_*`, `block_unsupported_browsers_*`, `adult_content_*`, `show_exact_matched_word`), Overlay (`overlay_*`, `show_block_*`, `custom_block_message`, `block_countdown_seconds`), Session (`session_*`, `emergency_parachutes_count`, `last_parachute_regen_date`, `total_focus_*`), Design (`dial_*`, `theme_mode`, `last_read_notice_version`).
- **Firestore Collections**: `users` (subcollections: `app_blocklist`, `blocked_keywords`, `keywords` legacy, `mindful_apps`, `schedules`, `time_limits`, `accountability`), `partnerships`, `users_by_email`, `devices`, `device_locks`.

## 9. TESTS AND SCRIPTS
- **Tests**: 97 `.kt` files under `app/src/test/java/com/focusguard/app/` (96 JUnit suites + 1 test-doubles helper; 551 unit tests, 0 failures/errors/skipped). **Instrumentation tests**: No (`app/src/androidTest/` absent; 0 files).
- **`scripts/`**:
  - `protection_audit.ps1`: On-device ADB smoke/full audit for launcher, neighbors, Settings/Admin/A11y/AppInfo/Uninstall tamper guards.
  - `feature_audit.ps1`: On-device ADB audit for Reels, supported/unsupported browsers, non-browsers, and app blocking.
  - `release_smoke.ps1`: Targeted/all-path ADB smoke runner with `uiautomator` checks for release verification.
  - `perf_baseline.ps1`: Measures cold start, idle CPU, batterystats, PSS memory, frame jank, and a11y perf counters on device.
- **Smoke Gates**: Run via `scripts\protection_audit.ps1` and `scripts\feature_audit.ps1` (default `-Runs 5`; neighbor checks capped at `min(3, Runs)`, settings at `2`; `-Full` raises launcher/reels/appBlock to `20`, neighbors to `10`).

## 10. DOCS AND RULES
- **`docs/`**:
  - `ARCHITECTURE-MAP.md`: Verified package/layer map.
  - `PROTECTIONS.md`: Locked protection behaviors, timing invariants, gate thresholds, VPN removal note.
  - `FEATURE-AND-SAFETY-REVIEW.md`: Historical (2026-10-30) feature & safety review.
  - `PLAN-A11Y-AUTO-RECOVERY.md`: Historical (2026-11-03) audit/plan for accessibility auto-recovery.
  - `reinstall-restore-gap-analysis.md`: Historical gap analysis for post-reinstall lock restore.
  - `firestore-device-locks-rules.md`: Required console Firestore ruleset for `device_locks/{deviceId}`.
  - `hardcore-device-owner-tier.md`: Optional ADB Device Owner provisioning reference.
  - `agents/{build-error-resolver,code-reviewer,security-privacy-auditor}.md`: Subagent role specs.
  - `audit/{ARCHITECTURE_AUDIT,REPOSITORY_MAP}.md`: Historical (2026-10-31) architecture audit and repo split tracker.
  - `design/REFERENCE_ANALYSIS.md`: Palette/contrast/typography visual reference analysis.
  - `perf/{BACKGROUND,BASELINE,RESULTS}.md`: Background work audit, Vivo baseline metrics, release/size results.
  - `prompts/_template.md` & `templates/{CleanArchitectureKonsistTest.kt,detekt-focusguard.yml,README.md}`: Task prompt and static-guardrail templates.
- **`AGENTS.md`**: 38 lines; headings: `FocusGuard: Agent Rules`, `Project`, `Working style`, `Code rules`, `Protected invariants & hard rules (never break)`, `Testing, permissions & report`.
- **Other Agent/Hook Files**: `.agents/agents/{build-error-resolver,code-reviewer,security-privacy-auditor}.md`, `.agents/skills/*` (9 local skills), `.agents/workflows/*.bak` (4 backups), `README-AGENT-KIT.md`, `.githooks/pre-commit`.

## 11. HEALTH
- **Kotlin Compiler Warnings**: 1 (`AndroidHapticsEngine.kt:62` condition always `true`).
- **Lint (`lintDebug`)**: 0 errors, 133 warnings (`GradleDependency` 66, `UnusedResources` 26, `ObsoleteSdkInt` 17, `PluralsCandidate` 8, `AndroidGradlePluginVersion` 3, `UnusedAttribute` 3, `DefaultLocale` 2, 1 each for `InlinedApi`, `HardwareIds`, `DataExtractionRules`, `BatteryLife`, `OldTargetApi`, `ExifInterface`, `Typos`, `ModifierParameter`).
- **Unit Tests (`testDebugUnitTest`)**: 551 tests, 0 failing, 0 skipped (96 suites).
- **TODO/FIXME**: 4 (`DeleteScheduleUseCase.kt`, `ToggleScheduleUseCase.kt`, `RemoveTimeLimitUseCase.kt`, `DeviceAdminManager.kt`).
- **Files > 300 Lines (main)**: 4 (`OemCompatibility.kt` 558, `AntiClonerEngine.kt` 318, `FocusGuardRepository.kt` 316, `HomeDialogsContainer.kt` 307).
- **Commented-out Code**: 1 code-like `//` line (`AccessibilityServiceScreenMatcher.kt:184`), 8 non-KDoc `/*` occurrences.
- **Logging / Markers**: `Log.d` = 87, `println` = 0, `TEMP-DEBUG` = 0.

## 12. GIT
- **Current Branch**: `main` (dirty working tree: `M AGENTS.md`, `M app/build.gradle.kts`, `M gradle/libs.versions.toml`; untracked `.agents/`, `.githooks/`, `README-AGENT-KIT.md`, `docs/ARCHITECTURE-MAP.md`, `docs/PROTECTIONS.md`, `docs/agents/`, `docs/prompts/`, `docs/templates/`).
- **Remote Branches (`origin`)**: `HEAD -> origin/main`, `bisect-work`, `feat/task-b-theme-settings-icons`, `feat/task-c-schedule-engaging-ux`, `feat/task-e-settings-overlay`, `fix-boot-cover-overlay`, `fix/three-loopholes-multiwindow`, `main`, `perf/part0-smoke-baseline`, `perf/part2-startup-memory-ui`, `perf/part3-release-size`, `wip-appinfo-guard`.
- **Last 15 Commits**:
  1. `1d495aa Merge pull request #8 from AbhishekTha-551024/fix/three-loopholes-multiwindow`
  2. `ed3ebdd fix: remove Play Store uninstall blocker, harden overlay/battery guards, and support split-screen/floating windows`
  3. `ec8ee76 feat: fix accountability challenge layout and add date-time settings guard`
  4. `c49640b Merge pull request #7 from AbhishekTha-551024/perf/part2-startup-memory-ui`
  5. `0d6d7d3 Merge pull request #6 from AbhishekTha-551024/perf/part3-release-size`
  6. `24a2dbf Merge pull request #5 from AbhishekTha-551024/perf/part0-smoke-baseline`
  7. `15d4997 Save Part 3 release size optimizations`
  8. `9674d2e WIP: Save Part 2 startup/memory/UI changes`
  9. `b3013d0 build: remove unused Compose assets dependencies`
  10. `df526ae chore: checkpoint before release size audit`
  11. `fcc6ead docs: inventory background work before on-device profiling`
  12. `4f42fd7 docs: record Vivo performance baseline`
  13. `faf7b6a test: add lean smoke and baseline harnesses`
  14. `8ea988f perf: add debug accessibility counters`
  15. `2f37a6b Merge pull request #4 from AbhishekTha-551024/feat/task-e-settings-overlay`

## 13. KNOWN RISKS
- `DeviceAdminManager.kt:32`: `isDeviceAdminActive()` falls back to raw `DevicePolicyManager` Binder IPC on the accessibility-event hot path when cache is false (`TODO`).
- `SystemGuardPipeline.kt:38`: KDoc lists `1.16: System clock rollback`, but `TimeTamperGuard` is not invoked in `SystemGuardPipeline`; it runs via `ProtectionRepositoryImpl.kt` and `ServiceReceiverManager.kt`.
- `FocusGuardAccessibilityService.kt:238-242` & `SettingsEventHandler.kt:51-55`: Mutable companion window timestamps (`adminActivationAllowedUntil`, `authorizedAdminTeardownUntil`) and handler instance timestamps live outside Hilt/atomic wrappers.
- `ChallengeRepositoryImpl.kt:64-71`: Polls `reconcilePendingChanges()` every 5s in an infinite `while (isActive)` loop alongside `PendingChangeApplyWorker`.
- `domain/` (`GetInstalledAppsUseCase.kt`, `AuthRepository.kt`, `SignInWithGoogleUseCase.kt`, `SignOutUseCase.kt`, `SettingsProtectionUseCase.kt`): 5 domain files import `android.content.Context` / `PackageManager`.
- `feature/*/ui` & `ui/limits/LimitsParentScreen.kt`: UI states and screens directly reference Room `@Entity` types (`PendingChangeEntity`, `PartnershipEntity`, `ScheduleEntity`, `AppTimeLimitEntity`).
- `data/repository/FocusGuardRepository.kt` (316) & `utils/OemCompatibility.kt` (558) & `AntiClonerEngine.kt` (318) & `HomeDialogsContainer.kt` (307): 4 files exceed the 300-line rule.
- `app/src/androidTest/`: Zero instrumentation/UI tests; on-device verification relies on ADB PowerShell scripts (`scripts/`) with Vivo-specific coordinates.
- `feature/auth/` & `PartnershipRepository.kt`: No unit tests covering Auth or Accountability Partner flows; `AUTH_ID_TOKEN` is persisted in `PreferencesCore.kt` / `syncPrefs`.
- `docs/firestore-device-locks-rules.md` & `CapabilityManager.kt:36`: `device_locks` requires manual Firebase Console ruleset deployment; `CapabilityManager.init` registers an unregistered `ContentObserver` for the process lifetime.
