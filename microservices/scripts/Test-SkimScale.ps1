#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080, [switch]$LocalBuild)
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

$compose += @('--profile','scale')
if ($LocalBuild) { $compose += @('-f',(Join-Path $project 'compose.local.yaml')) }
$replica = $false
try {
    $piste = Confirm-Status 'Create piste' (Invoke-Api POST '/api/v1/pistes' @{namePiste=$name; color='BLUE'; length=700; slope=13}) 201
    $pistePath = "/api/v1/pistes/$($piste.id)"
    $replica = $true
    docker compose @compose up -d --no-deps --no-build --wait --wait-timeout 100 piste-service-b | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Replica did not start' }
    $seen = [System.Collections.Generic.HashSet[string]]::new()
    $deadline = [DateTime]::UtcNow.AddSeconds(40)
    do {
        $timer = [Diagnostics.Stopwatch]::StartNew()
        $reply = $http.GetAsync("$baseUrl$pistePath").GetAwaiter().GetResult()
        try {
            Add-HttpObservation GET $pistePath ([int]$reply.StatusCode) $timer
            if ([int]$reply.StatusCode -eq 200) {
                foreach ($value in $reply.Headers.GetValues('X-Skim-Piste-Instance')) { [void]$seen.Add($value) }
            }
        }
        finally { $reply.Dispose() }
        if ($seen.Contains('piste-a') -and $seen.Contains('piste-b')) { break }
        Start-Sleep -Milliseconds 500
    } while ([DateTime]::UtcNow -lt $deadline)
    Assert-Value 'Gateway used both Eureka instances' (($seen | Sort-Object) -join ',') 'piste-a,piste-b'
} catch { $failure = $_.Exception.Message }
finally {
    if ($replica) {
        try {
            docker compose @compose stop --timeout 25 piste-service-b | Out-Null
            if ($LASTEXITCODE -ne 0) { throw 'Replica could not be stopped' }

            # Eureka and Gateway can still return the stopped instance for a short time.
            $stable = 0
            $deadline = [DateTime]::UtcNow.AddSeconds(60)
            do {
                $timer = [Diagnostics.Stopwatch]::StartNew()
                $reply = $http.GetAsync("$baseUrl$pistePath").GetAwaiter().GetResult()
                try {
                    Add-HttpObservation GET $pistePath ([int]$reply.StatusCode) $timer
                    if ([int]$reply.StatusCode -eq 200 -and
                        $reply.Headers.Contains('X-Skim-Piste-Instance') -and
                        $reply.Headers.GetValues('X-Skim-Piste-Instance') -contains 'piste-a') { $stable++ }
                    else { $stable = 0 }
                } finally { $reply.Dispose() }
                if ($stable -eq 6) { break }
                Start-Sleep -Milliseconds 600
            } while ([DateTime]::UtcNow -lt $deadline)
            Assert-Value 'Gateway recovered after stopping the replica' $stable 6
        } catch { if (-not $failure) { $failure = $_.Exception.Message } }
    }
    if ($piste) { try { Invoke-Api DELETE "/api/v1/pistes/$($piste.id)" | Out-Null } catch {} }
    $http.Dispose()
}

[ordered]@{schemaVersion=1; scenario='pistes.two-instance-balance'; status=if ($failure) {'FAIL'} else {'PASS'};
    assertions=$checks.ToArray(); requests=$requests.ToArray(); error=$failure} | ConvertTo-Json -Depth 8
if ($failure) { exit 1 }
exit 0
