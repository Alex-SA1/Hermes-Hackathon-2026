package system.backend.apps.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import system.backend.apps.domain.AppPlatform;

@Entity
@Table(name = "user_apps")
public class UserApp {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private AppPlatform platform;
    @Column(name = "external_app_id", nullable = false, length = 255)
    private String externalAppId;
    @Column(name = "display_name", nullable = false, length = 200)
    private String displayName;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    @Column(name = "archived_at")
    private Instant archivedAt;

    protected UserApp() { }

    public UserApp(UUID id, UUID userId, AppPlatform platform, String externalAppId, String displayName) {
        this.id = id;
        this.userId = userId;
        this.platform = platform;
        this.externalAppId = externalAppId;
        this.displayName = displayName;
        this.createdAt = Instant.now();
        this.updatedAt = createdAt;
    }

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public AppPlatform getPlatform() { return platform; }
    public String getExternalAppId() { return externalAppId; }
    public String getDisplayName() { return displayName; }
    public Instant getArchivedAt() { return archivedAt; }

    public void rename(String displayName) {
        this.displayName = displayName;
        this.updatedAt = Instant.now();
    }

    public void archive() {
        this.archivedAt = Instant.now();
        this.updatedAt = archivedAt;
    }
}
