package cl.duoc.pedidos360;
import cl.duoc.pedidos360.messaging.*;
import cl.duoc.pedidos360.events.PedidoEvent;
import org.junit.jupiter.api.Test;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import static org.mockito.Mockito.*;
import static org.assertj.core.api.Assertions.*;
class OutboxDeliveryTest {
    @Test @SuppressWarnings("unchecked") void failedSendStaysPendingThenSucceedsWithSameKeyAndPayload() {
        var repo=mock(OutboxRepository.class);
        KafkaTemplate<String,String> kafka=mock(KafkaTemplate.class);
        var row=new OutboxEvent("id",42L,PedidoEvent.BUSINESS_TOPIC,"{}");
        when(repo.pending(eq(PedidoEvent.BUSINESS_TOPIC),any())).thenReturn(List.of(row));
        when(kafka.send(PedidoEvent.BUSINESS_TOPIC,"42","{}"))
            .thenReturn(CompletableFuture.failedFuture(new RuntimeException("broker caido")))
            .thenReturn(CompletableFuture.completedFuture(null));
        var service=new OutboxDelivery(repo,kafka,mock(RabbitTemplate.class),new ObjectMapper());
        service.deliver(PedidoEvent.BUSINESS_TOPIC);
        assertThat(row.delivered).isFalse(); assertThat(row.attempts).isEqualTo(1);
        service.deliver(PedidoEvent.BUSINESS_TOPIC);
        assertThat(row.delivered).isTrue(); assertThat(row.attempts).isEqualTo(2);
        verify(kafka,times(2)).send(PedidoEvent.BUSINESS_TOPIC,"42","{}");
    }
}
