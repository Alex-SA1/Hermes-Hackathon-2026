package system.backend.relay.persistence.repository;

import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import system.backend.relay.persistence.entity.RelayMessage;

public interface RelayMessageRepository extends JpaRepository<RelayMessage, UUID> {
    List<RelayMessage> findByRecipientDeviceIdAndSequenceGreaterThanOrderBySequenceAsc(UUID deviceId, long sequence, Pageable page);
    long countByRecipientDeviceId(UUID deviceId);
    @Modifying
    @Query("DELETE FROM RelayMessage message WHERE message.recipientDeviceId = :deviceId AND message.sequence <= :cursor")
    int deleteAcknowledged(@Param("deviceId") UUID deviceId, @Param("cursor") long cursor);
    @Modifying
    @Query("DELETE FROM RelayMessage message WHERE message.recipientDeviceId = :deviceId OR message.senderDeviceId = :deviceId")
    int deleteForDevice(@Param("deviceId") UUID deviceId);
}
