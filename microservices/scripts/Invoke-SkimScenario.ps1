#requires -Version 5.1
param(
    [Parameter(Mandatory)][ValidateSet('skiers.piste-assignment', 'school.course-instructor')][string]$Scenario,
    [ValidateRange(1024, 65535)][int]$GatewayPort = 18080
)

$ErrorActionPreference = 'Stop'
Add-Type -AssemblyName System.Net.Http
$project = Split-Path -Parent $PSScriptRoot
$compose = @('--env-file', (Join-Path $project '.env'), '-f', (Join-Path $project 'compose.yaml'))
$baseUrl = "http://127.0.0.1:$GatewayPort"
$checks = [System.Collections.Generic.List[object]]::new()
$http = [System.Net.Http.HttpClient]::new()
$http.Timeout = [TimeSpan]::FromSeconds(10)
$refs = [ordered]@{}
$name = 'Sprint2-' + [guid]::NewGuid().ToString('N').Substring(0, 10)
$failure = $null
$pistes = [System.Collections.Generic.List[long]]::new()
$restartPistes = $false

function Invoke-Api([string]$Method, [string]$Path, $Body = $null) {
    $request = [System.Net.Http.HttpRequestMessage]::new([System.Net.Http.HttpMethod]::new($Method), "$baseUrl$Path")
    try {
        if ($null -ne $Body) {
            $json = ConvertTo-Json -InputObject $Body -Depth 10 -Compress
            $request.Content = [System.Net.Http.StringContent]::new($json, [Text.Encoding]::UTF8, 'application/json')
        }
        $response = $http.SendAsync($request).GetAwaiter().GetResult()
        try {
            $text = $response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
            [pscustomobject]@{
                Code = [int]$response.StatusCode
                Location = [string]$response.Headers.Location
                Json = if ($text -and $response.Content.Headers.ContentType.MediaType -like '*json') { ConvertFrom-Json $text }
            }
        } finally { $response.Dispose() }
    } finally { $request.Dispose() }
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

function Set-PisteContainer([string]$Action) {
    docker compose @compose $Action piste-service | Out-Null
    if ($LASTEXITCODE -ne 0) { throw "Action $Action impossible pour piste-service" }
}

function Wait-Pistes([long]$Id) {
    $end = [DateTime]::UtcNow.AddSeconds(90)
    do {
        try { if ((Invoke-Api GET "/api/v1/pistes/$Id").Code -eq 200) { return } } catch { }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $end)
    throw 'Pistes indisponible après relance'
}

try {
    Assert-Value 'Gateway disponible' (Invoke-Api GET '/actuator/health').Code 200
    if ($Scenario -eq 'skiers.piste-assignment') {
        $subscriptions = '/api/v1/subscriptions'
        foreach ($entry in @(@{type='ANNUAL'; end='2027-01-31'}, @{type='SEMESTRIEL'; end='2026-07-31'})) {
            $sub = Confirm-Status "Créer abonnement $($entry.type)" (Invoke-Api POST $subscriptions @{
                startDate='2026-01-31'; price=120; typeSub=$entry.type }) 201
            Assert-Value "Échéance $($entry.type)" $sub.endDate $entry.end
            $refs[$entry.type] = [long]$sub.id
        }
        $filtered = Confirm-Status 'Filtrer les abonnements par type et date' (Invoke-Api GET "$subscriptions`?type=ANNUAL&startFrom=2026-01-31&startTo=2026-01-31&size=100") 200
        Assert-Value 'Le type et la date sélectionnés ont des résultats' ($filtered.total -ge 1) $true
        Assert-Value 'Résultats du filtre de type' (@($filtered.items | Where-Object { $_.typeSub -ne 'ANNUAL' }).Count) 0
        $created = Invoke-Api POST '/api/v1/skiers' @{ firstName=$name; lastName='Demo'; dateOfBirth='2000-02-01'; city='Tunis';
            subscription=@{startDate='2026-01-31'; price=65; typeSub='MONTHLY'} }
        $skier = Confirm-Status 'Créer le skieur' $created 201
        $refs.skierId = [long]$skier.id
        $skierPath = "/api/v1/skiers/$($refs.skierId)"
        Assert-Value 'Location du skieur' $created.Location $skierPath
        $read = Confirm-Status 'Lire le skieur' (Invoke-Api GET $skierPath) 200
        Assert-Value 'Prénom JSON conservé' $read.firstName $name
        Assert-Value 'Échéance mensuelle en fin de mois' $read.subscription.endDate '2026-02-28'
        $originalSub = [long]$read.subscription.id
        Confirm-Status 'Associer un abonnement existant' (Invoke-Api PUT "$skierPath/subscription" @{subscriptionId=$refs.ANNUAL}) 204
        Assert-Value 'Abonnement associé en MySQL' (Read-Sql 'skier-db' "SELECT subscription_id FROM skier WHERE num_skier=$($refs.skierId)") $refs.ANNUAL
        $skierList = Confirm-Status "Filtrer les skieurs par type d’abonnement" (Invoke-Api GET '/api/v1/skiers?subscriptionType=ANNUAL&size=100') 200
        Assert-Value 'Le filtre ANNUAL contient des skieurs' ($skierList.total -ge 1) $true
        Assert-Value 'Chaque skieur retourné a un abonnement annuel' (@($skierList.items | Where-Object { $_.subscription.typeSub -ne 'ANNUAL' }).Count) 0
        Assert-Value 'Ancien abonnement conservé' (Invoke-Api GET "$subscriptions/$originalSub").Code 200
        $linked = Confirm-Status 'Lire abonnement associé' (Invoke-Api GET "$subscriptions/$($refs.ANNUAL)") 200
        $updated = Confirm-Status "Modifier le prix sans recalculer l’échéance" (Invoke-Api PUT "$subscriptions/$($refs.ANNUAL)" @{
            startDate=$linked.startDate; endDate=$linked.endDate; price=140; typeSub='ANNUAL' }) 200
        Assert-Value 'Prix modifié' $updated.price 140
        Assert-Value 'Échéance explicite conservée' $updated.endDate '2027-01-31'

        foreach ($label in 'obtenue', 'reprise', 'archivée') {
            $piste = Confirm-Status "Créer la piste $label" (Invoke-Api POST '/api/v1/pistes' @{
                namePiste="$name-$label"; color='BLUE'; length=600; slope=12 }) 201
            $pistes.Add([long]$piste.id)
        }
        $refs.pisteId = $pistes[0]
        Confirm-Status 'Affecter une piste via Feign' (Invoke-Api PUT "$skierPath/pistes/$($pistes[0])") 204
        Confirm-Status 'Rejouer une affectation existante' (Invoke-Api PUT "$skierPath/pistes/$($pistes[0])") 204
        $stored = Confirm-Status 'Lire le lien du skieur' (Invoke-Api GET $skierPath) 200
        Assert-Value 'ID de piste présent dans le JSON' ($stored.pisteIds -join ',') $pistes[0]
        Assert-Value 'Affectation unique en MySQL' (Read-Sql 'skier-db' "SELECT COUNT(*) FROM skier_piste WHERE skier_id=$($refs.skierId) AND piste_id=$($pistes[0])") 1

        $missing = Confirm-Status 'Refuser une piste inconnue' (Invoke-Api PUT "$skierPath/pistes/9223372036854775807") 404
        Assert-Value 'Code piste inconnue' $missing.code 'PISTE_NOT_FOUND'
        Confirm-Status 'Archiver la troisième piste' (Invoke-Api DELETE "/api/v1/pistes/$($pistes[2])") 204
        $archived = Confirm-Status 'Refuser une piste archivée' (Invoke-Api PUT "$skierPath/pistes/$($pistes[2])") 409
        Assert-Value 'Code piste archivée' $archived.code 'PISTE_ARCHIVED'

        $restartPistes = $true
        Set-PisteContainer stop
        $unavailable = Confirm-Status 'Affectation pendant arrêt de Pistes' (Invoke-Api PUT "$skierPath/pistes/$($pistes[1])") 503
        Assert-Value 'Code indisponibilité' $unavailable.code 'PISTE_UNAVAILABLE'
        Assert-Value 'Total sans écriture après les refus' (Read-Sql 'skier-db' "SELECT COUNT(*) FROM skier_piste WHERE skier_id=$($refs.skierId)") 1
        $stillAvailable = Confirm-Status 'Skieurs fonctionne pendant la panne de Pistes' (Invoke-Api GET $skierPath) 200
        Assert-Value 'Les liens historiques restent lisibles' ($stillAvailable.pisteIds -join ',') $pistes[0]
        Set-PisteContainer start
        Wait-Pistes $pistes[1]
        $restartPistes = $false
        $deadline = [DateTime]::UtcNow.AddSeconds(30)
        do {
            $recovery = Invoke-Api PUT "$skierPath/pistes/$($pistes[1])"
            if ($recovery.Code -ne 503 -or [DateTime]::UtcNow -ge $deadline) { break }
            Start-Sleep -Seconds 2
        } while ($true)
        Confirm-Status 'Affectation après reprise' $recovery 204
        Assert-Value 'Deux liens après reprise' (Read-Sql 'skier-db' "SELECT COUNT(*) FROM skier_piste WHERE skier_id=$($refs.skierId)") 2
        Confirm-Status 'Supprimer le skieur de test' (Invoke-Api DELETE $skierPath) 204
        Confirm-Status 'Le skieur supprimé est absent' (Invoke-Api GET $skierPath) 404 | Out-Null
        Confirm-Status 'Suppression en cascade de son abonnement lié' (Invoke-Api GET "$subscriptions/$($refs.ANNUAL)") 404 | Out-Null
        Assert-Value 'Suppression des liens de pistes' (Read-Sql 'skier-db' "SELECT COUNT(*) FROM skier_piste WHERE skier_id=$($refs.skierId)") 0
    } else {
        $courseBody = @{level=1; typeCourse='COLLECTIVE_ADULT'; support='SKI'; price=49.50; timeSlot=2}
        $created = Invoke-Api POST '/api/v1/courses' $courseBody
        $course = Confirm-Status 'Créer le cours' $created 201
        $refs.courseId = [long]$course.id
        $coursePath = "/api/v1/courses/$($refs.courseId)"
        Assert-Value 'Location du cours' $created.Location $coursePath
        $instructorBody = @{firstName=$name; lastName='École'; dateOfHire='2020-08-15'; courseIds=@($refs.courseId)}
        $instructor = Confirm-Status 'Créer et affecter le moniteur en une commande' (Invoke-Api POST '/api/v1/instructors' $instructorBody) 201
        $refs.instructorId = [long]$instructor.id
        $courseRead = Confirm-Status 'Lire le cours avec le moniteur' (Invoke-Api GET $coursePath) 200
        Assert-Value 'Lien cours-moniteur JSON' $courseRead.instructorId $refs.instructorId
        $instructorRead = Confirm-Status 'Lire le moniteur et ses cours' (Invoke-Api GET "/api/v1/instructors/$($refs.instructorId)") 200
        Assert-Value 'Lien inverse JSON' ($instructorRead.courseIds -join ',') $refs.courseId
        $instructors = Confirm-Status 'Lister les moniteurs' (Invoke-Api GET '/api/v1/instructors?size=100') 200
        Assert-Value 'Le catalogue contient des moniteurs' ($instructors.total -ge 1) $true
        $filtered = Confirm-Status 'Filtrer par moniteur, support et type' (Invoke-Api GET "/api/v1/courses?instructorId=$($refs.instructorId)&support=SKI&type=COLLECTIVE_ADULT") 200
        Assert-Value 'Résultat du filtre' $filtered.total 1
        $courseBody.support = 'SNOWBOARD'
        $updated = Confirm-Status 'Modifier le cours' (Invoke-Api PUT $coursePath $courseBody) 200
        Assert-Value 'Support modifié' $updated.support 'SNOWBOARD'
        Assert-Value 'Lien préservé à la mise à jour' $updated.instructorId $refs.instructorId
        $second = Confirm-Status 'Créer un moniteur sans cours' (Invoke-Api POST '/api/v1/instructors' @{firstName=$name; lastName='Second'}) 201
        $refs.secondInstructorId = [long]$second.id
        Confirm-Status 'Réaffecter le cours à un autre moniteur' (Invoke-Api PUT "$coursePath/instructor" @{instructorId=$refs.secondInstructorId}) 204
        Assert-Value 'Lien mis à jour en MySQL' (Read-Sql 'school-db' "SELECT instructor_id FROM course WHERE num_course=$($refs.courseId)") $refs.secondInstructorId
        $original = Confirm-Status 'Lire le premier moniteur après réaffectation' (Invoke-Api GET "/api/v1/instructors/$($refs.instructorId)") 200
        Assert-Value 'Ancien moniteur sans le cours' $original.courseIds.Count 0
        $modified = Confirm-Status 'Modifier le moniteur en conservant ses cours' (Invoke-Api PUT "/api/v1/instructors/$($refs.secondInstructorId)" @{firstName=$name; lastName='Modifié'}) 200
        Assert-Value 'Lien conservé après mise à jour du moniteur' ($modified.courseIds -join ',') $refs.courseId
        $before = Read-Sql 'school-db' 'SELECT COUNT(*) FROM instructor'
        Confirm-Status 'Refuser un cours inexistant dans la création combinée' (Invoke-Api POST '/api/v1/instructors' @{
            firstName=$name; lastName='Rollback'; courseIds=@([long]::MaxValue) }) 404 | Out-Null
        Assert-Value 'Création combinée annulée en MySQL' (Read-Sql 'school-db' 'SELECT COUNT(*) FROM instructor') $before
        $courseBody.support = 'INVALIDE'
        Confirm-Status 'Refuser un support invalide' (Invoke-Api POST '/api/v1/courses' $courseBody) 400 | Out-Null
        $openApi = Confirm-Status 'OpenAPI École via la Gateway' (Invoke-Api GET '/openapi/school') 200
        Assert-Value 'Contrat des cours publié' ($null -ne $openApi.paths.PSObject.Properties['/api/v1/courses']) $true
    }
} catch {
    $failure = $_.Exception.Message
} finally {
    try {
        if ($restartPistes) { Set-PisteContainer start; Wait-Pistes $pistes[0] }
        foreach ($id in $pistes) { Invoke-Api DELETE "/api/v1/pistes/$id" | Out-Null }
    } catch {
        $failure = (@($failure, $_.Exception.Message) | Where-Object { $_ }) -join ' | '
    } finally { $http.Dispose() }
}

$result = [ordered]@{
    schemaVersion = 1
    scenario = $Scenario
    status = if ($null -eq $failure) { 'PASS' } else { 'FAIL' }
    assertions = $checks.ToArray()
    resources = $refs
    error = $failure
}
$result | ConvertTo-Json -Depth 8
if ($null -ne $failure) { exit 1 }
exit 0
