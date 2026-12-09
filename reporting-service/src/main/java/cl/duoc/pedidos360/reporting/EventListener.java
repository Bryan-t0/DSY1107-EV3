package cl.duoc.pedidos360.reporting;
import cl.duoc.pedidos360.events.PedidoEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
@Component public class EventListener {
    private final ObjectMapper mapper; private final EventProcessor processor;
    public EventListener(ObjectMapper mapper,EventProcessor processor) { this.mapper=mapper; this.processor=processor; }
    // Recibe los eventos del topico asignado y convierte el JSON al contrato PedidoEvent.
    @KafkaListener(topics=PedidoEvent.BUSINESS_TOPIC)
    public void receive(String json) throws com.fasterxml.jackson.core.JsonProcessingException {
        processor.process(mapper.readValue(json,PedidoEvent.class));
    }
}
