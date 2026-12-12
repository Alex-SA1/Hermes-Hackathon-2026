package system.backend.reflection.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

@Entity
@Table(name = "journal_entries")
public class JournalEntry {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "device_id")
    private UUID deviceId;
    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate;
    @Column(length = 160)
    private String title;
    @Column(columnDefinition = "text")
    private String body;
    @Column(name = "is_private", nullable = false)
    private boolean privateEntry;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected JournalEntry() { }

    public JournalEntry(UUID id, UUID userId, UUID deviceId, LocalDate entryDate,
                        String title, String body, boolean privateEntry) {
        this.id = id;
        this.userId = userId;
        this.deviceId = deviceId;
        this.entryDate = entryDate;
        this.title = title;
        this.body = body;
        this.privateEntry = privateEntry;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getBody() { return body; }
    public boolean isPrivateEntry() { return privateEntry; }

    public void revise(String title, String body, boolean privateEntry) {
        this.title = title;
        this.body = body;
        this.privateEntry = privateEntry;
        this.updatedAt = Instant.now();
    }

    public void delete() {
        this.title = null;
        this.body = null;
        this.deletedAt = Instant.now();
        this.updatedAt = deletedAt;
    }
}
