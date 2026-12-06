$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
$marker = [System.IO.Path]::GetTempFileName()
Push-Location $projectRoot
try {
    & ".\gradlew.bat" ":app:connectedDebugAndroidTest" ":data:database:connectedDebugAndroidTest" ":update:connectedDebugAndroidTest" ":core:ui:connectedDebugAndroidTest" ":core:media:connectedDebugAndroidTest" ":feature:composer:connectedDebugAndroidTest" ":feature:thread:connectedDebugAndroidTest" ":feature:applock:connectedDebugAndroidTest" "-Pandroid.testInstrumentationRunnerArguments.timeout_msec=180000" "--stacktrace" "--warning-mode=fail" "--continue"
    $gradleExit = $LASTEXITCODE
    & python -B ".\scripts\verify_smoke_reports.py" --root $projectRoot --marker $marker
    $reportExit = $LASTEXITCODE
    if ($gradleExit -ne 0) {
        throw "DEVICE SMOKE: FAIL"
    }
    if ($reportExit -ne 0) {
        throw "DEVICE SMOKE: FAIL (reports)"
    }
    Write-Host ""
    Write-Host "DEVICE SMOKE: PASS"
} finally {
    Pop-Location
    Remove-Item -LiteralPath $marker -Force -ErrorAction SilentlyContinue
}