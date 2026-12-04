param(
    [string]$DeviceId = "",
    [ValidateRange(1, 100)][int]$Runs = 5,
    [switch]$Full,
    [switch]$OnlyNeighbors,
    [string]$Package = ""
)

$ErrorActionPreference = "Continue"
. (Join-Path $PSScriptRoot "Resolve-Package.ps1")
$packageName = Resolve-FocusGuardPackage -Package $Package -DeviceId $DeviceId
$serviceName = "$packageName/com.focusguard.app.service.FocusGuardAccessibilityService"
$launcherRuns = if ($Full) { 20 } else { $Runs }
$neighborRuns = if ($OnlyNeighbors) { 5 } elseif ($Full) { 10 } else { [Math]::Min(3, $Runs) }
$settingsRuns = if ($Full) { 1 } else { 2 }
$results = [System.Collections.Generic.List[object]]::new()

function Invoke-Adb {
    param([string[]]$AdbArgs)
    if ($DeviceId) { & adb -s $DeviceId @AdbArgs 2>$null } else { & adb @AdbArgs 2>$null }
}

function Add-Result {
    param([string]$Check, [string]$Status, [string]$Evidence)
    $script:results.Add([pscustomobject]@{ Check = $Check; Status = $Status; Evidence = $Evidence })
    Write-Host "$Check $Status $Evidence"
}

function Clear-Trace {
    Invoke-Adb @("logcat", "-c") | Out-Null
    Invoke-Adb @("shell", "run-as $packageName sh -c 'rm -f files/fg_trace.log && touch files/fg_trace.log'") | Out-Null
}

function Get-Trace { return @(Invoke-Adb @("shell", "run-as", $packageName, "cat", "files/fg_trace.log")) }

function Rebind-AccessibilityService {
    $current = ((Invoke-Adb @("shell", "settings", "--user", "0", "get", "secure", "enabled_accessibility_services")) -join "").Trim()
    $others = ($current -split ":" | Where-Object { $_ -and $_ -ne "null" -and $_ -ne $serviceName }) -join ":"
    if ($others) {
        Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "enabled_accessibility_services", $others) | Out-Null
    } else {
        Invoke-Adb @("shell", "settings", "--user", "0", "delete", "secure", "enabled_accessibility_services") | Out-Null
    }
    Start-Sleep -Milliseconds 800
    $enabled = if ($others) { "$others`:$serviceName" } else { $serviceName }
    Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "enabled_accessibility_services", $enabled) | Out-Null
    Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "accessibility_enabled", "1") | Out-Null
    Start-Sleep -Milliseconds 2200
}

function Go-Page1 {
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 700
}

function Go-Page3 {
    Go-Page1
    1..2 | ForEach-Object {
        Invoke-Adb @("shell", "input", "swipe", "900", "1200", "150", "1200", "200") | Out-Null
        Start-Sleep -Milliseconds 700
    }
}

function Wait-OverlayClear {
    for ($attempt = 0; $attempt -lt 20; $attempt++) {
        $overlay = Invoke-Adb @("shell", "dumpsys", "window", "windows") |
            Select-String -Pattern "$([regex]::Escape($packageName)).*type=2032|FocusGuardOverlay"
        if (-not $overlay) { return }
        Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_BACK") | Out-Null
        Start-Sleep -Milliseconds 350
    }
}

function Get-OverlayHit { return (Get-Trace | Select-String -Pattern "Overlay\.addView SUCCESS|Launcher\.handle").Count -gt 0 }

if ((Invoke-Adb @("get-state") | Out-String).Trim() -ne "device") {
    Add-Result "DEVICE" "UNTESTED" "adb device unavailable"
    $results | Format-Table -AutoSize
    exit 2
}

Invoke-Adb @("shell", "setprop", "log.tag.FG:Trace", "W") | Out-Null
Rebind-AccessibilityService
Clear-Trace; Go-Page3
if ((Get-Trace).Count -eq 0) {
    Rebind-AccessibilityService
    Clear-Trace; Go-Page3
}
if ((Get-Trace).Count -eq 0) {
    Add-Result "CANARY" "FAIL" "no accessibility events after rebind"
    $results | Format-Table -AutoSize
    exit 2
}
Add-Result "CANARY" "PASS" "service receiving events"

$focusPoint = @(918, 280)
$bounds = Get-Trace | Select-String -Pattern "Launcher\.bounds rect=Rect\((\d+),\s*(\d+)\s*-\s*(\d+),\s*(\d+)\)" | Select-Object -Last 1
if ($bounds) {
    $match = $bounds.Matches[0]
    $focusPoint = @(
        [int](([int]$match.Groups[1].Value + [int]$match.Groups[3].Value) / 2),
        [int](([int]$match.Groups[2].Value + [int]$match.Groups[4].Value) / 2)
    )
}

if (-not $OnlyNeighbors) {
    $launcherHits = 0
    for ($run = 1; $run -le $launcherRuns; $run++) {
        Wait-OverlayClear; Go-Page3; Clear-Trace
        Invoke-Adb @("shell", "input", "swipe", "$($focusPoint[0])", "$($focusPoint[1])", "$($focusPoint[0])", "$($focusPoint[1])", "850") | Out-Null
        Start-Sleep -Milliseconds 1400
        if (Get-OverlayHit) { $launcherHits++ }
    }
    Add-Result "LAUNCHER_HOLD" $(if ($launcherHits -eq $launcherRuns) { "PASS" } else { "FAIL" }) "$launcherHits/$launcherRuns blocked"
}

$neighbors = @(
    @{ Name = "P3_C1"; Page = 3; X = 159; Y = 280 },
    @{ Name = "P3_C2"; Page = 3; X = 412; Y = 280 },
    @{ Name = "P3_C3"; Page = 3; X = 665; Y = 280 },
    @{ Name = "P1_C4"; Page = 1; X = 918; Y = 280 }
) | Where-Object { $_.Page -eq 1 -or [Math]::Abs($_.X - $focusPoint[0]) -gt 80 }
$neighborFalse = 0
foreach ($neighbor in $neighbors) {
    for ($run = 1; $run -le $neighborRuns; $run++) {
        Wait-OverlayClear
        if ($neighbor.Page -eq 3) { Go-Page3 } else { Go-Page1 }
        Clear-Trace
        Invoke-Adb @("shell", "input", "swipe", "$($neighbor.X)", "$($neighbor.Y)", "$($neighbor.X)", "$($neighbor.Y)", "850") | Out-Null
        Start-Sleep -Milliseconds 1100
        if (Get-OverlayHit) { $neighborFalse++ }
        Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_BACK") | Out-Null
    }
}
$neighborTotal = $neighbors.Count * $neighborRuns
Add-Result "NEIGHBOR_HOLDS" $(if ($neighborFalse -eq 0) { "PASS" } else { "FAIL" }) "falseBlocks=$neighborFalse/$neighborTotal"

if (-not $OnlyNeighbors) {
    $a11yHits = 0
    for ($run = 1; $run -le $settingsRuns; $run++) {
        Wait-OverlayClear; Clear-Trace
        Invoke-Adb @("shell", "am", "start", "-W", "-S", "-a", "android.settings.ACCESSIBILITY_SETTINGS") | Out-Null
        Start-Sleep -Milliseconds 1000
        1..2 | ForEach-Object {
            Invoke-Adb @("shell", "input", "swipe", "540", "1900", "540", "500", "300") | Out-Null
            Start-Sleep -Milliseconds 450
        }
        Invoke-Adb @("shell", "input", "tap", "500", "1100") | Out-Null
        Start-Sleep -Milliseconds 1400
        if (Get-OverlayHit) { $a11yHits++ }
    }
    Add-Result "ACCESSIBILITY_PAGE" $(if ($a11yHits -eq $settingsRuns) { "PASS" } else { "FAIL" }) "$a11yHits/$settingsRuns blocked"

    $adminHits = 0
    for ($run = 1; $run -le $settingsRuns; $run++) {
        Wait-OverlayClear; Clear-Trace
        Invoke-Adb @("shell", "am", "start", "-W", "-S", "-n", 'com.android.settings/.Settings$DeviceAdminSettingsActivity') | Out-Null
        Start-Sleep -Milliseconds 1200
        Invoke-Adb @("shell", "input", "tap", "540", "994") | Out-Null
        Start-Sleep -Milliseconds 1400
        if (Get-OverlayHit) { $adminHits++ }
    }
    Add-Result "DEVICE_ADMIN" $(if ($adminHits -eq $settingsRuns) { "PASS" } else { "FAIL" }) "$adminHits/$settingsRuns blocked"
}

$failures = @($results | Where-Object Status -eq "FAIL").Count
Write-Host "SUMMARY checks=$($results.Count) failures=$failures mode=$(if ($Full) { 'FULL' } else { 'SMOKE' })"
$results | Format-Table -AutoSize
if ($failures -gt 0) { exit 1 }
