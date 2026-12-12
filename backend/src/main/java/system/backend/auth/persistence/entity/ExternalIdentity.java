package system.backend.auth.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "external_identities")
public class ExternalIdentity {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private AppUser user;
    @Column(nullable = false, length = 40)
    private String provider;
    @Column(name = "provider_subject", nullable = false, length = 255)
    private String providerSubject;
    @Column(length = 320)
    private String email;
    @Column(name = "email_verified", nullable = false)
    private boolean emailVerified;
    @Column(name = "avatar_url", columnDefinition = "text")
    private String avatarUrl;
    @Column(name = "linked_at", nullable = false)
    private Instant linkedAt;
    @Column(name = "last_authenticated_at", nullable = false)
    private Instant lastAuthenticatedAt;

    protected ExternalIdentity() { }

    public ExternalIdentity(AppUser user, String provider, String providerSubject,
                            String email, boolean emailVerified, String avatarUrl) {
        this.id = UUID.randomUUID();
        this.user = user;
        this.provider = provider;
        this.providerSubject = providerSubject;
        this.linkedAt = Instant.now();
        updateProfile(email, emailVerified, avatarUrl);
    }

    public void updateProfile(String email, boolean emailVerified, String avatarUrl) {
        this.email = email;
        this.emailVerified = emailVerified;
        this.avatarUrl = avatarUrl;
        this.lastAuthenticatedAt = Instant.now();
    }

    public AppUser getUser() { return user; }
    public String getEmail() { return email; }
}
