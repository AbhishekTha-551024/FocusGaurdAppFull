---
name: run-gates
description: Run the FocusGuard regression gates (build, adb install, canary, protection/feature audits, unit tests, lint) after a change and report compactly.
---

# Run Gates

1. Build: `.\gradlew.bat assembleDebug "-Psupport.master.secret=dev_placeholder" --no-daemon`. Install: `adb install -r -d app\build\outputs\apk\debug\app-debug.apk`.
2. Canary: confirm `com.focusguard.app/.service.FocusGuardAccessibilityService` receives events (`protection_audit.ps1` runs canary + rebind automatically; a batch without a passing canary is INVALID, not FAIL).
3. Run `powershell -ExecutionPolicy Bypass -File scripts\protection_audit.ps1` and `powershell -ExecutionPolicy Bypass -File scripts\feature_audit.ps1` (default 5 runs smoke; use `-Full` only when asked).
4. Run `.\gradlew.bat testDebugUnitTest lintDebug "-Psupport.master.secret=dev_placeholder" --no-daemon` (plus `detekt ktlintCheck` if configured). Report exact numbers.
5. Print one table: check | result (`PASS` / `FAIL` / `WEAK` / `FALSE-POSITIVE` / `UNTESTED`) | evidence in one line.
6. If a gate dropped: revert that change group or fix it. Max 2 fix loops, then stop and report the evidence.
