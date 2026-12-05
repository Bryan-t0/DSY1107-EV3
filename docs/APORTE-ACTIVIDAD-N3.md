# Referencia: actividad del compañero

Se revisó [Angel01622/Actividad_N3](https://github.com/Angel01622/Actividad_N3), commit `8d91c46`, como referencia proporcionada por el estudiante.

La actividad contiene un pipeline Kafka Streams de transacciones bancarias a alertas, DTO de entrada/salida, un productor de carga, un consumidor lento y configuraciones de batching, linger y compresión.

## Qué aprovechamos

La idea de experimentar con carga y observar el consumidor se adaptó a `scripts/carga-local.ps1`. Envía entre 1 y 100 pedidos reales, espera confirmación HTTP y comprueba que cada ID llegue a auditoría. Reporta tiempos de aceptación y procesamiento observado, y consulta el lag del grupo de reportería. No se copió el código bancario ni se incorporó su historial Git.

```powershell
./scripts/carga-local.ps1 -Cantidad 10
```

La carga crea datos de demostración y se utiliza con el perfil local. El tiempo de observación incluye consultas HTTP: no representa latencia pura del broker ni un benchmark de producción.

## Qué no se trasladó directamente y por qué

- El ejemplo usa Spring Boot 4.1.2; Pedidos360 conserva 3.5.5. Las dependencias y clases de serialización deben corresponder a cada versión.
- Su Compose tiene un broker y una réplica para offsets. Pedidos360 utiliza tres brokers para demostrar replicación.
- El método de carga llama a send de manera asíncrona y calcula su duración sin esperar los futuros. Ese resultado no demuestra por sí solo que todos los mensajes se hayan entregado o procesado.
- Los tópicos bancarios y la lógica de fraude no corresponden al negocio de pedidos.
- La retención corta de una actividad de tuning no se adopta para auditoría.
- Batching, linger y compresión son parámetros que se ajustan con mediciones. Aumentar linger puede agrupar más registros, pero también agrega espera; no se afirma que un valor sea mejor para cualquier carga.

## Cómo explicarlo al profesor

> Revisamos el ejercicio de Kafka Streams y tuning como referencia. Adaptamos la idea de generar carga al negocio de pedidos, comprobando la llegada a auditoría en lugar de medir únicamente llamadas al productor. Nuestra implementación usa listeners y proyecciones persistentes; no utiliza una topología Kafka Streams.
