package system.backend.devices.persistence.repository;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.devices.persistence.entity.DevicePushToken;

public interface DevicePushTokenRepository extends JpaRepository<DevicePushToken, UUID> {
    Optional<DevicePushToken> findByToken(String token);
    void deleteByUserIdAndDeviceId(UUID userId, UUID deviceId);
}
