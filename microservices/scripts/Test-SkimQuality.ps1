#requires -Version 5.1
param([switch]$Analyze)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$maven = if ($env:OS -eq 'Windows_NT') { 'mvn.cmd' } else { 'mvn' }
& $maven -B -ntp -f (Join-Path $project 'pom.xml') verify
if ($LASTEXITCODE -ne 0) { throw 'FAIL build ou tests Java 21' }
$coverage = Join-Path $project 'registration-service/target/site/jacoco/index.html'
if (-not (Test-Path -LiteralPath $coverage)) { throw 'FAIL rapport JaCoCo absent' }
Write-Host "PASS Maven et JaCoCo - $coverage"
if ($Analyze) {
    docker compose --env-file (Join-Path $project '.env') -f (Join-Path $project 'compose.yaml') --profile quality up -d sonarqube
    if ($LASTEXITCODE -ne 0) { throw 'FAIL démarrage SonarQube' }
    $env:SONAR_HOST_URL = 'http://127.0.0.1:19000'
    $deadline = [DateTime]::UtcNow.AddSeconds(160)
    do {
        try {
            $health = Invoke-RestMethod "$env:SONAR_HOST_URL/api/system/status" -TimeoutSec 3
            if ($health.status -eq 'UP') { break }
        } catch {}
        Start-Sleep -Seconds 3
    } while ([DateTime]::UtcNow -lt $deadline)
    if ($health.status -ne 'UP') { throw 'FAIL SonarQube indisponible' }
    Write-Host "PASS SonarQube $($health.version)"
    if (-not $env:SONAR_TOKEN) { throw 'Analyse SonarQube en attente du jeton local SONAR_TOKEN.' }
    & $maven -B -ntp -f (Join-Path $project 'pom.xml') org.sonarsource.scanner.maven:sonar-maven-plugin:5.5.0.6356:sonar `
        '-Dsonar.projectKey=station-ski-microservices' '-Dsonar.qualitygate.wait=true'
    if ($LASTEXITCODE -ne 0) { throw 'FAIL analyse ou Quality Gate SonarQube' }
    Write-Host 'PASS analyse et Quality Gate SonarQube'
}
