package cl.duoc.pedidos360.reporting;
import cl.duoc.pedidos360.events.PedidoEvent;
import java.time.Instant;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import static org.assertj.core.api.Assertions.*;
@ActiveProfiles("local")
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:reporting;DB_CLOSE_DELAY=-1","spring.jpa.hibernate.ddl-auto=create-drop","spring.kafka.listener.auto-startup=false"})
class EventProcessingTest {
    @Autowired EventProcessor processor;
    @Autowired EventRepository repository;
    @Autowired EventListener listener;
    @BeforeEach void clean() { repository.deleteAll(); }
    private PedidoEvent event(String id) { return new PedidoEvent(id,1,"PEDIDO_CREADO",7L,"Equipo","PENDIENTE",null,"usuario-1",Instant.now()); }
    @Test void duplicateDeliveryDoesNotInflateCounts() {
        processor.process(event("one")); processor.process(event("one"));
        assertThat(repository.count()).isEqualTo(1);
        assertThat(repository.uniqueOrders()).isEqualTo(1);
        assertThat(repository.findById("one").orElseThrow().actor).isEqualTo("usuario-1");
    }
    @Test void rejectsInvalidPayloadAndCanContinueWithNextEvent() {
        assertThatThrownBy(()->listener.receive("no es json")).isInstanceOf(com.fasterxml.jackson.core.JsonProcessingException.class);
        assertThatThrownBy(()->processor.process(new PedidoEvent("bad",99,"PEDIDO_CREADO",7L,"Equipo","PENDIENTE",null,"u",Instant.now())))
            .isInstanceOf(IllegalArgumentException.class);
        processor.process(event("valid")); assertThat(repository.count()).isEqualTo(1);
    }
}
