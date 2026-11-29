# Starts the Mobile Repair Shop app from any folder.
# Usage:  .\run.ps1
$projectDir = Join-Path $PSScriptRoot 'mobile-shop-repair\mobile-shop-repair'
if (-not (Test-Path (Join-Path $projectDir 'pom.xml'))) {
    Write-Error "pom.xml not found in $projectDir"
    exit 1
}
Push-Location $projectDir
try {
    .\mvnw.cmd spring-boot:run
}
finally {
    Pop-Location
}
