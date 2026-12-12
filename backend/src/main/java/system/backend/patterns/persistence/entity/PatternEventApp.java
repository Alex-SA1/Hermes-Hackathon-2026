package system.backend.patterns.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.util.UUID;
import system.backend.patterns.domain.PatternAppRole;

@Entity
@Table(name = "pattern_event_apps")
public class PatternEventApp {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "pattern_event_id", nullable = false)
    private UUID patternEventId;
    @Column(name = "app_id", nullable = false)
    private UUID appId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private PatternAppRole role;

    protected PatternEventApp() { }

    public PatternEventApp(UUID id, UUID userId, UUID patternEventId, UUID appId, PatternAppRole role) {
        this.id = id;
        this.userId = userId;
        this.patternEventId = patternEventId;
        this.appId = appId;
        this.role = role;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getPatternEventId() { return patternEventId; }
    public UUID getAppId() { return appId; }
    public PatternAppRole getRole() { return role; }
}
