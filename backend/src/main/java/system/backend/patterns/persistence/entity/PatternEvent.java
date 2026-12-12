package system.backend.patterns.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "pattern_events")
public class PatternEvent {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "device_id", nullable = false)
    private UUID deviceId;
    @Column(name = "app_id", nullable = false)
    private UUID appId;
    @Column(name = "pattern_code", nullable = false, length = 64)
    private String patternCode;
    @Column(name = "occurred_at", nullable = false)
    private Instant occurredAt;
    @Column(nullable = false)
    private short severity;
    @Column(name = "rule_version", nullable = false, length = 40)
    private String ruleVersion;
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false, columnDefinition = "jsonb")
    private Map<String, Object> evidence;
    @Column(name = "recorded_at", nullable = false)
    private Instant recordedAt;

    protected PatternEvent() { }

    public PatternEvent(UUID id, UUID userId, UUID deviceId, UUID appId, String patternCode,
                        Instant occurredAt, short severity, String ruleVersion, Map<String, Object> evidence) {
        this.id = id;
        this.userId = userId;
        this.deviceId = deviceId;
        this.appId = appId;
        this.patternCode = patternCode;
        this.occurredAt = occurredAt;
        this.severity = severity;
        this.ruleVersion = ruleVersion;
        this.evidence = evidence == null ? Map.of() : Map.copyOf(evidence);
        this.recordedAt = Instant.now();
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getDeviceId() { return deviceId; }
    public UUID getAppId() { return appId; }
    public String getPatternCode() { return patternCode; }
    public Instant getOccurredAt() { return occurredAt; }
    public short getSeverity() { return severity; }
    public String getRuleVersion() { return ruleVersion; }
    public Map<String, Object> getEvidence() { return evidence; }
}
