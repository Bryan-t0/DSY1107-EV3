# Correspondencia con la pauta EP5 / entrega EV3

| Indicador | Peso | Implementación |
|---|---:|---|
| Configuración cliente Kafka | 12% | application.properties: servidores, serializers, acks, idempotencia, offsets |
| Productores y consumidores de dos tópicos | 12% | OutboxDelivery y EventListener en reportería/auditoría; PedidoEvent compartido |
| Microservicio administrador | 6% | kafka-admin: crear, listar, inspeccionar, configurar, aumentar particiones y eliminar tópicos |
| Productores con DTO | 14% | PedidoEventProducer construye DTO; outbox conserva JSON; OutboxDelivery publica con clave pedidoId |
| Consumidores y separación de lógica | 14% | EventListener deserializa; EventProcessor valida/deduplica/persiste |
| Manejo de errores | 12% | Outbox, DefaultErrorHandler, reintentos, DLT, logging contextual |
| Parámetros de tópicos | 12% | KafkaManagement: particiones, réplicas, min ISR, delete, retenciones |
| Consumer groups | 12% | Grupos independientes, concurrencia 3, API de lag y offsets |
| Gestión replicable | 6% | Compose, tópicos declarativos, API y scripts |

Requisitos transversales: Angular, Spring Boot, MySQL, Cognito/JWT, RabbitMQ y DLQ conservados; Compose con ZooKeeper, tres brokers y Kafka UI.

Esta tabla identifica dónde demostrar cada requisito, no asigna una calificación. Las pruebas locales no reemplazan la validación del entorno cloud.
