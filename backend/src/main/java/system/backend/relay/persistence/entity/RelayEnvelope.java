package system.backend.relay.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/** Ciphertext waiting for one device. Rows are written by the repository's insert and never change. */
@Entity
@Table(name = "relay_envelopes")
public class RelayEnvelope {
    @Id
    private UUID id;
    @Column(nullable = false, insertable = false, updatable = false)
    private long sequence;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "sender_device_id", nullable = false)
    private UUID senderDeviceId;
    @Column(name = "target_device_id", nullable = false)
    private UUID targetDeviceId;
    @Column(nullable = false)
    private byte[] payload;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected RelayEnvelope() { }

    public UUID getId() { return id; }
    public UUID getSenderDeviceId() { return senderDeviceId; }
    public UUID getTargetDeviceId() { return targetDeviceId; }
    public byte[] getPayload() { return payload; }
    public Instant getCreatedAt() { return createdAt; }
}
