param(
    [string]$DeviceId = "10BE952T97002LD",
    [int]$ReelsRuns = 20,
    [int]$FeedNegativeActions = 30
)

$ErrorActionPreference = "Continue"

function Invoke-Adb {
    param([string[]]$AdbArgs)
    if ($DeviceId) { & adb -s $DeviceId @AdbArgs } else { & adb @AdbArgs }
}

function Clear-Trace {
    Invoke-Adb @("logcat", "-c") | Out-Null
    Invoke-Adb @("shell", "run-as", "com.focusguard.app", "rm", "-f", "files/fg_trace.log") | Out-Null
    Invoke-Adb @("shell", "run-as", "com.focusguard.app", "touch", "files/fg_trace.log") | Out-Null
}

function Get-Trace {
    $fileTrace = Invoke-Adb @("shell", "run-as com.focusguard.app cat files/fg_trace.log") 2>$null
    $logTrace = Invoke-Adb @("logcat", "-d", "-v", "time") | Select-String -Pattern "FG:" | ForEach-Object { $_.Line }
    return @($fileTrace) + @($logTrace)
}

function Wait-OverlayClear {
    for ($w = 0; $w -lt 25; $w++) {
        $win = (Invoke-Adb @("shell", "dumpsys", "window", "windows") | Select-String -Pattern "com\.focusguard\.app.*type=2032|FocusGuardOverlay")
        if (($win | Measure-Object).Count -eq 0) { break }
        Start-Sleep -Milliseconds 400
    }
    Start-Sleep -Milliseconds 250
}

function Enable-FgDebugLogs {
    Invoke-Adb @("shell", "setprop log.tag.FG:Launcher D; setprop log.tag.FG:Settings D; setprop log.tag.FG:Service D; setprop log.tag.FG:Trace W; setprop log.tag.FGBlockOverlay D") | Out-Null
}

function Check-Canary {
    Enable-FgDebugLogs
    Clear-Trace
    Invoke-Adb @("shell", "am start -W -S -a android.settings.SETTINGS >/dev/null 2>&1") | Out-Null
    Start-Sleep -Milliseconds 900
    Invoke-Adb @("shell", "input keyevent 3 >/dev/null 2>&1") | Out-Null
    Start-Sleep -Milliseconds 500
    Invoke-Adb @("shell", "input swipe 900 1200 150 1200 200 >/dev/null 2>&1") | Out-Null
    Start-Sleep -Milliseconds 600
    Invoke-Adb @("shell", "input swipe 900 1200 150 1200 200 >/dev/null 2>&1") | Out-Null
    Start-Sleep -Milliseconds 800
    $tr = Get-Trace
    return (($tr | Where-Object { $_ -and $_.Trim().Length -gt 0 } | Measure-Object).Count)
}

Write-Host "=== CANARY CHECK ==="
$a11yBefore = ((Invoke-Adb @("shell", "settings --user 0 get secure enabled_accessibility_services")) -join "").Trim()
Write-Host "A11Y_BOUND=$($a11yBefore -like '*com.focusguard.app*')"
$canaryCount = Check-Canary
if ($canaryCount -eq 0) {
    Write-Host "CANARY=0 -> rebinding FocusGuard accessibility service once..."
    $svc = "com.focusguard.app/com.focusguard.app.service.FocusGuardAccessibilityService"
    $others = ($a11yBefore -split ":" | Where-Object { $_ -and $_ -ne "null" -and $_ -ne $svc }) -join ":"
    if ([string]::IsNullOrEmpty($others)) {
        Invoke-Adb @("shell", "settings --user 0 delete secure enabled_accessibility_services") | Out-Null
    } else {
        Invoke-Adb @("shell", "settings --user 0 put secure enabled_accessibility_services $others") | Out-Null
    }
    Start-Sleep -Milliseconds 1000
    $newVal = if ($others) { "$others`:$svc" } else { $svc }
    Invoke-Adb @("shell", "settings --user 0 put secure enabled_accessibility_services $newVal") | Out-Null
    Invoke-Adb @("shell", "settings --user 0 put secure accessibility_enabled 1") | Out-Null
    Start-Sleep -Milliseconds 2500
    $canaryCount = Check-Canary
}
Write-Host "CANARY_EVENTS=$canaryCount"
if ($canaryCount -eq 0) {
    Write-Host "BATCH_INVALID: Accessibility service not receiving events."
    exit 2
}

Write-Host "=== RUNTIME HEALTH & STATE ==="
$usagePerm = (Invoke-Adb @("shell", "appops", "get", "com.focusguard.app", "GET_USAGE_STATS")) -join " "
Write-Host "USAGE_ACCESS=$usagePerm"
$memLines = Invoke-Adb @("shell", "dumpsys", "meminfo", "com.focusguard.app") | Select-String -Pattern "TOTAL PSS|TOTAL:"
Write-Host ("MEMINFO=" + (($memLines | Select-Object -First 2) -join " | "))
$crashLines = Invoke-Adb @("shell", "logcat", "-d", "-b", "crash") | Select-String -Pattern "FATAL EXCEPTION|Process: com.focusguard.app"
Write-Host ("CRASH_HITS=" + ($crashLines | Measure-Object).Count)
$syncPrefs = Invoke-Adb @("shell", "run-as", "com.focusguard.app", "cat", "shared_prefs/focusguard_sync_cache.xml") 2>$null
$syncFlags = $syncPrefs | Select-String -Pattern "block_unsupported_browsers|cached_active_time_limits_count|block_facebook_reels|is_challenge_active"
Write-Host ("SYNC_CACHE=" + (($syncFlags | ForEach-Object { $_.Line.Trim() }) -join " ; "))

Write-Host "`n=== FEATURE 1: FACEBOOK REELS ($ReelsRuns runs, wait-overlay-clear + immediate reopen) ==="
$reelsBlocked = 0
$reelLatenciesMs = @()
for ($i = 1; $i -le $ReelsRuns; $i++) {
    Wait-OverlayClear
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 400
    Invoke-Adb @("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "fb://feed", "com.facebook.katana") | Out-Null
    Start-Sleep -Milliseconds 1200
    Invoke-Adb @("shell", "input", "swipe", "540", "700", "540", "1700", "200") | Out-Null
    Start-Sleep -Milliseconds 700
    Invoke-Adb @("shell", "input", "tap", "250", "290") | Out-Null
    Start-Sleep -Milliseconds 800
    Clear-Trace
    Invoke-Adb @("shell", "input", "tap", "90", "290") | Out-Null
    Start-Sleep -Milliseconds 2100
    $trace = Get-Trace
    $hit = (($trace | Select-String -Pattern "Reel\.blocked|Overlay\.addView SUCCESS").Count -gt 0)
    if ($hit) { $reelsBlocked++ }
    $reelEvent = $trace | Select-String -Pattern '^(\d+) \| Reel\.blocked' | Select-Object -First 1
    $overlayAdded = $trace | Select-String -Pattern '^(\d+) \| Overlay\.addView SUCCESS' | Select-Object -First 1
    if ($reelEvent -and $overlayAdded) {
        $eventMs = [long]$reelEvent.Matches[0].Groups[1].Value
        $addedMs = [long]$overlayAdded.Matches[0].Groups[1].Value
        if ($addedMs -ge $eventMs) { $reelLatenciesMs += ($addedMs - $eventMs) }
    }
    Write-Host "REEL[$i/$ReelsRuns]=$hit"
    Wait-OverlayClear
}
Write-Host "FEATURE1_REELS_BLOCKED=$reelsBlocked/$ReelsRuns"
if ($reelLatenciesMs.Count -gt 0) {
    $sortedLatencies = @($reelLatenciesMs | Sort-Object)
    $p95Index = [Math]::Ceiling(0.95 * $sortedLatencies.Count) - 1
    $p50Index = [Math]::Ceiling(0.50 * $sortedLatencies.Count) - 1
    Write-Host "B9_REEL_TO_WINDOW_ADD_MS: N=$($sortedLatencies.Count) P50=$($sortedLatencies[$p50Index]) P95=$($sortedLatencies[$p95Index]) MAX=$($sortedLatencies[-1])"
} else {
    Write-Host "B9_REEL_TO_WINDOW_ADD_MS: UNMEASURED (no matched detection/addView pairs)"
}

Write-Host "`n=== FEATURE 1: FACEBOOK NON-REELS NEGATIVES ($FeedNegativeActions actions) ==="
Wait-OverlayClear
Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
Start-Sleep -Milliseconds 500
Invoke-Adb @("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "fb://feed", "com.facebook.katana") | Out-Null
Start-Sleep -Milliseconds 1500
Invoke-Adb @("shell", "input", "swipe", "540", "700", "540", "1700", "200") | Out-Null
Start-Sleep -Milliseconds 700
# Switch explicitly to Feed tab (250,290) first
Invoke-Adb @("shell", "input", "tap", "250", "290") | Out-Null
Start-Sleep -Milliseconds 1000

Clear-Trace
$tabs = @("415,290", "580,290", "745,290", "910,290", "250,290")
for ($j = 1; $j -le $FeedNegativeActions; $j++) {
    if ($j % 6 -eq 0) {
        $xy = $tabs[($j / 6 - 1) % $tabs.Count] -split ","
        Invoke-Adb @("shell", "input", "swipe", "540", "700", "540", "1700", "200") | Out-Null
        Start-Sleep -Milliseconds 500
        Invoke-Adb @("shell", "input", "tap", $xy[0], $xy[1]) | Out-Null
        Start-Sleep -Milliseconds 900
    } else {
        Invoke-Adb @("shell", "input", "swipe", "540", "1500", "540", "700", "220") | Out-Null
        Start-Sleep -Milliseconds 650
    }
}
$negTrace = Get-Trace
$negHits = ($negTrace | Select-String -Pattern "Reel\.blocked").Count
Write-Host "FEATURE1_NON_REELS_FALSE_BLOCKS=$negHits/$FeedNegativeActions"
Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
Start-Sleep -Milliseconds 600

Write-Host "`n=== FEATURE 3: SUPPORTED BROWSERS & NON-BROWSERS ==="
$supportedBrowsers = @("com.android.chrome", "com.brave.browser")
$supportedFalse = 0
foreach ($pkg in $supportedBrowsers) {
    Clear-Trace
    Invoke-Adb @("shell", "am", "start", "-a", "android.intent.action.VIEW", "-d", "https://example.com", $pkg) | Out-Null
    Start-Sleep -Milliseconds 1600
    $t = Get-Trace
    $blk = (($t | Select-String -Pattern "BrowserGuard\.blocked|Overlay\.addView SUCCESS").Count -gt 0)
    if ($blk) { $supportedFalse++ }
    Write-Host "SUPPORTED_BROWSER[$pkg]_BLOCKED=$blk"
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 500
}

$nonBrowsers = @(
    "com.android.settings",
    "com.android.vending",
    "com.google.android.youtube",
    "com.facebook.katana",
    "com.google.android.apps.photos",
    "com.android.deskclock",
    "com.android.dialer",
    "com.android.contacts",
    "com.google.android.calendar",
    "com.android.bbkcalculator"
)
$nonBrowserFalse = 0
foreach ($pkg in $nonBrowsers) {
    Clear-Trace
    Invoke-Adb @("shell", "monkey", "-p", $pkg, "-c", "android.intent.category.LAUNCHER", "1") | Out-Null
    Start-Sleep -Milliseconds 1200
    $t = Get-Trace
    $blk = (($t | Select-String -Pattern "BrowserGuard\.blocked").Count -gt 0)
    if ($blk) { $nonBrowserFalse++ }
    Write-Host "NON_BROWSER[$pkg]_BROWSER_BLOCKED=$blk"
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 400
}
Write-Host "FEATURE3_SUPPORTED_FALSE=$supportedFalse/$($supportedBrowsers.Count) | FEATURE3_NONBROWSER_FALSE=$nonBrowserFalse/$($nonBrowsers.Count)"

Write-Host "`n=== FEATURE 3: UNSUPPORTED BROWSERS (when block_unsupported_browsers_enabled=true) ==="
$unsupportedBrowsers = @(
    @{ Pkg = "com.kiwibrowser.browser"; Cmd = "monkey -p com.kiwibrowser.browser -c android.intent.category.LAUNCHER 1" },
    @{ Pkg = "com.xsafe.browser"; Cmd = "am start -W -n com.xsafe.browser/app.browser.main.BrowserActivity" },
    @{ Pkg = "com.xbrowser.play"; Cmd = "monkey -p com.xbrowser.play -c android.intent.category.LAUNCHER 1" }
)
$unsupportedBlocked = 0
foreach ($entry in $unsupportedBrowsers) {
    $pkg = $entry.Pkg
    Wait-OverlayClear
    Clear-Trace
    Invoke-Adb @("shell", $entry.Cmd) | Out-Null
    Start-Sleep -Milliseconds 1800
    $t = Get-Trace
    $blk = (($t | Select-String -Pattern "Browser\.blocked|Overlay\.addView SUCCESS").Count -gt 0)
    if ($blk) { $unsupportedBlocked++ }
    Write-Host "UNSUPPORTED_BROWSER[$pkg]_BLOCKED=$blk"
    Wait-OverlayClear
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 600
}
Write-Host "FEATURE3_UNSUPPORTED_BLOCKED=$unsupportedBlocked/$($unsupportedBrowsers.Count)"

Write-Host "`n=== FEATURE 4: USAGE STATS SNAPSHOT ==="
$usageSummary = Invoke-Adb @("shell", "dumpsys", "usagestats") | Select-String -Pattern "package=com\.android\.chrome|package=com\.facebook\.katana|package=com\.android\.settings" | Select-Object -First 6
$usageSummary | ForEach-Object { Write-Host ("USAGESTATS: " + $_.Line.Trim()) }
