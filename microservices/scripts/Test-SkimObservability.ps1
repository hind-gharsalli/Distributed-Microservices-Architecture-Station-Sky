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

$traceId = [guid]::NewGuid().ToString('N')
try {
    $piste = Confirm-Status 'Create piste' (Invoke-Api POST '/api/v1/pistes' @{namePiste=$name; color='BLUE'; length=600; slope=12}) 201
    $skier = Confirm-Status 'Create skier' (Invoke-Api POST '/api/v1/skiers' @{firstName=$name; lastName='Demo';
        dateOfBirth='1990-01-01'; subscription=@{startDate='2026-01-01'; price=60; typeSub='ANNUAL'}}) 201
    $assignPath = "/api/v1/skiers/$($skier.id)/pistes/$($piste.id)"
    $spanId = $traceId.Substring(0, 16)
    $request = [Net.Http.HttpRequestMessage]::new([Net.Http.HttpMethod]::Put, "$baseUrl$assignPath")
    $request.Headers.Add('traceparent', "00-$traceId-$spanId-01")
    try {
        $timer = [Diagnostics.Stopwatch]::StartNew()
        $response = $http.SendAsync($request).GetAwaiter().GetResult()
        try {
            Add-HttpObservation PUT $assignPath ([int]$response.StatusCode) $timer
            Assert-Value 'Traced real Feign call' ([int]$response.StatusCode) 204
        }
        finally { $response.Dispose() }
    } finally { $request.Dispose() }
    $deadline = [DateTime]::UtcNow.AddSeconds(50)
    do {
        try {
            $spans = Invoke-RestMethod "http://127.0.0.1:19411/api/v2/trace/$traceId" -TimeoutSec 5
            $names = @($spans.localEndpoint.serviceName | Sort-Object -Unique)
            if ('skier-service' -in $names -and 'piste-service' -in $names) { break }
        } catch {}
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    Assert-Value 'Gateway span found' ('api-gateway' -in $names) $true
    Assert-Value 'Skier span found with same trace ID' ('skier-service' -in $names) $true
    Assert-Value 'Piste span found with same trace ID' ('piste-service' -in $names) $true
    $scrapes = Invoke-RestMethod 'http://127.0.0.1:19090/api/v1/query?query=up%7Bjob%3D%22station-ski%22%7D' -TimeoutSec 5
    Assert-Value 'Prometheus sees five healthy targets' (@($scrapes.data.result | Where-Object { $_.value[1] -eq '1' }).Count) 5
    $grafana = Invoke-RestMethod 'http://127.0.0.1:13001/api/dashboards/uid/station-ski' -TimeoutSec 5
    Assert-Value 'Grafana provisioned dashboard' $grafana.dashboard.uid 'station-ski'
} catch { $failure = $_.Exception.Message }
finally {
    if ($skier) { try { Invoke-Api DELETE "/api/v1/skiers/$($skier.id)" | Out-Null } catch {} }
    if ($piste) { try { Invoke-Api DELETE "/api/v1/pistes/$($piste.id)" | Out-Null } catch {} }
    $http.Dispose()
}

[ordered]@{schemaVersion=1; scenario='observability.distributed-trace'; status=if ($failure) {'FAIL'} else {'PASS'};
    assertions=$checks.ToArray(); requests=$requests.ToArray(); error=$failure; traceId=$traceId} | ConvertTo-Json -Depth 8
if ($failure) { exit 1 }
exit 0
