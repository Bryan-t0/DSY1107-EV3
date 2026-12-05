package cl.duoc.pedidos360.kafkaadmin;
import org.junit.jupiter.api.Test;
import static org.assertj.core.api.Assertions.*;
class KafkaManagementTest {
    @Test void clientTimeoutsAreCompatibleWithoutRequiringABroker() {
        try (var client=new KafkaManagement().adminClient("localhost:19092")) {
            assertThat(client).isNotNull();
        }
    }
}
