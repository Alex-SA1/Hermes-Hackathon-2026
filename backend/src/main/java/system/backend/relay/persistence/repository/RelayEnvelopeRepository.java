package system.backend.relay.persistence.repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import system.backend.relay.persistence.entity.RelayEnvelope;

public interface RelayEnvelopeRepository extends JpaRepository<RelayEnvelope, UUID> {
    List<RelayEnvelope> findByTargetDeviceIdOrderBySequenceAsc(UUID targetDeviceId, Limit limit);

    /** Returns 0 when the ID is taken, so two simultaneous retries can't fail on the primary key. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO relay_envelopes (id, user_id, sender_device_id, target_device_id, payload)
            VALUES (:id, :userId, :senderDeviceId, :targetDeviceId, :payload)
            ON CONFLICT (id) DO NOTHING
            """)
    int insertIfAbsent(@Param("id") UUID id, @Param("userId") UUID userId,
                       @Param("senderDeviceId") UUID senderDeviceId,
                       @Param("targetDeviceId") UUID targetDeviceId, @Param("payload") byte[] payload);

    @Modifying
    @Query("DELETE FROM RelayEnvelope e WHERE e.id = :id AND e.targetDeviceId = :targetDeviceId")
    int deleteForTarget(@Param("id") UUID id, @Param("targetDeviceId") UUID targetDeviceId);

    @Modifying
    @Query("DELETE FROM RelayEnvelope e WHERE e.senderDeviceId = :deviceId OR e.targetDeviceId = :deviceId")
    int deleteForDevice(@Param("deviceId") UUID deviceId);

    @Modifying
    @Query("DELETE FROM RelayEnvelope e WHERE e.createdAt < :cutoff")
    int deleteCreatedBefore(@Param("cutoff") Instant cutoff);
}
