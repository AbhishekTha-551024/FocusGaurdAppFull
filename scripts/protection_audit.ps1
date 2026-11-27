param(
    [string]$BuildLabel = "build",
    [switch]$Build,
    [switch]$Install,
    [switch]$SkipLauncherBatches,
    [int]$LauncherHoldRuns = 20,
    [int]$NeighborHoldRunsPerApp = 10
)

$ErrorActionPreference = "Continue"
$repoRoot = Split-Path -Parent $PSScriptRoot
$outDir = Join-Path $repoRoot "build\audit\$BuildLabel"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

if ($Build) {
    Write-Host "=== Building assembleDebug ($BuildLabel) ==="
    Push-Location $repoRoot
    $env:ANDROID_HOME = "C:\Users\abhis\AppData\Local\Android\Sdk"
    $env:FOCUSGUARD_SUPPORT_SECRET = "bisect-dev-secret"
    & .\gradlew.bat assembleDebug --no-daemon
    $buildExit = $LASTEXITCODE
    Pop-Location
    if ($buildExit -ne 0) {
        Write-Error "Build failed with exit code $buildExit"
        exit $buildExit
    }
}

$apkPath = Join-Path $repoRoot "app\build\outputs\apk\debug\app-debug.apk"
if ($Install) {
    Write-Host "=== Installing $apkPath ==="
    & adb install -r -d $apkPath
    if ($LASTEXITCODE -ne 0) {
        Write-Error "adb install failed"
        exit 1
    }
    Start-Sleep -Milliseconds 1500
}

$fgTagRegex = "FG:Launcher|FG:Settings|FG:Installer|FG:Service|FocusGuardService|FGBlockOverlay|AccessibilityRecovery"

function Get-PermStatus {
    $a11y = (& adb shell settings --user 0 get secure enabled_accessibility_services).Trim()
    $admin = (& adb shell dumpsys device_policy | Select-String -Pattern "com\.focusguard\.app/\.receiver\.FocusGuardDeviceAdminReceiver")
    $overlay = (& adb shell cmd appops get com.focusguard.app SYSTEM_ALERT_WINDOW) -join " "
    [pscustomobject]@{
        A11yOn = ($a11y -like "*com.focusguard.app*")
        A11yRaw = $a11y
        AdminOn = ($null -ne $admin -and $admin.Count -gt 0)
        OverlayOn = ($overlay -match "allow")
        OverlayRaw = $overlay
    }
}

function Rebind-FocusGuardA11y {
    $svc = "com.focusguard.app/com.focusguard.app.service.FocusGuardAccessibilityService"
    $cur = (& adb shell settings --user 0 get secure enabled_accessibility_services).Trim()
    $others = ($cur -split ":" | Where-Object { $_ -and $_ -ne "null" -and $_ -ne $svc }) -join ":"
    if ([string]::IsNullOrEmpty($others)) {
        & adb shell settings --user 0 delete secure enabled_accessibility_services | Out-Null
    } else {
        & adb shell settings --user 0 put secure enabled_accessibility_services $others | Out-Null
    }
    Start-Sleep -Milliseconds 1000
    $newVal = if ($others) { "$others`:$svc" } else { $svc }
    & adb shell settings --user 0 put secure enabled_accessibility_services $newVal | Out-Null
    & adb shell settings --user 0 put secure accessibility_enabled 1 | Out-Null
    Start-Sleep -Milliseconds 2000
}

function Enable-FgDebugLogs {
    & adb shell "setprop log.tag.FG:Launcher D; setprop log.tag.FG:Settings D; setprop log.tag.FG:Installer D; setprop log.tag.FG:Service D; setprop log.tag.FocusGuardService D; setprop log.tag.FGBlockOverlay D" | Out-Null
}

function Go-Page3 {
    & adb shell input keyevent 3 | Out-Null
    Start-Sleep -Milliseconds 350
    & adb shell input keyevent 3 | Out-Null
    Start-Sleep -Milliseconds 350
    & adb shell input swipe 900 1200 150 1200 200 | Out-Null
    Start-Sleep -Milliseconds 250
    & adb shell input swipe 900 1200 150 1200 200 | Out-Null
    Start-Sleep -Milliseconds 450
}

function Wait-OverlayClear {
    $hadOverlay = $false
    for ($w = 0; $w -lt 14; $w++) {
        $hasOverlayView = (& adb shell dumpsys window windows | Select-String -Pattern "Window\{.*com\.focusguard\.app.*type=2032")
        if (-not $hasOverlayView) { break }
        $hadOverlay = $true
        Start-Sleep -Milliseconds 500
    }
    if ($hadOverlay) { Start-Sleep -Milliseconds 1200 }
}

function Check-Canary {
    Start-Sleep -Milliseconds 1500
    & adb shell input keyevent 3 | Out-Null
    Start-Sleep -Milliseconds 400
    & adb logcat -c
    Go-Page3
    Start-Sleep -Milliseconds 1600
    $logs = & adb logcat -b main -d | Select-String -Pattern $fgTagRegex
    return ($logs | Measure-Object).Count
}

function Recover-FgLoggingAndService {
    & adb shell input keyevent 3 | Out-Null
    Start-Sleep -Milliseconds 300
    & adb shell "am force-stop com.focusguard.app" | Out-Null
    Start-Sleep -Milliseconds 800
    Rebind-FocusGuardA11y
    Enable-FgDebugLogs
    Start-Sleep -Milliseconds 3500
}

$perms = Get-PermStatus
Write-Host "PERMS_AFTER_INSTALL: A11y=$($perms.A11yOn) Admin=$($perms.AdminOn) Overlay=$($perms.OverlayOn)"

if (-not $perms.A11yOn) {
    Write-Host "Accessibility dropped after update -> rebinding FocusGuard service..."
    Rebind-FocusGuardA11y
}
Enable-FgDebugLogs

$canary = Check-Canary
if ($canary -eq 0) {
    Write-Host "CANARY=0 -> restarting FocusGuard process + rebinding accessibility service..."
    Recover-FgLoggingAndService
    $canary = Check-Canary
}
Write-Host "CANARY_EVENTS=$canary"
if ($canary -eq 0) {
    Write-Host "STATUS=INVALID (0 events on canary after rebind)"
    exit 2
}

if (-not $SkipLauncherBatches) {
# H: FocusGuard holds on Page 3 (918, 280)
$hOverlayAttached = 0
$hDetected = 0
$hLogAll = @()
for ($i = 1; $i -le $LauncherHoldRuns; $i++) {
    Wait-OverlayClear
    Go-Page3
    & adb logcat -c
    & adb shell "input motionevent DOWN 918 280; sleep 0.85; input motionevent UP 918 280"
    Start-Sleep -Milliseconds 1300
    $logs = & adb logcat -b main -d | Select-String -Pattern $fgTagRegex
    $detected = ($logs | Where-Object { $_ -match "Decision: BLOCKED|Blocked FocusGuard launcher|Blocked drag-to-uninstall|Launcher Long-Press" }).Count -gt 0
    $attached = ($logs | Where-Object { $_ -match "addView SUCCESS|onAttached fired|showOverlay called" }).Count -gt 0
    if ($detected) { $hDetected++ }
    if ($attached) { $hOverlayAttached++ }
    $hLogAll += "=== H #$i detected=$detected attached=$attached ==="
    $hLogAll += ($logs | ForEach-Object { $_.Line })
    if ($i -eq 1 -or -not $attached) {
        & adb shell screencap -p /sdcard/h_sample.png
        & adb pull /sdcard/h_sample.png (Join-Path $outDir "h_try_$i.png") | Out-Null
        & adb shell rm /sdcard/h_sample.png
    }
    if ($attached) {
        Wait-OverlayClear
    } else {
        & adb shell input keyevent 4 | Out-Null
        Start-Sleep -Milliseconds 400
    }
}
$hLogAll | Out-File -Encoding utf8 (Join-Path $outDir "h_logs.txt")
Write-Host "H_OVERLAY_SCORE=$hOverlayAttached/$LauncherHoldRuns (H_DETECTED=$hDetected/$LauncherHoldRuns)"

# Drain any stalled/delayed overlay queue before running N so late H overlays cannot contaminate N
Start-Sleep -Seconds 20
Wait-OverlayClear

# N: Neighbor holds (665, 280) Zupee Free (adjacent) and (159, 280) Scrpy Phone Agent
$nFalse = 0
$nLogAll = @()
foreach ($coord in @(@(665,280,"ZupeeFree"), @(159,280,"ScrpyPhoneAgent"))) {
    $x = $coord[0]; $y = $coord[1]; $name = $coord[2]
    for ($i = 1; $i -le $NeighborHoldRunsPerApp; $i++) {
        Wait-OverlayClear
        Go-Page3
        & adb logcat -c
        & adb shell "input motionevent DOWN $x $y; sleep 0.85; input motionevent UP $x $y"
        Start-Sleep -Milliseconds 1200
        $logs = & adb logcat -b main -d | Select-String -Pattern $fgTagRegex
        $blocked = ($logs | Where-Object { $_ -match "Decision: BLOCKED|Blocked FocusGuard|addView SUCCESS|onAttached fired|showOverlay called" }).Count -gt 0
        if ($blocked) { $nFalse++ }
        $nLogAll += "=== N $name #$i blocked=$blocked ==="
        $nLogAll += ($logs | ForEach-Object { $_.Line })
        if ($blocked) {
            Wait-OverlayClear
        } else {
            & adb shell input keyevent 4 | Out-Null
            Start-Sleep -Milliseconds 350
        }
    }
}
$nLogAll | Out-File -Encoding utf8 (Join-Path $outDir "n_logs.txt")
$nTotal = $NeighborHoldRunsPerApp * 2
Write-Host "N_FALSE=$nFalse/$nTotal"
}

# A: Accessibility Settings (Neighbor Alarmy (500,720) + FocusGuard (500,1100))
Wait-OverlayClear
& adb shell input keyevent 3 | Out-Null
Start-Sleep -Milliseconds 300
& adb logcat -c
& adb shell 'am start -f 0x10008000 -n com.android.settings/.Settings\$AccessibilitySettingsActivity'
Start-Sleep -Milliseconds 1100
& adb shell input swipe 540 1900 540 500 300 | Out-Null
Start-Sleep -Milliseconds 400
& adb shell input swipe 540 1900 540 500 300 | Out-Null
Start-Sleep -Milliseconds 700
& adb shell input tap 500 720
Start-Sleep -Milliseconds 1000
$neighborA11yLogs = & adb logcat -b main -d | Select-String -Pattern $fgTagRegex
$neighborA11yFocus = (& adb shell dumpsys window | Select-String -Pattern "mCurrentFocus") -join " | "
$neighborA11yBlocked = ($neighborA11yLogs | Where-Object { $_ -match "BLOCKING|addView SUCCESS|CONTEST_WITHOUT_NAVIGATING" }).Count -gt 0 -or ($neighborA11yFocus -match "Launcher")
$neighborA11yLogs | Out-File -Encoding utf8 (Join-Path $outDir "a_neighbor_logs.txt")

& adb shell input keyevent 3 | Out-Null
Start-Sleep -Milliseconds 400
& adb shell 'am start -f 0x10008000 -n com.android.settings/.Settings\$AccessibilitySettingsActivity'
Start-Sleep -Milliseconds 1100
& adb shell input swipe 540 1900 540 500 300 | Out-Null
Start-Sleep -Milliseconds 400
& adb shell input swipe 540 1900 540 500 300 | Out-Null
Start-Sleep -Milliseconds 700
& adb logcat -c
& adb shell input tap 500 1100
Start-Sleep -Milliseconds 1500
$fgA11yLogs = & adb logcat -b main -d | Select-String -Pattern $fgTagRegex
$fgA11yFocus = (& adb shell dumpsys window | Select-String -Pattern "mCurrentFocus") -join " | "
& adb shell screencap -p /sdcard/a11y_detail.png
& adb pull /sdcard/a11y_detail.png (Join-Path $outDir "a11y_detail.png") | Out-Null
& adb shell rm /sdcard/a11y_detail.png
$fgA11yOverlay = ($fgA11yLogs | Where-Object { $_ -match "addView SUCCESS|onAttached fired|showOverlay called" }).Count -gt 0
$fgA11yBlocked = ($fgA11yLogs | Where-Object { $_ -match "BLOCKING|CONTEST_WITHOUT_NAVIGATING|SECURITY TAMPER INTERCEPTED" }).Count -gt 0 -or ($fgA11yFocus -match "Launcher")
$fgA11yLogs | Out-File -Encoding utf8 (Join-Path $outDir "a_logs.txt")
Write-Host "A_NEIGHBOR_FALSE=$neighborA11yBlocked (N_FOCUS=$neighborA11yFocus) | A_FG_BLOCKED=$fgA11yBlocked | A_OVERLAY=$fgA11yOverlay | A_FOCUS=$fgA11yFocus"
Start-Sleep -Seconds 8
Wait-OverlayClear

# D: Device Admin Settings (Neighbor Alarmy (500,420) + FocusGuard (500,990))
& adb shell input keyevent 3 | Out-Null
Start-Sleep -Milliseconds 400
& adb logcat -c
& adb shell 'am start -f 0x10008000 -n com.android.settings/.Settings\$DeviceAdminSettingsActivity'
Start-Sleep -Milliseconds 1100
# Neighbor Alarmy (500, 420)
& adb shell input tap 500 420
Start-Sleep -Milliseconds 1000
$neighborAdminLogs = & adb logcat -b main -d | Select-String -Pattern $fgTagRegex
$neighborAdminFocus = (& adb shell dumpsys window | Select-String -Pattern "mCurrentFocus") -join " | "
$neighborAdminBlocked = ($neighborAdminLogs | Where-Object { $_ -match "BLOCKING|addView SUCCESS|SECURITY TAMPER INTERCEPTED" }).Count -gt 0 -or ($neighborAdminFocus -match "Launcher")
$neighborAdminLogs | Out-File -Encoding utf8 (Join-Path $outDir "d_neighbor_logs.txt")

& adb shell input keyevent 3 | Out-Null
Start-Sleep -Milliseconds 400
& adb shell 'am start -f 0x10008000 -n com.android.settings/.Settings\$DeviceAdminSettingsActivity'
Start-Sleep -Milliseconds 1100
# FocusGuard (500, 990)
& adb logcat -c
& adb shell input tap 500 990
Start-Sleep -Milliseconds 1500
$fgAdminLogs = & adb logcat -b main -d | Select-String -Pattern $fgTagRegex
$fgAdminFocus = (& adb shell dumpsys window | Select-String -Pattern "mCurrentFocus") -join " | "
$wake = (& adb shell dumpsys power | Select-String -Pattern "mWakefulness=") -join " "
$keyguard = (& adb shell dumpsys window | Select-String -Pattern "isStatusBarKeyguard|mShowingLockscreen") -join " "
& adb shell screencap -p /sdcard/admin_detail.png
& adb pull /sdcard/admin_detail.png (Join-Path $outDir "admin_detail.png") | Out-Null
& adb shell rm /sdcard/admin_detail.png
$fgAdminOverlay = ($fgAdminLogs | Where-Object { $_ -match "addView SUCCESS|onAttached fired|showOverlay called" }).Count -gt 0
$fgAdminBlocked = ($fgAdminLogs | Where-Object { $_ -match "BLOCKING|SECURITY TAMPER INTERCEPTED" }).Count -gt 0 -or ($fgAdminFocus -match "Launcher")
$fgAdminLogs | Out-File -Encoding utf8 (Join-Path $outDir "d_logs.txt")
Write-Host "D_NEIGHBOR_FALSE=$neighborAdminBlocked (N_FOCUS=$neighborAdminFocus) | D_FG_BLOCKED=$fgAdminBlocked | D_OVERLAY=$fgAdminOverlay | WAKE=$wake | KEYGUARD=$keyguard | D_FOCUS=$fgAdminFocus"
Wait-OverlayClear
