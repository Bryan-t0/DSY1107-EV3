package cl.duoc.pedidos360.messaging;
import jakarta.persistence.*;
import java.time.Instant;
@Entity
@Table(indexes=@Index(name="outbox_pending",columnList="destination,delivered,id"))
public class OutboxEvent {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) public Long id;
    public String eventId;
    public Long pedidoId;
    public String destination;
    @Lob @Column(columnDefinition="TEXT") public String payload;
    public boolean delivered;
    public int attempts;
    public Instant deliveredAt;
    protected OutboxEvent() {}
    public OutboxEvent(String eventId,Long pedidoId,String destination,String payload) {
        this.eventId=eventId; this.pedidoId=pedidoId; this.destination=destination; this.payload=payload;
    }
}
