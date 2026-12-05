package cl.duoc.pedidos360.messaging;
import cl.duoc.pedidos360.events.PedidoEvent;
import org.springframework.context.annotation.Configuration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.*;
@Configuration @EnableScheduling
@ConditionalOnProperty(name="app.outbox.enabled",havingValue="true",matchIfMissing=true)
public class OutboxScheduler {
    private final OutboxDelivery delivery;
    public OutboxScheduler(OutboxDelivery delivery) { this.delivery=delivery; }
    @Scheduled(fixedDelayString="${app.outbox.delay-ms:2000}") public void business() { delivery.deliver(PedidoEvent.BUSINESS_TOPIC); }
    @Scheduled(fixedDelayString="${app.outbox.delay-ms:2000}") public void audit() { delivery.deliver(PedidoEvent.AUDIT_TOPIC); }
    @Scheduled(fixedDelayString="${app.outbox.delay-ms:2000}") public void rabbit() { delivery.deliver("rabbitmq"); }
}
