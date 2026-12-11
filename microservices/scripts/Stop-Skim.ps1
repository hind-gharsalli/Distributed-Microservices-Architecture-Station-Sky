#requires -Version 5.1
$ErrorActionPreference = 'Stop'
$project = Split-Path -Parent $PSScriptRoot
$envFile = Join-Path $project '.env'
if (-not (Test-Path -LiteralPath $envFile)) { return }

docker compose --profile '*' --env-file $envFile -f (Join-Path $project 'compose.yaml') down
if ($LASTEXITCODE -ne 0) { throw 'Arrêt de la pile SKIM échoué.' }
