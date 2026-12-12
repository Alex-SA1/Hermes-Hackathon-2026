package system.backend.devices.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "device_push_tokens")
public class DevicePushToken {
    @Id
    @Column(name = "device_id")
    private UUID deviceId;
    @Column(name = "user_id", nullable = false)
    private UUID userId;
    @Column(nullable = false)
    private String token;
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
    protected DevicePushToken() { }
    public DevicePushToken(UUID userId, UUID deviceId, String token) {
        this.userId = userId; this.deviceId = deviceId; this.token = token; this.updatedAt = Instant.now();
    }
    public UUID getDeviceId() { return deviceId; }
    public UUID getUserId() { return userId; }
    public String getToken() { return token; }
    public void update(String token) { this.token = token; this.updatedAt = Instant.now(); }
}
