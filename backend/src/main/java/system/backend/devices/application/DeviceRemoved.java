package system.backend.devices.application;

import java.util.UUID;

/** Published inside the removal transaction, so other features can drop what they hold for the device. */
public record DeviceRemoved(UUID userId, UUID deviceId) { }
