package cl.duoc.pedidos360;
import cl.duoc.pedidos360.controller.PedidoController;
import cl.duoc.pedidos360.messaging.*;
import cl.duoc.pedidos360.repository.PedidoRepository;
import cl.duoc.pedidos360.events.PedidoEvent;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import java.util.Map;
import static org.assertj.core.api.Assertions.*;
@ActiveProfiles("local")
@SpringBootTest(properties={"spring.datasource.url=jdbc:h2:mem:outbox;DB_CLOSE_DELAY=-1","spring.datasource.driver-class-name=org.h2.Driver",
    "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect","spring.jpa.hibernate.ddl-auto=create-drop","app.outbox.enabled=false"})
class OutboxTransactionTest {
    @Autowired PedidoController controller;
    @Autowired PedidoRepository pedidos;
    @Autowired OutboxRepository outbox;
    @Autowired PlatformTransactionManager transactionManager;
    @Autowired ObjectMapper mapper;
    @BeforeEach void clear() { outbox.deleteAll(); pedidos.deleteAll(); }
    @Test void createsOrderAndThreePendingDeliveriesWithoutBrokers() throws Exception {
        controller.crear(Map.of("descripcion","Notebook"));
        assertThat(pedidos.count()).isEqualTo(1);
        var rows=outbox.findAll();
        assertThat(rows).hasSize(3).allMatch(row->!row.delivered);
        assertThat(rows.stream().map(row->row.eventId).distinct()).hasSize(1);
        var event=mapper.readValue(rows.getFirst().payload,PedidoEvent.class);
        assertThat(event.tipo()).isEqualTo("PEDIDO_CREADO");
        assertThat(event.occurredAt()).isNotNull();
        assertThat(event.actor()).isNotBlank();
    }
    @Test void rollbackRemovesOrderAndEventsTogether() {
        var transaction=new TransactionTemplate(transactionManager);
        assertThatThrownBy(()->transaction.execute(status->{
            controller.crear(Map.of("descripcion","Rollback"));
            throw new IllegalStateException("falla de negocio");
        })).isInstanceOf(IllegalStateException.class);
        assertThat(pedidos.count()).isZero(); assertThat(outbox.count()).isZero();
    }
    @Test void invalidOrderDoesNotEmitEvents() {
        assertThat(controller.crear(Map.of("descripcion"," ")).getStatusCode().value()).isEqualTo(400);
        assertThat(outbox.count()).isZero();
    }
    @Test void emitsLifecycleEventsIncludingDelete() {
        controller.crear(Map.of("descripcion","Original"));
        long id=pedidos.findAll().getFirst().getId();
        controller.editar(id,Map.of("descripcion","Modificado"));
        controller.eliminar(id);
        assertThat(pedidos.count()).isZero();
        assertThat(outbox.count()).isEqualTo(9);
    }
}
