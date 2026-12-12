package system.backend.patterns.application;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import system.backend.apps.application.AppIdentityService;
import system.backend.apps.domain.AppPlatform;
import system.backend.auth.application.AuthSessionService;
import system.backend.devices.persistence.repository.RegisteredDeviceRepository;
import system.backend.patterns.persistence.entity.PatternEvent;
import system.backend.patterns.persistence.repository.PatternEventRepository;
import system.backend.patterns.persistence.repository.PatternEventWriteRepository;
import system.backend.sync.application.ChangeRecorder;

@Service
public class PatternEventService {
    private final PatternEventRepository events;
    private final PatternEventWriteRepository writes;
    private final RegisteredDeviceRepository devices;
    private final AuthSessionService sessions;
    private final AppIdentityService apps;
    private final ChangeRecorder changes;
    private final JsonMapper json;

    public PatternEventService(PatternEventRepository events, PatternEventWriteRepository writes,
            RegisteredDeviceRepository devices, AuthSessionService sessions, AppIdentityService apps,
            ChangeRecorder changes, JsonMapper json) {
        this.events = events; this.writes = writes; this.devices = devices; this.sessions = sessions;
        this.apps = apps; this.changes = changes; this.json = json;
    }

    @Transactional
    public UploadResult upload(UUID userId, String accessToken, Upload request) {
        validate(request);
        UUID deviceId = sessions.deviceForToken(accessToken);
        var device = deviceId == null ? null : devices.findByIdAndUserId(deviceId, userId).orElse(null);
        if (device == null || device.getRemovedAt() != null)
            throw new EventDeviceRequiredException();
        if (!device.getPlatform().name().equals(request.app().platform().name()))
            throw new IllegalArgumentException("App platform must match the current device");
        writes.lockId(request.id());
        var existing = events.findById(request.id());
        if (existing.isPresent()) {
            var event = existing.orElseThrow();
            if (!event.getUserId().equals(userId) || !event.getDeviceId().equals(deviceId)
                    || event.getOccurredAt().compareTo(request.occurredAt()) != 0
                    || !event.getPatternCode().equals(request.patternCode()) || event.getSeverity() != request.severity()
                    || !event.getRuleVersion().equals(request.ruleVersion())
                    || !event.getEvidence().equals(request.evidence() == null ? Map.of() : request.evidence())
                    || event.getAppId() == null)
                throw new EventConflictException();
            // Resolve the stable app identity as well, so an ID cannot be replayed for another app.
            var app = apps.resolve(userId, request.app().platform(), request.app().externalAppId(), request.app().displayName());
            if (!event.getAppId().equals(app.getId())) throw new EventConflictException();
            return new UploadResult(event.getId(), false);
        }
        var app = apps.resolve(userId, request.app().platform(), request.app().externalAppId(), request.app().displayName());
        events.saveAndFlush(new PatternEvent(request.id(), userId, deviceId, app.getId(),
                request.patternCode(), request.occurredAt(), request.severity(), request.ruleVersion(), request.evidence()));
        changes.record(userId, "PATTERN_EVENT", request.id(), "UPSERT");
        return new UploadResult(request.id(), true);
    }

    @Transactional(readOnly = true)
    public EventResponse get(UUID userId, UUID id) {
        var event = events.findByIdAndUserId(id, userId).orElse(null);
        return event == null ? null : new EventResponse(event.getId(), event.getDeviceId(), event.getAppId(),
                event.getPatternCode(), event.getOccurredAt(), event.getSeverity(), event.getRuleVersion(), event.getEvidence());
    }

    private void validate(Upload r) {
        if (r == null || r.id() == null || r.app() == null || r.app().platform() == null
                || r.patternCode() == null || !r.patternCode().matches("[A-Z0-9_]{1,64}")
                || r.occurredAt() == null || r.occurredAt().isAfter(Instant.now().plusSeconds(300))
                || r.occurredAt().isBefore(Instant.now().minusSeconds(366L * 24 * 3600))
                || r.severity() < 1 || r.severity() > 3 || r.ruleVersion() == null
                || r.ruleVersion().isBlank() || r.ruleVersion().length() > 40)
            throw new IllegalArgumentException("Invalid pattern event");
        try {
            if (json.writeValueAsBytes(r.evidence() == null ? Map.of() : r.evidence()).length > 4096)
                throw new IllegalArgumentException("Event evidence is too large");
        } catch (JacksonException e) { throw new IllegalArgumentException("Invalid event evidence"); }
        if (r.evidence() != null) {
            for (var entry : r.evidence().entrySet()) {
                Object value = entry.getValue();
                if (!entry.getKey().matches("[A-Za-z][A-Za-z0-9_]{0,39}")
                        || !(value instanceof Number || value instanceof Boolean ||
                        (value instanceof String text && text.length() <= 64 && !text.contains("://"))))
                    throw new IllegalArgumentException("Event evidence must contain short scalar metadata only");
            }
        }
    }

    public record AppIdentity(AppPlatform platform, String externalAppId, String displayName) { }
    public record Upload(UUID id, AppIdentity app, String patternCode, Instant occurredAt,
                         short severity, String ruleVersion, Map<String, Object> evidence) { }
    public record UploadResult(UUID id, boolean created) { }
    public record EventResponse(UUID id, UUID deviceId, UUID appId, String patternCode, Instant occurredAt,
                                short severity, String ruleVersion, Map<String, Object> evidence) { }
}
