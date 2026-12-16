# Start FoodBridge – Java Full Stack Application (Spring Boot + Bootstrap 5 + Chart.js + ZXing)
param(
    [string]$SpringProfile = ""
)
$ErrorActionPreference = "Stop"

$toolsDir = "$env:LOCALAPPDATA\Programs\java-tools"
if (Test-Path "$toolsDir\jdk21\bin\java.exe") {
    $env:JAVA_HOME = "$toolsDir\jdk21"
    $env:PATH = "$toolsDir\jdk21\bin;$toolsDir\maven\bin;$env:PATH"
}

$jar = Join-Path $PSScriptRoot "backend\target\foodbridge-backend-1.0.0.jar"
if (-not (Test-Path $jar)) {
    Write-Host "Building FoodBridge with Maven..." -ForegroundColor Cyan
    Push-Location (Join-Path $PSScriptRoot "backend")
    mvn clean package -DskipTests
    Pop-Location
}

Write-Host "Starting FoodBridge on http://localhost:8080 ..." -ForegroundColor Green
Push-Location (Join-Path $PSScriptRoot "backend")
if ($SpringProfile) {
    java -jar $jar "--spring.profiles.active=$SpringProfile"
} else {
    java -jar $jar
}
Pop-Location
