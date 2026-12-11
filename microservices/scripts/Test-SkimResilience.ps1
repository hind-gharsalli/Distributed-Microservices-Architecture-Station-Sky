#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$project = Split-Path -Parent $PSScriptRoot
$compose = @('--env-file', (Join-Path $project '.env'), '-f', (Join-Path $project 'compose.yaml'))
$baseUrl = "http://127.0.0.1:$GatewayPort"
$checks = [System.Collections.Generic.List[object]]::new()
$requests = [System.Collections.Generic.List[object]]::new()
$http = [System.Net.Http.HttpClient]::new()
$http.Timeout = [TimeSpan]::FromSeconds(18)
$failure = $null
. (Join-Path $PSScriptRoot 'SkimScenarioSupport.ps1')
$name = 'Lab-' + [guid]::NewGuid().ToString('N').Substring(0, 10)

function Invoke-LabDocker([string[]]$Arguments) {
    & docker @Arguments | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Docker lab action failed' }
}

function Set-Fault([string]$Mode) {
    Invoke-LabDocker (@('compose') + $compose + @('exec','-T','piste-service','sh','-c',
        'wget -qO- --header=X-Skim-Lab-Token:$SKIM_DEMO_FAULT_TOKEN --post-data= http://127.0.0.1:18081/internal/lab/piste-fault?mode=$1',
        'skim-lab',$Mode))
}

function Read-Metric([string]$Metric) {
    $metricLines = @(docker compose @compose exec -T skier-service wget -qO- http://127.0.0.1:18082/actuator/prometheus)
    if ($LASTEXITCODE -ne 0) { throw 'Missing metrics endpoint' }
    $line = $metricLines | Where-Object { $_ -match "^$Metric(?:\{[^}]*\})? (\S+)" } | Select-Object -First 1
    if ($line) { return [double]::Parse(($line -split ' ')[-1], [Globalization.CultureInfo]::InvariantCulture) }
    return 0
}

function Wait-Assignment {
    $deadline = [DateTime]::UtcNow.AddSeconds(50)
    do {
        $reply = Invoke-Api PUT $assignPath
        if ($reply.Code -eq 204) { return }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    throw 'Piste assignment did not recover'
}

$networkDisconnected = $false
$dbStopped = $false
$faultActive = $false
try {
    $piste = Confirm-Status 'Create piste' (Invoke-Api POST '/api/v1/pistes' @{namePiste=$name; color='BLUE'; length=600; slope=12}) 201
    $skier = Confirm-Status 'Create skier' (Invoke-Api POST '/api/v1/skiers' @{firstName=$name; lastName='Demo';
        dateOfBirth='1990-01-01'; subscription=@{startDate='2026-01-01'; price=60; typeSub='ANNUAL'}}) 201
    $assignPath = "/api/v1/skiers/$($skier.id)/pistes/$($piste.id)"
    Wait-Assignment
    foreach ($i in 1..3) { Confirm-Status 'Stabilize breaker before the experiment' (Invoke-Api PUT $assignPath) 204 | Out-Null }
    $before = Read-Metric 'skim_piste_retry_total'
    Set-Fault malformed
    $faultActive = $true
    $invalid = Confirm-Status 'Malformed upstream response fallback' (Invoke-Api PUT $assignPath) 503
    Assert-Value 'Malformed response is classified' $invalid.code 'PISTE_UNAVAILABLE'
    Assert-Value 'Two retries after the first attempt' ((Read-Metric 'skim_piste_retry_total') - $before) 2

    Set-Fault slow
    $watch = [Diagnostics.Stopwatch]::StartNew()
    Confirm-Status '6-second upstream latency fallback' (Invoke-Api PUT $assignPath) 503 | Out-Null
    Assert-Value 'Retry window includes three read timeouts' ($watch.Elapsed.TotalSeconds -ge 6) $true
    Set-Fault malformed
    foreach ($i in 1..4) { Confirm-Status "Failure for circuit breaker $i" (Invoke-Api PUT $assignPath) 503 | Out-Null }
    Assert-Value 'Circuit breaker rejected real calls' ((Read-Metric 'skim_piste_breaker_rejected_total') -gt 0) $true
    Set-Fault none
    $faultActive = $false
    Wait-Assignment

    Invoke-LabDocker @('network','disconnect','skim-s1-app','skim-s1-piste')
    $networkDisconnected = $true
    Confirm-Status 'Dependency disconnected from application network' (Invoke-Api PUT $assignPath) 503 | Out-Null
    Invoke-LabDocker @('network','connect','--alias','piste-service','skim-s1-app','skim-s1-piste')
    $networkDisconnected = $false
    Wait-Assignment

    Invoke-LabDocker (@('compose') + $compose + @('stop','piste-db'))
    $dbStopped = $true
    Confirm-Status 'Piste database unavailable' (Invoke-Api PUT $assignPath) 503 | Out-Null
    Invoke-LabDocker (@('compose') + $compose + @('start','piste-db'))
    $dbStopped = $false
    Wait-Assignment
    Assert-Value 'Faults preserve the initial assignment' (Read-Sql 'skier-db' "SELECT COUNT(*) FROM skier_piste WHERE skier_id=$($skier.id);") 1

    $cataloguePath = '/api/v1/pistes'
    $pendingRequests = @(1..36 | ForEach-Object {
        $timer = [Diagnostics.Stopwatch]::StartNew()
        @{task = $http.GetAsync("$baseUrl$cataloguePath"); timer = $timer}
    })
    $statuses = foreach ($pending in $pendingRequests) {
        $reply = $pending.task.GetAwaiter().GetResult()
        try {
            $status = [int]$reply.StatusCode
            Add-HttpObservation GET $cataloguePath $status $pending.timer
            $status
        } finally { $reply.Dispose() }
    }
    Assert-Value 'Concurrent catalogue calls contain 429 responses' (429 -in $statuses) $true
    Assert-Value 'Concurrent catalogue calls still contain successes' (200 -in $statuses) $true
} catch { $failure = $_.Exception.Message }
finally {
    try {
        if ($networkDisconnected) { Invoke-LabDocker @('network','connect','--alias','piste-service','skim-s1-app','skim-s1-piste') }
        if ($dbStopped) { Invoke-LabDocker (@('compose') + $compose + @('start','piste-db')) }
        if ($faultActive) { Set-Fault none }
        if ($skier) { Invoke-Api DELETE "/api/v1/skiers/$($skier.id)" | Out-Null }
        if ($piste) { Invoke-Api DELETE "/api/v1/pistes/$($piste.id)" | Out-Null }
    } catch { $failure = (@($failure, $_.Exception.Message) | Where-Object { $_ }) -join ' | ' }
    $http.Dispose()
}

[ordered]@{schemaVersion=1; scenario='resilience.piste-faults'; status=if ($failure) {'FAIL'} else {'PASS'};
    assertions=$checks.ToArray(); requests=$requests.ToArray(); error=$failure} | ConvertTo-Json -Depth 8
if ($failure) { exit 1 }
exit 0
