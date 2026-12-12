#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$FrontendPort = 13000,
      [ValidateRange(1024, 65535)][int]$GatewayPort = 18080,
      [switch]$LocalBuild)
$ErrorActionPreference = 'Stop'
$base = "http://127.0.0.1:$FrontendPort/lab/worker"
$runtime = Join-Path (Split-Path -Parent $PSScriptRoot) 'target/demo'
$token = (Get-Content -LiteralPath (Join-Path $runtime 'worker-token') -Raw).Trim()
$headers = @{ Authorization = "Bearer $token" }
$commands = @{
    'skiers.piste-assignment' = @('Invoke-SkimScenario.ps1', '-Scenario', 'skiers.piste-assignment')
    'school.course-instructor' = @('Invoke-SkimScenario.ps1', '-Scenario', 'school.course-instructor')
    'registrations.capacity-cqrs' = @('Test-SkimRegistration.ps1')
    'resilience.piste-faults' = @('Test-SkimResilience.ps1')
    'pistes.two-instance-balance' = @('Test-SkimScale.ps1')
    'observability.distributed-trace' = @('Test-SkimObservability.ps1')
}
foreach ($mode in @('service-down','latency','malformed','network','mysql','retry','breaker','fallback','rate-limit')) {
    $commands["resilience.$mode"] = @('Test-SkimFault.ps1', '-Mode', $mode)
}
if ($LocalBuild) { $commands['pistes.two-instance-balance'] += '-LocalBuild' }

function Invoke-Scenario($Job) {
    $command = $commands[[string]$Job.scenario]
    if (-not $command) { return @{ exitCode = 1; result = $null } }
    $arguments = @('-NoProfile', '-NonInteractive', '-File', (Join-Path $PSScriptRoot $command[0]), '-GatewayPort', $GatewayPort)
    $arguments += @($command | Select-Object -Skip 1)
    $stderr = Join-Path $runtime 'scenario-stderr.log'
    $ErrorActionPreference = 'Continue'
    $lines = @(& powershell.exe @arguments 2> $stderr)
    $code = $LASTEXITCODE
    $output = ($lines -join "`n").Trim()
    # Native tools may print a status line before the single JSON report.
    $start = $output.IndexOf("{`n")
    $result = $null
    if ($start -ge 0) {
        try { $result = ConvertFrom-Json -InputObject $output.Substring($start) } catch { }
    }
    return @{ exitCode = $code; result = $result }
}

$lock = [IO.File]::Open((Join-Path $runtime 'worker.lock'), 'OpenOrCreate', 'ReadWrite', 'None')
try {
    $report = $null
    $failures = 0
    while ($true) {
        try {
            if ($report) {
                Invoke-RestMethod "$base/results/$jobId" -Method Post -Headers $headers -ContentType 'application/json; charset=utf-8' -Body $report -TimeoutSec 5 | Out-Null
                $report = $null
            }
            $next = Invoke-RestMethod "$base/poll" -Method Post -Headers $headers -TimeoutSec 5
            $failures = 0
        } catch {
            $failures++
            if ($failures -ge 20) { throw 'Demo Runner unreachable.' }
            Start-Sleep -Seconds 1
            continue
        }
        if ($next.stop) { break }
        $parsed = [guid]::Empty
        if ($next.job -and [guid]::TryParseExact([string]$next.job.id, 'D', [ref]$parsed)) {
            $jobId = $parsed.ToString('D')
            try { $result = Invoke-Scenario $next.job } catch { $result = @{ exitCode = 1; result = $null } }
            $report = $result | ConvertTo-Json -Depth 20 -Compress
        } else {
            Start-Sleep -Seconds 1
        }
    }
} finally { $lock.Dispose() }
