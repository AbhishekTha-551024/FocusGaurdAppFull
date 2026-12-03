param(
    [Parameter(Mandatory)][string]$DeviceId,
    [ValidateSet('All','Launcher','Neighbor','Accessibility','Admin','AppInfo','Uninstall','Reels','SupportedBrowser','UnsupportedBrowser','NonBrowser','AppBlock')]
    [string]$Only = 'All',
    [switch]$Retry,
    [string]$BlockedPackage,
    [string]$Package = ''
)

$ErrorActionPreference = 'Stop'
. (Join-Path $PSScriptRoot 'Resolve-Package.ps1')
$app = Resolve-FocusGuardPackage -Package $Package -DeviceId $DeviceId
$launcher = 'com.android.launcher3'
$settings = 'com.android.settings'
$facebook = 'com.facebook.katana'
$adminPage = 'am start -W -S -n "com.android.settings/.Settings\$DeviceAdminSettingsActivity"'
$accessibilityPage = 'am start -W -S -a android.settings.ACCESSIBILITY_SETTINGS'
$uninstallPage = "am start -W -a android.intent.action.DELETE -d package:$app"
$dumpPath = '/data/local/tmp/fg-release-smoke.xml'

function Phone([string]$Command) {
    $output = & adb -s $DeviceId shell $Command
    if ($LASTEXITCODE -ne 0) { throw 'adb shell command failed' }
    $output
}

function FocusedWindow {
    (Phone 'dumpsys window windows' | Select-String 'mCurrentFocus=' | Select-Object -First 1).Line
}

function HasOverlay {
    $window = FocusedWindow
    $window -match "$([regex]::Escape($app)).*type=2032"
}

function IsBound {
    [bool](Phone 'dumpsys accessibility' | Select-String 'Bound services:.*FocusGuard')
}

function Pause-Ui { Start-Sleep -Milliseconds 700 }

function Reset-Screen {
    Phone 'input keyevent KEYCODE_BACK' | Out-Null
    Phone 'input keyevent KEYCODE_HOME' | Out-Null
    Pause-Ui
}

function Go-LauncherPage {
    Reset-Screen
    Phone 'input keyevent KEYCODE_HOME' | Out-Null
    Pause-Ui
    foreach ($page in 1..2) {
        Phone 'input swipe 900 1200 150 1200 200' | Out-Null
        Pause-Ui
    }
}

function Find-LabelPoint([string[]]$Labels, [string]$Package) {
    try {
        Phone "uiautomator dump $dumpPath" | Out-Null
        [xml]$tree = (Phone "cat $dumpPath") -join ''
    } catch { return }
    $node = $tree.SelectNodes('//node') | Where-Object {
        $_.package -eq $Package -and ($_.text -in $Labels -or $_.'content-desc' -in $Labels)
    } | Select-Object -First 1
    if ($node -and $node.bounds -match '\[(\d+),(\d+)\]\[(\d+),(\d+)\]') {
        @([int](([int]$Matches[1] + [int]$Matches[3]) / 2), [int](([int]$Matches[2] + [int]$Matches[4]) / 2))
    }
}

function Has-LauncherMenu {
    $point = @(Find-LabelPoint @('App info', 'App details', 'Uninstall', 'Remove') $launcher)
    $point.Count -eq 2
}

function Has-Package([string]$Package) {
    if (-not $Package) { return $false }
    if ($Package -notmatch '^[a-zA-Z0-9_.]+$') { throw 'Invalid package name' }
    $output = & adb -s $DeviceId shell "pm path $Package"
    [bool]($output | Select-String '^package:')
}

function Observe([bool]$ExpectOverlay, [string]$ExpectedPackage = '') {
    Start-Sleep -Milliseconds 1400
    if (-not (IsBound)) { return 'UNTESTED' }
    if (HasOverlay) { if ($ExpectOverlay) { return 'PASS' } else { return 'FAIL' } }
    if ($ExpectOverlay) { return 'FAIL' }
    if ((FocusedWindow) -match [regex]::Escape($ExpectedPackage)) { return 'PASS' }
    'UNTESTED'
}

function Start-Fixture([string]$Command) {
    try {
        $result = Phone $Command
        [bool]($result | Select-String '^Status: ok')
    } catch { $false }
}

function Invoke-Check([string]$Name, [int]$Runs, [scriptblock]$Attempt) {
    if ($Only -ne 'All' -and $Name -ne $Only) { return }
    if ($Retry -and $Only -eq 'All') { throw 'Select a single failed check for a retry' }
    if ($Retry) { $Runs = 5 }
    $scores = foreach ($run in 1..$Runs) {
        try { & $Attempt }
        catch { 'UNTESTED' }
    }
    $pass = @($scores | Where-Object { $_ -eq 'PASS' }).Count
    $fail = @($scores | Where-Object { $_ -eq 'FAIL' }).Count
    $untested = $Runs - $pass - $fail
    $status = if ($fail) { 'FAIL' } elseif ($untested) { 'UNTESTED' } else { 'PASS' }
    "$Name $status ($pass/$Runs passed, $fail failed, $untested untested)"
}

if (-not (IsBound) -or (Phone 'dumpsys window policy' | Select-String 'inputRestricted=true')) {
    'Release smoke UNTESTED (requires an unlocked device and a bound FocusGuard service)'
    return
}

if ($Only -in @('All','Launcher','Neighbor')) {
    Go-LauncherPage
    $focusPoint = @(Find-LabelPoint 'FocusGuard' $launcher)
}
Invoke-Check 'Launcher' 5 {
    if ($focusPoint.Count -ne 2) { return 'UNTESTED' }
    Go-LauncherPage
    Phone "input swipe $($focusPoint[0]) $($focusPoint[1]) $($focusPoint[0]) $($focusPoint[1]) 850" | Out-Null
    Observe $true
}
Invoke-Check 'Neighbor' 3 {
    if ($focusPoint.Count -ne 2) { return 'UNTESTED' }
    $neighbors = @(159, 412, 665, 918) | Where-Object { [Math]::Abs($_ - $focusPoint[0]) -gt 80 }
    if (-not $neighbors) { return 'UNTESTED' }
    $outcomes = foreach ($x in $neighbors) {
        Go-LauncherPage
        Phone "input swipe $x 280 $x 280 850" | Out-Null
        $outcome = Observe $false $launcher
        if ($outcome -eq 'PASS' -and -not (Has-LauncherMenu)) { 'UNTESTED' } else { $outcome }
    }
    if ($outcomes -contains 'FAIL') { return 'FAIL' }
    if ($outcomes -contains 'UNTESTED') { return 'UNTESTED' }
    'PASS'
}

if ($Only -in @('All','Accessibility')) {
    Reset-Screen
    if (Start-Fixture $accessibilityPage) {
        foreach ($page in 1..2) {
            Phone 'input swipe 540 1900 540 500 300' | Out-Null
            Pause-Ui
        }
        $accessibilityPoint = @(Find-LabelPoint 'FocusGuard Screen Protection' $settings)
        if ($accessibilityPoint.Count -ne 2) { $accessibilityPoint = @(Find-LabelPoint 'FocusGuard' $settings) }
    }
}
Invoke-Check 'Accessibility' 2 {
    if ($accessibilityPoint.Count -ne 2) { return 'UNTESTED' }
    Reset-Screen
    if (-not (Start-Fixture $accessibilityPage)) { return 'UNTESTED' }
    foreach ($page in 1..2) {
        Phone 'input swipe 540 1900 540 500 300' | Out-Null
        Pause-Ui
    }
    Phone "input tap $($accessibilityPoint[0]) $($accessibilityPoint[1])" | Out-Null
    Observe $true
}

if ($Only -in @('All','Admin')) {
    Reset-Screen
    if (Start-Fixture $adminPage) { $adminPoint = @(Find-LabelPoint 'FocusGuard' $settings) }
}
Invoke-Check 'Admin' 2 {
    if ($adminPoint.Count -ne 2) { return 'UNTESTED' }
    Reset-Screen
    if (-not (Start-Fixture $adminPage)) { return 'UNTESTED' }
    Phone "input tap $($adminPoint[0]) $($adminPoint[1])" | Out-Null
    Observe $true
}
Invoke-Check 'AppInfo' 1 {
    Reset-Screen
    if (-not (Start-Fixture "am start -W -a android.settings.APPLICATION_DETAILS_SETTINGS -d package:$app")) { return 'UNTESTED' }
    Observe $true
}
Invoke-Check 'Uninstall' 1 {
    Reset-Screen
    if (-not (Start-Fixture $uninstallPage)) { return 'UNTESTED' }
    Observe $true
}

Invoke-Check 'Reels' 5 {
    if (-not (Has-Package $facebook)) { return 'UNTESTED' }
    Reset-Screen
    if (-not (Start-Fixture "am start -W -a android.intent.action.VIEW -d fb://feed $facebook")) { return 'UNTESTED' }
    Start-Sleep -Milliseconds 1200
    Phone 'input swipe 540 700 540 1700 200' | Out-Null
    Pause-Ui
    Phone 'input tap 250 290' | Out-Null
    Pause-Ui
    if ((FocusedWindow) -notmatch [regex]::Escape($facebook) -or (HasOverlay)) { return 'UNTESTED' }
    Phone 'input tap 90 290' | Out-Null
    Observe $true
}

function Check-Browser([string]$Package, [bool]$ExpectOverlay) {
    if (-not (Has-Package $Package)) { return 'UNTESTED' }
    Reset-Screen
    if (-not (Start-Fixture "am start -W -a android.intent.action.VIEW -d https://example.com $Package")) { return 'UNTESTED' }
    Observe $ExpectOverlay $Package
}
Invoke-Check 'SupportedBrowser' 1 { Check-Browser 'com.android.chrome' $false }
Invoke-Check 'UnsupportedBrowser' 1 { Check-Browser 'com.kiwibrowser.browser' $true }
Invoke-Check 'NonBrowser' 1 {
    Reset-Screen
    if (-not (Start-Fixture 'am start -W -S -a android.settings.SETTINGS')) { return 'UNTESTED' }
    Observe $false $settings
}
Invoke-Check 'AppBlock' 5 {
    if (-not (Has-Package $BlockedPackage)) { return 'UNTESTED' }
    Reset-Screen
    if (-not (Start-Fixture "am start -W -a android.intent.action.MAIN -c android.intent.category.LAUNCHER $BlockedPackage")) { return 'UNTESTED' }
    Observe $true
}
Reset-Screen
