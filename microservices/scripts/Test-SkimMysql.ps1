#requires -Version 5.1
param([ValidateRange(1024, 65535)][int]$DatabasePort = 13316, [switch]$Legacy)

$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$maven = if ($env:OS -eq 'Windows_NT') { 'mvn.cmd' } else { 'mvn' }
if (-not $env:JAVA_HOME) { throw 'Configurer JAVA_HOME sur le JDK requis (21 ou 8 avec -Legacy).' }
$container = 'skim-s1-it-' + [guid]::NewGuid().ToString('N').Substring(0, 12)
$schema = if ($Legacy) { 'skim_legacy_test' } else { 'skim_pistes_test' }
$jdbcUrl = "jdbc:mysql://127.0.0.1:$DatabasePort/$schema"
$environment = @{
    MYSQL_ROOT_PASSWORD = [guid]::NewGuid().ToString('N')
    MYSQL_PASSWORD = [guid]::NewGuid().ToString('N')
}
$environment.SKIM_TEST_JDBC_URL = $jdbcUrl
$environment.SKIM_TEST_DB_USER = 'skim_it'
$environment.SKIM_TEST_DB_PASSWORD = $environment.MYSQL_PASSWORD
if ($Legacy) { $environment.SPRING_DATASOURCE_PASSWORD = $environment.MYSQL_PASSWORD }
$previous = @{}
foreach ($name in $environment.Keys) {
    $previous[$name] = [Environment]::GetEnvironmentVariable($name)
    [Environment]::SetEnvironmentVariable($name, $environment[$name])
}

$started = $false
try {
    docker run --rm -d --name $container -p "127.0.0.1:${DatabasePort}:3306" `
        -e MYSQL_ROOT_PASSWORD -e MYSQL_PASSWORD -e MYSQL_USER=skim_it -e "MYSQL_DATABASE=$schema" mysql:8.4 `
        --innodb-redo-log-capacity=8388608 --skip-log-bin --innodb-buffer-pool-size=67108864 --performance-schema=OFF | Out-Null
    if ($LASTEXITCODE -ne 0) { throw 'Démarrage de la base de test échoué.' }
    $started = $true
    $deadline = [DateTime]::UtcNow.AddSeconds(120)
    do {
        docker exec $container sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql -h127.0.0.1 -u"$MYSQL_USER" "$MYSQL_DATABASE" -Nse "SELECT 1"' 2>$null | Out-Null
        if ($LASTEXITCODE -eq 0) { break }
        if ([DateTime]::UtcNow -ge $deadline) { throw 'MySQL de test indisponible après 120 secondes.' }
        Start-Sleep -Seconds 2
    } while ($true)

    if ($Legacy) {
        & $maven -B -ntp -f (Join-Path (Split-Path -Parent $project) 'pom.xml') `
            "-Dspring.datasource.url=$jdbcUrl" '-Dspring.datasource.username=skim_it' `
            '-Dspring.datasource.driver-class-name=com.mysql.cj.jdbc.Driver' `
            '-Dspring.test.database.replace=NONE' `
            '-Dspring.jpa.properties.hibernate.dialect=org.hibernate.dialect.MySQL8Dialect' test
    } else {
        & $maven -B -ntp -f (Join-Path $project 'pom.xml') -pl piste-service -Pmysql-it `
            test-compile failsafe:integration-test failsafe:verify
    }
    if ($LASTEXITCODE -ne 0) { throw 'Échec des tests Maven sur MySQL.' }
} finally {
    if ($started) { docker stop $container | Out-Null }
    foreach ($name in $previous.Keys) {
        [Environment]::SetEnvironmentVariable($name, $previous[$name])
    }
}
