param(
    [string]$DeviceId = "",
    [ValidateRange(1, 100)][int]$Runs = 5,
    [switch]$Full,
    [string]$AppBlockPackage = "com.zupee.free",
    [string]$Package = ""
)

$ErrorActionPreference = "Continue"
. (Join-Path $PSScriptRoot "Resolve-Package.ps1")
$packageName = Resolve-FocusGuardPackage -Package $Package -DeviceId $DeviceId
$reelsRuns = if ($Full) { 20 } else { $Runs }
$appBlockRuns = if ($Full) { 20 } else { $Runs }
$supportedBrowsers = if ($Full) { @("com.android.chrome", "com.brave.browser") } else { @("com.android.chrome") }
$unsupportedBrowsers = if ($Full) { @("com.kiwibrowser.browser", "com.xsafe.browser", "com.xbrowser.play") } else { @("com.kiwibrowser.browser") }
$nonBrowsers = if ($Full) {
    @(
        "com.android.settings", "com.android.vending", "com.google.android.youtube",
        "com.facebook.katana", "com.google.android.apps.photos", "com.android.deskclock",
        "com.android.dialer", "com.android.contacts", "com.google.android.calendar",
        "com.android.bbkcalculator"
    )
} else { @("com.android.settings") }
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

function Get-Trace {
    return @(Invoke-Adb @("shell", "run-as", $packageName, "cat", "files/fg_trace.log"))
}

function Go-Home {
    Invoke-Adb @("shell", "input", "keyevent", "KEYCODE_HOME") | Out-Null
    Start-Sleep -Milliseconds 500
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

function Test-PackageInstalled {
    param([string]$Package)
    return ((Invoke-Adb @("shell", "pm", "path", $Package) | Out-String).Trim()).StartsWith("package:")
}

if ((Invoke-Adb @("get-state") | Out-String).Trim() -ne "device") {
    Add-Result "DEVICE" "UNTESTED" "adb device unavailable"
    $results | Format-Table -AutoSize
    exit 2
}

Invoke-Adb @("shell", "setprop", "log.tag.FG:Trace", "W") | Out-Null

$reelsHits = 0
if (Test-PackageInstalled "com.facebook.katana") {
    for ($run = 1; $run -le $reelsRuns; $run++) {
        Wait-OverlayClear; Go-Home
        Invoke-Adb @("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "fb://feed", "com.facebook.katana") | Out-Null
        Start-Sleep -Milliseconds 1200
        Invoke-Adb @("shell", "input", "swipe", "540", "700", "540", "1700", "200") | Out-Null
        Start-Sleep -Milliseconds 700
        Invoke-Adb @("shell", "input", "tap", "250", "290") | Out-Null
        Start-Sleep -Milliseconds 700
        Clear-Trace
        Invoke-Adb @("shell", "input", "tap", "90", "290") | Out-Null
        Start-Sleep -Milliseconds 2100
        if ((Get-Trace | Select-String -Pattern "Reel\.blocked|Overlay\.addView SUCCESS").Count -gt 0) { $reelsHits++ }
    }
    Add-Result "REELS" $(if ($reelsHits -eq $reelsRuns) { "PASS" } else { "FAIL" }) "$reelsHits/$reelsRuns blocked"
} else { Add-Result "REELS" "UNTESTED" "Facebook unavailable" }

if ($Full -and (Test-PackageInstalled "com.facebook.katana")) {
    Wait-OverlayClear; Go-Home
    Invoke-Adb @("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "fb://feed", "com.facebook.katana") | Out-Null
    Start-Sleep -Milliseconds 1500
    Invoke-Adb @("shell", "input", "tap", "250", "290") | Out-Null
    Clear-Trace
    for ($action = 1; $action -le 30; $action++) {
        Invoke-Adb @("shell", "input", "swipe", "540", "1500", "540", "700", "220") | Out-Null
        Start-Sleep -Milliseconds 500
    }
    $falseBlocks = (Get-Trace | Select-String -Pattern "Reel\.blocked").Count
    Add-Result "NON_REELS" $(if ($falseBlocks -eq 0) { "PASS" } else { "FAIL" }) "falseBlocks=$falseBlocks/30"
}

$appBlockHits = 0
if (Test-PackageInstalled $AppBlockPackage) {
    for ($run = 1; $run -le $appBlockRuns; $run++) {
        Wait-OverlayClear; Go-Home; Clear-Trace
        Invoke-Adb @("shell", "monkey", "-p", $AppBlockPackage, "-c", "android.intent.category.LAUNCHER", "1") | Out-Null
        Start-Sleep -Milliseconds 1800
        if ((Get-Trace | Select-String -Pattern "Overlay\.addView SUCCESS|AppBlock|Instant 0ms Block").Count -gt 0) { $appBlockHits++ }
    }
    Add-Result "APP_BLOCK" $(if ($appBlockHits -eq $appBlockRuns) { "PASS" } else { "FAIL" }) "$appBlockHits/$appBlockRuns blocked package=$AppBlockPackage"
} else { Add-Result "APP_BLOCK" "UNTESTED" "package unavailable: $AppBlockPackage" }

$supportedFalse = 0
foreach ($browser in $supportedBrowsers) {
    if (-not (Test-PackageInstalled $browser)) { continue }
    Wait-OverlayClear; Clear-Trace
    Invoke-Adb @("shell", "am", "start", "-W", "-a", "android.intent.action.VIEW", "-d", "https://example.com", $browser) | Out-Null
    Start-Sleep -Milliseconds 1600
    if ((Get-Trace | Select-String -Pattern "BrowserGuard\.blocked|UnsupportedBrowser").Count -gt 0) { $supportedFalse++ }
}
Add-Result "BROWSER_SUPPORTED" $(if ($supportedFalse -eq 0) { "PASS" } else { "FAIL" }) "falseBlocks=$supportedFalse tested=$($supportedBrowsers.Count)"

$unsupportedHits = 0
foreach ($browser in $unsupportedBrowsers) {
    if (-not (Test-PackageInstalled $browser)) { continue }
    Wait-OverlayClear; Clear-Trace
    Invoke-Adb @("shell", "monkey", "-p", $browser, "-c", "android.intent.category.LAUNCHER", "1") | Out-Null
    Start-Sleep -Milliseconds 1800
    if ((Get-Trace | Select-String -Pattern "Browser\.blocked|Overlay\.addView SUCCESS").Count -gt 0) { $unsupportedHits++ }
}
Add-Result "BROWSER_UNSUPPORTED" $(if ($unsupportedHits -eq $unsupportedBrowsers.Count) { "PASS" } else { "FAIL" }) "$unsupportedHits/$($unsupportedBrowsers.Count) blocked"

$nonBrowserFalse = 0
foreach ($app in $nonBrowsers) {
    if (-not (Test-PackageInstalled $app)) { continue }
    Go-Home; Clear-Trace
    Invoke-Adb @("shell", "monkey", "-p", $app, "-c", "android.intent.category.LAUNCHER", "1") | Out-Null
    Start-Sleep -Milliseconds 1200
    if ((Get-Trace | Select-String -Pattern "Browser\.blocked|BrowserGuard\.blocked").Count -gt 0) { $nonBrowserFalse++ }
}
Add-Result "NON_BROWSER" $(if ($nonBrowserFalse -eq 0) { "PASS" } else { "FAIL" }) "falseBlocks=$nonBrowserFalse tested=$($nonBrowsers.Count)"

$failures = @($results | Where-Object Status -eq "FAIL").Count
Write-Host "SUMMARY checks=$($results.Count) failures=$failures mode=$(if ($Full) { 'FULL' } else { 'SMOKE' })"
$results | Format-Table -AutoSize
if ($failures -gt 0) { exit 1 }
