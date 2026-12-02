# FocusGuard: Agent Rules

Always-on rules. Keep this file short. Details live in `docs/PROTECTIONS.md` and `docs/ARCHITECTURE-MAP.md`.

## Project
- Native Android self-control app (`com.focusguard.app`): Kotlin 2.0.21, Jetpack Compose, Hilt, Room, DataStore, WorkManager, Firebase Auth/Firestore (`minSdk 26`, `targetSdk 35`, JVM 17). Also `admin-panel/` (Vite + React).
- Distributed as an APK from the owner's website (not Google Play).
- Clean Architecture: `domain/` = pure Kotlin (no `android.*`); `ui` -> `domain` -> `data` (ViewModels must NOT use DAOs; Compose must NOT use Room `@Entity`); Hilt `@Singleton` (no mutable static/companion state).
- Test device: Vivo V2355 over adb (code must work on all OEMs via `dp`/ratios + generic fallbacks).
- Before touching accessibility, guards, overlays, or Deep Focus, read `docs/PROTECTIONS.md`.

## Working style
1. Plan first for any change touching more than 3 files or risky areas. Show the plan and wait for approval (`/plan-first`).
2. One task per chat. Change ONLY the files needed; do not start unrelated work.
3. Decide small details yourself and note the assumption in one line. Ask only when unsure or costly — never guess.
4. When moving code, copy logic exact first; delete old dead code, unused imports, commented-out code. Never delete a file without grepping references first.
5. No new dependencies, Gradle, or manifest changes without asking.
6. Verify unknown APIs/symbols via codebase search or Context7 docs before using them. Never invent names.

## Code rules
- Max 300 lines per file (propose split before editing larger files). User-facing strings in resources. No empty `catch` blocks. Flows must be collected.
- Design tokens only (colors, `dp`, fonts, motion) from `core/designsystem`. Named constants for magic numbers/packages.
- `domain/` uses pure Kotlin / injected time params (no `android.*`); service/guard timers use `SystemClock.elapsedRealtime()`. Never query Room/DataStore on the accessibility thread (use in-memory caches).
- Event-driven with bounded re-checks. No infinite polling, no blind sleeps. Every new pure policy/use case gets a JVM test.

## Protected invariants & hard rules (never break)
- **Never touch without explicit OK:** `LauncherEventHandler`, `LauncherTargetResolver`, `LauncherPopupDetector`, `BlockOverlayManager` window type (`TYPE_ACCESSIBILITY_OVERLAY`), `AndroidManifest.xml`, `build.gradle.kts`, ProGuard rules, Firebase config.
- **Navigation invariant:** App blocks & confirmed FocusGuard launcher protection use `BACK -> overlay -> HOME` (no auto `HOME` on countdown dismiss; "Leave this app" is separate). Settings/installer tamper uses `BACK -> HOME -> delayed-overlay`. Deep Focus kiosk must NOT send `HOME`.
- **Event safety:** First check skips `com.focusguard.app`. Launcher classifies `FOCUSGUARD / OTHER / UNKNOWN` and ignores `OTHER`/`UNKNOWN` (never fallback-guess `FOCUSGUARD`). Anti-cloning has no UI toggle. Unblock/limit/disable requires an active challenge.
- **Safety & Privacy:** No `lockNow()`, no Recovery Mode, no BootCover. Emergency numbers (`112`/`100`) and authorized exit paths must always work. Never store, log (`FG:*`), or upload raw typed text, URLs, passcodes, or secrets; strip debug logs in release and keep `FLAG_SECURE`. Never copy another app's assets/text.

## Testing, permissions & report
- Build: `.\gradlew.bat assembleDebug "-Psupport.master.secret=dev_placeholder"` (never commit real secrets; quotes needed in PowerShell). Install: `adb install -r -d`.
- Gates (`/run-gates`): `scripts\protection_audit.ps1` and `scripts\feature_audit.ps1` (5 runs smoke), then `.\gradlew.bat testDebugUnitTest lintDebug --no-daemon`.
- Never run `uiautomator dump` while measuring guards (use `screencap`, `dumpsys`, `logcat`). Run canary before every measured batch.
- Mark results `PASS / FAIL / WEAK / FALSE-POSITIVE / UNTESTED` (never claim `PASS` unrun). Max 2 fix loops, then stop and report evidence. Never claim "unbypassable".
- Pre-authorized adb: `install -r -d`, `am start`, `input`, `screencap`, `logcat`, `dumpsys`, rebinding FocusGuard a11y service. Needs OK: `pm clear`, uninstalling apps, factory reset, changing date/time, other apps' data.
- Report (max 12 lines + before/after table): what changed | files touched (line counts) | behavior changed: yes/no | gate scores | test+lint numbers | untested items | manual steps (one numbered list).
