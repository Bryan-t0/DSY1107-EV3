# Validación local de EV3

Fecha: 30 de noviembre de 2026, America/Santiago.

Revisión adicional: 1 de diciembre de 2026. Se incorporó una prueba de carga basada conceptualmente en la actividad del compañero y se ajustó el apagado/reinicio de brokers ante sesiones ZooKeeper todavía abiertas. La repetición de recuperación completa se interrumpió al cerrarse Docker Desktop; no se presenta esa repetición como aprobada. Antes de la interrupción se había comprobado la outbox sin pendientes tras reiniciar el backend corregido.

## Comprobaciones realizadas

| Comprobación | Resultado |
|---|---|
| Maven verify del reactor | Correcto: 16 pruebas en backend, notificaciones, administrador RabbitMQ, reportería y auditoría |
| Regresión del administrador Kafka tras corregir sus timeouts | Correcto: 1 prueba adicional |
| Angular, compilación de producción | Correcto |
| Angular, prueba unitaria | Correcto: 1 prueba |
| Construcción de las seis imágenes de microservicios | Correcto |
| Docker Compose | Infraestructura y microservicios iniciados |
| Clúster RabbitMQ | Dos nodos presentes y en ejecución según cluster_status |
| Kafka | Tres brokers; tópicos principales con tres particiones, tres réplicas y min ISR 2 |
| Interfaz | Creación y aprobación de pedido desde el navegador verificadas |
| Métricas y auditoría | Acciones reflejadas en el panel y en las API |
| Evento duplicado | El contador permaneció en 4 antes y después de repetir el evento |
| Mensaje inválido | `no-es-json-ev3` apareció en pedidos.eventos.v1.DLT |
| Administración | Crear, cambiar retención a 7200000 ms, aumentar a dos particiones y eliminar tópico de prueba |
| Caída total de Kafka | Se guardó el pedido 3 con los tres brokers detenidos |
| Recuperación | El evento del pedido 3 llegó a auditoría al reiniciar los brokers |
| Consumer group | Stable, tres miembros y lag 0 en las particiones con offsets registrados al finalizar |

Los IDs y contadores pertenecen a esta ejecución local; al repetir el guion cambiarán. El mensaje inválido y el duplicado no cuentan como nuevos eventos de negocio. La comprobación visual inicial mostró cinco eventos válidos de tres pedidos; las repeticiones de la prueba agregan pedidos adicionales.

## Alcance y límites de la evidencia

- Las pruebas usaron el perfil local y MySQL en Docker. No se utilizó una cuenta AWS ni un token Cognito real.
- El código conserva validación JWT fuera de local, pero no se certificó aquí el login contra el despliegue cloud.
- No se ejecutó Terraform ni se desplegaron los nuevos componentes en AWS.
- No se hicieron commits ni push; los realiza el estudiante.
- El nuevo guion `carga-local.ps1` se revisó sintácticamente, pero su ejecución quedó pendiente por el cierre de Docker.
- El entorno EV3 usa RabbitMQ en los puertos externos 5674 y 15674 para no interferir con los contenedores anteriores.

## Repetición

1. `scripts/build.ps1` compila y prueba Java y compila Angular.
2. `npm test -- --watch=false` dentro de frontend-angular ejecuta su prueba.
3. `scripts/start-local.ps1` construye e inicia la demo.
4. `scripts/verify-integration.ps1` prueba duplicados, DLT, administración y recuperación. **Detiene temporalmente los tres brokers de este proyecto** y los vuelve a iniciar.

Consultar DEFENSA-EV3.md para explicar por qué estas pruebas demuestran resiliencia, y qué no demuestran.

## Recuperación y validación del 5 de diciembre de 2026

Se recuperó el trabajo local, se publicó en main y se renombró el repositorio a DSY1107-EV3. Maven verify completó 17 pruebas sin fallos; Angular compiló correctamente. La demostración local confirmó creación y aprobación del pedido 8, recepción en auditoría y lag cero en reportes. Ver [capturas y registro de ejecución](evidencias/README.md). AWS/Cognito y las pruebas de caída no se verificaron nuevamente en esta ejecución.

