package system.backend.sync.persistence.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.sync.persistence.entity.SyncChange;

public interface SyncChangeRepository extends JpaRepository<SyncChange, UUID> {
    List<SyncChange> findByUserIdAndSequenceGreaterThanOrderBySequenceAsc(UUID userId, long sequence, Pageable page);
}
