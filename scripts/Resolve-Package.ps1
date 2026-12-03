function Resolve-FocusGuardPackage {
    param(
        [string]$Package = "",
        [string]$DeviceId = "",
        [string]$RepoRoot = (Split-Path -Parent $PSScriptRoot)
    )

    if (-not [string]::IsNullOrWhiteSpace($Package)) {
        return $Package.Trim()
    }

    $gradleFile = Join-Path $RepoRoot "app\build.gradle.kts"
    if (Test-Path $gradleFile) {
        $match = Select-String -Path $gradleFile -Pattern '^\s*applicationId\s*=\s*"([^"]+)"' | Select-Object -First 1
        if ($match) {
            return $match.Matches[0].Groups[1].Value.Trim()
        }
    }

    $adbArgs = if ($DeviceId) { @("-s", $DeviceId, "shell", "pm", "list", "packages") } else { @("shell", "pm", "list", "packages") }
    $pkgs = @(& adb @adbArgs 2>$null | ForEach-Object {
        if ($_ -match '^package:([^\r\n]+)$' -and $Matches[1] -match 'focusguard') { $Matches[1].Trim() }
    } | Select-Object -Unique)
    if ($pkgs.Count -eq 1) { return $pkgs[0] }
    throw "Unable to resolve FocusGuard package name (gradle match missing; adb matches=$($pkgs.Count)). Pass -Package explicitly."
}
