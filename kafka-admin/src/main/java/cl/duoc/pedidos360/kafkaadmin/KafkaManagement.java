package cl.duoc.pedidos360.kafkaadmin;

import cl.duoc.pedidos360.events.PedidoEvent;
import java.util.*;
import java.util.concurrent.TimeUnit;
import org.apache.kafka.clients.admin.*;
import org.apache.kafka.common.config.ConfigResource;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.*;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaAdmin;

@Configuration
public class KafkaManagement {
    // AdminClient permite administrar los recursos del cluster Kafka.
    @Bean(destroyMethod="close") AdminClient adminClient(@Value("${spring.kafka.bootstrap-servers}") String servers) {
        return AdminClient.create(Map.of("bootstrap.servers",servers,"request.timeout.ms",5000,"default.api.timeout.ms",10000));
    }
    // Declara los dos topicos principales y sus respectivos topicos de errores.
    @Bean KafkaAdmin.NewTopics topics() {
        var topics=new ArrayList<NewTopic>();
        for (String name:List.of(PedidoEvent.BUSINESS_TOPIC,PedidoEvent.AUDIT_TOPIC)) {
            // Eventos de negocio: 7 dias. Auditoria: 30 dias. DLT: 30 dias.
            String retention=name.equals(PedidoEvent.BUSINESS_TOPIC)?"604800000":"2592000000";
            // Tres particiones permiten paralelismo; tres copias protegen los datos.
            topics.add(TopicBuilder.name(name).partitions(3).replicas(3)
                .config("min.insync.replicas","2").config("retention.ms",retention).config("cleanup.policy","delete").build());
            // El DLT conserva los mensajes fallidos para su revision posterior.
            topics.add(TopicBuilder.name(name+".DLT").partitions(3).replicas(3)
                .config("min.insync.replicas","2").config("retention.ms","2592000000").config("cleanup.policy","delete").build());
        }
        return new KafkaAdmin.NewTopics(topics.toArray(NewTopic[]::new));
    }
}
