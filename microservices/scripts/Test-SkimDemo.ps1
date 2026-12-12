#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$FrontendPort = 13000,
      [string[]]$Scenario)
$ErrorActionPreference = 'Stop'
$base = "http://127.0.0.1:$FrontendPort"
$page = Invoke-WebRequest $base -UseBasicParsing -TimeoutSec 10
if ($page.StatusCode -ne 200 -or $page.Content -notmatch 'src="(/assets/[^\"]+\.js)"') { throw 'React index or bundle missing.' }
$bundle = Invoke-WebRequest "$base$($Matches[1])" -UseBasicParsing -TimeoutSec 10
if ($bundle.StatusCode -ne 200 -or $bundle.RawContentLength -lt 1000) { throw 'React bundle not served.' }
$pistes = Invoke-RestMethod "$base/api/v1/pistes" -TimeoutSec 10
if ($null -eq $pistes.total) { throw 'Gateway response did not contain the pistes catalogue.' }
$labStatus = Invoke-RestMethod "$base/lab/status" -TimeoutSec 5
if (!$labStatus.workerReady -or $labStatus.busy) { throw 'Demo Worker must be connected and idle.' }

$available = (Invoke-RestMethod "$base/lab/scenarios" -TimeoutSec 5).id
$manifest = Get-Content (Join-Path $PSScriptRoot '../scenarios/manifest.json') -Raw -Encoding UTF8 | ConvertFrom-Json
if (Compare-Object $manifest.scenarios.id $available) { throw 'The runner scenarios differ from the manifest.' }
if (!$Scenario) { $Scenario = $available }
foreach ($id in $Scenario) {
    if ($id -cnotin $available) { throw "Unknown demonstration scenario: $id" }
    $job = Invoke-RestMethod "$base/lab/scenarios/$id" -Method Post -Headers @{Origin=$base; 'X-Skim-Runner'='1'} -TimeoutSec 5
    if ($id -eq 'resilience.mysql') {
        try {
            Invoke-RestMethod "$base/lab/scenarios/resilience.network" -Method Post -Headers @{Origin=$base; 'X-Skim-Runner'='1'} -TimeoutSec 5 | Out-Null
            throw 'A concurrent outage was accepted.'
        } catch { if ([int]$_.Exception.Response.StatusCode -ne 409) { throw } }
    }
    $deadline = [DateTime]::UtcNow.AddSeconds(360)
    do {
        Start-Sleep -Seconds 2
        $report = Invoke-RestMethod "$base/lab/results/$($job.id)" -TimeoutSec 5
    } while ($report.status -in @('QUEUED','RUNNING') -and [DateTime]::UtcNow -lt $deadline)
    if ($report.status -ne 'PASS' -or !$report.assertions.Count -or !$report.requests.Count) {
        $report | ConvertTo-Json -Depth 10
        throw "Demo Lab scenario failed: $id"
    }
    if ($id -in @('resilience.service-down','resilience.latency','resilience.malformed','resilience.network','resilience.mysql')) {
        $proof = @($report.timeline | Where-Object { $_.http })
        if (($proof.phase -join ',') -ne 'initial,initial,initial,incident,incident,recovery,recovery' -or
            ($proof.http.status -join ',') -ne '200,200,204,503,200,200,204' -or
            $proof[4].http.method -ne 'GET' -or $proof[4].http.path -ne '/api/v1/skiers') {
            throw "Chronological proof is incomplete: $id"
        }
    }
    $report | ConvertTo-Json -Depth 10
    Write-Host "PASS $id | $($report.assertions.Count) assertions | $($report.requests.Count) HTTP requests"
}
