param(
    # Also assembles the app once per bundled ABI (-Ppawchan.videoAbis), before the universal build.
    [switch] $AllAbis
)

$ErrorActionPreference = "Stop"
$localCheckStopwatch = [System.Diagnostics.Stopwatch]::StartNew()

$javaExecutable =
    if ($env:JAVA_HOME) {
        Join-Path $env:JAVA_HOME "bin\java.exe"
    } else {
        "java"
    }
$javaVersionLine = (& $javaExecutable --version | Select-Object -First 1).ToString()
$gradleJvmProperty = @()
if ($javaVersionLine -match '(?<major>\d+)') {
    $javaMajor = [int] $Matches.major
    if ($javaMajor -ge 24) {
        $gradleJvmProperty +=
            "-Dorg.gradle.jvmargs=-Xmx2048m -Dfile.encoding=UTF-8 --sun-misc-unsafe-memory-access=allow"
    }
}

function Write-FailureDiagnostics {
    $reports =
        Get-ChildItem `
            -Path "." `
            -Recurse `
            -File `
            -Filter "lint-results-*.txt" `
            -ErrorAction SilentlyContinue |
        Where-Object { $_.FullName -match "[\\/]build[\\/]" } |
        Sort-Object FullName -Unique

    foreach ($report in $reports) {
        Write-Host ""
        Write-Host "==== FULL REPORT: $($report.FullName) ===="
        Get-Content -LiteralPath $report.FullName -Raw
    }
}

function Clear-LintReports {
    Get-ChildItem `
        -Path "." `
        -Recurse `
        -File `
        -Filter "lint-results-*.txt" `
        -ErrorAction SilentlyContinue |
    Where-Object { $_.FullName -match "[\\/]build[\\/]" } |
    Remove-Item -Force
}

function Write-LocalCheckResult {
    param(
        [Parameter(Mandatory = $true)]
        [bool] $Succeeded,
        [Parameter(Mandatory = $true)]
        [string] $Message
    )

    $localCheckStopwatch.Stop()
    $elapsed = $localCheckStopwatch.Elapsed
    $hours = [Math]::Floor($elapsed.TotalHours)
    $elapsedText =
        "TOTAL TIME: {0:00}:{1:00}:{2:00}" -f
            $hours,
            $elapsed.Minutes,
            $elapsed.Seconds
    $color = if ($Succeeded) { "Green" } else { "Red" }
    Write-Host ""
    Write-Host $Message -ForegroundColor $color
    Write-Host $elapsedText -ForegroundColor $color
}

function Invoke-GradleStep {
    param(
        [Parameter(Mandatory = $true)]
        [string] $Title,
        [Parameter(Mandatory = $true)]
        [string[]] $Tasks
    )

    Write-Host ""
    Write-Host "==== $Title ===="
    & ".\gradlew.bat" @gradleJvmProperty @Tasks "--stacktrace" "--warning-mode=fail" "--console=plain"
    if ($LASTEXITCODE -ne 0) {
        Write-FailureDiagnostics
        Write-LocalCheckResult $false "LOCAL CHECK: FAIL at step '$Title'"
        exit 1
    }
}

# The checksum manifest is the one list of bundled player ABIs: rows look like "<sha256>  <abi>/lib<name>.so".
function Get-BundledAbis {
    $manifest = Join-Path $PSScriptRoot "..\video-ffmpeg\mpv-libraries.sha256"
    Get-Content -LiteralPath $manifest |
        Where-Object { $_.Trim() } |
        ForEach-Object { ($_ -split "  ", 2)[1].Split("/")[0] } |
        Select-Object -Unique
}

& ".\gradlew.bat" @gradleJvmProperty "--stop"
if ($LASTEXITCODE -ne 0) {
    Write-LocalCheckResult $false "LOCAL CHECK: FAIL at daemon reset"
    exit 1
}

if ($AllAbis) {
    # A build with one ABI repackages the same APK, so these run first: the APKs left in build\outputs are the
    # universal ones from the steps below.
    $bundledAbis = @(Get-BundledAbis)
    if ($bundledAbis.Count -lt 2) {
        Write-Host ""
        Write-Host "==== per-ABI builds skipped: only $($bundledAbis -join ', ') is bundled ===="
    } else {
        foreach ($abi in $bundledAbis) {
            Invoke-GradleStep "assembleDebug ($abi only)" @(":app:assembleDebug", "-Ppawchan.videoAbis=$abi")
            Invoke-GradleStep "assembleRelease ($abi only)" @(":app:assembleRelease", "-Ppawchan.videoAbis=$abi")
        }
    }
}
Invoke-GradleStep "assembleDebug" @(":app:assembleDebug")
Invoke-GradleStep "assembleRelease" @(":app:assembleRelease")
Clear-LintReports
# --continue: one run lists every failing module and check instead of stopping at the first one.
Invoke-GradleStep "quality and tests" @("qualityCheck", "--continue")

Write-LocalCheckResult $true "LOCAL CHECK: PASS"
