package system.backend.reflection.persistence.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.reflection.persistence.entity.CheckIn;

public interface CheckInRepository extends JpaRepository<CheckIn, UUID> {
    Optional<CheckIn> findByIdAndUserId(UUID id, UUID userId);
}
