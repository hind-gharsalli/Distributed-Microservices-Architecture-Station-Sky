#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080,
      [ValidateRange(1024, 65535)][int]$FrontendPort = 13000,
      [switch]$LocalBuild)
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$runtime = Join-Path $project 'target/demo'
$tokenFile = Join-Path $runtime 'worker-token'
$stateFile = Join-Path $runtime 'worker.json'
$base = "http://127.0.0.1:$FrontendPort"

if (Test-Path -LiteralPath $stateFile) {
    $state = Get-Content -LiteralPath $stateFile -Raw | ConvertFrom-Json
    $process = Get-Process -Id $state.pid -ErrorAction SilentlyContinue
    if ($process -and $process.ProcessName -eq 'powershell' -and $process.StartTime.ToFileTimeUtc() -eq $state.start) {
        if ($state.port -ne $FrontendPort -or $state.gatewayPort -ne $GatewayPort -or $state.localBuild -ne [bool]$LocalBuild) {
            throw 'Stop the current demo before changing its parameters.'
        }
        if ((Invoke-RestMethod "$base/lab/status" -TimeoutSec 5).workerReady) {
            Write-Host "Demo Lab disponible sur $base"
            return
        }
        throw 'The local worker is running but has not connected. Check its log or stop the demo.'
    }
}

& (Join-Path $PSScriptRoot 'Start-Skim.ps1') -GatewayPort $GatewayPort -LocalBuild:$LocalBuild -DemoFaults -Observability
New-Item -ItemType Directory -Path $runtime -Force | Out-Null
if (!(Test-Path -LiteralPath $tokenFile)) {
    $bytes = New-Object byte[] 32
    $random = [Security.Cryptography.RandomNumberGenerator]::Create()
    try { $random.GetBytes($bytes) } finally { $random.Dispose() }
    [IO.File]::WriteAllText($tokenFile, [BitConverter]::ToString($bytes).Replace('-', '').ToLowerInvariant())
}

$env:SKIM_FRONTEND_PORT = [string]$FrontendPort
$compose = @('--env-file', (Join-Path $project '.env'), '-f', (Join-Path $project 'compose.yaml'),
    '-f', (Join-Path $project 'compose.demo.yaml'))
docker compose @compose up -d --build --no-deps --wait --wait-timeout 90 frontend
if ($LASTEXITCODE -ne 0) { throw 'Frontend Docker failed to start.' }

$worker = Join-Path $PSScriptRoot 'Invoke-SkimDemoWorker.ps1'
$arguments = @('-NoProfile', '-NonInteractive', '-File', ('"{0}"' -f $worker), '-FrontendPort', $FrontendPort, '-GatewayPort', $GatewayPort)
if ($LocalBuild) { $arguments += '-LocalBuild' }
$process = Start-Process -FilePath powershell.exe -ArgumentList $arguments -WorkingDirectory $project -WindowStyle Hidden -PassThru `
    -RedirectStandardOutput (Join-Path $runtime 'worker.log') -RedirectStandardError (Join-Path $runtime 'worker-error.log')
@{pid=$process.Id; start=$process.StartTime.ToFileTimeUtc(); port=$FrontendPort; gatewayPort=$GatewayPort; localBuild=[bool]$LocalBuild} |
    ConvertTo-Json | Set-Content -LiteralPath $stateFile -Encoding Ascii

$deadline = [DateTime]::UtcNow.AddSeconds(25)
do {
    if ($process.HasExited) { throw 'Worker exited. See microservices/target/demo/worker-error.log.' }
    try { $status = Invoke-RestMethod "$base/lab/status" -TimeoutSec 2 } catch { $status = $null }
    if ($status.workerReady) {
        Write-Host "Demo Lab disponible sur $base"
        return
    }
    Start-Sleep -Seconds 1
} while ([DateTime]::UtcNow -lt $deadline)
throw 'The PowerShell worker did not connect to the frontend.'
