---
name: pre-release
description: Final verification checklist before building and distributing a release FocusGuard APK on the website.
---

# Pre-Release

1. Read `AGENTS.md` and `docs/PROTECTIONS.md`.
2. Run `security-privacy-auditor` on the release diff / critical components:
   - `FLAG_SECURE` enabled in release builds (debug exemptions gated by `BuildConfig.DEBUG`).
   - No `lockNow()`, no raw text/URL/search logging or persistence, emergency numbers (`112`/`100`) unblocked.
   - No hardcoded `support.master.secret`, keystores, or debug flags in release config.
3. Run `/run-gates` (canary + `protection_audit.ps1` + `feature_audit.ps1` + `testDebugUnitTest` + `lintDebug`).
4. Build release APK (`.\gradlew.bat assembleRelease` — ask the user to supply the real `support.master.secret` and signing credentials locally; never log or commit them).
5. Verify on test device (fresh install or upgrade over previous release): AccessibilityService bind, Deep Focus exit path, and overlay rendering.
6. Output one release-readiness table: check | result (`PASS` / `FAIL` / `UNTESTED`) | evidence.
