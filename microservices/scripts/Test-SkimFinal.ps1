#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080, [switch]$LocalBuild)
$ErrorActionPreference = 'Stop'

& (Join-Path $PSScriptRoot 'Test-Skim.ps1') -GatewayPort $GatewayPort
& (Join-Path $PSScriptRoot 'Test-SkimSprint2.ps1') -GatewayPort $GatewayPort
foreach ($script in @('Test-SkimRegistration.ps1', 'Test-SkimResilience.ps1', 'Test-SkimScale.ps1', 'Test-SkimObservability.ps1')) {
    $params = @{GatewayPort=$GatewayPort}
    if ($script -eq 'Test-SkimScale.ps1' -and $LocalBuild) { $params.LocalBuild = $true }
    & (Join-Path $PSScriptRoot $script) @params
    if ($LASTEXITCODE -ne 0) { throw "FAIL $script" }
}
Write-Host 'PASS Station Ski'
