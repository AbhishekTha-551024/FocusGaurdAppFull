param(
    [string]$DeviceId = "",
    [ValidateRange(30, 1800)][int]$IdleSeconds = 300,
    [string]$BlockedPackage = "com.zupee.free",
    [int]$SettingsTabX = 900,
    [int]$SettingsTabY = 2200,
    [int]$PickerX = 540,
    [int]$PickerY = 700,
    [string]$Package = ""
)

$ErrorActionPreference = "Continue"
. (Join-Path $PSScriptRoot "Resolve-Package.ps1")
$packageName = Resolve-FocusGuardPackage -Package $Package -DeviceId $DeviceId
$component = "$packageName/com.focusguard.app.ui.onboarding.OnboardingActivity"
$serviceName = "$packageName/com.focusguard.app.service.FocusGuardAccessibilityService"
$repoRoot = Split-Path -Parent $PSScriptRoot
$rows = [System.Collections.Generic.List[object]]::new()

function Invoke-Adb {
    param([string[]]$AdbArgs)
    if ($DeviceId) { & adb -s $DeviceId @AdbArgs 2>$null } else { & adb @AdbArgs 2>$null }
}

function Add-Row {
    param([string]$Area, [string]$Metric, [string]$Value, [string]$Note = "")
    $script:rows.Add([pscustomobject]@{ Area = $Area; Metric = $Metric; Value = $Value; Note = $Note })
}

function Get-Percentile {
    param([double[]]$Values, [int]$Percentile)
    if (-not $Values -or $Values.Count -eq 0) { return 0 }
    $sorted = @($Values | Sort-Object)
    $index = [Math]::Ceiling(($Percentile / 100.0) * $sorted.Count) - 1
    return $sorted[[Math]::Max(0, [Math]::Min($index, $sorted.Count - 1))]
}

function Get-EnabledServices {
    return ((Invoke-Adb @("shell", "settings", "--user", "0", "get", "secure", "enabled_accessibility_services")) -join "").Trim()
}

function Rebind-AccessibilityService {
    param([string]$Previous)
    $others = ($Previous -split ":" | Where-Object { $_ -and $_ -ne "null" -and $_ -ne $serviceName }) -join ":"
    if ($others) {
        Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "enabled_accessibility_services", $others) | Out-Null
    } else {
        Invoke-Adb @("shell", "settings", "--user", "0", "delete", "secure", "enabled_accessibility_services") | Out-Null
    }
    Start-Sleep -Milliseconds 700
    $newValue = if ($others) { "$others`:$serviceName" } else { $serviceName }
    Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "enabled_accessibility_services", $newValue) | Out-Null
    Invoke-Adb @("shell", "settings", "--user", "0", "put", "secure", "accessibility_enabled", "1") | Out-Null
    Start-Sleep -Milliseconds 1800
}

function Get-Pid { return ((Invoke-Adb @("shell", "pidof", $packageName)) -join "").Trim().Split(" ")[0] }

function Get-CpuTicks {
    $processId = Get-Pid
    if (-not $processId) { return 0L }
    $stat = ((Invoke-Adb @("shell", "cat", "/proc/$processId/stat")) -join " ") -split " "
    if ($stat.Count -lt 15) { return 0L }
    return [long]$stat[13] + [long]$stat[14]
}

function Get-PackageUid {
    $line = Invoke-Adb @("shell", "dumpsys", "package", $packageName) | Select-String -Pattern "userId=(\d+)" | Select-Object -First 1
    if (-not $line) { return "" }
    return $line.Matches[0].Groups[1].Value
}

function Get-BatteryCounter {
    param([string]$Uid, [string]$Tag)
    if (-not $Uid) { return 0L }
    $total = 0L
    $lines = Invoke-Adb @("shell", "dumpsys", "batterystats", "--checkin") | Select-String -Pattern "^\d+,$Uid,l,$Tag,"
    foreach ($line in $lines) {
        foreach ($value in ($line.Line -split "," | Select-Object -Skip 4)) {
            $number = 0L
            if ([long]::TryParse($value, [ref]$number)) { $total += $number }
        }
    }
    return $total
}

function Get-AlarmCount {
    return @(Invoke-Adb @("shell", "dumpsys", "alarm") | Select-String -Pattern $packageName).Count
}

function Get-JobCount {
    return @(Invoke-Adb @("shell", "dumpsys", "jobscheduler", $packageName) | Select-String -Pattern "JOB #|$packageName").Count
}

function Get-Memory {
    $dump = @(Invoke-Adb @("shell", "dumpsys", "meminfo", $packageName))
    $total = $dump | Select-String -Pattern "TOTAL PSS:\s*(\d+)" | Select-Object -First 1
    if (-not $total) { $total = $dump | Select-String -Pattern "^\s*TOTAL\s+(\d+)" | Select-Object -First 1 }
    $activities = $dump | Select-String -Pattern "Activities:\s*(\d+)" | Select-Object -First 1
    $views = $dump | Select-String -Pattern "Views:\s*(\d+)" | Select-Object -First 1
    return [pscustomobject]@{
        PssKb = if ($total) { [int]$total.Matches[0].Groups[1].Value } else { 0 }
        Activities = if ($activities) { [int]$activities.Matches[0].Groups[1].Value } else { 0 }
        Views = if ($views) { [int]$views.Matches[0].Groups[1].Value } else { 0 }
    }
}

function Invoke-UiCycle {
    Invoke-Adb @("shell", "monkey", "-p", $packageName, "-c", "android.intent.category.LAUNCHER", "1") | Out-Null
    Start-Sleep -Milliseconds 900
    Invoke-Adb @("shell", "input", "tap", "$SettingsTabX", "$SettingsTabY") | Out-Null
    Start-Sleep -Milliseconds 700
    Invoke-Adb @("shell", "input", "tap", "$PickerX", "$PickerY") | Out-Null
    Start-Sleep -Milliseconds 700
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_BACK") | Out-Null
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    if ((Invoke-Adb @("shell", "pm", "path", $BlockedPackage) | Out-String).Trim().StartsWith("package:")) {
        Invoke-Adb @("shell", "monkey", "-p", $BlockedPackage, "-c", "android.intent.category.LAUNCHER", "1") | Out-Null
        Start-Sleep -Milliseconds 900
        Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_BACK") | Out-Null
    }
    Start-Sleep -Milliseconds 500
}

function Get-FrameTimesMs {
    $lines = @(Invoke-Adb @("shell", "dumpsys", "gfxinfo", $packageName, "framestats"))
    $header = $lines | Where-Object { $_ -match "^Flags,IntendedVsync" } | Select-Object -First 1
    if (-not $header) { return @() }
    $columns = $header -split ","
    $startIndex = [Array]::IndexOf($columns, "IntendedVsync")
    $endIndex = [Array]::IndexOf($columns, "FrameCompleted")
    $times = [System.Collections.Generic.List[double]]::new()
    foreach ($line in ($lines | Where-Object { $_ -match "^\d+,\d+" })) {
        $values = $line -split ","
        if ($values.Count -le [Math]::Max($startIndex, $endIndex)) { continue }
        $start = 0L; $end = 0L
        if ([long]::TryParse($values[$startIndex], [ref]$start) -and [long]::TryParse($values[$endIndex], [ref]$end) -and $end -gt $start) {
            $times.Add(($end - $start) / 1000000.0)
        }
    }
    return @($times)
}

$connected = ((Invoke-Adb @("get-state") | Out-String).Trim() -eq "device")
if ($connected) {
    $screen = (Invoke-Adb @("shell", "dumpsys", "power") | Select-String -Pattern "mWakefulness=Awake|Display Power: state=ON")
    Add-Row "STATE" "device" "connected" "screenOn=$([bool]$screen)"
    $coldTimes = [System.Collections.Generic.List[int]]::new()
    $rebinds = 0
    for ($run = 1; $run -le 3; $run++) {
        $enabledBefore = Get-EnabledServices
        Invoke-Adb @("shell", "am", "force-stop", $packageName) | Out-Null
        $start = Invoke-Adb @("shell", "am", "start", "-W", "-n", $component)
        $total = $start | Select-String -Pattern "TotalTime:\s*(\d+)" | Select-Object -First 1
        if ($total) { $coldTimes.Add([int]$total.Matches[0].Groups[1].Value) }
        if ((Get-EnabledServices) -notlike "*$serviceName*") { Rebind-AccessibilityService $enabledBefore; $rebinds++ }
    }
    Add-Row "START" "cold.TotalTimeMs" ($coldTimes -join ",") "median=$(Get-Percentile @($coldTimes) 50) rebinds=$rebinds"

    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    $uid = Get-PackageUid
    $cpuBefore = Get-CpuTicks; $alarmsBefore = Get-AlarmCount; $jobsBefore = Get-JobCount
    $batteryCpuBefore = Get-BatteryCounter $uid "cpu"; $batteryWakeBefore = Get-BatteryCounter $uid "wl"
    Start-Sleep -Seconds $IdleSeconds
    $cpuAfter = Get-CpuTicks; $alarmsAfter = Get-AlarmCount; $jobsAfter = Get-JobCount
    $batteryCpuAfter = Get-BatteryCounter $uid "cpu"; $batteryWakeAfter = Get-BatteryCounter $uid "wl"
    Add-Row "IDLE" "cpuTimeDeltaMs" ((($cpuAfter - $cpuBefore) * 10).ToString()) "window=${IdleSeconds}s"
    Add-Row "IDLE" "alarms/jobs.delta" "$($alarmsAfter-$alarmsBefore)/$($jobsAfter-$jobsBefore)" "records"
    Add-Row "IDLE" "battery.cpu/wakelock.delta" "$($batteryCpuAfter-$batteryCpuBefore)/$($batteryWakeAfter-$batteryWakeBefore)" "checkin units"

    $idleMemory = Get-Memory
    Add-Row "MEMORY" "idle" "$($idleMemory.PssKb)KB" "activities=$($idleMemory.Activities) views=$($idleMemory.Views)"
    1..5 | ForEach-Object { Invoke-UiCycle }
    $activeMemory = Get-Memory
    Add-Row "MEMORY" "after5Cycles" "$($activeMemory.PssKb)KB" "activities=$($activeMemory.Activities) views=$($activeMemory.Views)"

    Invoke-Adb @("shell", "dumpsys", "gfxinfo", $packageName, "reset") | Out-Null
    Invoke-Adb @("shell", "monkey", "-p", $packageName, "-c", "android.intent.category.LAUNCHER", "1") | Out-Null
    Start-Sleep -Milliseconds 900
    1..4 | ForEach-Object { Invoke-Adb @("shell", "input", "swipe", "540", "1700", "540", "500", "350") | Out-Null; Start-Sleep -Milliseconds 250 }
    Invoke-Adb @("shell", "input", "tap", "$SettingsTabX", "$SettingsTabY") | Out-Null
    1..4 | ForEach-Object { Invoke-Adb @("shell", "input", "swipe", "540", "1700", "540", "500", "350") | Out-Null; Start-Sleep -Milliseconds 250 }
    Invoke-Adb @("shell", "input", "swipe", "300", "1500", "820", "1200", "700") | Out-Null
    $frames = @(Get-FrameTimesMs)
    $janky = @($frames | Where-Object { $_ -gt 16.67 }).Count
    $jankPct = if ($frames.Count) { [Math]::Round($janky * 100.0 / $frames.Count, 2) } else { 0 }
    $p90 = Get-Percentile $frames 90
    $p95 = Get-Percentile $frames 95
    if ($frames.Count -eq 0) {
        $gfx = @(Invoke-Adb @("shell", "dumpsys", "gfxinfo", $packageName, "framestats"))
        $rendered = $gfx | Select-String -Pattern "Total frames rendered:\s*(\d+)" | Where-Object { [int]$_.Matches[0].Groups[1].Value -gt 0 } | Select-Object -First 1
        $jank = $gfx | Select-String -Pattern "Janky frames:\s*\d+\s*\(([\d.]+)%\)" | Where-Object { [double]$_.Matches[0].Groups[1].Value -gt 0 } | Select-Object -First 1
        $p90Line = $gfx | Select-String -Pattern "90th percentile:\s*(\d+)ms" | Where-Object { [int]$_.Matches[0].Groups[1].Value -lt 4950 } | Select-Object -First 1
        $p95Line = $gfx | Select-String -Pattern "95th percentile:\s*(\d+)ms" | Where-Object { [int]$_.Matches[0].Groups[1].Value -lt 4950 } | Select-Object -First 1
        if ($rendered) { $frames = 1..([int]$rendered.Matches[0].Groups[1].Value) }
        if ($jank) { $jankPct = [double]$jank.Matches[0].Groups[1].Value }
        if ($p90Line) { $p90 = [int]$p90Line.Matches[0].Groups[1].Value }
        if ($p95Line) { $p95 = [int]$p95Line.Matches[0].Groups[1].Value }
    }
    Add-Row "JANK" "frames" "$($frames.Count)" "janky=$jankPct% p90=${p90}ms p95=${p95}ms"
} else {
    Add-Row "DEVICE" "measurements" "UNTESTED" "adb device unavailable"
}

$debugApk = Join-Path $repoRoot "app\build\outputs\apk\debug\app-debug.apk"
$releaseApk = Join-Path $repoRoot "app\build\outputs\apk\release\app-release.apk"
if (-not (Test-Path $debugApk) -and $env:FOCUSGUARD_SUPPORT_SECRET) {
    Push-Location $repoRoot
    & .\gradlew.bat assembleDebug --no-daemon *> $null
    Pop-Location
}
Add-Row "APK" "debug" $(if (Test-Path $debugApk) { "{0:N0} bytes" -f (Get-Item $debugApk).Length } else { "UNTESTED" }) "assembleDebug output"
Add-Row "APK" "release" $(if (Test-Path $releaseApk) { "{0:N0} bytes" -f (Get-Item $releaseApk).Length } else { "UNTESTED" }) "release signing not configured"

$rows | Format-Table -AutoSize -Wrap
