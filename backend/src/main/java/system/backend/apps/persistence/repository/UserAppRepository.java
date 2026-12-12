package system.backend.apps.persistence.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.apps.domain.AppPlatform;
import system.backend.apps.persistence.entity.UserApp;

public interface UserAppRepository extends JpaRepository<UserApp, UUID> {
    Optional<UserApp> findByIdAndUserId(UUID id, UUID userId);
    Optional<UserApp> findByUserIdAndPlatformAndExternalAppId(
            UUID userId, AppPlatform platform, String externalAppId);
}
