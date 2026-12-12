package system.backend.sync.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "sync_streams")
public class SyncStream {
    @Id
    @Column(name = "user_id")
    private UUID userId;
    @Column(name = "last_sequence", nullable = false)
    private long lastSequence;

    protected SyncStream() { }
    public SyncStream(UUID userId) { this.userId = userId; }
    public long nextSequence() { return ++lastSequence; }
}
