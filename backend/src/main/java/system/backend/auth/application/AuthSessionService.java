package system.backend.auth.application;

import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.persistence.entity.AuthSession;
import system.backend.auth.persistence.repository.AuthSessionRepository;

@Service
public class AuthSessionService {
    private final AuthSessionRepository sessions;

    public AuthSessionService(AuthSessionRepository sessions) { this.sessions = sessions; }

    @Transactional
    public void create(UUID userId, UUID deviceId, String accessToken, Instant expiresAt) {
        sessions.save(new AuthSession(userId, deviceId, TokenDigests.sha256(accessToken), expiresAt));
    }

    @Transactional(readOnly = true)
    public UUID userForToken(String accessToken) {
        return activeSession(accessToken).map(AuthSession::getUserId).orElse(null);
    }

    @Transactional(readOnly = true)
    public UUID deviceForToken(String accessToken) {
        return activeSession(accessToken).map(AuthSession::getDeviceId).orElse(null);
    }

    @Transactional
    public boolean bindDevice(String accessToken, UUID userId, UUID deviceId) {
        return sessions.bindDevice(TokenDigests.sha256(accessToken), userId, deviceId) == 1;
    }

    @Transactional
    public void revokeDevice(UUID deviceId) { sessions.revokeForDevice(deviceId); }

    @Transactional
    public boolean revokeToken(String accessToken) {
        return sessions.revoke(TokenDigests.sha256(accessToken)) == 1;
    }

    private java.util.Optional<AuthSession> activeSession(String accessToken) {
        return sessions.findByTokenHashAndRevokedAtIsNullAndExpiresAtAfter(
                TokenDigests.sha256(accessToken), Instant.now());
    }
}
