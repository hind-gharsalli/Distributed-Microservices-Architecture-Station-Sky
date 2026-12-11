#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080, [switch]$LocalBuild,
      [switch]$DemoFaults, [switch]$Observability)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $project '.env'
$existing = if (Test-Path -LiteralPath $envFile) { @(Get-Content -LiteralPath $envFile) } else { @() }
$required = 'SKIM_PISTE_DB_PASSWORD', 'SKIM_MYSQL_ROOT_PASSWORD', 'SKIM_SKIER_DB_PASSWORD',
    'SKIM_SKIER_ROOT_PASSWORD', 'SKIM_SCHOOL_DB_PASSWORD', 'SKIM_SCHOOL_ROOT_PASSWORD',
    'SKIM_REGISTRATION_DB_PASSWORD', 'SKIM_REGISTRATION_ROOT_PASSWORD'
if ($DemoFaults) { $required += 'SKIM_DEMO_FAULT_TOKEN' }
foreach ($name in $required) {
    if (-not ($existing -match "^$name=")) {
        Add-Content -LiteralPath $envFile -Encoding Ascii -Value "$name=$([guid]::NewGuid().ToString('N'))"
    }
}

$env:SKIM_GATEWAY_PORT = [string]$GatewayPort
$env:SKIM_DEMO_FAULTS = $DemoFaults.ToString().ToLowerInvariant()
$env:SKIM_TRACING_SAMPLE = if ($Observability) { '1' } else { '0' }
# Keep Compose lifecycle commands consistent across PowerShell processes.
$settings = @(Get-Content -LiteralPath $envFile | Where-Object { $_ -notmatch '^SKIM_(DEMO_FAULTS|TRACING_SAMPLE)=' })
($settings + "SKIM_DEMO_FAULTS=$env:SKIM_DEMO_FAULTS" + "SKIM_TRACING_SAMPLE=$env:SKIM_TRACING_SAMPLE") |
    Set-Content -LiteralPath $envFile -Encoding Ascii
$compose = @('--parallel', '2', '--env-file', $envFile, '-f', (Join-Path $project 'compose.yaml'))
if ($Observability) { $compose += @('--profile', 'observability') }
if ($LocalBuild) {
    mvn.cmd -B -ntp -f (Join-Path $project 'pom.xml') -DskipTests package
    if ($LASTEXITCODE -ne 0) { throw 'Build Maven local de SKIM échoué.' }
    $compose += @('-f', (Join-Path $project 'compose.local.yaml'))
} else {
    docker compose @compose build config-server
    if ($LASTEXITCODE -ne 0) { throw "Construction de l’image SKIM échouée." }
}
$applications = @('api-gateway','registration-service','school-service','skier-service','piste-service','discovery-server','config-server')
if ($LocalBuild -or $DemoFaults) {
    docker compose @compose --profile scale rm -f --stop @applications piste-service-b
    if ($LASTEXITCODE -ne 0) { throw 'Actualisation des conteneurs Java échouée.' }
}
if ($LocalBuild) {
    # Running containers must read a stable copy while Maven replaces target JARs.
    $runtime = Join-Path $project 'target/runtime'
    New-Item -ItemType Directory -Path $runtime -Force | Out-Null
    foreach ($app in $applications) {
        Copy-Item -LiteralPath (Join-Path $project "$app/target/$app.jar") -Destination $runtime -Force
    }
}
$upOptions = @('-d','--no-build','--wait','--wait-timeout','540')
if ($DemoFaults) { $upOptions += '--no-recreate' }
docker compose @compose up @upOptions
if ($LASTEXITCODE -ne 0) { throw 'Démarrage de la pile SKIM échoué.' }
& (Join-Path $PSScriptRoot 'Test-Skim.ps1') -GatewayPort $GatewayPort -ReadinessOnly
Write-Host "Swagger UI disponible sur http://127.0.0.1:$GatewayPort/swagger-ui.html"
