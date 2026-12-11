#requires -Version 5.1
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $project '.env'
if (!(Test-Path -LiteralPath $envFile)) { return }
$runtime = Join-Path $project 'target/demo'
$stateFile = Join-Path $runtime 'worker.json'
$tokenFile = Join-Path $runtime 'worker-token'

if (Test-Path -LiteralPath $stateFile) {
    $state = Get-Content -LiteralPath $stateFile -Raw | ConvertFrom-Json
    $env:SKIM_FRONTEND_PORT = [string]$state.port
    $worker = Get-Process -Id $state.pid -ErrorAction SilentlyContinue
    if ($worker -and $worker.ProcessName -eq 'powershell' -and $worker.StartTime.ToFileTimeUtc() -eq $state.start) {
        $token = (Get-Content -LiteralPath $tokenFile -Raw).Trim()
        $deadline = [DateTime]::UtcNow.AddSeconds(360)
        do {
            $status = Invoke-RestMethod "http://127.0.0.1:$($state.port)/lab/worker/drain" -Method Post `
                -Headers @{Authorization = "Bearer $token"} -TimeoutSec 5
            if (-not $status.busy) { break }
            Start-Sleep -Seconds 2
        } while ([DateTime]::UtcNow -lt $deadline)
        if ($status.busy -or !$worker.WaitForExit(10000)) { throw 'Wait for the active scenario to restore its services.' }
    }
}

docker compose --profile '*' --env-file $envFile -f (Join-Path $project 'compose.yaml') -f (Join-Path $project 'compose.demo.yaml') down
if ($LASTEXITCODE -ne 0) { throw 'SKIM demo shutdown failed.' }
foreach ($path in @($stateFile, $tokenFile)) {
    if (Test-Path -LiteralPath $path) { Remove-Item -LiteralPath $path }
}
