package system.backend.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "auth_challenges")
public class AuthChallenge {
    @Id
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "nonce_hash", length = 64, columnDefinition = "char(64)")
    private String nonceHash;
    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;
    @Column(name = "consumed_at")
    private Instant consumedAt;

    protected AuthChallenge() { }

    public AuthChallenge(String nonceHash, Instant expiresAt) {
        this.nonceHash = nonceHash;
        this.expiresAt = expiresAt;
    }
}
