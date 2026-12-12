package system.backend.auth.application;

import system.backend.auth.persistence.entity.AppUser;
import system.backend.auth.persistence.entity.AuthChallenge;
import system.backend.auth.persistence.entity.ExternalIdentity;
import system.backend.auth.persistence.repository.AppUserRepository;
import system.backend.auth.persistence.repository.AuthChallengeRepository;
import system.backend.auth.persistence.repository.ExternalIdentityRepository;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.application.DeviceService;
import system.backend.devices.application.InvalidDeviceException;
import system.backend.devices.domain.DevicePlatform;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthService.class);
    private static final Duration CHALLENGE_LIFETIME = Duration.ofMinutes(5);
    private static final Duration SESSION_LIFETIME = Duration.ofDays(30);

    private final AppUserRepository users;
    private final ExternalIdentityRepository identities;
    private final AuthChallengeRepository challenges;
    private final AuthSessionService sessions;
    private final DeviceService devices;
    private final GoogleTokenVerifier googleVerifier;
    private final SecureRandom random = new SecureRandom();

    public AuthService(AppUserRepository users, ExternalIdentityRepository identities,
                       AuthChallengeRepository challenges, AuthSessionService sessions,
                       DeviceService devices, GoogleTokenVerifier googleVerifier) {
        this.users = users;
        this.identities = identities;
        this.challenges = challenges;
        this.sessions = sessions;
        this.devices = devices;
        this.googleVerifier = googleVerifier;
    }

    public ChallengeResponse createChallenge() {
        String nonce = randomToken();
        Instant expiresAt = Instant.now().plus(CHALLENGE_LIFETIME);
        challenges.save(new AuthChallenge(TokenDigests.sha256(nonce), expiresAt));
        log.info("Google challenge issued expiresAt={}", expiresAt);
        return new ChallengeResponse(nonce, expiresAt);
    }

    @Transactional
    public AuthResponse registerWithGoogle(String idToken, String nonce, DeviceRegistration device) {
        return authenticateWithGoogle(idToken, nonce, device, true);
    }

    @Transactional
    public AuthResponse loginWithGoogle(String idToken, String nonce, DeviceRegistration device) {
        return authenticateWithGoogle(idToken, nonce, device, false);
    }

    private AuthResponse authenticateWithGoogle(String idToken, String nonce,
                                                DeviceRegistration device, boolean createIfMissing) {
        if (device == null || device.platform() != DevicePlatform.ANDROID)
            throw new InvalidDeviceException("Google registration and login require an Android device");
        GoogleIdentity google = googleVerifier.verify(idToken, nonce);
        int consumed = challenges.consume(TokenDigests.sha256(nonce));
        if (consumed != 1) {
            log.warn("Google challenge rejected reason=missing_expired_or_replayed");
            throw new InvalidGoogleTokenException();
        }

        // Serialize registration for this Google subject so concurrent requests cannot create duplicate users.
        identities.lockSubject("google:" + google.subject());
        var existing = identities.findByProviderAndProviderSubject("google", google.subject());

        boolean newUser = existing.isEmpty();
        if (newUser && !createIfMissing) {
            log.warn("Google login rejected reason=identity_not_registered");
            throw new InvalidGoogleTokenException();
        }
        AppUser user;
        if (newUser) {
            String name = google.name() == null || google.name().isBlank() ? "Friend" : google.name().trim();
            if (name.length() > 200) name = name.substring(0, 200);
            user = users.save(new AppUser(UUID.randomUUID(), name));
            identities.save(new ExternalIdentity(user, "google", google.subject(),
                    google.email(), google.emailVerified(), google.pictureUrl()));
        } else {
            var identity = existing.orElseThrow();
            user = identity.getUser();
            identity.updateProfile(google.email(), google.emailVerified(), google.pictureUrl());
        }

        UUID deviceId = devices.registerForSignIn(user.getId(), device);
        var response = issueDeviceSession(user.getId(), deviceId);
        log.info("Google authentication completed flow={} newUser={} sessionExpiresAt={}",
                createIfMissing ? "register" : "login", newUser, response.expiresAt());
        return new AuthResponse(response.accessToken(), response.tokenType(), response.expiresAt(),
                response.user(), deviceId, newUser);
    }

    /** Called only after a Chrome installation has been approved by an Android device. */
    @Transactional
    public AuthResponse issueDeviceSession(UUID userId, UUID deviceId) {
        String accessToken = randomToken();
        Instant expiresAt = Instant.now().plus(SESSION_LIFETIME);
        sessions.create(userId, deviceId, accessToken, expiresAt);
        return new AuthResponse(accessToken, "Bearer", expiresAt, user(userId), deviceId, false);
    }

    @Transactional(readOnly = true)
    public UserResponse user(UUID userId) {
        var user = users.findById(userId).orElseThrow();
        var email = identities.findFirstByUser_IdAndEmailVerifiedTrueOrderByLastAuthenticatedAtDesc(userId)
                .map(ExternalIdentity::getEmail).orElse(null);
        return new UserResponse(user.getId(), user.getDisplayName(), email);
    }

    @Transactional(readOnly = true)
    public UUID userForSession(String accessToken) {
        return sessions.userForToken(accessToken);
    }

    @Transactional
    public void revokeSession(String accessToken) {
        boolean revoked = sessions.revokeToken(accessToken);
        log.info("Session revocation completed revoked={}", revoked);
    }

    private String randomToken() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    public record ChallengeResponse(String nonce, Instant expiresAt) { }
    public record UserResponse(UUID id, String displayName, String email) { }
    public record AuthResponse(String accessToken, String tokenType, Instant expiresAt,
                               UserResponse user, UUID deviceId, boolean newUser) { }
}
