<#
.SYNOPSIS
    Copies the built 3dlat jar into a Prism Launcher instance's mods folder.
.PARAMETER Instance
    The instance's folder name under %APPDATA%\PrismLauncher\instances (not its display name).
#>
param(
    [string]$Instance = '26.2  copy'
)

$ErrorActionPreference = 'Stop'
$projectRoot = Split-Path -Parent $PSScriptRoot
$jar = Get-ChildItem (Join-Path $projectRoot 'build\libs') -Filter '3dlat-*.jar' |
    Where-Object { $_.Name -notlike '*-sources.jar' } |
    Sort-Object LastWriteTime -Descending | Select-Object -First 1
if (-not $jar) {
    throw 'No built jar in build\libs. Run .\gradlew.bat build first.'
}

$mods = Join-Path $env:APPDATA "PrismLauncher\instances\$Instance\minecraft\mods"
if (-not (Test-Path $mods)) {
    throw "Prism instance folder not found: $mods"
}

$running = Get-CimInstance Win32_Process -Filter "Name='javaw.exe'" |
    Where-Object { $_.CommandLine -like "*instances/$Instance/*" }
if ($running) {
    throw "Instance '$Instance' is running. Close Minecraft first, then run this again."
}

# Remove older jars of this mod, also under its former name, so only one copy loads.
Get-ChildItem (Join-Path $mods '*') -Include 'kuudrasuite-*.jar', '3dlat-*.jar' | Remove-Item -Force
Copy-Item $jar.FullName $mods -Force
Write-Host "Installed $($jar.Name) into '$Instance' ($mods)"
