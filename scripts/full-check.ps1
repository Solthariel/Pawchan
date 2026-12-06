# Full pre-ship check, same order as docs/DEVELOPMENT.md:
# privacy check, local-check (with a build per bundled ABI), three Python suites, device-smoke. Stops at the first failure.
# Needs a phone with USB debugging (or an emulator) for the last step.
# Whatever the result, all reports of the run are packed into check-reports\Full-Check_<time>_<PASS|FAIL>.zip.
$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $projectRoot
$status = "FAIL"
$step = ""
$log = Join-Path $env:TEMP "pawchan-full-check-console.log"
$transcript = $false
try {
    Start-Transcript -Path $log -Force | Out-Null
    $transcript = $true
} catch {
    Write-Host "console log is not recorded: $($_.Exception.Message)"
}
try {
    $step = "privacy check"
    python -B scripts\check_personal_traces.py --history
    if ($LASTEXITCODE -ne 0) { throw "PRIVACY CHECK failed: personal traces or secrets found" }

    $step = "test freshness"
    python -B scripts\check_test_freshness.py
    if ($LASTEXITCODE -ne 0) { throw "TEST FRESHNESS failed: a test imports code that no longer exists" }

    $step = "local check"
    & ".\scripts\local-check.ps1" -AllAbis
    if ($LASTEXITCODE -ne 0) { throw "LOCAL CHECK failed" }

    $step = "python suites"
    python -B -m unittest discover -s scripts/tests -v
    if ($LASTEXITCODE -ne 0) { throw "scripts/tests failed" }
    python -B -m unittest discover -s update/publishing/tests -v
    if ($LASTEXITCODE -ne 0) { throw "publishing/tests failed" }
    python -B -m unittest discover -s update/publishing/tools/tests -v
    if ($LASTEXITCODE -ne 0) { throw "publishing/tools/tests failed" }

    $step = "device smoke"
    & ".\scripts\device-smoke.ps1"
    if ($LASTEXITCODE -ne 0) { throw "DEVICE SMOKE failed" }

    $status = "PASS"
    $step = ""
    Write-Host ""
    Write-Host "FULL CHECK: PASS. Read the reports before shipping."
} finally {
    if ($transcript) { Stop-Transcript | Out-Null }
    Write-Host ""
    python -B scripts\pack_check_reports.py "--root=$projectRoot" "--status=$status" "--step=$step" "--log=$log"
    Pop-Location
}
