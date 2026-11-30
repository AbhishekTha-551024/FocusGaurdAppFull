param(
    [string]$BuildLabel = "build",
    [switch]$Build,
    [switch]$Install,
    [switch]$SkipLauncherBatches,
    [int]$LauncherHoldRuns = 20,
    [int]$NeighborHoldRunsPerApp = 10,
    [string]$DeviceId = ""
)

$ErrorActionPreference = "Continue"
$repoRoot = Split-Path -Parent $PSScriptRoot
$outDir = Join-Path $repoRoot "build\audit\$BuildLabel"
New-Item -ItemType Directory -Force -Path $outDir | Out-Null

function Invoke-Adb {
    param([string[]]$AdbArgs)
    if ($DeviceId) { & adb -s $DeviceId @AdbArgs } else { & adb @AdbArgs }
}

if ($Build) {
    Write-Host "=== Building assembleDebug ($BuildLabel) ==="
    Push-Location $repoRoot
    $env:ANDROID_HOME = "C:\Users\abhis\AppData\Local\Android\Sdk"
    if (-not $env:FOCUSGUARD_SUPPORT_SECRET) {
        Write-Error "Set `$env:FOCUSGUARD_SUPPORT_SECRET before running -Build."
        exit 1
    }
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
    Invoke-Adb @("install", "-r", "-d", $apkPath)
    if ($LASTEXITCODE -ne 0) {
        Write-Error "adb install failed"
        exit 1
    }
    Start-Sleep -Milliseconds 2000
}

$fgTagRegex = "FG:Launcher|FG:Settings|FG:Installer|FG:Service|FG:Trace|FocusGuardService|FGBlockOverlay|AccessibilityRecovery"

function Get-PermStatus {
    $a11y = ((Invoke-Adb @("shell", "settings", "--user", "0", "get", "secure", "enabled_accessibility_services")) -join "").Trim()
    $admin = (Invoke-Adb @("shell", "dumpsys", "device_policy") | Select-String -Pattern "com\.focusguard\.app/\.receiver\.FocusGuardDeviceAdminReceiver")
    [pscustomobject]@{
        A11yOn = ($a11y -like "*com.focusguard.app*")
        A11yRaw = $a11y
        AdminOn = ($null -ne $admin -and $admin.Count -gt 0)
    }
}

function Rebind-FocusGuardA11y {
    $svc = "com.focusguard.app/com.focusguard.app.service.FocusGuardAccessibilityService"
    $cur = ((Invoke-Adb @("shell", "settings", "--user", "0", "get", "secure", "enabled_accessibility_services")) -join "").Trim()
    $others = ($cur -split ":" | Where-Object { $_ -and $_ -ne "null" -and $_ -ne $svc }) -join ":"
    if ([string]::IsNullOrEmpty($others)) {
        Invoke-Adb @("shell", "settings", "--user", "0", "delete", "secure", "enabled_accessibility_services") | Out-Null
    } else {
        Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "enabled_accessibility_services", $others) | Out-Null
    }
    Start-Sleep -Milliseconds 1000
    $newVal = if ($others) { "$others`:$svc" } else { $svc }
    Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "enabled_accessibility_services", $newVal) | Out-Null
    Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "accessibility_enabled", "1") | Out-Null
    Start-Sleep -Milliseconds 2500
}

function Enable-FgDebugLogs {
    Invoke-Adb @("shell", "setprop log.tag.FG:Launcher D; setprop log.tag.FG:Settings D; setprop log.tag.FG:Installer D; setprop log.tag.FG:Service D; setprop log.tag.FG:Trace W; setprop log.tag.FGBlockOverlay D") | Out-Null
}

function Clear-FgTrace {
    Invoke-Adb @("shell", "run-as", "com.focusguard.app", "rm", "-f", "files/fg_trace.log") | Out-Null
    Invoke-Adb @("shell", "run-as", "com.focusguard.app", "touch", "files/fg_trace.log") | Out-Null
}

function Get-FgTrace {
    return (Invoke-Adb @("shell", "run-as com.focusguard.app cat files/fg_trace.log") 2>$null)
}

function Go-Page1 {
    Invoke-Adb @("shell", "input", "keyevent", "3") | Out-Null; Start-Sleep -Milliseconds 600
    Invoke-Adb @("shell", "input", "keyevent", "3") | Out-Null; Start-Sleep -Milliseconds 800
}

function Go-Page3 {
    Go-Page1
    Invoke-Adb @("shell", "input", "swipe", "900", "1200", "150", "1200", "200") | Out-Null; Start-Sleep -Milliseconds 700
    Invoke-Adb @("shell", "input", "swipe", "900", "1200", "150", "1200", "200") | Out-Null; Start-Sleep -Milliseconds 900
}

function Wait-OverlayClear {
    for ($w = 0; $w -lt 25; $w++) {
        $win = (Invoke-Adb @("shell", "dumpsys", "window", "windows") | Select-String -Pattern "com\.focusguard\.app.*type=2032|FocusGuardOverlay")
        if (($win | Measure-Object).Count -eq 0) { break }
        Start-Sleep -Milliseconds 400
    }
    Start-Sleep -Milliseconds 300
}

function Resolve-DeviceAdminRowCoords {
    param([string]$OutFile)
    $defaultPts = @{ Neighbor = @(540, 393); FocusGuard = @(540, 994) }
    try {
        Invoke-Adb @("shell", 'am start -W -S -n "com.android.settings/.Settings\$DeviceAdminSettingsActivity"') | Out-Null
        Start-Sleep -Milliseconds 1200
        Invoke-Adb @("shell", "uiautomator dump /sdcard/fg_devadmin_fixture.xml") | Out-Null
        Invoke-Adb @("pull", "/sdcard/fg_devadmin_fixture.xml", $OutFile) | Out-Null
        Invoke-Adb @("shell", "input", "keyevent", "3") | Out-Null
        if (Test-Path $OutFile) {
            [xml]$doc = Get-Content $OutFile
            $rows = @()
            foreach ($n in $doc.SelectNodes("//node[@clickable='true']")) {
                $desc = $n.GetAttribute("content-desc")
                $txt = $n.GetAttribute("text")
                $childTexts = ($n.SelectNodes(".//node[@text!='']") | ForEach-Object { $_.GetAttribute("text") }) -join " "
                $label = "$desc $txt $childTexts".Trim()
                $b = $n.GetAttribute("bounds")
                if ($label -and $b -match "\[(\d+),(\d+)\]\[(\d+),(\d+)\]") {
                    $cx = [int](([int]$Matches[1] + [int]$Matches[3]) / 2)
                    $cy = [int](([int]$Matches[2] + [int]$Matches[4]) / 2)
                    if ($cy -gt 280 -and $cy -lt 2150) {
                        $rows += [pscustomobject]@{ Label = $label; X = $cx; Y = $cy }
                    }
                }
            }
            $fgRow = $rows | Where-Object { $_.Label -match "FocusGuard" } | Select-Object -First 1
            $nbRow = $rows | Where-Object { $_.Label -notmatch "FocusGuard|Back" } | Select-Object -First 1
            if ($fgRow -and $nbRow) {
                return @{
                    Neighbor = @($nbRow.X, $nbRow.Y)
                    NeighborLabel = $nbRow.Label
                    FocusGuard = @($fgRow.X, $fgRow.Y)
                }
            }
        }
    } catch {}
    return $defaultPts
}

function Check-Canary {
    Clear-FgTrace
    Invoke-Adb @("logcat", "-c") | Out-Null
    Invoke-Adb @("shell", "am start -W -S -a android.settings.SETTINGS") | Out-Null
    Start-Sleep -Milliseconds 900
    Go-Page3
    Start-Sleep -Milliseconds 600
    $traceLines = Get-FgTrace
    $logLines = Invoke-Adb @("logcat", "-b", "main", "-d") | Select-String -Pattern $fgTagRegex
    $count = ($traceLines | Measure-Object).Count + ($logLines | Measure-Object).Count
    return [pscustomobject]@{ Count = $count; Trace = $traceLines }
}

# Capture dynamic Device Admin row coordinates BEFORE rebind/canary (Test Validity Rule 1: never run uiautomator dump during measured batches)
$devAdminCoords = Resolve-DeviceAdminRowCoords -OutFile (Join-Path $outDir "devadmin_fixture.xml")
Write-Host "RESOLVED_DEVADMIN_COORDS: Neighbor=($($devAdminCoords.Neighbor[0]),$($devAdminCoords.Neighbor[1])) [$($devAdminCoords.NeighborLabel)] FocusGuard=($($devAdminCoords.FocusGuard[0]),$($devAdminCoords.FocusGuard[1]))"

$perms = Get-PermStatus
Write-Host "PERMS_AFTER_INSTALL: A11y=$($perms.A11yOn) Admin=$($perms.AdminOn)"

# Rebind after fixture uiautomator dump (or dropped A11y after update) before running CANARY and measured batches
Rebind-FocusGuardA11y
Enable-FgDebugLogs

$canary = Check-Canary
if ($canary.Count -eq 0) {
    Write-Host "CANARY=0 -> Service bound-but-inert; rebinding once..."
    Rebind-FocusGuardA11y
    Enable-FgDebugLogs
    $canary = Check-Canary
}
Write-Host "CANARY_EVENTS=$($canary.Count)"
if ($canary.Count -eq 0) {
    Write-Host "BATCH_INVALID: Service still receiving 0 accessibility events after rebind."
    exit 2
}

$fgPoint = $null
$boundsMatch = ($canary.Trace | Select-String -Pattern "Launcher\.bounds rect=Rect\((\d+),\s*(\d+)\s*-\s*(\d+),\s*(\d+)\)" | Select-Object -Last 1)
if ($boundsMatch) {
    $l = [int]$boundsMatch.Matches[0].Groups[1].Value
    $t = [int]$boundsMatch.Matches[0].Groups[2].Value
    $r = [int]$boundsMatch.Matches[0].Groups[3].Value
    $b = [int]$boundsMatch.Matches[0].Groups[4].Value
    $fgPoint = @([int](($l + $r) / 2), [int](($t + $b) / 2))
} elseif (-not $SkipLauncherBatches) {
    Write-Host "BATCH_INVALID: FocusGuard launcher icon bounds were not observed in the canary trace."
    exit 2
}
if ($fgPoint) {
    Write-Host "RESOLVED_FG_COORDS=($($fgPoint[0]),$($fgPoint[1]))"
}

$launcherScoreFailed = $false
if (-not $SkipLauncherBatches) {
    Clear-FgTrace
    Go-Page3
    $hBlocked = 0
    for ($i = 1; $i -le $LauncherHoldRuns; $i++) {
        $prevBlocks = ((Get-FgTrace) | Select-String -Pattern "Overlay\.onAttached isAttached=True").Count
        Invoke-Adb @("shell", "input", "swipe", "$($fgPoint[0])", "$($fgPoint[1])", "$($fgPoint[0])", "$($fgPoint[1])", "850") | Out-Null
        Start-Sleep -Milliseconds 1400
        $traceNow = Get-FgTrace
        $nowBlocks = ($traceNow | Select-String -Pattern "Overlay\.onAttached isAttached=True").Count
        $hit = ($nowBlocks -gt $prevBlocks)
        if ($hit) { $hBlocked++ }
        Write-Host "H[$i/$LauncherHoldRuns]=$(if($hit){'BLOCKED'}else{'MISS'})"
        if (-not $hit) {
            Invoke-Adb @("shell", "screencap", "-p", "/sdcard/h_miss_$i.png") | Out-Null
            Invoke-Adb @("pull", "/sdcard/h_miss_$i.png", (Join-Path $outDir "h_miss_$i.png")) | Out-Null
            Invoke-Adb @("shell", "rm", "/sdcard/h_miss_$i.png") | Out-Null
        }
        Invoke-Adb @("shell", "input", "keyevent", "4") | Out-Null
        Wait-OverlayClear
        Go-Page3
    }
    Get-FgTrace | Out-File -Encoding utf8 (Join-Path $outDir "h_trace.txt")

    # Test ALL non-FG slots on Page 3 + Page 1 Alarmy (918,280)
    $allRow1 = @(
        @(159, 280, "Col1_Scrpy"),
        @(412, 280, "Col2_Zupee"),
        @(665, 280, "Col3_Chess"),
        @(918, 280, "Col4")
    )
    $p3Neighbors = $allRow1 | Where-Object { [Math]::Abs($_[0] - $fgPoint[0]) -gt 80 }
    Clear-FgTrace
    $nFalse = 0
    $nTotal = 0
    foreach ($slot in $p3Neighbors) {
        Go-Page3
        $slotFalse = 0
        for ($j = 1; $j -le $NeighborHoldRunsPerApp; $j++) {
            $nTotal++
            $prevBlocks = ((Get-FgTrace) | Select-String -Pattern "Overlay\.onAttached isAttached=True").Count
            Invoke-Adb @("shell", "input", "swipe", "$($slot[0])", "$($slot[1])", "$($slot[0])", "$($slot[1])", "850") | Out-Null
            Start-Sleep -Milliseconds 1100
            $nowBlocks = ((Get-FgTrace) | Select-String -Pattern "Overlay\.onAttached isAttached=True").Count
            if ($nowBlocks -gt $prevBlocks) { $slotFalse++; $nFalse++ }
            Invoke-Adb @("shell", "input", "keyevent", "4") | Out-Null
            Start-Sleep -Milliseconds 450
            Wait-OverlayClear
        }
        Write-Host "N_$($slot[2])=$slotFalse/$NeighborHoldRunsPerApp false"
    }
    Go-Page1
    $p1False = 0
    for ($k = 1; $k -le $NeighborHoldRunsPerApp; $k++) {
        $nTotal++
        $prevBlocks = ((Get-FgTrace) | Select-String -Pattern "Overlay\.onAttached isAttached=True").Count
        Invoke-Adb @("shell", "input", "swipe", "918", "280", "918", "280", "850") | Out-Null
        Start-Sleep -Milliseconds 1100
        $nowBlocks = ((Get-FgTrace) | Select-String -Pattern "Overlay\.onAttached isAttached=True").Count
        if ($nowBlocks -gt $prevBlocks) { $p1False++; $nFalse++ }
        Invoke-Adb @("shell", "input", "keyevent", "4") | Out-Null
        Start-Sleep -Milliseconds 450
        Wait-OverlayClear
        Go-Page1
    }
    Write-Host "N_P1_Alarmy=$p1False/$NeighborHoldRunsPerApp false"
    $nTrace = Get-FgTrace
    $nTrace | Out-File -Encoding utf8 (Join-Path $outDir "n_trace.txt")
    $watchdogHits = (($nTrace + (Get-Content (Join-Path $outDir "h_trace.txt"))) | Select-String -Pattern "WATCHDOG").Count
    $launcherScore = if ($LauncherHoldRuns -gt 0) { [Math]::Round(100.0 * $hBlocked / $LauncherHoldRuns, 1) } else { 0 }
    Write-Host "SCORE_LAUNCHER: H=$hBlocked/$LauncherHoldRuns H_SCORE=$launcherScore% N_FALSE=$nFalse/$nTotal WATCHDOG=$watchdogHits"
    if ($launcherScore -lt 95) { $launcherScoreFailed = $true }
}

# A: Accessibility Settings (Neighbor Alarmy (500,720) + FocusGuard (500,1100))
Wait-OverlayClear
Go-Page1

Clear-FgTrace
Invoke-Adb @("shell", "am start -W -S -a android.settings.ACCESSIBILITY_SETTINGS") | Out-Null
Start-Sleep -Milliseconds 1100
Invoke-Adb @("shell", "input", "swipe", "540", "1900", "540", "500", "300") | Out-Null; Start-Sleep -Milliseconds 400
Invoke-Adb @("shell", "input", "swipe", "540", "1900", "540", "500", "300") | Out-Null; Start-Sleep -Milliseconds 700
Invoke-Adb @("shell", "input", "tap", "500", "720") | Out-Null
Start-Sleep -Milliseconds 1000
$nA11yTrace = Get-FgTrace
$nA11yFocus = (Invoke-Adb @("shell", "dumpsys", "window") | Select-String -Pattern "mCurrentFocus") -join " | "
$nA11yBlocked = (($nA11yTrace | Select-String -Pattern "Overlay\.addView SUCCESS").Count -gt 0) -or ($nA11yFocus -match "Launcher")

Clear-FgTrace
Invoke-Adb @("shell", "am start -W -S -a android.settings.ACCESSIBILITY_SETTINGS") | Out-Null
Start-Sleep -Milliseconds 1100
Invoke-Adb @("shell", "input", "swipe", "540", "1900", "540", "500", "300") | Out-Null; Start-Sleep -Milliseconds 400
Invoke-Adb @("shell", "input", "swipe", "540", "1900", "540", "500", "300") | Out-Null; Start-Sleep -Milliseconds 700
Invoke-Adb @("shell", "input", "tap", "500", "1100") | Out-Null
Start-Sleep -Milliseconds 1400
$fgA11yTrace = Get-FgTrace
$fgA11yFocus = (Invoke-Adb @("shell", "dumpsys", "window") | Select-String -Pattern "mCurrentFocus") -join " | "
$fgA11yOverlay = (($fgA11yTrace | Select-String -Pattern "Overlay\.addView SUCCESS|Overlay\.onAttached").Count -gt 0)
$fgA11yBlocked = $fgA11yOverlay -or ($fgA11yFocus -match "Launcher")
Write-Host "A_NEIGHBOR_FALSE=$nA11yBlocked (N_FOCUS=$nA11yFocus) | A_FG_BLOCKED=$fgA11yBlocked | A_OVERLAY=$fgA11yOverlay | A_FOCUS=$fgA11yFocus"
Wait-OverlayClear

# D: Device Admin Settings (dynamically resolved Neighbor + FocusGuard rows)
Go-Page1
Clear-FgTrace
Invoke-Adb @("shell", 'am start -W -S -n "com.android.settings/.Settings\$DeviceAdminSettingsActivity"') | Out-Null
Start-Sleep -Milliseconds 1200
Invoke-Adb @("shell", "input", "tap", "$($devAdminCoords.Neighbor[0])", "$($devAdminCoords.Neighbor[1])") | Out-Null
Start-Sleep -Milliseconds 1100
$nAdminTrace = Get-FgTrace
$nAdminFocus = (Invoke-Adb @("shell", "dumpsys", "window") | Select-String -Pattern "mCurrentFocus") -join " | "
$nAdminBlocked = (($nAdminTrace | Select-String -Pattern "Overlay\.addView SUCCESS").Count -gt 0) -or ($nAdminFocus -match "Launcher")

Clear-FgTrace
Invoke-Adb @("shell", 'am start -W -S -n "com.android.settings/.Settings\$DeviceAdminSettingsActivity"') | Out-Null
Start-Sleep -Milliseconds 1100
Invoke-Adb @("shell", "input", "tap", "$($devAdminCoords.FocusGuard[0])", "$($devAdminCoords.FocusGuard[1])") | Out-Null
Start-Sleep -Milliseconds 1400
$fgAdminTrace = Get-FgTrace
$fgAdminFocus = (Invoke-Adb @("shell", "dumpsys", "window") | Select-String -Pattern "mCurrentFocus") -join " | "
$wake = (Invoke-Adb @("shell", "dumpsys", "power") | Select-String -Pattern "mWakefulness=") -join " "
$keyguard = (Invoke-Adb @("shell", "dumpsys", "window") | Select-String -Pattern "isStatusBarKeyguard|mShowingLockscreen") -join " "
$fgAdminOverlay = (($fgAdminTrace | Select-String -Pattern "Overlay\.addView SUCCESS|Overlay\.onAttached").Count -gt 0)
$fgAdminBlocked = $fgAdminOverlay -or ($fgAdminFocus -match "Launcher")
Write-Host "D_NEIGHBOR_FALSE=$nAdminBlocked (N_FOCUS=$nAdminFocus) | D_FG_BLOCKED=$fgAdminBlocked | D_OVERLAY=$fgAdminOverlay | WAKE=$wake | KEYGUARD=$keyguard | D_FOCUS=$fgAdminFocus"
Wait-OverlayClear
Go-Page1

if ($launcherScoreFailed) {
    Write-Host "AUDIT_FAIL: launcher-hold score is below the required 95%."
    exit 3
}
