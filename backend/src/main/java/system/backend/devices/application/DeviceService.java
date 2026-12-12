package system.backend.devices.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.application.AuthSessionService;
import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;
import system.backend.devices.persistence.entity.RegisteredDevice;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;

@Service
public class DeviceService {
    private final RegisteredDeviceRepository devices;
    private final AuthSessionService sessions;
    private final system.backend.devices.persistence.repository.DevicePushTokenRepository pushTokens;
    private final ApplicationEventPublisher events;

    public DeviceService(RegisteredDeviceRepository devices, AuthSessionService sessions,
                         system.backend.devices.persistence.repository.DevicePushTokenRepository pushTokens,
                         ApplicationEventPublisher events) {
        this.devices = devices;
        this.sessions = sessions;
        this.pushTokens = pushTokens;
        this.events = events;
    }

    @Transactional
    public UUID registerForSignIn(UUID userId, DeviceRegistration request) {
        String name = validate(request);
        var existing = devices.findByUserIdAndInstallationId(userId, request.installationId());
        if (existing.isPresent()) {
            var device = existing.orElseThrow();
            if (device.getPlatform() != request.platform())
                throw new InvalidDeviceException("Installation platform cannot change");
            device.seenAs(request.deviceType(), name);
            return device.getId();
        }
        return devices.save(new RegisteredDevice(userId, request.installationId(),
                request.platform(), request.deviceType(), name)).getId();
    }

    @Transactional
    public DeviceResponse registerCurrent(UUID userId, String accessToken, DeviceRegistration request) {
        validate(request);
        if (request.platform() != DevicePlatform.ANDROID)
            throw new InvalidDeviceException("Current-device registration requires Android");
        UUID boundDeviceId = sessions.deviceForToken(accessToken);
        if (boundDeviceId != null) {
            var boundDevice = devices.findByIdAndUserId(boundDeviceId, userId)
                    .orElseThrow(DeviceNotFoundException::new);
            if (!boundDevice.getInstallationId().equals(request.installationId()))
                throw new InvalidDeviceException("Current session is bound to another installation");
        }
        UUID deviceId = registerForSignIn(userId, request);
        if (!sessions.bindDevice(accessToken, userId, deviceId))
            throw new InvalidDeviceException("Current session is no longer active");
        return toResponse(devices.findById(deviceId).orElseThrow(), deviceId);
    }

    @Transactional(readOnly = true)
    public List<DeviceResponse> list(UUID userId, String accessToken) {
        UUID currentId = sessions.deviceForToken(accessToken);
        return devices.findByUserIdAndRemovedAtIsNullOrderByLastSeenAtDesc(userId)
                .stream().map(device -> toResponse(device, currentId)).toList();
    }

    @Transactional
    public void remove(UUID userId, UUID deviceId) {
        var device = devices.findByIdAndUserId(deviceId, userId).orElseThrow(DeviceNotFoundException::new);
        if (device.getRemovedAt() == null) device.remove();
        pushTokens.deleteByUserIdAndDeviceId(userId, deviceId);
        sessions.revokeDevice(deviceId);
        events.publishEvent(new DeviceRemoved(deviceId));
    }

    @Transactional(readOnly = true)
    public boolean isActiveOwned(UUID userId, UUID deviceId) {
        return deviceId != null && devices.findByIdAndUserId(deviceId, userId)
                .filter(device -> device.getRemovedAt() == null).isPresent();
    }

    private String validate(DeviceRegistration request) {
        if (request == null || request.installationId() == null || request.platform() == null
                || request.deviceType() == null || request.displayName() == null)
            throw new InvalidDeviceException("Device details are required");
        String name = request.displayName().strip();
        if (name.isEmpty() || name.length() > 100)
            throw new InvalidDeviceException("Device name must be 1 to 100 characters");
        boolean validKind = (request.platform() == DevicePlatform.ANDROID &&
                (request.deviceType() == DeviceType.PHONE || request.deviceType() == DeviceType.TABLET)) ||
                (request.platform() == DevicePlatform.CHROME_EXTENSION &&
                        request.deviceType() == DeviceType.BROWSER_EXTENSION);
        if (!validKind) throw new InvalidDeviceException("Platform and device type do not match");
        return name;
    }

    private DeviceResponse toResponse(RegisteredDevice device, UUID currentId) {
        return new DeviceResponse(device.getId(), device.getPlatform(), device.getDeviceType(),
                device.getDisplayName(), device.getRegisteredAt(), device.getLastSeenAt(),
                device.getId().equals(currentId));
    }

    public record DeviceResponse(UUID id, DevicePlatform platform, DeviceType deviceType,
                                 String displayName, Instant registeredAt, Instant lastSeenAt,
                                 boolean current) { }
    public record DeviceRemoved(UUID deviceId) { }
}
