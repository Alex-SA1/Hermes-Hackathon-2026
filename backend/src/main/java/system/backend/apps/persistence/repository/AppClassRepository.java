package system.backend.apps.persistence.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.apps.persistence.entity.AppClass;

public interface AppClassRepository extends JpaRepository<AppClass, UUID> {
    Optional<AppClass> findByAppIdAndUserId(UUID appId, UUID userId);
}
