$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
try {
    docker compose --profile app up -d --build
    if ($LASTEXITCODE -ne 0) { throw 'No se pudo levantar el sistema; revisar Docker Desktop' }
    $ready = $false
    for ($attempt=0; $attempt -lt 60; $attempt++) {
        try {
            foreach ($port in @(8080,8083,8084,8085)) {
                Invoke-RestMethod "http://localhost:$port/actuator/health" -TimeoutSec 3 | Out-Null
            }
            $topics = Invoke-RestMethod 'http://localhost:8085/kafka/topics' -TimeoutSec 3
            if ($topics -contains 'pedidos.eventos.v1' -and $topics -contains 'pedidos.auditoria.v1') { $ready=$true; break }
        } catch { }
        Start-Sleep -Seconds 2
    }
    if (!$ready) { throw 'Los servicios aun no estan listos. Revisar docker compose logs; los contenedores se conservan.' }
    $configPath = 'frontend-angular/public/config.json'
    $config = Get-Content $configPath -Raw | ConvertFrom-Json
    $config.modoLocal = $true
    $config | ConvertTo-Json | Set-Content $configPath -Encoding utf8
    Write-Host 'Servicios iniciados. Angular: cd frontend-angular; npm ci; npm start -- --port 5173'
    Write-Host 'Kafka UI: http://localhost:8090 | RabbitMQ: http://localhost:15674'
} finally { Pop-Location }
