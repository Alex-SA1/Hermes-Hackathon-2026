package system.backend.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "chrome_pairings")
public class ChromePairing {
    public enum Status { PENDING, APPROVED, DENIED }

    @Id private UUID id;
    @Column(name = "user_id", nullable = false) private UUID userId;
    @Column(name = "installation_id", nullable = false) private UUID installationId;
    @Column(name = "display_name", nullable = false, length = 100) private String displayName;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "request_token_hash", nullable = false, length = 64, columnDefinition = "char(64)") private String requestTokenHash;
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "verification_code", nullable = false, length = 6, columnDefinition = "char(6)") private String verificationCode;
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16) private Status status;
    @Column(name = "created_at", nullable = false) private Instant createdAt;
    @Column(name = "expires_at", nullable = false) private Instant expiresAt;
    @Column(name = "consumed_at") private Instant consumedAt;
    @Column(name = "browser_public_key", columnDefinition = "text") private String browserPublicKey;
    @Column(name = "key_envelope", columnDefinition = "text") private String keyEnvelope;

    protected ChromePairing() { }

    public ChromePairing(UUID userId, UUID installationId, String displayName,
                         String requestTokenHash, String verificationCode, Instant expiresAt, String browserPublicKey) {
        this.id = UUID.randomUUID();
        this.userId = userId;
        this.installationId = installationId;
        this.displayName = displayName;
        this.requestTokenHash = requestTokenHash;
        this.verificationCode = verificationCode;
        this.status = Status.PENDING;
        this.createdAt = Instant.now();
        this.expiresAt = expiresAt;
        this.browserPublicKey = browserPublicKey;
    }

    public void approve(String keyEnvelope) { this.keyEnvelope = keyEnvelope; status = Status.APPROVED; }
    public void deny() { status = Status.DENIED; }
    public void consume() { consumedAt = Instant.now(); }
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public UUID getInstallationId() { return installationId; }
    public String getDisplayName() { return displayName; }
    public String getRequestTokenHash() { return requestTokenHash; }
    public String getVerificationCode() { return verificationCode; }
    public Status getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConsumedAt() { return consumedAt; }
    public String getBrowserPublicKey() { return browserPublicKey; }
    public String getKeyEnvelope() { return keyEnvelope; }
}
