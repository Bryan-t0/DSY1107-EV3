package cl.duoc.pedidos360.messaging;
import java.util.List;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.domain.Pageable;
public interface OutboxRepository extends JpaRepository<OutboxEvent,Long> {
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from OutboxEvent e where e.destination = :destination and e.delivered = false order by e.id")
    List<OutboxEvent> pending(String destination, Pageable page);
}
