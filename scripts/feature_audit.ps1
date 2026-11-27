param(
    [string]$DeviceId = "10BE952T97002LD",
    [int]$ReelsRuns = 10,
    [int]$FeedNegativeActions = 30
)

$ErrorActionPreference = "Continue"

function Invoke-Adb {
    param([string[]]$AdbArgs)
    if ($DeviceId) { & adb -s $DeviceId @AdbArgs } else { & adb @AdbArgs }
}

function Clear-Trace {
    Invoke-Adb @("logcat", "-c") | Out-Null
}

function Get-Trace {
    Invoke-Adb @("logcat", "-d", "-v", "time") | Select-String -Pattern "FG:" | ForEach-Object { $_.Line }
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

Write-Host "`n=== FEATURE 1: FACEBOOK REELS ($ReelsRuns runs) ==="
$reelsBlocked = 0
for ($i = 1; $i -le $ReelsRuns; $i++) {
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_BACK") | Out-Null
    Start-Sleep -Milliseconds 400
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 1000
    Invoke-Adb @("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "fb://feed", "com.facebook.katana") | Out-Null
    Start-Sleep -Milliseconds 1200
    # Ensure we start on Feed tab (250,290) before tapping Reels tab (90,290)
    Invoke-Adb @("shell", "input", "tap", "250", "290") | Out-Null
    Start-Sleep -Milliseconds 900
    Clear-Trace
    Invoke-Adb @("shell", "input", "tap", "90", "290") | Out-Null
    Start-Sleep -Milliseconds 1800
    $trace = Get-Trace
    $hit = (($trace | Select-String -Pattern "Reel\.blocked|Overlay\.addView SUCCESS").Count -gt 0)
    if ($hit) { $reelsBlocked++ }
    Write-Host "REEL[$i/$ReelsRuns]=$hit"
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_BACK") | Out-Null
    Start-Sleep -Milliseconds 400
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 800
}
Write-Host "FEATURE1_REELS_BLOCKED=$reelsBlocked/$ReelsRuns"

Write-Host "`n=== FEATURE 1: FACEBOOK NON-REELS NEGATIVES ($FeedNegativeActions actions) ==="
Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
Start-Sleep -Milliseconds 500
Invoke-Adb @("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "fb://feed", "com.facebook.katana") | Out-Null
Start-Sleep -Milliseconds 1500
# Switch explicitly to Feed tab (250,290) first
Invoke-Adb @("shell", "input", "tap", "250", "290") | Out-Null
Start-Sleep -Milliseconds 1000

Clear-Trace
$tabs = @("415,290", "580,290", "745,290", "910,290", "250,290")
for ($j = 1; $j -le $FeedNegativeActions; $j++) {
    if ($j % 6 -eq 0) {
        $xy = $tabs[($j / 6 - 1) % $tabs.Count] -split ","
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
    Clear-Trace
    Invoke-Adb @("shell", $entry.Cmd) | Out-Null
    Start-Sleep -Milliseconds 1800
    $t = Get-Trace
    $blk = (($t | Select-String -Pattern "Browser\.blocked|Overlay\.addView SUCCESS").Count -gt 0)
    if ($blk) { $unsupportedBlocked++ }
    Write-Host "UNSUPPORTED_BROWSER[$pkg]_BLOCKED=$blk"
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 1200
}
Write-Host "FEATURE3_UNSUPPORTED_BLOCKED=$unsupportedBlocked/$($unsupportedBrowsers.Count)"

Write-Host "`n=== FEATURE 4: USAGE STATS SNAPSHOT ==="
$usageSummary = Invoke-Adb @("shell", "dumpsys", "usagestats") | Select-String -Pattern "package=com\.android\.chrome|package=com\.facebook\.katana|package=com\.android\.settings" | Select-Object -First 6
$usageSummary | ForEach-Object { Write-Host ("USAGESTATS: " + $_.Line.Trim()) }
