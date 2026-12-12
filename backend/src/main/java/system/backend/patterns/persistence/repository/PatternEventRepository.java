package system.backend.patterns.persistence.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.patterns.persistence.entity.PatternEvent;

public interface PatternEventRepository extends JpaRepository<PatternEvent, UUID> {
    Optional<PatternEvent> findByIdAndUserId(UUID id, UUID userId);
}
