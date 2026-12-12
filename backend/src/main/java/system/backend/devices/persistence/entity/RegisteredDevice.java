package system.backend.devices.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;

@Entity
@Table(name = "registered_devices")
public class RegisteredDevice {
    @Id
    private UUID id;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(name = "installation_id", nullable = false)
    private UUID installationId;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private DevicePlatform platform;
    @Enumerated(EnumType.STRING)
    @Column(name = "device_type", nullable = false, length = 40)
    private DeviceType deviceType;
    @Column(name = "display_name", nullable = false, length = 100)
    private String displayName;
    @Column(name = "registered_at", nullable = false)
    private Instant registeredAt;
    @Column(name = "last_seen_at", nullable = false)
    private Instant lastSeenAt;
    @Column(name = "removed_at")
    private Instant removedAt;

    protected RegisteredDevice() { }

    public RegisteredDevice(UUID userId, UUID installationId, DevicePlatform platform,
                            DeviceType deviceType, String displayName) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.installationId = installationId;
        this.platform = platform;
        this.deviceType = deviceType;
        this.displayName = displayName;
        this.registeredAt = Instant.now();
        this.lastSeenAt = registeredAt;
    }

    public void seenAs(DeviceType deviceType, String displayName) {
        this.deviceType = deviceType;
        this.displayName = displayName;
        this.lastSeenAt = Instant.now();
        this.removedAt = null;
    }

    public void remove() { this.removedAt = Instant.now(); }
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getInstallationId() { return installationId; }
    public DevicePlatform getPlatform() { return platform; }
    public DeviceType getDeviceType() { return deviceType; }
    public String getDisplayName() { return displayName; }
    public Instant getRegisteredAt() { return registeredAt; }
    public Instant getLastSeenAt() { return lastSeenAt; }
    public Instant getRemovedAt() { return removedAt; }
}
