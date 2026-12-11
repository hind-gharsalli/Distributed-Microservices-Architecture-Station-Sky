#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080)

$ErrorActionPreference = 'Stop'
try {
    & (Join-Path $PSScriptRoot 'Test-Skim.ps1') -GatewayPort $GatewayPort
} catch {
    throw "FAIL pistes.catalogue. $($_.Exception.Message)"
}
$manifest = Get-Content -Raw -LiteralPath (Join-Path (Split-Path -Parent $PSScriptRoot) 'scenarios/manifest.json') | ConvertFrom-Json
foreach ($item in $manifest.scenarios | Where-Object id -In @('skiers.piste-assignment', 'school.course-instructor')) {
    & (Join-Path $PSScriptRoot 'Invoke-SkimScenario.ps1') -Scenario $item.id -GatewayPort $GatewayPort
    if ($LASTEXITCODE -ne 0) { throw "FAIL $($item.id)" }
}
Write-Host 'PASS Sprint 2'
