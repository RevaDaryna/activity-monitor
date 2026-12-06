# Збирання інсталятора "Монітора активності системи".
# Запуск із кореня репозиторію:
#   powershell -ExecutionPolicy Bypass -File installer\build-installer.ps1
# Потрібно: JDK (з jpackage) і Inno Setup 6.
# Результат: target\dist\ActivityMonitor-<версія>-setup.exe

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$version = "1.0.0"
$dist = Join-Path $root "target\dist"
$lib = Join-Path $dist "lib"
$image = Join-Path $dist "image"

Write-Host "1/4 Cleaning $dist"
if (Test-Path $dist) { Remove-Item $dist -Recurse -Force }
New-Item -ItemType Directory -Path $lib | Out-Null

Write-Host "2/4 Building and testing the project"
& .\mvnw.cmd -q clean install
if ($LASTEXITCODE -ne 0) { throw "Maven build failed" }

Write-Host "3/4 Collecting jars"
& .\mvnw.cmd -q -pl monitor-service,monitor-ui dependency:copy-dependencies "-DoutputDirectory=$lib" "-DincludeScope=runtime"
if ($LASTEXITCODE -ne 0) { throw "Copying dependencies failed" }
Copy-Item "monitor-service\target\monitor-service-$version.jar" $lib
Copy-Item "monitor-ui\target\monitor-ui-$version.jar" $lib

Write-Host "    jpackage: application image with two launchers"
& jpackage --type app-image --name ActivityMonitor --app-version $version --vendor "Reva Daryna" `
    --input $lib --main-jar "monitor-ui-$version.jar" --main-class ua.reva.activitymonitor.ui.Launcher `
    --add-launcher "ActivityMonitorService=$root\installer\service-launcher.properties" `
    --dest $image
if ($LASTEXITCODE -ne 0) { throw "jpackage failed" }

Write-Host "4/4 Inno Setup"
$iscc = "${env:ProgramFiles(x86)}\Inno Setup 6\ISCC.exe"
if (-not (Test-Path $iscc)) { $iscc = "$env:LOCALAPPDATA\Programs\Inno Setup 6\ISCC.exe" }
if (-not (Test-Path $iscc)) { throw "Inno Setup 6 not found (ISCC.exe)" }
& $iscc "/DAppVersion=$version" "/DSourceDir=$image\ActivityMonitor" "/O$dist" "installer\activity-monitor.iss"
if ($LASTEXITCODE -ne 0) { throw "Inno Setup failed" }

Write-Host "Done: $dist\ActivityMonitor-$version-setup.exe"
