package cl.duoc.pedidos360.audit;
import org.springframework.web.bind.annotation.*;
import org.springframework.data.domain.*;
@RestController @RequestMapping("/auditoria") public class AuditController {
    private final EventRepository repository;
    public AuditController(EventRepository repository) { this.repository=repository; }
    @GetMapping("/eventos") public Page<StoredEvent> events(@RequestParam(required=false) Long pedidoId,
        @RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size) {
        var pageable=PageRequest.of(Math.max(0,page),Math.min(100,Math.max(1,size)),Sort.by("occurredAt").descending());
        return pedidoId==null?repository.findAll(pageable):repository.findByPedidoId(pedidoId,pageable);
    }
}
