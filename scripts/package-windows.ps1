# Builds a standalone Windows OmniDrop.exe distribution (with bundled JRE + Next.js UI)
# Output:
#   dist\OmniDrop\OmniDrop.exe        (double-click runnable app-image)
#   dist\OmniDrop-Windows-x64.zip     (ready-to-share ZIP archive)
#   dist\OmniDrop-1.0.0.msi           (also built if WiX Toolset is installed)

$ErrorActionPreference = "Stop"

$RootDir = Split-Path -Parent $PSScriptRoot
$FrontendDir = Join-Path $RootDir "frontend"
$FrontendOutDir = Join-Path $FrontendDir "out"
$BackendDir = Join-Path $RootDir "backend"
$StaticDir = Join-Path $BackendDir "src\main\resources\static"
$StageDir = Join-Path $RootDir "dist\jpackage-input"
$DistDir = Join-Path $RootDir "dist"

Write-Host "=== 1. Building Next.js static frontend ===" -ForegroundColor Cyan
Push-Location $FrontendDir
try {
    if (-not (Test-Path "node_modules")) {
        npm ci
    }
    npm run build
} finally {
    Pop-Location
}

Write-Host "=== 2. Copying static UI into Spring Boot resources ===" -ForegroundColor Cyan
if (Test-Path $StaticDir) {
    Remove-Item $StaticDir -Recurse -Force
}
New-Item -ItemType Directory -Path $StaticDir -Force | Out-Null
Copy-Item -Path (Join-Path $FrontendOutDir "*") -Destination $StaticDir -Recurse -Force

Write-Host "=== 3. Building Spring Boot fat JAR ===" -ForegroundColor Cyan
Push-Location $BackendDir
try {
    mvn clean package -DskipTests
} finally {
    Pop-Location
}

$JarFile = Get-ChildItem -Path (Join-Path $BackendDir "target") -Filter "omnidrop-backend-*.jar" |
    Where-Object { $_.Name -notlike "*.original" } |
    Select-Object -First 1

if (-not $JarFile) {
    throw "Could not find Spring Boot JAR in backend\target"
}

Write-Host "=== 4. Staging JAR for jpackage ===" -ForegroundColor Cyan
if (Test-Path $StageDir) { Remove-Item $StageDir -Recurse -Force }
New-Item -ItemType Directory -Path $StageDir -Force | Out-Null
Copy-Item $JarFile.FullName -Destination (Join-Path $StageDir "omnidrop.jar")

$AppImageOut = Join-Path $DistDir "OmniDrop"
if (Test-Path $AppImageOut) { Remove-Item $AppImageOut -Recurse -Force }

Write-Host "=== 5. Packaging standalone OmniDrop.exe via jpackage ===" -ForegroundColor Cyan
jpackage `
    --type app-image `
    --name "OmniDrop" `
    --app-version "1.0.0" `
    --vendor "OmniDrop Team" `
    --description "Offline Peer-to-Peer File Sharing and One-to-Many Distribution" `
    --input $StageDir `
    --main-jar "omnidrop.jar" `
    --dest $DistDir `
    --win-console `
    --arguments "--omnidrop.ui.auto-open-browser=true"

$ZipPath = Join-Path $DistDir "OmniDrop-Windows-x64.zip"
if (Test-Path $ZipPath) { Remove-Item $ZipPath -Force }
Compress-Archive -Path $AppImageOut -DestinationPath $ZipPath

Write-Host "=== 6. Checking for WiX Toolset for .msi installer ===" -ForegroundColor Cyan
$HasWix = (Get-Command wix -ErrorAction SilentlyContinue) -or (Get-Command candle -ErrorAction SilentlyContinue)
if ($HasWix) {
    jpackage `
        --type msi `
        --name "OmniDrop" `
        --app-version "1.0.0" `
        --vendor "OmniDrop Team" `
        --input $StageDir `
        --main-jar "omnidrop.jar" `
        --dest $DistDir `
        --win-console `
        --win-dir-chooser `
        --win-menu `
        --win-shortcut `
        --arguments "--omnidrop.ui.auto-open-browser=true"
    Write-Host "MSI installer created in $DistDir" -ForegroundColor Green
} else {
    Write-Host "WiX Toolset not found; skipped .msi installer (standalone OmniDrop.exe and .zip are ready!)." -ForegroundColor Yellow
}

Write-Host "Done! Standalone app: $AppImageOut\OmniDrop.exe" -ForegroundColor Green
Write-Host "Shareable ZIP: $ZipPath" -ForegroundColor Green
