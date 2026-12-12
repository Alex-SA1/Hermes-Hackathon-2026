package system.backend.devices.application;

import system.backend.devices.domain.DevicePlatform;
import system.backend.devices.domain.DeviceType;

import java.util.UUID;

public record DeviceRegistration(UUID installationId, DevicePlatform platform,
                                 DeviceType deviceType, String displayName) { }
