package cl.duoc.pedidos360.reporting;
import jakarta.persistence.*;
import java.time.Instant;
import cl.duoc.pedidos360.events.PedidoEvent;
@Entity @Table(indexes=@Index(name="event_pedido",columnList="pedidoId"))
public class StoredEvent {
    @Id @Column(length=36) public String eventId;
    public Long pedidoId;
    public String tipo;
    public String estado;
    @Column(length=2048) public String descripcion;
    @Column(length=2048) public String comentario;
    public String actor;
    public Instant occurredAt;
    public Instant receivedAt;
    protected StoredEvent() {}
    public StoredEvent(PedidoEvent e) {
        eventId=e.eventId(); pedidoId=e.pedidoId(); tipo=e.tipo(); estado=e.estado(); descripcion=e.descripcion();
        comentario=e.comentario(); actor=e.actor(); occurredAt=e.occurredAt(); receivedAt=Instant.now();
    }
}
