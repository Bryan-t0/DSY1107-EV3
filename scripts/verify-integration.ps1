# Solo para el entorno local de demostracion creado por este Compose.
$ErrorActionPreference = 'Stop'
Push-Location (Join-Path $PSScriptRoot '..')
$results = [ordered]@{}
function Api($method,$path,$body=$null) {
    $params=@{Method=$method;Uri=$path;ContentType='application/json';TimeoutSec=15}
    if ($null -ne $body) { $params.Body=($body | ConvertTo-Json -Depth 10) }
    Invoke-RestMethod @params
}
function Wait-Audit($id,$count) {
    for ($i=0;$i -lt 45;$i++) {
        $audit=Api GET "http://localhost:8084/auditoria/eventos?pedidoId=$id"
        if ($audit.totalElements -ge $count) { return $audit }
        Start-Sleep -Seconds 2
    }
    throw "No llegaron $count eventos del pedido $id"
}
try {
    $pedido=Api POST 'http://localhost:8080/pedidos' @{descripcion='Prueba de integracion EV3'}
    Api PUT "http://localhost:8080/pedidos/$($pedido.id)/aprobar" @{comentario='Validacion automatizada'} | Out-Null
    $audit=Wait-Audit $pedido.id 2
    $results.lifecycle=@{pedidoId=$pedido.id;events=$audit.totalElements}

    # El mismo eventId debe producir un solo efecto aunque llegue otra vez.
    $original=$audit.content | Where-Object tipo -eq 'PEDIDO_CREADO' | Select-Object -First 1
    $duplicate=@{eventId=$original.eventId;schemaVersion=1;tipo=$original.tipo;pedidoId=$original.pedidoId;descripcion=$original.descripcion;estado=$original.estado;comentario=$original.comentario;actor=$original.actor;occurredAt=$original.occurredAt} | ConvertTo-Json -Compress
    $before=Api GET 'http://localhost:8083/reportes/metricas'
    $duplicate | docker compose exec -T kafka-1 kafka-console-producer --bootstrap-server kafka-1:29092 --topic pedidos.eventos.v1
    if ($LASTEXITCODE -ne 0) { throw 'Fallo envio duplicado' }
    Start-Sleep -Seconds 5
    $after=Api GET 'http://localhost:8083/reportes/metricas'
    if ($after.totalEventos -ne $before.totalEventos) { throw 'El duplicado altero el contador' }
    $results.deduplication=@{before=$before.totalEventos;after=$after.totalEventos;eventId=$original.eventId}

    $invalid='no-es-json-ev3-'+[Guid]::NewGuid().ToString()
    $invalid | docker compose exec -T kafka-1 kafka-console-producer --bootstrap-server kafka-1:29092 --topic pedidos.eventos.v1
    $dead= docker compose exec -T kafka-1 kafka-console-consumer --bootstrap-server kafka-1:29092 --topic pedidos.eventos.v1.DLT --from-beginning --timeout-ms 10000 2>$null
    if ($dead -notcontains $invalid) { throw 'El nuevo registro defectuoso no llego a DLT' }
    $results.deadLetter=$invalid

    $topic='pedidos.verificacion.'+[DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    Api POST 'http://localhost:8085/kafka/topics' @{name=$topic;partitions=1;replicationFactor=3;configs=@{'retention.ms'='3600000'}} | Out-Null
    Api PUT "http://localhost:8085/kafka/topics/$topic/configs" @{'retention.ms'='7200000'} | Out-Null
    Api PUT "http://localhost:8085/kafka/topics/$topic/partitions" @{total=2} | Out-Null
    $description=Api GET "http://localhost:8085/kafka/topics/$topic"
    if ($description.partitions.Count -ne 2 -or $description.configs.'retention.ms' -ne '7200000') { throw 'Administracion no aplicada' }
    Api DELETE "http://localhost:8085/kafka/topics/$topic" | Out-Null
    $results.administration=$description

    try {
        docker compose stop kafka-1 kafka-2 kafka-3 | Out-Null
        $pending=Api POST 'http://localhost:8080/pedidos' @{descripcion='Pedido guardado durante caida Kafka'}
        $results.outage=@{savedPedidoId=$pending.id;state=$pending.estado}
    } finally {
        docker compose start kafka-1 kafka-2 kafka-3 | Out-Null
    }
    $recovered=Wait-Audit $pending.id 1
    $results.recovery=@{events=$recovered.totalElements;pedidoId=$pending.id}
    $remaining = -1
    for ($i=0;$i -lt 45;$i++) {
        $value = docker compose exec -T mysql sh -c 'mysql -uroot -p"$MYSQL_ROOT_PASSWORD" -N -B -e "SELECT COUNT(*) FROM backend.outbox_event WHERE delivered=0;"' 2>$null
        if ($LASTEXITCODE -eq 0) { $remaining=[int]$value }
        if ($remaining -eq 0) { break }
        Start-Sleep -Seconds 2
    }
    if ($remaining -ne 0) { throw "La outbox conserva $remaining entregas pendientes" }
    $results.pendingDeliveries=$remaining
    $results.group=Api GET 'http://localhost:8085/kafka/groups/pedidos360-reporting-v1'
    $results.topics=Api GET 'http://localhost:8085/kafka/topics/pedidos.eventos.v1'
    $results.completedAt=[DateTimeOffset]::Now.ToString('o')
    $results | ConvertTo-Json -Depth 12
} finally { Pop-Location }
