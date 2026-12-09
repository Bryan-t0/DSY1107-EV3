package cl.duoc.pedidos360.events;
import java.time.Instant;
import java.util.Set;
/** Contrato versionado compartido; eventId permite deduplicar una reentrega. */
public record PedidoEvent(String eventId, int schemaVersion, String tipo, Long pedidoId,
        String descripcion, String estado, String comentario, String actor, Instant occurredAt) {
    // Topico de eventos de negocio utilizado para generar reportes.
    public static final String BUSINESS_TOPIC = "pedidos.eventos.v1";
    // Topico de auditoria utilizado para registrar el historial de operaciones.
    public static final String AUDIT_TOPIC = "pedidos.auditoria.v1";
    // Verifica los campos obligatorios y la version del contrato antes de procesarlo.
    public void validate() {
        if (eventId == null || eventId.isBlank() || eventId.length()>36 || schemaVersion != 1
            || pedidoId == null || pedidoId <= 0 || occurredAt == null || actor == null || actor.isBlank()
            || descripcion == null || descripcion.isBlank() || tipo == null || estado == null
            || !Set.of("PEDIDO_CREADO","PEDIDO_EDITADO","PEDIDO_ELIMINADO","PEDIDO_APROBADO","PEDIDO_RECHAZADO").contains(tipo)
            || !Set.of("PENDIENTE","APROBADO","RECHAZADO").contains(estado))
            throw new IllegalArgumentException("Evento de pedido invalido o version no soportada");
    }
}
