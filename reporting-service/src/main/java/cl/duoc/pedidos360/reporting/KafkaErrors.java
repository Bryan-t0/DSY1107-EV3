package cl.duoc.pedidos360.reporting;
import org.springframework.context.annotation.*;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.*;
import org.springframework.util.backoff.FixedBackOff;
import org.apache.kafka.common.TopicPartition;
@Configuration public class KafkaErrors {
    @Bean DefaultErrorHandler kafkaErrorHandler(KafkaTemplate<String,String> template) {
        // Envia los eventos fallidos al DLT correspondiente conservando la particion.
        var recoverer=new DeadLetterPublishingRecoverer(template,(record,error)->new TopicPartition(record.topic()+".DLT",record.partition()));
        // Si falla la DLT no avanzamos el offset: el evento todavia necesita recuperacion.
        recoverer.setFailIfSendResultIsError(true);
        // Configura dos reintentos adicionales con un segundo de espera.
        var handler=new DefaultErrorHandler(recoverer,new FixedBackOff(1000L,2L));
        handler.setRetryListeners((record,ex,attempt)->org.slf4j.LoggerFactory.getLogger(KafkaErrors.class)
            .warn("Fallo topic={} partition={} offset={} intento={} causa={}",record.topic(),record.partition(),record.offset(),attempt,ex.toString()));
        return handler;
    }
}
