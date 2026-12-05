package cl.duoc.pedidos360.reporting;
import org.springframework.web.bind.annotation.*;
import java.time.Instant;
import java.util.*;
@RestController @RequestMapping("/reportes") public class MetricsController {
    private final EventRepository repository;
    public MetricsController(EventRepository repository) { this.repository=repository; }
    @GetMapping("/metricas") public Map<String,Object> metrics() {
        Map<String,Long> counts=new TreeMap<>();
        for (Object[] row:repository.counts()) counts.put((String)row[0],(Long)row[1]);
        return Map.of("eventosPorTipo",counts,"totalEventos",repository.count(),"pedidosObservados",repository.uniqueOrders(),
            "eventosUltimoMinuto",repository.countByOccurredAtAfter(Instant.now().minusSeconds(60)),"calculadoEn",Instant.now());
    }
}
