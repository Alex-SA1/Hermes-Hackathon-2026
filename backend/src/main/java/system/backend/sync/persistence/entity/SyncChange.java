package system.backend.sync.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "sync_changes")
public class SyncChange {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private long sequence;
    @Column(name = "resource_type", nullable = false, length = 64)
    private String resourceType;
    @Column(name = "resource_id", nullable = false)
    private UUID resourceId;
    @Column(nullable = false, length = 16)
    private String operation;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected SyncChange() { }
    public SyncChange(UUID userId, long sequence, String resourceType, UUID resourceId, String operation) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.sequence = sequence;
        this.resourceType = resourceType;
        this.resourceId = resourceId;
        this.operation = operation;
        this.createdAt = Instant.now();
    }
    public long getSequence() { return sequence; }
    public String getResourceType() { return resourceType; }
    public UUID getResourceId() { return resourceId; }
    public String getOperation() { return operation; }
    public Instant getCreatedAt() { return createdAt; }
}
