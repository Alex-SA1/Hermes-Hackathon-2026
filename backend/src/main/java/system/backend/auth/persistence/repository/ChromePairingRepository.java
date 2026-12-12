package system.backend.auth.persistence.repository;

import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import system.backend.auth.persistence.entity.ChromePairing;

public interface ChromePairingRepository extends JpaRepository<ChromePairing, UUID> {
    List<ChromePairing> findTop20ByUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
            UUID userId, ChromePairing.Status status, Instant now);
    long countByUserIdAndStatusAndExpiresAtAfter(UUID userId, ChromePairing.Status status, Instant now);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from ChromePairing p where p.id = :id")
    Optional<ChromePairing> lockById(@Param("id") UUID id);

    void deleteByExpiresAtBefore(Instant cutoff);
}
