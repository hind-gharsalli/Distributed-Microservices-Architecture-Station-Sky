#requires -Version 5.1
$ErrorActionPreference = 'Stop'
$pidFile = Join-Path (Split-Path -Parent $PSScriptRoot) 'target/demo/runner.json'
if (Test-Path -LiteralPath $pidFile -PathType Leaf) {
    $record = Get-Content -LiteralPath $pidFile -Raw | ConvertFrom-Json
    $runner = Get-Process -Id $record.id -ErrorAction SilentlyContinue
    if ($runner -and $runner.ProcessName -eq 'node' -and $runner.StartTime.ToFileTimeUtc() -eq $record.start) {
        $end = [DateTime]::UtcNow.AddSeconds(55)
        do {
            $status = Invoke-RestMethod "http://127.0.0.1:$($record.port)/lab/status" -TimeoutSec 3
            if (-not $status.busy) { break }
            Start-Sleep -Seconds 2
        } while ([DateTime]::UtcNow -lt $end)
        if ($status.busy) { throw "Le scénario actif doit se terminer avant l’arrêt." }
        Stop-Process -InputObject $runner
    }
    Remove-Item -LiteralPath $pidFile
}
& (Join-Path $PSScriptRoot 'Stop-Skim.ps1')
