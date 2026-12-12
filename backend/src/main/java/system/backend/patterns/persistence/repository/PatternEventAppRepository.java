package system.backend.patterns.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.patterns.persistence.entity.PatternEventApp;

public interface PatternEventAppRepository extends JpaRepository<PatternEventApp, UUID> {
    Optional<PatternEventApp> findByIdAndUserId(UUID id, UUID userId);
    List<PatternEventApp> findByPatternEventIdAndUserId(UUID patternEventId, UUID userId);
}
