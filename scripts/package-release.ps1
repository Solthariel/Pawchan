$ErrorActionPreference = "Stop"

$projectRoot = Split-Path -Parent $PSScriptRoot
Push-Location $projectRoot
try {
    $requiredVariables =
        @(
            "PAWCHAN_KEYSTORE",
            "PAWCHAN_KEY_ALIAS",
            "PAWCHAN_STORE_PASSWORD",
            "PAWCHAN_KEY_PASSWORD",
            "PAWCHAN_UPDATE_MANIFEST_URL"
        )
    foreach ($variable in $requiredVariables) {
        if ([string]::IsNullOrWhiteSpace([Environment]::GetEnvironmentVariable($variable))) {
            throw "RELEASE PACKAGE: missing environment variable '$variable'"
        }
    }
    $updateManifestUrl = [Environment]::GetEnvironmentVariable("PAWCHAN_UPDATE_MANIFEST_URL")
    & python scripts/validate_update_url.py $updateManifestUrl
    if ($LASTEXITCODE -ne 0) { throw "Invalid update manifest URL" }

    & ".\scripts\local-check.ps1"
    if ($LASTEXITCODE -ne 0) {
        throw "RELEASE PACKAGE: FAIL during local check"
    }

    & ".\gradlew.bat" `
        ":app:assembleRelease" `
        "-Ppawchan.updateManifestUrl=$updateManifestUrl" `
        "--no-configuration-cache" `
        "--warning-mode=fail"
    if ($LASTEXITCODE -ne 0) {
        throw "RELEASE PACKAGE: FAIL during signed release build"
    }

    $source = Join-Path $projectRoot "app\build\outputs\apk\release\app-release.apk"
    $dist = Join-Path $projectRoot "dist"
    $versions =
        Get-Content `
            -LiteralPath (Join-Path $projectRoot "update\publishing\versions.json") `
            -Raw |
        ConvertFrom-Json
    $latestVersion = $versions.versions | Sort-Object code -Descending | Select-Object -First 1
    $versionName = $latestVersion.name
    $apkName = "Pawchan-$versionName.apk"
    $target = Join-Path $dist $apkName
    New-Item -ItemType Directory -Force -Path $dist | Out-Null
    Copy-Item -Force $source $target
    $mappingSource = Join-Path $projectRoot "app\build\outputs\mapping\release\mapping.txt"
    $mappingDir = Join-Path $dist "mapping"
    New-Item -ItemType Directory -Force -Path $mappingDir | Out-Null
    Copy-Item -Force $mappingSource (Join-Path $mappingDir "Pawchan-$versionName-mapping.txt")
    & python ".\update\publishing\tools\update_manifest.py" $target
    if ($LASTEXITCODE -ne 0) {
        throw "RELEASE PACKAGE: FAIL while updating release manifest"
    }
    $hash = (Get-FileHash -Algorithm SHA256 $target).Hash.ToLowerInvariant()

    Write-Host ""
    Write-Host "RELEASE PACKAGE: PASS"
    Write-Host "APK: $target"
    Write-Host "SHA-256: $hash"
} finally {
    Pop-Location
}
