#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$GatewayPort = 18080, [switch]$ReadinessOnly)

$ErrorActionPreference = 'Stop'
$baseUrl = "http://127.0.0.1:$GatewayPort"
$path = '/api/v1/pistes'
$deadline = [DateTime]::UtcNow.AddSeconds(60)
do {
    try {
        $catalogue = Invoke-RestMethod "$baseUrl$path" -TimeoutSec 5
        break
    } catch {
        if ([DateTime]::UtcNow -ge $deadline) { throw }
        Start-Sleep -Seconds 2
    }
} while ($true)
if ($null -eq $catalogue.total) { throw 'Le catalogue ne respecte pas le contrat.' }
if ($ReadinessOnly) { return }

$api = Invoke-RestMethod "$baseUrl/openapi/pistes"
if (-not $api.openapi -or -not $api.paths.PSObject.Properties[$path]) { throw 'Contrat OpenAPI Pistes introuvable.' }
$swagger = Invoke-WebRequest "$baseUrl/swagger-ui.html" -UseBasicParsing
if ($swagger.StatusCode -ne 200 -or $swagger.Content -notmatch 'Swagger UI') { throw 'Swagger UI introuvable.' }
foreach ($probe in @(
    @{path='/api/v1/pistes'; headers=@{Origin='https://example.invalid'}; code=403},
    @{path='/internal/v1/skiers/1/course-eligibility'; headers=@{}; code=404}
)) {
    try {
        Invoke-WebRequest "$baseUrl$($probe.path)" -Headers $probe.headers -UseBasicParsing -TimeoutSec 5 | Out-Null
        throw "Gateway accepted restricted request: $($probe.path)"
    } catch {
        if ([int]$_.Exception.Response.StatusCode -ne $probe.code) { throw }
    }
}
Write-Host 'PASS Gateway boundary: foreign origin 403, internal route 404.'
$id = $null
try {
    $body = @{ namePiste = 'Piste de demonstration ' + [guid]::NewGuid().ToString('N'); color = 'BLUE'; length = 600; slope = 12 }
    $created = Invoke-WebRequest "$baseUrl$path" -UseBasicParsing -Method Post -ContentType 'application/json' -Body ($body | ConvertTo-Json -Compress)
    $piste = $created.Content | ConvertFrom-Json
    $id = $piste.id
    if ($created.StatusCode -ne 201 -or $created.Headers.Location -ne "$path/$id") { throw 'Une création doit répondre 201 avec Location.' }
    $read = Invoke-RestMethod "$baseUrl$path/$id"
    if ($read.namePiste -ne $body.namePiste -or $read.color -ne 'BLUE' -or $read.length -ne 600) { throw 'La lecture ne retrouve pas la piste enregistrée.' }
    Write-Host "POST 201 et GET 200 - piste $id retrouvée via la passerelle."

    $body.length = -1
    try {
        Invoke-RestMethod "$baseUrl$path" -Method Post -ContentType 'application/json' -Body ($body | ConvertTo-Json -Compress) | Out-Null
        throw 'La requête invalide a été acceptée.'
    } catch {
        if ($_.Exception.Response.StatusCode -ne 400) { throw }
    }
    Write-Host 'POST 400 - longueur négative rejetée. Swagger UI et OpenAPI vérifiés.'
} finally {
    if ($null -ne $id) { Invoke-RestMethod "$baseUrl$path/$id" -Method Delete | Out-Null }
}
