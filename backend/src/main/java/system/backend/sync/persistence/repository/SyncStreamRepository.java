package system.backend.sync.persistence.repository;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import system.backend.sync.persistence.entity.SyncStream;

public interface SyncStreamRepository extends JpaRepository<SyncStream, UUID> {
    @Modifying
    @Query(value = "INSERT INTO sync_streams(user_id, last_sequence) VALUES (:userId, 0) ON CONFLICT DO NOTHING", nativeQuery = true)
    void ensureExists(@Param("userId") UUID userId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT stream FROM SyncStream stream WHERE stream.userId = :userId")
    Optional<SyncStream> lockForUser(@Param("userId") UUID userId);
}
