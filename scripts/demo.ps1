param([string]$Token = '')
$ErrorActionPreference = 'Stop'
$headers = @{}
if ($Token) { $headers.Authorization = "Bearer $Token" }
function Request($method, $url, $body) {
    $params = @{Method=$method; Uri=$url; Headers=$headers; ContentType='application/json'; TimeoutSec=15}
    if ($null -ne $body) { $params.Body = ($body | ConvertTo-Json -Depth 10) }
    Invoke-RestMethod @params
}
$pedido = Request POST 'http://localhost:8080/pedidos' @{descripcion="Demostracion EV3 $(Get-Date -Format HHmmss)"}
Request PUT "http://localhost:8080/pedidos/$($pedido.id)/aprobar" @{comentario='Aprobado durante la demostracion'} | Out-Null
$found = $false
for ($attempt=0; $attempt -lt 30; $attempt++) {
    $audit = Request GET "http://localhost:8084/auditoria/eventos?pedidoId=$($pedido.id)" $null
    if ($audit.totalElements -ge 2) { $found=$true; break }
    Start-Sleep -Seconds 2
}
if (!$found) { throw 'No llegaron ambos eventos a auditoria dentro de 60 segundos' }
Write-Host "Pedido #$($pedido.id): creacion y aprobacion recibidas por auditoria."
$audit.content | Select-Object eventId,pedidoId,tipo,actor,occurredAt | Format-Table
Request GET 'http://localhost:8083/reportes/metricas' $null | ConvertTo-Json -Depth 6
Request GET 'http://localhost:8085/kafka/groups/pedidos360-reporting-v1' $null | ConvertTo-Json -Depth 6
Request GET 'http://localhost:8085/kafka/topics/pedidos.eventos.v1' $null | ConvertTo-Json -Depth 6
