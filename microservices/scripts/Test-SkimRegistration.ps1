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
$http.Timeout = [TimeSpan]::FromSeconds(20)
$name = 'Enrollment-' + [guid]::NewGuid().ToString('N').Substring(0, 12)
$ids = New-Object System.Collections.Generic.List[long]
$failure = $null
. (Join-Path $PSScriptRoot 'SkimScenarioSupport.ps1')

function New-Command([long]$Skier, [long]$Course, [string]$Week, [string]$Key, [string]$Path = '/api/v1/registrations') {
    $method = if ($Path -like '*/confirmation') { [Net.Http.HttpMethod]::Put } else { [Net.Http.HttpMethod]::Post }
    $request = [Net.Http.HttpRequestMessage]::new($method, "$baseUrl$Path")
    $request.Headers.Add('Idempotency-Key', $Key)
    $request.Content = [Net.Http.StringContent]::new((@{skierId=$Skier; courseId=$Course; week=$Week} | ConvertTo-Json -Compress),
        [Text.Encoding]::UTF8, 'application/json')
    return @{request=$request; task=$http.SendAsync($request); path=$Path; timer=[Diagnostics.Stopwatch]::StartNew()}
}

function Complete-Command($Pending) {
    try {
        $response = $Pending.task.GetAwaiter().GetResult()
        try {
            $requests.Add(@{method=$Pending.request.Method.Method; path=$Pending.path; status=[int]$response.StatusCode;
                elapsedMs=$Pending.timer.ElapsedMilliseconds})
            return @{Code=[int]$response.StatusCode; Json=($response.Content.ReadAsStringAsync().GetAwaiter().GetResult() | ConvertFrom-Json)}
        } finally { $response.Dispose() }
    } finally { $Pending.request.Dispose() }
}

try {
    $course = Confirm-Status 'Create collective course' (Invoke-Api POST '/api/v1/courses' @{
        level=1; typeCourse='COLLECTIVE_ADULT'; support='SKI'; price=30; timeSlot=1 }) 201
    $courseId = [long]$course.id
    $teacher = Confirm-Status 'Assign instructor' (Invoke-Api POST '/api/v1/instructors' @{
        firstName=$name; lastName='Demo'; courseIds=@($courseId) }) 201
    foreach ($i in 1..8) {
        $birth = if ($i -eq 8) { '2020-01-01' } else { '1995-01-01' }
        $skier = Confirm-Status "Create skier $i" (Invoke-Api POST '/api/v1/skiers' @{
            firstName=$name; lastName="Skier-$i"; dateOfBirth=$birth;
            subscription=@{startDate='2026-01-01'; price=50; typeSub='ANNUAL'} }) 201
        $ids.Add([long]$skier.id)
    }
    $invalid = Confirm-Status 'Invalid ISO week' (Complete-Command (New-Command $ids[0] $courseId '2021-W53' "$name-iso")) 400
    Assert-Value 'Invalid ISO week code' $invalid.code 'INVALID_ISO_WEEK'
    $age = Confirm-Status 'Child cannot enroll in adult class' (Complete-Command (New-Command $ids[7] $courseId '2027-W10' "$name-age")) 422
    Assert-Value 'Age rejection code' $age.code 'AGE_INELIGIBLE'
    foreach ($i in 0..4) {
        $confirmed = Confirm-Status "Confirm $i" (Complete-Command (New-Command $ids[$i] $courseId '2027-W10' "$name-$i")) 201
        if ($i -eq 0) { $first = [long]$confirmed.id }
    }
    $replay = Confirm-Status 'Replay successful command' (Complete-Command (New-Command $ids[0] $courseId '2027-W10' "$name-0")) 201
    Assert-Value 'Replay keeps registration ID' $replay.id $first
    $duplicate = Confirm-Status 'Different key cannot duplicate registration' (Complete-Command (New-Command $ids[0] $courseId '2027-W10' "$name-duplicate")) 409
    Assert-Value 'Duplicate has its own code' $duplicate.code 'REGISTRATION_DUPLICATE'
    $conflict = Confirm-Status 'Reused key with different data' (Complete-Command (New-Command $ids[0] $courseId '2027-W11' "$name-0")) 409
    Assert-Value 'Key conflict has its own code' $conflict.code 'IDEMPOTENCY_KEY_REUSED'

    $left = New-Command $ids[5] $courseId '2027-W10' "$name-race-left"
    $right = New-Command $ids[6] $courseId '2027-W10' "$name-race-right"
    $competing = @((Complete-Command $left), (Complete-Command $right))
    Assert-Value 'One winner for the sixth seat' (($competing.Code | Sort-Object) -join ',') '201,409'
    Assert-Value 'The loser is rejected for capacity' (($competing | Where-Object Code -eq 409).Json.code) 'COURSE_FULL'
    Assert-Value 'Exactly six rows in MySQL' (Read-Sql 'registration-db' "SELECT COUNT(*) FROM registration WHERE course_id=$courseId AND iso_year=2027 AND iso_week=10 AND state='CONFIRMED';") 6
    Confirm-Status 'Same skier and week in a different ISO year' (Complete-Command (New-Command $ids[0] $courseId '2028-W10' "$name-next-year")) 201 | Out-Null
    Assert-Value 'MySQL preserves both ISO years' (Read-Sql 'registration-db' "SELECT COUNT(DISTINCT iso_year) FROM registration WHERE skier_id=$($ids[0]) AND course_id=$courseId AND iso_week=10;") 2

    $pendingA = New-Command $ids[0] $courseId '2027-W11' "$name-shared"
    $pendingB = New-Command $ids[0] $courseId '2027-W11' "$name-shared"
    $sameA = Confirm-Status 'Concurrent replay A' (Complete-Command $pendingA) 201
    $sameB = Confirm-Status 'Concurrent replay B' (Complete-Command $pendingB) 201
    Assert-Value 'Concurrent replays preserve one ID' $sameA.id $sameB.id

    $draft = Confirm-Status 'Create draft' (Invoke-Api POST '/api/v1/registration-drafts' @{skierId=$ids[1]; week='2027-W11'}) 201
    $confirmedDraft = Confirm-Status 'Confirm draft' (Complete-Command (New-Command $ids[1] $courseId '2027-W11' "$name-draft" "/api/v1/registration-drafts/$($draft.id)/confirmation")) 201
    Assert-Value 'Draft retains identity' $confirmedDraft.id $draft.id

    $deadline = [DateTime]::UtcNow.AddSeconds(65)
    do {
        $view = Invoke-Api GET "/api/v1/registrations?courseId=$courseId&week=2027-W10"
        if ($view.Code -eq 200 -and $view.Json.total -eq 6) { break }
        Start-Sleep -Seconds 2
    } while ([DateTime]::UtcNow -lt $deadline)
    Confirm-Status 'CQRS query available' $view 200 | Out-Null
    Assert-Value 'CQRS projection has all six places' $view.Json.total 6
    Assert-Value 'Six projected rows in MySQL' (Read-Sql 'registration-db' "SELECT COUNT(*) FROM registration_view WHERE course_id=$courseId AND iso_year=2027 AND iso_week=10;") 6
    $query = Confirm-Status 'Read one confirmed registration' (Invoke-Api GET "/api/v1/registrations/$first") 200
    Assert-Value 'Read model exact reference' $query.id $first
    $weeks = Confirm-Status 'Read instructor weeks by support' (Invoke-Api GET "/api/v1/instructors/$($teacher.id)/registration-weeks?support=SKI") 200
    Assert-Value 'Planning contains confirmed ISO week' ('2027-W10' -in $weeks.weeks) $true
} catch {
    $failure = $_.Exception.Message
} finally { $http.Dispose() }

[ordered]@{schemaVersion=1; scenario='registrations.capacity-cqrs'; status=if ($failure) {'FAIL'} else {'PASS'};
    assertions=$checks.ToArray(); requests=$requests.ToArray(); resources=@{courseId=$courseId; registrationId=$first}; error=$failure} | ConvertTo-Json -Depth 8
if ($failure) { exit 1 }
exit 0
