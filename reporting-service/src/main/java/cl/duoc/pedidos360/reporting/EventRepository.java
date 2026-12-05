package cl.duoc.pedidos360.reporting;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.*;
import java.time.Instant;
import java.util.List;
public interface EventRepository extends JpaRepository<StoredEvent,String> {
    Page<StoredEvent> findByPedidoId(Long pedidoId,Pageable page);
    @Query("select e.tipo, count(e) from StoredEvent e group by e.tipo") List<Object[]> counts();
    @Query("select count(distinct e.pedidoId) from StoredEvent e") long uniqueOrders();
    long countByOccurredAtAfter(Instant since);
}
