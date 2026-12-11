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
if ($available.Count -ne 6) { throw 'Six demonstration scenarios are expected.' }
if (!$Scenario) { $Scenario = $available }
foreach ($id in $Scenario) {
    if ($id -cnotin $available) { throw "Unknown demonstration scenario: $id" }
    $job = Invoke-RestMethod "$base/lab/scenarios/$id" -Method Post -Headers @{Origin=$base; 'X-Skim-Runner'='1'} -TimeoutSec 5
    $deadline = [DateTime]::UtcNow.AddSeconds(360)
    do {
        Start-Sleep -Seconds 2
        $report = Invoke-RestMethod "$base/lab/results/$($job.id)" -TimeoutSec 5
    } while ($report.status -in @('QUEUED','RUNNING') -and [DateTime]::UtcNow -lt $deadline)
    if ($report.status -ne 'PASS' -or !$report.assertions.Count -or !$report.requests.Count) {
        $report | ConvertTo-Json -Depth 10
        throw "Demo Lab scenario failed: $id"
    }
    $report | ConvertTo-Json -Depth 10
    Write-Host "PASS $id | $($report.assertions.Count) assertions | $($report.requests.Count) HTTP requests"
}
