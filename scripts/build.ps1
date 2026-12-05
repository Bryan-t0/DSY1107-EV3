$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    mvn -B -ntp verify
    if ($LASTEXITCODE -ne 0) { throw 'Fallaron las pruebas Java' }
    Push-Location frontend-angular
    try {
        npm.cmd ci
        if ($LASTEXITCODE -ne 0) { throw 'Fallo npm ci' }
        npm.cmd run build
        if ($LASTEXITCODE -ne 0) { throw 'Fallo Angular' }
    } finally { Pop-Location }
} finally { Pop-Location }
