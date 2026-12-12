#requires -Version 5.1
param(
    [Parameter(Mandatory)][ValidateSet('service-down','latency','malformed','network','mysql','retry','breaker','fallback','rate-limit')][string]$Mode,
    [ValidateRange(1024, 65535)][int]$GatewayPort = 18080
)
$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$project = Split-Path -Parent $PSScriptRoot
$compose = @('--env-file', (Join-Path $project '.env'), '-f', (Join-Path $project 'compose.yaml'))
$baseUrl = "http://127.0.0.1:$GatewayPort"
$checks = [System.Collections.Generic.List[object]]::new()
$requests = [System.Collections.Generic.List[object]]::new()
$timeline = [System.Collections.Generic.List[object]]::new()
$http = [System.Net.Http.HttpClient]::new()
$http.Timeout = [TimeSpan]::FromSeconds(15)
. (Join-Path $PSScriptRoot 'SkimScenarioSupport.ps1')
. (Join-Path $PSScriptRoot 'SkimFaultSupport.ps1')

function Add-Step($Phase, $Label, $Detail, $Proof = $null) {
    $timeline.Add([ordered]@{phase=$Phase; label=$Label; detail=$Detail; http=$Proof})
}

function Observe($Phase, $Label, $Method, $Path, $Detail) {
    $response = Invoke-Api $Method $Path
    Add-Step $Phase $Label $Detail $requests[$requests.Count - 1]
    return $response
}

function Get-ContainerRunning($Name) {
    $running = docker inspect --format '{{.State.Running}}' $Name
    if ($LASTEXITCODE -ne 0) { throw "Conteneur introuvable : $Name" }
    return $running -eq 'true'
}

function Test-PisteNetwork {
    $networks = docker inspect --format '{{json .NetworkSettings.Networks}}' skim-s1-piste
    if ($LASTEXITCODE -ne 0) { throw 'Réseau de Pistes illisible.' }
    return $null -ne ($networks | ConvertFrom-Json).'skim-s1-app'
}

function Wait-Response($Method, $Path, $Expected, $Seconds) {
    $deadline = [DateTime]::UtcNow.AddSeconds($Seconds)
    do {
        $response = Invoke-Api $Method $Path
        if ($response.Code -eq $Expected) { return $response }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    return $response
}

$failure = $null
$restore = $false
$fault = switch ($Mode) {
    'service-down' { 'service-down' }
    'network' { 'network' }
    'mysql' { 'mysql' }
    'latency' { 'slow' }
    'rate-limit' { 'rate-limit' }
    default { 'malformed' }
}
$faultDescription = @{
    'service-down' = 'Le conteneur piste-service a été arrêté.'
    'network' = 'Pistes a été déconnecté de skim-s1-app. Son accès à son réseau MySQL est conservé.'
    'mysql' = 'Le conteneur piste-db a été arrêté. Le service Pistes tourne encore, avec sa base inaccessible.'
    'slow' = 'Le service Pistes injecte 6 secondes de latence. Le client OpenFeign dépasse son délai de lecture.'
    'malformed' = 'Le service Pistes répond avec un document invalide que le client OpenFeign rejette.'
}

try {
    if ($Mode -eq 'rate-limit') {
        $statuses = Invoke-CatalogueBurst
        Assert-Value 'Une partie de la rafale est acceptée' (200 -in $statuses) $true
        Assert-Value 'Le quota rejette des requêtes' (429 -in $statuses) $true
    } else {
        $replica = docker ps -q --filter 'name=^/skim-piste-b$'
        if ($LASTEXITCODE -ne 0 -or $replica) { throw 'La pile doit avoir une seule instance de Pistes.' }
        # Keep two reusable synthetic records. No scenario removes rows or volumes.
        $pisteId = Read-Sql 'piste-db' "SELECT num_piste FROM piste WHERE name_piste='SKIM-Demo-Lab-Isolation' AND archived=0 ORDER BY num_piste LIMIT 1;"
        if (!$pisteId) {
            $pisteId = (Confirm-Status 'Créer la piste de démonstration' (Invoke-Api POST '/api/v1/pistes' @{namePiste='SKIM-Demo-Lab-Isolation';color='BLUE';length=600;slope=12}) 201).id
        }
        $skierId = Read-Sql 'skier-db' "SELECT num_skier FROM skier WHERE first_name='SKIM-Demo-Lab-Isolation' AND last_name='Exercice' ORDER BY num_skier LIMIT 1;"
        if (!$skierId) {
            $skierId = (Confirm-Status 'Créer le skieur de démonstration' (Invoke-Api POST '/api/v1/skiers' @{firstName='SKIM-Demo-Lab-Isolation';lastName='Exercice';dateOfBirth='1990-01-01';subscription=@{startDate='2026-01-01';price=60;typeSub='ANNUAL'}}) 201).id
        }
        $pistePath = "/api/v1/pistes/$([long]$pisteId)"
        $assignPath = "/api/v1/skiers/$([long]$skierId)/pistes/$([long]$pisteId)"
        Assert-Value 'Pistes disponible au départ' (Observe 'initial' 'Pistes disponible' GET $pistePath 'Lecture du catalogue dans MySQL Pistes.').Code 200
        Assert-Value 'Skieurs disponible au départ' (Observe 'initial' 'Skieurs disponible' GET '/api/v1/skiers' 'Lecture dans la base dédiée de Skieurs.').Code 200
        [void](Wait-Response PUT $assignPath 204 60)
        for ($i=0; $i -lt 3; $i++) { Assert-Value 'Affectation valide avant injection' (Invoke-Api PUT $assignPath).Code 204 }
        Assert-Value 'Affectation avant injection' (Observe 'initial' 'Appel interservices valide' PUT $assignPath 'Skieurs valide la piste via OpenFeign.').Code 204

        if ($Mode -eq 'retry') { $before = Read-Metric 'skim_piste_retry_total' }
        if ($Mode -eq 'breaker') { $before = Read-Metric 'skim_piste_breaker_rejected_total' }
        $injectionTimer = [Diagnostics.Stopwatch]::StartNew()
        $restore = $true
        switch ($fault) {
            'service-down' { Invoke-LabDocker (@('compose') + $compose + @('stop','piste-service')) }
            'mysql' { Invoke-LabDocker (@('compose') + $compose + @('stop','piste-db')) }
            'network' { Invoke-LabDocker @('network','disconnect','skim-s1-app','skim-s1-piste') }
            default { Set-Fault $fault }
        }
        Add-Step 'injection' 'Panne injectée' $faultDescription[$fault]

        $failed = Observe 'incident' 'L''affectation dépendante échoue' PUT $assignPath 'Skieurs ne peut plus valider la piste. Le fallback signale l''indisponibilité.'
        $failedTime = $requests[$requests.Count - 1].elapsedMs
        $independent = Observe 'incident' 'Skieurs répond pendant la panne' GET '/api/v1/skiers' 'Cette lecture utilise uniquement MySQL Skieurs. La restauration commence après cette requête.'
        Assert-Value 'Code HTTP de l''affectation pendant la panne' $failed.Code 503
        Assert-Value 'Code du fallback' $failed.Json.code 'PISTE_UNAVAILABLE'
        Assert-Value 'Code HTTP indépendant pendant la panne' $independent.Code 200
        switch ($fault) {
            'service-down' { Assert-Value 'Pistes toujours arrêté après le GET indépendant' (Get-ContainerRunning 'skim-s1-piste') $false }
            'mysql' {
                Assert-Value 'MySQL Pistes toujours arrêté après le GET indépendant' (Get-ContainerRunning 'skim-s1-piste-db') $false
                Assert-Value 'Application Pistes restée démarrée' (Get-ContainerRunning 'skim-s1-piste') $true
            }
            'network' { Assert-Value 'Pistes toujours hors du réseau après le GET indépendant' (Test-PisteNetwork) $false }
            'slow' { Assert-Value 'Appel dépendant au-delà de cinq secondes' ($failedTime -gt 5000) $true }
        }
        if ($fault -in @('slow','malformed')) {
            Assert-Value 'Les deux appels ont eu lieu avant expiration de la panne injectée' ($injectionTimer.Elapsed.TotalSeconds -lt 30) $true
        }
        if ($Mode -eq 'retry') { Assert-Value 'Deux nouvelles tentatives mesurées après le premier appel' ((Read-Metric 'skim_piste_retry_total') - $before) 2 }
        if ($Mode -eq 'breaker') {
            for ($i=0; $i -lt 4; $i++) { Assert-Value 'Réponse pendant l''ouverture du circuit' (Invoke-Api PUT $assignPath).Code 503 }
            Assert-Value 'Le compteur de rejets du circuit a augmenté' ((Read-Metric 'skim_piste_breaker_rejected_total') -gt $before) $true
        }
    }
} catch { $failure = $_.Exception.Message }
finally {
    if ($restore) {
        try {
            switch ($fault) {
                'service-down' { Invoke-LabDocker (@('compose') + $compose + @('start','piste-service')) }
                'mysql' { Invoke-LabDocker (@('compose') + $compose + @('start','piste-db')) }
                'network' {
                    if (!(Test-PisteNetwork)) { Invoke-LabDocker @('network','connect','--alias','piste-service','skim-s1-app','skim-s1-piste') }
                }
                default { Set-Fault none }
            }
            Add-Step 'restoration' 'Restauration automatique lancée' 'La dépendance est rétablie. Le scénario attend les réponses HTTP de reprise.'
            $piste = Wait-Response GET $pistePath 200 185
            Add-Step 'recovery' 'Pistes répond après restauration' 'La lecture traverse de nouveau Pistes et sa base MySQL.' $requests[$requests.Count - 1]
            Assert-Value 'Code HTTP Pistes après restauration' $piste.Code 200
            $assignment = Wait-Response PUT $assignPath 204 70
            Add-Step 'recovery' 'L''affectation fonctionne de nouveau' 'Skieurs peut de nouveau valider la piste.' $requests[$requests.Count - 1]
            Assert-Value 'Code HTTP affectation après restauration' $assignment.Code 204
        } catch { $failure = (@($failure, $_.Exception.Message) | Where-Object { $_ }) -join ' | ' }
    }
    $http.Dispose()
}

[ordered]@{schemaVersion=1; scenario="resilience.$Mode"; status=if ($failure) {'FAIL'} else {'PASS'};
    assertions=$checks.ToArray(); requests=$requests.ToArray(); timeline=$timeline.ToArray(); error=$failure} | ConvertTo-Json -Depth 10
if ($failure) { exit 1 }
exit 0
