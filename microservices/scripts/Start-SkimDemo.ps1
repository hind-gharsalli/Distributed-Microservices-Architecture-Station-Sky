#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080,
      [ValidateRange(1024, 65535)][int]$FrontendPort = 13000,
      [switch]$LocalBuild)
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$frontend = Join-Path $project 'frontend'
$runtimeDir = Join-Path $project 'target/demo'
$pidFile = Join-Path $runtimeDir 'runner.json'
if (Test-Path -LiteralPath $pidFile) { throw 'Une session Demo Lab existe. Exécuter Stop-SkimDemo.ps1.' }
& (Join-Path $PSScriptRoot 'Start-Skim.ps1') -GatewayPort $GatewayPort -LocalBuild:$LocalBuild -DemoFaults -Observability
Push-Location $frontend
try {
    npm.cmd ci --no-audit --no-fund
    if ($LASTEXITCODE -ne 0) { throw 'Installation npm échouée.' }
    npm.cmd run build
    if ($LASTEXITCODE -ne 0) { throw 'Construction React échouée.' }
} finally { Pop-Location }
New-Item -ItemType Directory -Path $runtimeDir -Force | Out-Null
$env:SKIM_FRONTEND_PORT = [string]$FrontendPort
$env:SKIM_GATEWAY_PORT = [string]$GatewayPort
$env:SKIM_DEMO_LOCAL_BUILD = $LocalBuild.ToString().ToLowerInvariant()
$node = (Get-Command node.exe -ErrorAction Stop).Source
$runner = Start-Process -FilePath $node -ArgumentList 'runner.mjs' -WorkingDirectory $frontend -WindowStyle Hidden -PassThru -RedirectStandardOutput (Join-Path $runtimeDir 'runner.log') -RedirectStandardError (Join-Path $runtimeDir 'runner-error.log')
@{id=$runner.Id; start=$runner.StartTime.ToFileTimeUtc(); port=$FrontendPort} | ConvertTo-Json | Set-Content -LiteralPath $pidFile -Encoding Ascii
$deadline=[DateTime]::UtcNow.AddSeconds(25)
do {
    if ($runner.HasExited) { throw 'Le Demo Runner a quitté. Voir microservices/target/demo/runner-error.log.' }
    try {
        Invoke-RestMethod "http://127.0.0.1:$FrontendPort/lab/status" -TimeoutSec 2 | Out-Null
        Write-Host "Demo Lab disponible sur http://127.0.0.1:$FrontendPort"
        return
    } catch { Start-Sleep -Seconds 1 }
} while ([DateTime]::UtcNow -lt $deadline)
throw 'Demo Lab indisponible.'
