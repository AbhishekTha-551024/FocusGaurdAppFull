# FocusGuard Architecture Map

Verified against `app/src/main/java/com/focusguard/app/` (so agents locate code without scanning the whole repo).

## Android App Layers (`app/src/main/java/com/focusguard/app/`)
- `domain/` — Pure Kotlin models (`BlockReason`, `DeepFocusStateMachine`, `DomainSuffixTrie`), policies (`domain/policy/*`), presenters (`domain/presenter/*`), repository interfaces (`domain/repository/*`), and use cases (`domain/usecase/*`). **No `android.*` imports.**
- `core/` — Shared modules: `core/common` (constants, `LogPrivacy`, `InputValidator`), `core/database` (Room DB, entities, DAOs), `core/datastore` (`FocusGuardPreferences`), `core/designsystem` (all colors, typography, `dp`, motion tokens), `core/di`, `core/engine` (`DefaultBlockDecisionEngine` + rules), `core/model`, `core/startup`.
- `data/` — `FocusGuardRepository` facade + `data/` implementations (being extracted per `docs/audit/REPOSITORY_MAP.md`).
- `feature/` — Vertical UI + data slices (`appblocker`, `auth`, `home`, `keywordblocker`, `mindful`, `schedules`, `session`, `settings`, `timelimits`). Composables stay dumb (state in, events out); ViewModels never call DAOs directly.
- `service/` & `overlay/` — `FocusGuardAccessibilityService`, `FocusSessionService`, `GuardTimestamps`, `service/handlers/*`, `service/utils/*`, `overlay/manager/BlockOverlayManager` (`TYPE_ACCESSIBILITY_OVERLAY`).
- `blockers/` & `tracker/` & `usage/` — `ReelBlocker`, `KeywordBlocker`, `MultiWindowGuard`, `TimeTamperGuard`, `AntiClonerEngine`, `SessionBlockManager`, `BrowserUrlTracker`, `UsageStatsReader`, `TimeLimitEvaluator`, `ScheduleEvaluator`.
- `receiver/`, `worker/`, `observer/`, `commitment/`, `capability/`, `security/`, `sync/`, `ui/`, `di/`, `utils/`.

## Companion & Tooling Outside `:app`
- `admin-panel/` — Vite + React support console (`src/App.jsx`, `src/firebase.js`).
- `scripts/` — PowerShell verification suites (`protection_audit.ps1`, `feature_audit.ps1`, `perf_baseline.ps1`, `release_smoke.ps1`).
- `docs/audit/` — Detailed repository & architecture audit docs (`REPOSITORY_MAP.md`, `ARCHITECTURE_AUDIT.md`).
