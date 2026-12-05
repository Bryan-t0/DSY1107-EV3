param([ValidateRange(1,100)][int]$Cantidad=10)
# Inspirado en la actividad de tuning de Angel01622/Actividad_N3.
# Mide pedidos confirmados por la API, su llegada a auditoria y consulta el lag de reporteria.
$ErrorActionPreference='Stop'
$ids=[System.Collections.Generic.List[long]]::new()
$timer=[System.Diagnostics.Stopwatch]::StartNew()
for ($i=0;$i -lt $Cantidad;$i++) {
    $body=@{descripcion="Carga EV3 $i - $([Guid]::NewGuid().ToString('N').Substring(0,8))"} | ConvertTo-Json
    $pedido=Invoke-RestMethod -Method Post -Uri 'http://localhost:8080/pedidos' -ContentType application/json -Body $body -TimeoutSec 20
    $ids.Add([long]$pedido.id)
}
$apiMs=$timer.ElapsedMilliseconds
$complete=$false
for ($attempt=0;$attempt -lt 60;$attempt++) {
    $received=0
    foreach ($id in $ids) {
        $audit=Invoke-RestMethod "http://localhost:8084/auditoria/eventos?pedidoId=$id" -TimeoutSec 10
        if ($audit.totalElements -gt 0) { $received++ }
    }
    if ($received -eq $Cantidad) { $complete=$true; break }
    Start-Sleep -Seconds 2
}
$timer.Stop()
if (!$complete) { throw "Solo $received de $Cantidad pedidos llegaron a auditoria dentro del plazo" }
[pscustomobject]@{
    PedidosAceptados=$Cantidad
    PedidosEnAuditoria=$received
    TiempoAPI_ms=$apiMs
    TiempoHastaAuditoria_ms=$timer.ElapsedMilliseconds
    PedidosAceptadosPorSegundo=[Math]::Round($Cantidad/[Math]::Max($apiMs/1000,0.001),2)
    PedidoIds=$ids.ToArray()
} | ConvertTo-Json
Invoke-RestMethod 'http://localhost:8085/kafka/groups/pedidos360-reporting-v1' | ConvertTo-Json -Depth 6
Write-Host 'El tiempo hasta auditoria incluye sondeo HTTP. No es una medida de latencia pura Kafka ni certifica carga maxima.'
