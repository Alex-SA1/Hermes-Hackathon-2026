package system.backend.relay.persistence.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import system.backend.relay.persistence.entity.RelayStream;

public interface RelayStreamRepository extends JpaRepository<RelayStream, UUID> {
    @Modifying
    @Query(value = "INSERT INTO relay_streams(device_id) VALUES (:deviceId) ON CONFLICT DO NOTHING", nativeQuery = true)
    void ensureExists(@Param("deviceId") UUID deviceId);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT stream FROM RelayStream stream WHERE stream.deviceId = :deviceId")
    Optional<RelayStream> lockForDevice(@Param("deviceId") UUID deviceId);
}
