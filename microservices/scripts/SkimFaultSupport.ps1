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

function Invoke-CatalogueBurst {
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
    return $statuses
}
