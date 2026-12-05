# Pedidos360 EV3: guía para entender y defender el proyecto

## 1. Qué problema resolvemos

Pedidos360 permite registrar, editar, eliminar, aprobar y rechazar pedidos. La EV2 ya tenía autenticación Cognito, roles, MySQL y notificaciones por RabbitMQ. La EV3 agrega un registro de eventos Kafka para construir métricas y auditar acciones sin hacer que esos servicios formen parte de la petición del usuario.

Una respuesta inicial al profesor puede ser:

> Al modificar un pedido, guardo el cambio y el evento en una misma transacción. Un publicador toma los eventos pendientes y los envía a RabbitMQ y a dos tópicos Kafka. Reportería y auditoría consumen los eventos de forma independiente. Si hay una caída, los eventos pendientes se reintentan; si se repiten, se deduplican por su identificador.

No memorices solamente esa frase. Recorre un ejemplo: crear el pedido 42 produce PEDIDO_CREADO; aprobarlo produce PEDIDO_APROBADO. Auditoría muestra ambas acciones y reportería aumenta los contadores correspondientes.

## 2. El recorrido completo de una operación

1. Angular obtiene un access token de Cognito y lo envía como `Authorization: Bearer ...`.
2. Spring Security valida el JWT y convierte los grupos Cognito en roles.
3. `PedidoController` valida la operación y guarda el pedido.
4. `PedidoEventProducer` construye un DTO `PedidoEvent` y guarda tres entregas en `OutboxEvent`: una para RabbitMQ y una para cada tópico Kafka.
5. `@Transactional` hace que el pedido y las entregas pendientes se confirmen juntos. Si la operación falla, se deshacen juntos.
6. `OutboxScheduler` ejecuta periódicamente las entregas. `OutboxDelivery` espera confirmación antes de marcarlas como entregadas.
7. Kafka conserva el evento en una partición. La clave es el ID del pedido.
8. Un `@KafkaListener` lee el JSON, lo convierte al DTO y llama a `EventProcessor`.
9. El procesador valida y guarda el evento si su ID no existe. La base de datos conserva el resultado aunque reinicie el servicio.
10. Angular consulta las métricas y la auditoría cada cinco segundos. Por eso el resultado es eventualmente consistente: puede aparecer unos segundos después de guardar el pedido.

## 3. Qué significa cada concepto

| Concepto | Explicación aplicada al proyecto |
|---|---|
| Evento | Un hecho que ya ocurrió: el pedido fue aprobado. No es una orden de aprobarlo. |
| Productor | El backend publica eventos pendientes mediante KafkaTemplate. |
| Tópico | Flujo nombrado de registros. Tenemos negocio y auditoría. |
| Partición | Subdivisión ordenada de un tópico. Permite repartir trabajo. |
| Clave | Usamos pedidoId para dirigir los eventos del mismo pedido a la misma partición, mientras no cambie el número de particiones. |
| Broker | Servidor Kafka que almacena particiones y atiende clientes. Tenemos tres. |
| Réplica | Copia de una partición en otro broker. No es otro evento de negocio. |
| Líder | Réplica que recibe lecturas/escrituras de esa partición. |
| ISR | Réplicas que están sincronizadas con el líder. |
| Offset | Posición de un registro dentro de una partición. No es un identificador global. |
| Consumer group | Identidad de consumidores que comparten el trabajo de un tópico. |
| Lag | Diferencia entre el final de la partición y el offset confirmado del grupo. Mide registros pendientes, no segundos. |
| DTO | Estructura tipada que define el contenido y versión de un evento. |
| Retención | Cuánto tiempo conserva Kafka los registros, independientemente de si se leyeron. |
| DLT | Tópico de registros que no pudieron procesarse después de los reintentos. |
| Outbox | Tabla de entregas pendientes escrita en la misma transacción que el pedido. |
| Idempotencia | Repetir una entrega no duplica el efecto en la proyección. |

## 4. Por qué RabbitMQ y Kafka conviven

RabbitMQ mantiene el flujo de notificaciones ya existente: cola, consumidor, ACK, reintentos y DLQ. El consumidor actual demuestra la notificación en logs; no envía correos reales.

Kafka aporta flujos retenidos para reportería y auditoría. Leer un registro no lo elimina del tópico. Cada grupo conserva su propia posición de lectura y puede reconstruir su vista dentro de la retención disponible.

Ambas tecnologías pueden resolver más casos que estos; esta división responde al diseño y a la pauta, no a que una tecnología sea incapaz de hacer lo de la otra.

## 5. Los dos tópicos y sus parámetros

| Tópico | Uso | Particiones | Réplicas | Retención | Limpieza |
|---|---|---:|---:|---|---|
| pedidos.eventos.v1 | Contadores de actividad | 3 | 3 | 7 días | delete |
| pedidos.auditoria.v1 | Historial de acciones | 3 | 3 | 30 días | delete |
| Cada tópico + .DLT | Registros fallidos | 3 | 3 | 30 días | delete |

Los dos tópicos principales reciben los mismos hechos, con distintos propósitos y retenciones. No son dos fuentes de verdad distintas. Son flujos separados para este diseño académico.

`cleanup.policy=delete` conserva los cambios durante la retención. `compact` conserva principalmente el último valor por clave; usar pedidoId como clave con compactación eliminaría parte del historial que necesitamos auditar.

`acks=all` pide confirmación a todas las réplicas que están en ISR. `min.insync.replicas=2` impide aceptar escrituras cuando quedan menos de dos réplicas sincronizadas. Con tres brokers podemos tolerar la caída de uno bajo condiciones normales. Con dos caídos, preferimos detener la entrega y conservar la outbox antes que aceptar una escritura insuficientemente replicada.

## 6. Consumer groups y escalado

`pedidos360-reporting-v1` consume negocio. `pedidos360-audit-v1` consume auditoría. Cada listener tiene concurrencia 3: hasta tres particiones pueden procesarse en paralelo dentro de cada grupo.

Si otro proceso usa el mismo groupId y tópico, comparte particiones; no recibe necesariamente todos los eventos. Si se necesita otra proyección independiente, se usa otro groupId. Con tres particiones, un cuarto consumidor del mismo grupo puede quedar sin partición asignada.

El orden se garantiza dentro de una partición, no entre todas las particiones. Aumentar particiones puede cambiar el destino de una clave: no conviene hacerlo sobre un flujo activo que depende de su orden histórico sin planificar la migración.

## 7. Errores, reintentos y duplicados

**Kafka apagado:** el endpoint de pedidos puede guardar el pedido y la outbox. El publicador no marca la entrega como enviada y vuelve a intentar. Cada destino tiene su tarea; la caída de RabbitMQ no bloquea permanentemente las entregas Kafka.

El productor dispone de un plazo de entrega de diez segundos. Si el intento falla, renueva su conexión antes de reintentar desde la outbox. La consulta de pendientes usa aislamiento READ_COMMITTED para evitar bloqueos de rangos sobre nuevas inserciones mientras espera la confirmación. Recibir un evento no basta para cerrar la prueba: también comprobamos que la outbox quede sin entregas pendientes.

**Caída después de enviar pero antes de marcar la outbox:** el evento puede enviarse otra vez. Por eso no decimos que existe exactamente una entrega. El eventId estable permite que los consumidores ignoren el duplicado.

**Payload mal formado:** el listener falla; DefaultErrorHandler intenta procesarlo otra vez y, agotados los reintentos, lo manda a `.DLT` con información del fallo. Si también falla la publicación a DLT, no se da el registro por recuperado.

**Reinicio del consumidor:** continúa desde sus offsets confirmados. Si la base se actualizó y el offset no alcanzó a confirmarse, habrá relectura, resuelta por deduplicación.

La garantía práctica es **entrega al menos una vez con consumidores idempotentes**. `enable.idempotence=true` protege los reintentos del productor Kafka, pero no convierte automáticamente la transacción MySQL y Kafka en una sola transacción distribuida.

## 8. Qué métricas estamos mostrando

- Total de eventos válidos y únicos procesados.
- Cantidad de IDs de pedidos distintos observados.
- Cantidad de eventos cuyo instante de ocurrencia pertenece al último minuto.
- Cantidad de eventos por tipo: creados, editados, eliminados, aprobados y rechazados.

No confundas "eventos de aprobación" con "pedidos actualmente aprobados". Los contadores describen actividad histórica. "Pedidos observados" incluye pedidos que después fueron eliminados. Un evento atrasado puede aumentar el total sin aumentar el contador del último minuto.

El panel consulta cada cinco segundos. No usa WebSocket ni Kafka Streams: consume eventos con Spring Kafka y consulta una proyección persistente con una API REST.

## 9. Seguridad y entorno local

Fuera del perfil `local`, los nuevos servicios validan el JWT de Cognito y requieren APROBADOR. El usuario del evento proviene del contexto de seguridad del backend, no de un campo libre enviado por Angular.

El perfil `local` permite la demostración sin Cognito, igual que la base anterior. Está pensado para desarrollo; no demuestra autorización real. Las pruebas de roles deben hacerse usando tokens reales con el perfil de despliegue.

Los puertos Compose se publican en 127.0.0.1. La configuración incluida usa comunicación local sin TLS ni SASL. Un despliegue cloud necesita red privada, secretos y seguridad de los brokers configurados para ese entorno.

## 10. Preguntas probables del profesor

**¿Dónde están el productor y los consumidores?** Productor: backend/messaging/OutboxDelivery, método deliver. Consumidores: EventListener en reporting-service y audit-service.

**¿Por qué no llamar directamente a reportería desde el controlador?** Eso acoplaría la disponibilidad de reportería al guardado del pedido. El evento permite procesar después y agregar consumidores independientes.

**¿Qué sucede si Kafka está caído?** Las entregas quedan en la tabla outbox. Al recuperarse, el publicador reintenta. Debemos vigilar que la tabla no crezca indefinidamente.

**¿Cómo sabes que se envió?** La entrega Kafka espera el resultado del envío configurado con acks=all. RabbitMQ usa confirmación del publicador y comprueba mensajes devueltos por falta de ruta.

**¿Kafka borra el mensaje al leerlo?** No. Los registros se conservan conforme a la política de retención. El grupo avanza su offset.

**¿Por qué tres particiones y tres réplicas?** Las particiones permiten paralelismo y las réplicas tolerancia a fallas. Son conceptos diferentes; elegimos tres para demostrar ambos con tres brokers.

**¿Cómo evitas duplicados?** eventId es único y clave primaria en la proyección. El consumidor revisa si ya lo procesó. No depende de que el contenido sea igual ni de la hora.

**¿Puedes reconstruir la auditoría desde Kafka?** Dentro de los registros aún retenidos. Hay que coordinar la base de la proyección y los offsets; cambiar solo el groupId no borra los datos existentes ni evita por sí mismo duplicados.

**¿Por qué ZooKeeper?** Porque esta pauta lo solicita explícitamente. Se fijó una versión de la imagen Kafka compatible con ese modo. No afirmamos que sea la arquitectura obligatoria de las versiones modernas de Kafka.

**¿Qué puede administrar tu servicio?** Crear, listar, inspeccionar y eliminar tópicos; modificar retención, cleanup policy y min ISR; aumentar particiones; listar grupos e inspeccionar miembros, offsets y lag. No reasigna réplicas ni permite resetear offsets de grupos activos.

**¿La DLT corrige automáticamente el mensaje?** No. Lo aparta para investigar y reprocesar después de corregir la causa. Hay que controlar el replay para no duplicar efectos.

**¿Qué significa tiempo real aquí?** Procesamiento continuo de eventos y consulta periódica del panel. Hay latencia de publicación, consumo y refresco, no una actualización instantánea garantizada.

**¿Ya está todo desplegado en AWS?** La implementación incluye configuración para MySQL y Cognito, pero una prueba local no certifica el despliegue cloud. Hay que mostrar evidencia del entorno concreto antes de afirmarlo.

## 11. Qué archivos estudiar, en orden

1. `event-contracts/.../PedidoEvent.java`: campos y validación.
2. `backend/.../PedidoController.java`: transacción y operaciones de negocio.
3. `backend/.../messaging/PedidoEventProducer.java`: creación del evento y outbox.
4. `backend/.../messaging/OutboxDelivery.java`: confirmaciones, clave y reintentos.
5. `reporting-service/.../EventListener.java` y `EventProcessor.java`: infraestructura separada del procesamiento.
6. `reporting-service/.../KafkaErrors.java`: reintentos y DLT.
7. `kafka-admin/.../KafkaManagement.java`: creación de tópicos y parámetros.
8. `kafka-admin/.../KafkaAdminController.java`: operaciones administrativas.
9. `docker-compose.yml`: brokers, listeners internos/externos, volúmenes y perfiles.
10. `frontend-angular/src/app/analytics.component.ts`: panel y consulta periódica.

## 12. Demostración sugerida de 8 a 10 minutos

1. Mostrar el diagrama y explicar el recorrido de un pedido.
2. Mostrar tres brokers y los tópicos en Kafka UI.
3. Crear y aprobar un pedido; observar los contadores y las dos acciones en auditoría.
4. Mostrar la clave pedidoId, el eventId y el actor del evento.
5. Mostrar el grupo y su lag con la API administrativa.
6. Explicar las pruebas automatizadas de rollback, duplicados y recuperación de publicación.
7. Mostrar la DLT usando el procedimiento de prueba y explicar que un registro malo no debe bloquear todos los siguientes.
8. Cerrar con las limitaciones reales y explicar qué requeriría el despliegue cloud.

## 13. Commits: los haces tú

No se han creado commits ni ejecutado push durante la implementación. Antes de registrar cambios, revisa `git diff` y `git status`. Comprueba `git config user.name` y `git config user.email`: deben corresponder a tu cuenta.

Agrupación sugerida:

1. `Agrega contrato de eventos y outbox transaccional de pedidos`.
2. `Integra consumidores Kafka de reporteria y auditoria`.
3. `Agrega administracion Kafka y entorno Docker Compose`.
4. `Integra panel Angular y actualiza compilacion de servicios`.
5. `Agrega pruebas y guia de demostracion EV3`.

El nombre local EV3 no renombra el repositorio remoto. Al cambiarlo tú en GitHub, actualiza origin con `git remote set-url origin https://github.com/Bryan-t0/DSY1107-EV3.git` y confirma con `git remote -v`.

## 14. Límites que debes conocer

- No hay garantía de exactamente una entrega entre MySQL y Kafka.
- La outbox y las proyecciones necesitan una política de archivo/limpieza para uso prolongado.
- La entrega preserva el orden secuencial por destino y puede retrasarse detrás de una entrega fallida. No es un publicador de máximo rendimiento.
- El modelo de pedidos heredado no incluye control de versión para resolver modificaciones concurrentes del mismo pedido.
- El cambio de particiones de un tópico activo requiere planificación por el orden de las claves.
- Las notificaciones heredadas escriben logs; no son correo ni SMS.
- Los contadores históricos no son una vista del estado actual de cada pedido.
- Kafka UI y los brokers necesitan autenticación y cifrado si salen del entorno local.

## Fuentes técnicas consultadas

- Spring Kafka: [manejo de excepciones y DLT](https://docs.spring.io/spring-kafka/reference/kafka/annotation-error-handling.html).
- Confluent Platform 7.9: [configuración de imágenes Docker y listeners](https://docs.confluent.io/platform/7.9/installation/docker/config-reference.html).
