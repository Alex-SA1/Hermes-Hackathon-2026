package system.backend.relay.persistence.repository;

import java.time.Instant;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import system.backend.relay.persistence.entity.RelayReceipt;

public interface RelayReceiptRepository extends JpaRepository<RelayReceipt, UUID> {
    @Modifying
    @Query(value = "DELETE FROM relay_receipts r WHERE r.created_at < :before " +
            "AND NOT EXISTS (SELECT 1 FROM relay_messages m WHERE m.id = r.id)", nativeQuery = true)
    int deleteDeliveredBefore(@Param("before") Instant before);
}
