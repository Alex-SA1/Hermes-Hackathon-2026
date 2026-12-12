package system.backend.auth;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration CHALLENGE_LIFETIME = Duration.ofMinutes(5);
    private static final Duration SESSION_LIFETIME = Duration.ofDays(30);

    private final JdbcTemplate jdbc;
    private final GoogleTokenVerifier googleVerifier;
    private final SecureRandom random = new SecureRandom();

    public AuthService(JdbcTemplate jdbc, GoogleTokenVerifier googleVerifier) {
        this.jdbc = jdbc;
        this.googleVerifier = googleVerifier;
    }

    public ChallengeResponse createChallenge() {
        String nonce = randomToken();
        Instant expiresAt = Instant.now().plus(CHALLENGE_LIFETIME);
        jdbc.update("INSERT INTO auth_challenges (nonce_hash, expires_at) VALUES (?, ?)",
                TokenDigests.sha256(nonce), java.sql.Timestamp.from(expiresAt));
        log.info("Google challenge issued expiresAt={}", expiresAt);
        return new ChallengeResponse(nonce, expiresAt);
    }

    @Transactional
    public AuthResponse registerWithGoogle(String idToken, String nonce) {
        return authenticateWithGoogle(idToken, nonce, true);
    }

    @Transactional
    public AuthResponse loginWithGoogle(String idToken, String nonce) {
        return authenticateWithGoogle(idToken, nonce, false);
    }

    private AuthResponse authenticateWithGoogle(String idToken, String nonce, boolean createIfMissing) {
        GoogleIdentity google = googleVerifier.verify(idToken, nonce);
        int consumed = jdbc.update("""
                UPDATE auth_challenges SET consumed_at = now()
                WHERE nonce_hash = ? AND consumed_at IS NULL AND expires_at > now()
                """, TokenDigests.sha256(nonce));
        if (consumed != 1) {
            log.warn("Google challenge rejected reason=missing_expired_or_replayed");
            throw new InvalidGoogleTokenException();
        }

        // Serialize registration for this Google subject so concurrent requests cannot create duplicate users.
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(hashtextextended(?, 0))", Object.class,
                "google:" + google.subject());
        List<UUID> existing = jdbc.query("""
                SELECT user_id FROM external_identities
                WHERE provider = 'google' AND provider_subject = ?
                """, (rs, row) -> rs.getObject("user_id", UUID.class), google.subject());

        boolean newUser = existing.isEmpty();
        if (newUser && !createIfMissing) {
            log.warn("Google login rejected reason=identity_not_registered");
            throw new InvalidGoogleTokenException();
        }
        UUID userId;
        if (newUser) {
            userId = UUID.randomUUID();
            String name = google.name() == null || google.name().isBlank() ? "Friend" : google.name().trim();
            if (name.length() > 200) name = name.substring(0, 200);
            jdbc.update("INSERT INTO app_users (id, display_name) VALUES (?, ?)", userId, name);
            jdbc.update("""
                    INSERT INTO external_identities
                      (id, user_id, provider, provider_subject, email, email_verified, avatar_url)
                    VALUES (?, ?, 'google', ?, ?, ?, ?)
                    """, UUID.randomUUID(), userId, google.subject(), google.email(),
                    google.emailVerified(), google.pictureUrl());
        } else {
            userId = existing.getFirst();
            jdbc.update("""
                    UPDATE external_identities SET email = ?, email_verified = ?, avatar_url = ?,
                      last_authenticated_at = now()
                    WHERE provider = 'google' AND provider_subject = ?
                    """, google.email(), google.emailVerified(), google.pictureUrl(), google.subject());
        }

        String accessToken = randomToken();
        Instant expiresAt = Instant.now().plus(SESSION_LIFETIME);
        jdbc.update("INSERT INTO auth_sessions (id, user_id, token_hash, expires_at) VALUES (?, ?, ?, ?)",
                UUID.randomUUID(), userId, TokenDigests.sha256(accessToken), java.sql.Timestamp.from(expiresAt));
        log.info("Google authentication completed flow={} newUser={} sessionExpiresAt={}",
                createIfMissing ? "register" : "login", newUser, expiresAt);
        return new AuthResponse(accessToken, "Bearer", expiresAt, user(userId), newUser);
    }

    public UserResponse user(UUID userId) {
        return jdbc.queryForObject("""
                SELECT u.id, u.display_name, i.email
                FROM app_users u
                LEFT JOIN LATERAL (
                    SELECT email FROM external_identities
                    WHERE user_id = u.id AND email_verified = true
                    ORDER BY last_authenticated_at DESC LIMIT 1
                ) i ON true
                WHERE u.id = ?
                """, (rs, row) -> new UserResponse(rs.getObject("id", UUID.class),
                rs.getString("display_name"), rs.getString("email")), userId);
    }

    public UUID userForSession(String accessToken) {
        List<UUID> users = jdbc.query("""
                SELECT user_id FROM auth_sessions
                WHERE token_hash = ? AND revoked_at IS NULL AND expires_at > now()
                """, (rs, row) -> rs.getObject("user_id", UUID.class), TokenDigests.sha256(accessToken));
        return users.isEmpty() ? null : users.getFirst();
    }

    public void revokeSession(String accessToken) {
        int revoked = jdbc.update("UPDATE auth_sessions SET revoked_at = now() WHERE token_hash = ? AND revoked_at IS NULL",
                TokenDigests.sha256(accessToken));
        log.info("Session revocation completed revoked={}", revoked == 1);
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record ChallengeResponse(String nonce, Instant expiresAt) { }
    public record UserResponse(UUID id, String displayName, String email) { }
    public record AuthResponse(String accessToken, String tokenType, Instant expiresAt,
                               UserResponse user, boolean newUser) { }
}
