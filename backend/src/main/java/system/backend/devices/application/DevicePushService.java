package system.backend.devices.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.application.AuthSessionService;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.persistence.entity.DevicePushToken;
import system.backend.devices.persistence.repository.DevicePushTokenRepository;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;

@Service
public class DevicePushService {
    private final DevicePushTokenRepository tokens;
    private final RegisteredDeviceRepository devices;
    private final AuthSessionService sessions;
    public DevicePushService(DevicePushTokenRepository tokens, RegisteredDeviceRepository devices, AuthSessionService sessions) {
        this.tokens = tokens; this.devices = devices; this.sessions = sessions;
    }
    @Transactional
    public void register(UUID userId, String sessionToken, String pushToken) {
        if (pushToken == null || pushToken.isBlank() || pushToken.length() > 4096)
            throw new InvalidDeviceException("Invalid push token");
        UUID deviceId = sessions.deviceForToken(sessionToken);
        var device = deviceId == null ? null : devices.findByIdAndUserId(deviceId, userId).orElse(null);
        if (device == null || device.getRemovedAt() != null || device.getPlatform() != DevicePlatform.ANDROID)
            throw new InvalidDeviceException("Current Android device is required");
        tokens.findByToken(pushToken).filter(other -> !other.getDeviceId().equals(deviceId)).ifPresent(other -> {
            tokens.delete(other);
            tokens.flush();
        });
        var existing = tokens.findById(deviceId).orElse(null);
        if (existing == null) tokens.save(new DevicePushToken(userId, deviceId, pushToken));
        else existing.update(pushToken);
    }
    @Transactional
    public void unregister(UUID userId, String sessionToken) {
        UUID deviceId = sessions.deviceForToken(sessionToken);
        if (deviceId != null) tokens.deleteByUserIdAndDeviceId(userId, deviceId);
    }
    @Transactional(readOnly = true)
    public Optional<String> tokenFor(UUID deviceId) {
        return tokens.findById(deviceId).map(DevicePushToken::getToken);
    }
    /** Firebase says the app is gone from this device. */
    @Transactional
    public void forget(UUID deviceId) { tokens.deleteById(deviceId); }
}
