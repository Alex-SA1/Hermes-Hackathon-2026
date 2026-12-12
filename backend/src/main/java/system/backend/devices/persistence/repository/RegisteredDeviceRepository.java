package system.backend.devices.persistence.repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import system.backend.devices.persistence.entity.RegisteredDevice;

public interface RegisteredDeviceRepository extends JpaRepository<RegisteredDevice, UUID> {
    Optional<RegisteredDevice> findByUserIdAndInstallationId(UUID userId, UUID installationId);
    Optional<RegisteredDevice> findByIdAndUserId(UUID id, UUID userId);
    List<RegisteredDevice> findByUserIdAndRemovedAtIsNullOrderByLastSeenAtDesc(UUID userId);
}
