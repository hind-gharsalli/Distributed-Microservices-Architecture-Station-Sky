function Invoke-Api([string]$Method, [string]$Path, $Body = $null) {
    $timer = [Diagnostics.Stopwatch]::StartNew()
    $request = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::new($Method), "$baseUrl$Path")
    try {
        if ($null -ne $Body) {
            $json = ConvertTo-Json -InputObject $Body -Depth 10 -Compress
            $request.Content = [System.Net.Http.StringContent]::new($json, [Text.Encoding]::UTF8, 'application/json')
        }
        $response = $http.SendAsync($request).GetAwaiter().GetResult()
        try {
            Add-HttpObservation $Method $Path ([int]$response.StatusCode) $timer
            $text = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
            [pscustomobject]@{
                Code = [int]$response.StatusCode
                Location = [string]$response.Headers.Location
                Json = if ($text -and $response.Content.Headers.ContentType.MediaType -like '*json') { ConvertFrom-Json $text }
            }
        } finally { $response.Dispose() }
    } finally { $request.Dispose() }
}

function Add-HttpObservation([string]$Method, [string]$Path, [int]$Status, [Diagnostics.Stopwatch]$Timer) {
    $requests.Add(@{method=$Method; path=$Path; status=$Status; elapsedMs=$Timer.ElapsedMilliseconds})
}

function Assert-Value([string]$Label, $Observed, $Expected) {
    $same = [object]::Equals([string]$Observed, [string]$Expected)
    $checks.Add([ordered]@{ label = $Label; expected = $Expected; observed = $Observed; passed = $same })
    if (-not $same) { throw "$Label attendu [$Expected], reçu [$Observed]" }
}

function Confirm-Status([string]$Label, $Response, [int]$Code) {
    Assert-Value $Label $Response.Code $Code
    return $Response.Json
}

function Read-Sql([string]$Service, [string]$Query) {
    # Stream SQL over stdin. The Windows native argument parser never sees the query or its quotes.
    $value = $Query | docker compose @compose exec -T $Service sh -c 'export MYSQL_PWD=$MYSQL_PASSWORD; exec mysql --batch --skip-column-names --user=$MYSQL_USER --database=$MYSQL_DATABASE'
    if ($LASTEXITCODE -ne 0) { throw "Lecture de contrôle MySQL échouée pour $Service" }
    return ($value -join "`n").Trim()
}

