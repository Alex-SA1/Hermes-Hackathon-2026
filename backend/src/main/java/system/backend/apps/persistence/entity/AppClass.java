package system.backend.apps.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import system.backend.apps.domain.ClassificationSource;
import system.backend.apps.domain.RiskLevel;

@Entity
@Table(name = "app_classes")
public class AppClass {
    @Id
    @Column(name = "app_id")
    private UUID appId;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Enumerated(EnumType.STRING)
    @Column(name = "risk_level", nullable = false, length = 16)
    private RiskLevel riskLevel;
    @Column(name = "category_code", nullable = false, length = 40)
    private String categoryCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private ClassificationSource source;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected AppClass() { }

    public AppClass(UUID appId, UUID userId, RiskLevel riskLevel,
                    String categoryCode, ClassificationSource source) {
        this.appId = appId;
        this.userId = userId;
        this.riskLevel = riskLevel;
        this.categoryCode = categoryCode;
        this.source = source;
        this.updatedAt = Instant.now();
    }

    public UUID getAppId() { return appId; }
    public UUID getUserId() { return userId; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public String getCategoryCode() { return categoryCode; }
    public ClassificationSource getSource() { return source; }

    public void reclassify(RiskLevel riskLevel, String categoryCode, ClassificationSource source) {
        this.riskLevel = riskLevel;
        this.categoryCode = categoryCode;
        this.source = source;
        this.updatedAt = Instant.now();
    }
}
