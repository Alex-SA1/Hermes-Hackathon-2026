package system.backend.reflection.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "check_ins")
public class CheckIn {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "device_id")
    private UUID deviceId;
    @Column(name = "pattern_event_id")
    private UUID patternEventId;
    @Column(name = "prompt_code", nullable = false, length = 64)
    private String promptCode;
    @Column(name = "context_code", length = 40)
    private String contextCode;
    @Column(name = "mood_code", length = 40)
    private String moodCode;
    @Column(name = "answer_text", columnDefinition = "text")
    private String answerText;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "is_private", nullable = false)
    private boolean privateEntry;
    @Column(name = "deleted_at")
    private Instant deletedAt;

    protected CheckIn() { }

    public CheckIn(UUID id, UUID userId, UUID deviceId, UUID patternEventId, String promptCode,
                   String contextCode, String moodCode, String answerText, Instant occurredAt,
                   boolean privateEntry) {
        this.id = id;
        this.userId = userId;
        this.deviceId = deviceId;
        this.patternEventId = patternEventId;
        this.promptCode = promptCode;
        this.contextCode = contextCode;
        this.moodCode = moodCode;
        this.answerText = answerText;
        this.occurredAt = occurredAt;
        this.createdAt = Instant.now();
        this.privateEntry = privateEntry;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getPatternEventId() { return patternEventId; }
    public String getAnswerText() { return answerText; }
    public boolean isPrivateEntry() { return privateEntry; }

    public void delete() {
        this.contextCode = null;
        this.moodCode = null;
        this.answerText = null;
        this.deletedAt = Instant.now();
    }
}
