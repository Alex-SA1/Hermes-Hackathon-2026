package system.backend.auth.application;

import java.security.SecureRandom;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.GeneralSecurityException;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.X509EncodedKeySpec;
import java.util.HexFormat;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.persistence.entity.ChromePairing;
import system.backend.auth.persistence.repository.ChromePairingRepository;
import system.backend.auth.persistence.repository.ExternalIdentityRepository;
import system.backend.devices.application.DeviceRegistration;
import system.backend.devices.application.DeviceService;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;

@Service
public class ChromePairingService {
    private static final Duration LIFETIME = Duration.ofMinutes(10);
    private final GoogleChromeVerifier google;
    private final ExternalIdentityRepository identities;
    private final ChromePairingRepository pairings;
    private final AuthSessionService sessions;
    private final RegisteredDeviceRepository registeredDevices;
    private final DeviceService devices;
    private final AuthService auth;
    private final SecureRandom random = new SecureRandom();

    public ChromePairingService(GoogleChromeVerifier google, ExternalIdentityRepository identities,
            ChromePairingRepository pairings, AuthSessionService sessions,
            RegisteredDeviceRepository registeredDevices, DeviceService devices, AuthService auth) {
        this.google = google;
        this.identities = identities;
        this.pairings = pairings;
        this.sessions = sessions;
        this.registeredDevices = registeredDevices;
        this.devices = devices;
        this.auth = auth;
    }

    public PairingStarted start(String googleAccessToken, UUID installationId, String displayName, String browserPublicKey) {
        if (installationId == null || displayName == null || displayName.strip().isEmpty()
                || displayName.strip().length() > 100 || browserPublicKey == null || browserPublicKey.length() > 300)
            throw new ChromePairingException(ChromePairingException.Reason.INVALID);
        byte[] publicKey;
        try { publicKey = Base64.getUrlDecoder().decode(browserPublicKey); }
        catch (IllegalArgumentException ex) { throw new ChromePairingException(ChromePairingException.Reason.INVALID); }
        if (publicKey.length < 65 || publicKey.length > 200)
            throw new ChromePairingException(ChromePairingException.Reason.INVALID);
        try {
            var key = KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(publicKey));
            var parameters = AlgorithmParameters.getInstance("EC");
            parameters.init(new ECGenParameterSpec("secp256r1"));
            var expected = parameters.getParameterSpec(ECParameterSpec.class);
            if (!(key instanceof ECPublicKey ec) || !ec.getParams().getOrder().equals(expected.getOrder())
                    || !ec.getParams().getCurve().equals(expected.getCurve()))
                throw new ChromePairingException(ChromePairingException.Reason.INVALID);
        } catch (GeneralSecurityException ex) {
            throw new ChromePairingException(ChromePairingException.Reason.INVALID);
        }
        String subject = google.subject(googleAccessToken);
        var identity = identities.findByProviderAndProviderSubject("google", subject)
                .orElseThrow(InvalidGoogleTokenException::new);
        UUID userId = identity.getUser().getId();
        if (pairings.countByUserIdAndStatusAndExpiresAtAfter(userId, ChromePairing.Status.PENDING,
                Instant.now()) >= 5)
            throw new ChromePairingException(ChromePairingException.Reason.INVALID);
        byte[] secretBytes = new byte[32];
        random.nextBytes(secretBytes);
        String requestToken = Base64.getUrlEncoder().withoutPadding().encodeToString(secretBytes);
        String code = String.format(java.util.Locale.ROOT, "%06d", random.nextInt(1_000_000));
        var pairing = pairings.save(new ChromePairing(userId, installationId,
                displayName.strip(), TokenDigests.sha256(requestToken), code, Instant.now().plus(LIFETIME), browserPublicKey));
        return new PairingStarted(pairing.getId(), requestToken, code, fingerprint(publicKey), pairing.getExpiresAt());
    }

    @Transactional(readOnly = true)
    public List<PendingPairing> pending(UUID userId, String androidToken) {
        requireAndroid(userId, androidToken);
        return pairings.findTop20ByUserIdAndStatusAndExpiresAtAfterOrderByCreatedAtDesc(
                userId, ChromePairing.Status.PENDING, Instant.now()).stream()
                .map(p -> new PendingPairing(p.getId(), p.getDisplayName(),
                        p.getVerificationCode(), p.getBrowserPublicKey(), fingerprint(Base64.getUrlDecoder()
                                .decode(p.getBrowserPublicKey())), p.getExpiresAt())).toList();
    }

    @Transactional
    public void decide(UUID userId, String androidToken, UUID pairingId, boolean approve, String keyEnvelope) {
        requireAndroid(userId, androidToken);
        var pairing = pairings.lockById(pairingId)
                .orElseThrow(() -> new ChromePairingException(ChromePairingException.Reason.NOT_FOUND));
        if (!pairing.getUserId().equals(userId))
            throw new ChromePairingException(ChromePairingException.Reason.NOT_FOUND);
        if (!Instant.now().isBefore(pairing.getExpiresAt()))
            throw new ChromePairingException(ChromePairingException.Reason.EXPIRED);
        if (pairing.getStatus() != ChromePairing.Status.PENDING)
            throw new ChromePairingException(ChromePairingException.Reason.INVALID);
        if (approve) {
            if (keyEnvelope == null || keyEnvelope.length() < 40 || keyEnvelope.length() > 2048)
                throw new ChromePairingException(ChromePairingException.Reason.INVALID);
            pairing.approve(keyEnvelope);
        } else pairing.deny();
    }

    @Transactional
    public Completion complete(UUID pairingId, String requestToken) {
        if (requestToken == null || requestToken.length() != 43)
            throw new ChromePairingException(ChromePairingException.Reason.FORBIDDEN);
        var pairing = pairings.lockById(pairingId)
                .orElseThrow(() -> new ChromePairingException(ChromePairingException.Reason.NOT_FOUND));
        if (!TokenDigests.sha256(requestToken).equals(pairing.getRequestTokenHash()))
            throw new ChromePairingException(ChromePairingException.Reason.FORBIDDEN);
        if (!Instant.now().isBefore(pairing.getExpiresAt()))
            throw new ChromePairingException(ChromePairingException.Reason.EXPIRED);
        if (pairing.getStatus() == ChromePairing.Status.DENIED)
            throw new ChromePairingException(ChromePairingException.Reason.DENIED);
        if (pairing.getStatus() == ChromePairing.Status.PENDING) return new Completion("PENDING", null, null);
        if (pairing.getConsumedAt() != null)
            throw new ChromePairingException(ChromePairingException.Reason.INVALID);
        UUID deviceId = devices.registerForSignIn(pairing.getUserId(), new DeviceRegistration(
                pairing.getInstallationId(), DevicePlatform.CHROME_EXTENSION,
                DeviceType.BROWSER_EXTENSION, pairing.getDisplayName()));
        var session = auth.issueDeviceSession(pairing.getUserId(), deviceId);
        pairing.consume();
        return new Completion("ACTIVE", session, pairing.getKeyEnvelope());
    }

    private void requireAndroid(UUID userId, String accessToken) {
        UUID deviceId = sessions.deviceForToken(accessToken);
        var device = deviceId == null ? null : registeredDevices.findByIdAndUserId(deviceId, userId).orElse(null);
        if (device == null || device.getRemovedAt() != null || device.getPlatform() != DevicePlatform.ANDROID)
            throw new ChromePairingException(ChromePairingException.Reason.FORBIDDEN);
    }

    private static String fingerprint(byte[] publicKey) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(publicKey)).substring(0, 12); }
        catch (NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }

    public record PairingStarted(UUID pairingId, String requestToken, String verificationCode,
                                 String keyFingerprint, Instant expiresAt) { }
    public record PendingPairing(UUID id, String displayName, String verificationCode,
                                 String browserPublicKey, String keyFingerprint, Instant expiresAt) { }
    public record Completion(String status, AuthService.AuthResponse session, String keyEnvelope) { }
}
