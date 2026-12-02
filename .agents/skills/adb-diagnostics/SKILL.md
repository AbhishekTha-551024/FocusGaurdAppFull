---
name: adb-diagnostics
description: Safe ADB inspection, canary verification, logcat filtering, and accessibility service rebinding for FocusGuard (com.focusguard.app) on Vivo V2355 and generic Android devices. Use whenever debugging runtime behavior, guard triggers, or running device checks.
---

# ADB Diagnostics (FocusGuard)

## Hard Rules
- **NEVER** run `uiautomator dump` while protection guards are being measured (it interferes with accessibility/window timing).
- Use `screencap`, `dumpsys`, and `logcat` instead.
- Always run a **canary check** before any measured batch; a batch without a passing canary is `INVALID`, not `FAIL`.
- Never run `pm clear`, uninstall other apps, or change device date/time without explicit user permission.

## Standard Commands (`com.focusguard.app`)
1. **Check connected device:**
   `adb devices`
2. **Install debug APK:**
   `adb install -r -d app\build\outputs\apk\debug\app-debug.apk`
3. **Canary — verify AccessibilityService is bound and alive:**
   `adb shell settings --user 0 get secure enabled_accessibility_services`
   `adb shell dumpsys accessibility | findstr /I "FocusGuard"`
4. **Inspect current foreground window & FocusGuard overlay (`type=2032`):**
   `adb shell dumpsys window windows | findstr /I "mCurrentFocus FocusGuardOverlay type=2032"`
5. **Capture screen without touching UI hierarchy:**
   `adb exec-out screencap -p > screen.png`
6. **Filtered logcat using FocusGuard tags (`FG:*`):**
   `adb logcat -c && adb logcat -v time FG:Service:V FG:Launcher:V FG:Settings:V FG:Installer:V FG:TargetApp:V FGBlockOverlay:V *:S`

## Output
Always report exact command output, device state, and mark each check `PASS` / `FAIL` / `INVALID` / `UNTESTED`.
