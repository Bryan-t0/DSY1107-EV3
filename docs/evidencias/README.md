# Evidencias locales — 5 de diciembre de 2026

Repositorio: https://github.com/Bryan-t0/DSY1107-EV3

Validación realizada sobre el proyecto recuperado:

- Maven `verify`: BUILD SUCCESS, 17 pruebas, sin fallos ni errores.
- Angular `npm run build`: compilación completada.
- `scripts/demo.ps1`: pedido 8 creado y aprobado; ambos eventos recibidos en auditoría. Reportería registró 13 eventos en total y el grupo de reportes terminó con lag 0 en sus tres particiones.
- Tópico `pedidos.eventos.v1`: tres particiones, tres réplicas por partición, ISR completo, retención de siete días, `cleanup.policy=delete` y `min.insync.replicas=2`.

## Capturas para el informe

1. [Clúster Kafka](01-kafka-cluster.png): panel de infraestructura local.
2. [Tópicos](02-kafka-topics.png): tópicos de auditoría y eventos con sus DLT, tres particiones y factor de réplica tres; ninguna réplica fuera de sincronización.
3. [Consumidores](03-kafka-consumidores.png): grupos de auditoría y reportes en estado estable. La UI mostraba lag N/A; el lag cero de reportes se comprobó después mediante la API en el registro de demostración.
4. [Registro de demostración](04-demo-local.txt): salida real de creación, aprobación, auditoría, métricas, grupo consumidor y configuración del tópico.

Las capturas reflejan el entorno local y sus datos persistidos, incluidos mensajes DLT de ejecuciones previas. Esta ejecución no repitió la prueba de fallos ni verificó despliegue AWS o autenticación Cognito; el flujo local utiliza `anonymousUser`.
