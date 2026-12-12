package system.backend.relay.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "relay_receipts")
public class RelayReceipt {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "sender_device_id", nullable = false) private UUID senderDeviceId;
    @Column(name = "recipient_device_id", nullable = false) private UUID recipientDeviceId;
    @Column(nullable = false) private long sequence;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "payload_hash", nullable = false, columnDefinition = "char(64)") private String payloadHash;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected RelayReceipt() { }
    public RelayReceipt(UUID id, UUID userId, UUID senderDeviceId, UUID recipientDeviceId, long sequence, String payloadHash) {
        this.id = id; this.userId = userId; this.senderDeviceId = senderDeviceId;
        this.recipientDeviceId = recipientDeviceId; this.sequence = sequence; this.payloadHash = payloadHash;
        this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getSenderDeviceId() { return senderDeviceId; }
    public UUID getRecipientDeviceId() { return recipientDeviceId; }
    public long getSequence() { return sequence; }
    public String getPayloadHash() { return payloadHash; }
}
