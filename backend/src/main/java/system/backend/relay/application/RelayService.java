package system.backend.relay.application;

import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.auth.application.AuthSessionService;
import system.backend.devices.application.DeviceNotFoundException;
import system.backend.devices.application.DeviceRemoved;
import system.backend.devices.application.DeviceService;
import system.backend.relay.persistence.entity.RelayEnvelope;
import system.backend.relay.persistence.repository.RelayEnvelopeRepository;

/** Passes encrypted envelopes between one user's devices. It never sees what is inside them. */
@Service
public class RelayService {
    private static final int MAX_PAYLOAD_BYTES = 64 * 1024;
    private static final int MAX_PAGE = 100;
    /** As long as a session lasts: a device silent for longer has to sign in again anyway. */
    private static final Duration KEEP_UNDELIVERED = Duration.ofDays(30);

    private final RelayEnvelopeRepository envelopes;
    private final DeviceService devices;
    private final AuthSessionService sessions;
    private final ApplicationEventPublisher events;

    public RelayService(RelayEnvelopeRepository envelopes, DeviceService devices,
                        AuthSessionService sessions, ApplicationEventPublisher events) {
        this.envelopes = envelopes;
        this.devices = devices;
        this.sessions = sessions;
        this.events = events;
    }

    @Transactional
    public UploadResult upload(UUID userId, String accessToken, Upload request) {
        validate(request);
        UUID sender = currentDevice(userId, accessToken);
        if (sender.equals(request.targetDeviceId()))
            throw new IllegalArgumentException("An envelope must go to another device");
        if (!devices.isActive(userId, request.targetDeviceId())) throw new DeviceNotFoundException();

        boolean created = envelopes.insertIfAbsent(request.id(), userId, sender,
                request.targetDeviceId(), request.payload()) == 1;
        if (created) events.publishEvent(new EnvelopeQueued(userId, request.targetDeviceId()));
        else requireSameEnvelope(request, sender);
        return new UploadResult(request.id(), created);
    }

    @Transactional(readOnly = true)
    public EnvelopePage waiting(UUID userId, String accessToken, int limit) {
        if (limit < 1 || limit > MAX_PAGE) throw new IllegalArgumentException("Limit must be 1 to " + MAX_PAGE);
        var rows = envelopes.findByTargetDeviceIdOrderBySequenceAsc(
                currentDevice(userId, accessToken), Limit.of(limit + 1));
        var page = rows.stream().limit(limit).map(row -> new EnvelopeResponse(row.getId(),
                row.getSenderDeviceId(), row.getPayload(), row.getCreatedAt())).toList();
        return new EnvelopePage(page, rows.size() > limit);
    }

    /** Safe to repeat: an envelope that is already gone counts as acknowledged. */
    @Transactional
    public void acknowledge(UUID userId, String accessToken, UUID envelopeId) {
        envelopes.deleteForTarget(envelopeId, currentDevice(userId, accessToken));
    }

    @EventListener
    @Transactional
    public void dropFor(DeviceRemoved removed) { envelopes.deleteForDevice(removed.deviceId()); }

    @Scheduled(fixedDelay = 86_400_000)
    @Transactional
    public void removeUndelivered() { envelopes.deleteCreatedBefore(Instant.now().minus(KEEP_UNDELIVERED)); }

    private void validate(Upload request) {
        if (request == null || request.id() == null || request.targetDeviceId() == null || request.payload() == null)
            throw new IllegalArgumentException("Envelope ID, target device and payload are required");
        if (request.payload().length == 0 || request.payload().length > MAX_PAYLOAD_BYTES)
            throw new IllegalArgumentException("Payload must be 1 to " + MAX_PAYLOAD_BYTES + " bytes");
    }

    private UUID currentDevice(UUID userId, String accessToken) {
        UUID deviceId = sessions.deviceForToken(accessToken);
        if (deviceId == null || !devices.isActive(userId, deviceId)) throw new RelayDeviceRequiredException();
        return deviceId;
    }

    private void requireSameEnvelope(Upload request, UUID sender) {
        RelayEnvelope existing = envelopes.findById(request.id()).orElseThrow(EnvelopeConflictException::new);
        if (!existing.getSenderDeviceId().equals(sender)
                || !existing.getTargetDeviceId().equals(request.targetDeviceId())
                || !Arrays.equals(existing.getPayload(), request.payload()))
            throw new EnvelopeConflictException();
    }

    public record Upload(UUID id, UUID targetDeviceId, byte[] payload) { }
    public record UploadResult(UUID id, boolean created) { }
    public record EnvelopeResponse(UUID id, UUID senderDeviceId, byte[] payload, Instant createdAt) { }
    public record EnvelopePage(List<EnvelopeResponse> envelopes, boolean hasMore) { }
    public record EnvelopeQueued(UUID userId, UUID targetDeviceId) { }
}
