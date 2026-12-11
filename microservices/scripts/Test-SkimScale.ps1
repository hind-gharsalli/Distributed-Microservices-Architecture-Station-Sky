#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080, [switch]$LocalBuild)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$project = Split-Path -Parent $PSScriptRoot
$compose = @('--env-file', (Join-Path $project '.env'), '-f', (Join-Path $project 'compose.yaml'))
$baseUrl = "http://127.0.0.1:$GatewayPort"
$checks = [System.Collections.Generic.List[object]]::new()
$http = [System.Net.Http.HttpClient]::new()
$http.Timeout = [TimeSpan]::FromSeconds(18)
$failure = $null
. (Join-Path $PSScriptRoot 'SkimScenarioSupport.ps1')
$name = 'Lab-' + [guid]::NewGuid().ToString('N').Substring(0, 10)

$compose += @('--profile','scale')
if ($LocalBuild) { $compose += @('-f',(Join-Path $project 'compose.local.yaml')) }
$replica = $false
try {
    $piste = Confirm-Status 'Create piste' (Invoke-Api POST '/api/v1/pistes' @{namePiste=$name; color='BLUE'; length=700; slope=13}) 201
    docker compose @compose up -d --no-deps --no-build --wait --wait-timeout 100 piste-service-b | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Replica did not start' }
    $replica = $true
    $seen = [System.Collections.Generic.HashSet[string]]::new()
    $deadline = [DateTime]::UtcNow.AddSeconds(40)
    do {
        $reply = $http.GetAsync("$baseUrl/api/v1/pistes/$($piste.id)").GetAwaiter().GetResult()
        try { if ([int]$reply.StatusCode -eq 200) { foreach ($value in $reply.Headers.GetValues('X-Skim-Piste-Instance')) { [void]$seen.Add($value) } } }
        finally { $reply.Dispose() }
        if ($seen.Contains('piste-a') -and $seen.Contains('piste-b')) { break }
        Start-Sleep -Milliseconds 500
    } while ([DateTime]::UtcNow -lt $deadline)
    Assert-Value 'Gateway used both Eureka instances' (($seen | Sort-Object) -join ',') 'piste-a,piste-b'
} catch { $failure = $_.Exception.Message }
finally {
    if ($replica) {
        docker compose @compose stop piste-service-b | Out-Null
        if ($LASTEXITCODE -ne 0) { $failure = 'Replica could not be stopped' }
    }
    if ($piste) { try { Invoke-Api DELETE "/api/v1/pistes/$($piste.id)" | Out-Null } catch {} }
    $http.Dispose()
}

[ordered]@{schemaVersion=1; scenario='pistes.two-instance-balance'; status=if ($failure) {'FAIL'} else {'PASS'};
    assertions=$checks.ToArray(); error=$failure} | ConvertTo-Json -Depth 8
if ($failure) { exit 1 }
exit 0
