param(
    [switch]$Package
)

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

$pom = Join-Path $PSScriptRoot 'os project\pom.xml'
if (-not (Get-Command mvn -ErrorAction SilentlyContinue)) {
    Write-Error "Maven (mvn) is not installed or not on PATH. Install Maven and retry, or run using the VS Code Task after Maven is installed."
    exit 1
}

if (-not (Test-Path $pom)) {
    Write-Error "Cannot find pom.xml at: $pom"
    exit 1
}

Write-Host "Running OS Simulation (JavaFX) via Maven..."
& mvn -f $pom javafx:run

if ($Package) {
    Write-Host "Packaging fat JAR..."
    & mvn -f $pom -DskipTests package
}
