package cl.duoc.pedidos360.messaging;
import cl.duoc.pedidos360.model.Pedido;
import cl.duoc.pedidos360.events.PedidoEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
@Service
public class PedidoEventProducer {
    private final OutboxRepository repository;
    private final ObjectMapper mapper;
    public PedidoEventProducer(OutboxRepository repository, ObjectMapper mapper) { this.repository=repository; this.mapper=mapper; }
    // Guarda el evento pendiente dentro de la misma transaccion del pedido.
    @Transactional(propagation=Propagation.MANDATORY)
    public void publicar(String tipo, Pedido pedido) {
        var auth=SecurityContextHolder.getContext().getAuthentication();
        // Genera un identificador unico para reconocer reentregas del mismo evento.
        var event=new PedidoEvent(UUID.randomUUID().toString(),1,tipo,pedido.getId(),pedido.getDescripcion(),
            pedido.getEstado(),pedido.getComentario(),auth==null ? "local-demo" : auth.getName(),Instant.now());
        event.validate();
        try {
            String json=mapper.writeValueAsString(event);
            // Tres entregas independientes; la caida de RabbitMQ no bloquea Kafka ni viceversa.
            for (String destination : new String[]{PedidoEvent.BUSINESS_TOPIC,PedidoEvent.AUDIT_TOPIC,"rabbitmq"})
                repository.save(new OutboxEvent(event.eventId(),pedido.getId(),destination,json));
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) { throw new IllegalStateException(e); }
    }
}
