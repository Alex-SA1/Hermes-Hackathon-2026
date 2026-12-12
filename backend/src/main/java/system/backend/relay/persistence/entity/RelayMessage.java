package system.backend.relay.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "relay_messages")
public class RelayMessage {
    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "sender_device_id", nullable = false) private UUID senderDeviceId;
    @Column(name = "recipient_device_id", nullable = false) private UUID recipientDeviceId;
    @Column(nullable = false) private long sequence;
    @Column(nullable = false, length = 24) private String nonce;
    @Column(nullable = false, columnDefinition = "text") private String ciphertext;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    protected RelayMessage() { }
    public RelayMessage(UUID id, UUID userId, UUID senderDeviceId, UUID recipientDeviceId, long sequence, String nonce, String ciphertext) {
        this.id = id; this.userId = userId; this.senderDeviceId = senderDeviceId; this.recipientDeviceId = recipientDeviceId;
        this.sequence = sequence; this.nonce = nonce; this.ciphertext = ciphertext; this.createdAt = Instant.now();
    }
    public UUID getId() { return id; }
    public UUID getSenderDeviceId() { return senderDeviceId; }
    public long getSequence() { return sequence; }
    public String getNonce() { return nonce; }
    public String getCiphertext() { return ciphertext; }
    public Instant getCreatedAt() { return createdAt; }
}
