package cl.duoc.pedidos360.reporting;
import cl.duoc.pedidos360.events.PedidoEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
@Service public class EventProcessor {
    private final EventRepository repository;
    public EventProcessor(EventRepository repository) { this.repository=repository; }
    @Transactional public void process(PedidoEvent event) {
        event.validate();
        // La misma entrega puede repetirse tras un reinicio; el eventId evita contar dos veces.
        // Comprueba eventId para no guardar nuevamente un evento ya procesado.
        if (!repository.existsById(event.eventId())) repository.saveAndFlush(new StoredEvent(event));
    }
}
